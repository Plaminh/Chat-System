package com.chat.server.handler;

import static org.junit.jupiter.api.Assertions.*;

import com.chat.common.dto.RequestEnvelope;
import com.chat.common.dto.ResponseEnvelope;
import com.chat.common.dto.admin.AdminUpdateUserRequest;
import com.chat.common.dto.admin.AdminUserInfo;
import com.chat.common.dto.user.UpdateProfileRequest;
import com.chat.common.enums.AccountStatus;
import com.chat.common.enums.ActionType;
import com.chat.common.enums.ErrorCode;
import com.chat.common.enums.Gender;
import com.chat.common.enums.UserRole;
import com.chat.server.handler.impl.AdminUpdateUserHandler;
import com.chat.server.model.User;
import com.chat.server.session.OnlineSessionRegistry;
import com.chat.server.session.SessionContext;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class AdminUpdateUserHandlerTest {
  private final ObjectMapper mapper = AuthHandlerTestSupport.MAPPER;
  private AuthHandlerTestSupport.StubUserRepository userRepository;
  private OnlineSessionRegistry sessionRegistry;
  private AdminUpdateUserHandler handler;

  @BeforeEach
  void setUp() {
    userRepository = AuthHandlerTestSupport.stubUserRepository();
    sessionRegistry = new OnlineSessionRegistry(mapper);
    handler = new AdminUpdateUserHandler(mapper, userRepository, sessionRegistry);
  }

  @Test
  void actionIsAdminUpdateUser() {
    assertEquals(ActionType.ADMIN_UPDATE_USER, handler.action());
  }

  @Test
  void updatesUserProfileSuccessfully() throws Exception {
    User user =
        AuthHandlerTestSupport.createTestUser(5L, "bob", UserRole.USER, AccountStatus.ACTIVE);
    userRepository.addUser(user);

    UpdateProfileRequest profile =
        new UpdateProfileRequest(
            "Bob Updated",
            "bob_updated@example.com",
            "New Address 99",
            LocalDate.of(1996, 6, 15),
            Gender.MALE);
    AdminUpdateUserRequest payload = new AdminUpdateUserRequest(5L, profile, UserRole.USER);

    RequestEnvelope request =
        new RequestEnvelope("req-update-1", ActionType.ADMIN_UPDATE_USER, mapper.valueToTree(payload));
    SessionContext session = new SessionContext("conn-1");

    ResponseEnvelope response = handler.handle(request, session);

    assertTrue(response.success());
    assertEquals("req-update-1", response.requestId());

    AdminUserInfo info = mapper.treeToValue(response.data(), AdminUserInfo.class);
    assertEquals("Bob Updated", info.account().summary().fullName());
    assertEquals("bob_updated@example.com", info.account().email());
    assertEquals("New Address 99", info.account().address());
  }

  @Test
  void returnsNotFoundForNonExistentUser() throws Exception {
    UpdateProfileRequest profile =
        new UpdateProfileRequest(
            "Ghost", "ghost@example.com", "Nowhere", LocalDate.of(1990, 1, 1), Gender.OTHER);
    AdminUpdateUserRequest payload = new AdminUpdateUserRequest(999L, profile, UserRole.USER);

    RequestEnvelope request =
        new RequestEnvelope("req-update-2", ActionType.ADMIN_UPDATE_USER, mapper.valueToTree(payload));
    SessionContext session = new SessionContext("conn-1");

    ResponseEnvelope response = handler.handle(request, session);

    assertFalse(response.success());
    assertEquals(ErrorCode.NOT_FOUND, response.errorCode());
  }

  @Test
  void rejectsDuplicateEmailFromAnotherUser() throws Exception {
    User user1 =
        AuthHandlerTestSupport.createTestUser(10L, "user1", UserRole.USER, AccountStatus.ACTIVE);
    User user2 =
        AuthHandlerTestSupport.createTestUser(11L, "user2", UserRole.USER, AccountStatus.ACTIVE);
    userRepository.addUser(user1);
    userRepository.addUser(user2);

    UpdateProfileRequest profile =
        new UpdateProfileRequest(
            "User 1 New Name",
            user2.email(),
            "Addr",
            LocalDate.of(1990, 1, 1),
            Gender.FEMALE);
    AdminUpdateUserRequest payload = new AdminUpdateUserRequest(10L, profile, UserRole.USER);

    RequestEnvelope request =
        new RequestEnvelope("req-update-3", ActionType.ADMIN_UPDATE_USER, mapper.valueToTree(payload));
    SessionContext session = new SessionContext("conn-1");

    ResponseEnvelope response = handler.handle(request, session);

    assertFalse(response.success());
    assertEquals(ErrorCode.ALREADY_EXISTS, response.errorCode());
  }
}
