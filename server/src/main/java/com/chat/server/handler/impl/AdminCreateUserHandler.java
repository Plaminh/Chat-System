package com.chat.server.handler.impl;

import com.chat.common.dto.RequestEnvelope;
import com.chat.common.dto.ResponseEnvelope;
import com.chat.common.dto.admin.AdminCreateUserRequest;
import com.chat.common.dto.admin.AdminUserInfo;
import com.chat.common.dto.auth.RegisterRequest;
import com.chat.common.dto.user.UserAccountDetail;
import com.chat.common.dto.user.UserSummary;
import com.chat.common.enums.ActionType;
import com.chat.common.enums.ErrorCode;
import com.chat.common.enums.PresenceStatus;
import com.chat.common.enums.UserRole;
import com.chat.common.exception.ProtocolValidationException;
import com.chat.common.protocol.ProtocolValidator;
import com.chat.server.handler.ActionHandler;
import com.chat.server.model.NewUser;
import com.chat.server.model.User;
import com.chat.server.repository.UserRepository;
import com.chat.server.session.OnlineSessionRegistry;
import com.chat.server.session.SessionContext;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Optional;
import java.util.regex.Pattern;
import org.mindrot.jbcrypt.BCrypt;
import org.springframework.stereotype.Component;

@Component
public class AdminCreateUserHandler implements ActionHandler {
  private static final Pattern USERNAME_PATTERN = Pattern.compile("^[a-zA-Z0-9_]{3,32}$");
  private static final Pattern EMAIL_PATTERN = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");

  private final ObjectMapper mapper;
  private final UserRepository userRepository;
  private final OnlineSessionRegistry sessionRegistry;

  public AdminCreateUserHandler(
      ObjectMapper mapper, UserRepository userRepository, OnlineSessionRegistry sessionRegistry) {
    this.mapper = mapper;
    this.userRepository = userRepository;
    this.sessionRegistry = sessionRegistry;
  }

  @Override
  public ActionType action() {
    return ActionType.ADMIN_CREATE_USER;
  }

  @Override
  public ResponseEnvelope handle(RequestEnvelope request, SessionContext session)
      throws ProtocolValidationException {
    String requestId = request.requestId();
    AdminCreateUserRequest payload =
        ProtocolValidator.decodePayload(mapper, request, AdminCreateUserRequest.class);

    if (payload == null || payload.account() == null) {
      return new ResponseEnvelope(
          requestId, false, null, ErrorCode.INVALID_REQUEST, "account is required");
    }

    RegisterRequest account = payload.account();
    validate(requestId, account);

    if (userRepository.existsByUsername(account.username())) {
      return new ResponseEnvelope(
          requestId, false, null, ErrorCode.ALREADY_EXISTS, "Username already exists");
    }
    if (userRepository.existsByEmail(account.email(), 0)) {
      return new ResponseEnvelope(
          requestId, false, null, ErrorCode.ALREADY_EXISTS, "Email already exists");
    }

    UserRole role = payload.role() != null ? payload.role() : UserRole.USER;
    String passwordHash = BCrypt.hashpw(account.password(), BCrypt.gensalt());

    long userId =
        userRepository.insert(
            new NewUser(
                account.username(),
                passwordHash,
                account.email(),
                account.fullName(),
                account.address(),
                account.dateOfBirth(),
                account.gender(),
                role));

    Optional<User> userOpt = userRepository.findById(userId);
    if (userOpt.isEmpty()) {
      return new ResponseEnvelope(
          requestId, false, null, ErrorCode.INTERNAL_ERROR, "Failed to retrieve created user");
    }

    User user = userOpt.get();
    PresenceStatus presence =
        (sessionRegistry != null && sessionRegistry.isUserOnline(user.userId()))
            ? PresenceStatus.ONLINE
            : PresenceStatus.OFFLINE;

    UserSummary summary =
        new UserSummary(
            user.userId(), user.username(), user.fullName(), user.accountStatus(), presence);

    UserAccountDetail detail =
        new UserAccountDetail(
            summary,
            user.email(),
            user.address(),
            user.dateOfBirth(),
            user.gender(),
            user.role(),
            user.createdAt(),
            user.updatedAt());

    AdminUserInfo adminUserInfo = new AdminUserInfo(detail);
    return new ResponseEnvelope(requestId, true, mapper.valueToTree(adminUserInfo), null, null);
  }

  private void validate(String requestId, RegisterRequest account)
      throws ProtocolValidationException {
    if (account.username() == null || !USERNAME_PATTERN.matcher(account.username()).matches()) {
      throw new ProtocolValidationException(
          ErrorCode.VALIDATION_FAILED,
          requestId,
          "username must be 3-32 alphanumeric characters or underscore");
    }
    if (account.password() == null || account.password().length() < 6) {
      throw new ProtocolValidationException(
          ErrorCode.VALIDATION_FAILED, requestId, "password must be at least 6 characters");
    }
    if (account.email() == null || !EMAIL_PATTERN.matcher(account.email()).matches()) {
      throw new ProtocolValidationException(
          ErrorCode.VALIDATION_FAILED, requestId, "email must be a valid email address");
    }
    if (account.fullName() == null || account.fullName().isBlank()) {
      throw new ProtocolValidationException(
          ErrorCode.VALIDATION_FAILED, requestId, "fullName is required");
    }
    if (account.dateOfBirth() == null) {
      throw new ProtocolValidationException(
          ErrorCode.VALIDATION_FAILED, requestId, "dateOfBirth is required");
    }
  }
}
