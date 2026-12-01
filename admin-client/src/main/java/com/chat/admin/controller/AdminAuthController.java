package com.chat.admin.controller;

import com.chat.admin.network.SocketClient;
import com.chat.common.dto.ResponseEnvelope;
import com.chat.common.dto.admin.AdminUserInfo;
import com.chat.common.dto.auth.AuthenticationResult;
import com.chat.common.dto.auth.LoginRequest;
import com.chat.common.dto.social.UserTarget;
import com.chat.common.enums.ActionType;
import com.chat.common.enums.ErrorCode;
import com.chat.common.enums.UserRole;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import java.io.IOException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

/** Controller handling authentication and administrator role gating for the Admin Console. */
public final class AdminAuthController {
  private static final SocketClient SHARED_SOCKET_CLIENT = new SocketClient();

  private final SocketClient socketClient;
  private final ObjectMapper mapper;

  private static final long RESPONSE_TIMEOUT_SECONDS = 5;

  public static final String NOT_ADMIN_MESSAGE =
      "Account does not have administrator privileges.";

  public record AuthResult(boolean success, AdminUserInfo adminUser, String errorMessage) {}

  public AdminAuthController() {
    this(SHARED_SOCKET_CLIENT);
  }

  public AdminAuthController(SocketClient socketClient) {
    this.socketClient = socketClient;
    this.mapper =
        JsonMapper.builder()
            .addModule(new JavaTimeModule())
            .disable(DeserializationFeature.ADJUST_DATES_TO_CONTEXT_TIME_ZONE)
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
            .build();
  }

  public static SocketClient getSharedSocketClient() {
    return SHARED_SOCKET_CLIENT;
  }

  public SocketClient getSocketClient() {
    return socketClient;
  }

  /** Executes asynchronous 2-step admin authentication over TCP socket. */
  public CompletableFuture<AuthResult> authenticateAsync(String username, String password) {
    if (username == null || username.trim().isEmpty()) {
      return CompletableFuture.completedFuture(
          new AuthResult(false, null, "Please enter an administrator username."));
    }
    if (password == null || password.isEmpty()) {
      return CompletableFuture.completedFuture(
          new AuthResult(false, null, "Please enter your password."));
    }

    String cleanUser = username.trim();

    try {
      if (!socketClient.isConnected()) {
        socketClient.connect();
      }
    } catch (IOException ex) {
      return CompletableFuture.completedFuture(
          new AuthResult(false, null, "Unable to connect to the server: " + ex.getMessage()));
    }

    // The password is sent exactly as typed: leading/trailing spaces may be part of it.
    LoginRequest loginReq = new LoginRequest(cleanUser, password);
    return socketClient
        .sendAsync(ActionType.LOGIN, loginReq)
        .orTimeout(RESPONSE_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .exceptionally(ex -> null)
        .thenCompose(
            loginResp -> {
              if (loginResp == null) {
                return CompletableFuture.completedFuture(
                    new AuthResult(
                        false,
                        null,
                        "Unable to connect to the server or the server did not respond."));
              }
              if (!loginResp.success()) {
                String msg = mapErrorCode(loginResp.errorCode(), loginResp.message());
                return CompletableFuture.completedFuture(new AuthResult(false, null, msg));
              }

              // From here on the server session is authenticated: every failure must LOGOUT.
              long userId;
              try {
                AuthenticationResult authResult =
                    mapper.treeToValue(loginResp.data(), AuthenticationResult.class);
                userId = authResult.user().userId();
              } catch (Exception e) {
                return rejectAndLogout(
                    "Failed to parse authentication response from the server.");
              }

              // Step 2: Verify administrative privileges via ADMIN_GET_USER
              return socketClient
                  .sendAsync(ActionType.ADMIN_GET_USER, new UserTarget(userId))
                  .orTimeout(RESPONSE_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                  .exceptionally(ex -> null)
                  .thenCompose(adminResp -> verifyAdminResponse(adminResp));
            });
  }

  private CompletableFuture<AuthResult> verifyAdminResponse(ResponseEnvelope adminResp) {
    if (adminResp == null) {
      return rejectAndLogout(
          "Unable to verify administrator privileges: server did not respond.");
    }
    if (!adminResp.success()) {
      if (adminResp.errorCode() == ErrorCode.UNAUTHORIZED) {
        return rejectAndLogout(NOT_ADMIN_MESSAGE);
      }
      return rejectAndLogout(
          "Unable to verify administrator privileges: "
              + mapErrorCode(adminResp.errorCode(), adminResp.message()));
    }

    AdminUserInfo adminInfo;
    try {
      adminInfo = mapper.treeToValue(adminResp.data(), AdminUserInfo.class);
    } catch (Exception e) {
      return rejectAndLogout("Failed to parse administrator privilege details.");
    }
    if (adminInfo == null || adminInfo.account().role() != UserRole.ADMIN) {
      return rejectAndLogout(NOT_ADMIN_MESSAGE);
    }
    return CompletableFuture.completedFuture(new AuthResult(true, adminInfo, null));
  }

  /**
   * Ends the half-open server session, then reports the failure regardless of the LOGOUT outcome.
   */
  private CompletableFuture<AuthResult> rejectAndLogout(String message) {
    return logoutAsync()
        .orTimeout(RESPONSE_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .exceptionally(ex -> null)
        .thenApply(ignored -> new AuthResult(false, null, message));
  }

  /** Synchronous bridge for legacy or blocking authentication invocations. */
  public AuthResult authenticate(String username, String password) {
    try {
      return authenticateAsync(username, password)
          .get(3 * RESPONSE_TIMEOUT_SECONDS + 1, TimeUnit.SECONDS);
    } catch (Exception e) {
      return new AuthResult(false, null, "Connection timed out or the server did not respond.");
    }
  }

  /** Sends a LOGOUT action to clean up server session state. */
  public CompletableFuture<ResponseEnvelope> logoutAsync() {
    if (!socketClient.isConnected()) {
      return CompletableFuture.completedFuture(null);
    }
    return socketClient.sendAsync(ActionType.LOGOUT, null);
  }

  private String mapErrorCode(ErrorCode code, String fallbackMessage) {
    if (code == null) {
      return fallbackMessage != null ? fallbackMessage : "Sign-in failed.";
    }
    return switch (code) {
      case INVALID_CREDENTIALS -> "Invalid username or password.";
      case ACCOUNT_LOCKED -> "Account has been locked by a system administrator.";
      case ACCOUNT_DELETED -> "Account has been disabled or deleted.";
      case UNAUTHORIZED -> NOT_ADMIN_MESSAGE;
      case UNAUTHENTICATED -> "Session is not authenticated.";
      default ->
          (fallbackMessage != null && !fallbackMessage.isBlank())
              ? fallbackMessage
              : "Sign-in failed (Error code: " + code + ").";
    };
  }
}
