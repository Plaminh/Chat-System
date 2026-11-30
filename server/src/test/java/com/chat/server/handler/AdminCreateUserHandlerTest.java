package com.chat.server.handler;

import static org.junit.jupiter.api.Assertions.*;

import com.chat.common.dto.RequestEnvelope;
import com.chat.common.dto.ResponseEnvelope;
import com.chat.common.dto.admin.AdminCreateUserRequest;
import com.chat.common.dto.admin.AdminUserInfo;
import com.chat.common.dto.auth.RegisterRequest;
import com.chat.common.enums.AccountStatus;
import com.chat.common.enums.ActionType;
import com.chat.common.enums.ErrorCode;
import com.chat.common.enums.Gender;
import com.chat.common.enums.UserRole;
import com.chat.common.exception.ProtocolValidationException;
import com.chat.server.handler.impl.AdminCreateUserHandler;
import com.chat.server.model.User;
import com.chat.server.session.OnlineSessionRegistry;
import com.chat.server.session.SessionContext;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class AdminCreateUserHandlerTest {
  private final ObjectMapper mapper = AuthHandlerTestSupport.MAPPER;
  private AuthHandlerTestSupport.StubUserRepository userRepository;
  private OnlineSessionRegistry sessionRegistry;
  private AdminCreateUserHandler handler;

  @BeforeEach
  void setUp() {
    userRepository = AuthHandlerTestSupport.stubUserRepository();
    sessionRegistry = new OnlineSessionRegistry(mapper);
    handler = new AdminCreateUserHandler(mapper, userRepository, sessionRegistry);
  }

  @Test
  void actionIsAdminCreateUser() {
    assertEquals(ActionType.ADMIN_CREATE_USER, handler.action());
  }

  @Test
  void createsUserSuccessfully() throws Exception {
    RegisterRequest register =
        new RegisterRequest(
            "newuser",
            "secret123",
            "newuser@example.com",
            "New User",
            "123 Street",
            LocalDate.of(2000, 1, 1),
            Gender.MALE);
    AdminCreateUserRequest payload = new AdminCreateUserRequest(register, UserRole.USER);

    RequestEnvelope request =
        new RequestEnvelope("req-create-1", ActionType.ADMIN_CREATE_USER, mapper.valueToTree(payload));
    SessionContext session = new SessionContext("conn-1");
    session.authenticate(1L, "admin", UserRole.ADMIN);

    ResponseEnvelope response = handler.handle(request, session);

    assertTrue(response.success());
    assertEquals("req-create-1", response.requestId());
    assertNotNull(response.data());

    AdminUserInfo info = mapper.treeToValue(response.data(), AdminUserInfo.class);
    assertEquals("newuser", info.account().summary().username());
    assertEquals("New User", info.account().summary().fullName());
    assertEquals("newuser@example.com", info.account().email());
    assertEquals(AccountStatus.ACTIVE, info.account().summary().accountStatus());
    assertTrue(userRepository.existsByUsername("newuser"));
  }

  @Test
  void rejectsDuplicateUsername() throws Exception {
    User existing =
        AuthHandlerTestSupport.createTestUser(2L, "existing", UserRole.USER, AccountStatus.ACTIVE);
    userRepository.addUser(existing);

    RegisterRequest register =
        new RegisterRequest(
            "existing",
            "secret123",
            "other@example.com",
            "Other User",
            "456 Street",
            LocalDate.of(2000, 1, 1),
            Gender.FEMALE);
    AdminCreateUserRequest payload = new AdminCreateUserRequest(register, UserRole.USER);

    RequestEnvelope request =
        new RequestEnvelope("req-create-2", ActionType.ADMIN_CREATE_USER, mapper.valueToTree(payload));
    SessionContext session = new SessionContext("conn-1");

    ResponseEnvelope response = handler.handle(request, session);

    assertFalse(response.success());
    assertEquals(ErrorCode.ALREADY_EXISTS, response.errorCode());
  }

  @Test
  void rejectsDuplicateEmail() throws Exception {
    User existing =
        AuthHandlerTestSupport.createTestUser(2L, "existing", UserRole.USER, AccountStatus.ACTIVE);
    userRepository.addUser(existing);

    RegisterRequest register =
        new RegisterRequest(
            "unique_user",
            "secret123",
            existing.email(),
            "Unique User",
            "456 Street",
            LocalDate.of(2000, 1, 1),
            Gender.FEMALE);
    AdminCreateUserRequest payload = new AdminCreateUserRequest(register, UserRole.USER);

    RequestEnvelope request =
        new RequestEnvelope("req-create-3", ActionType.ADMIN_CREATE_USER, mapper.valueToTree(payload));
    SessionContext session = new SessionContext("conn-1");

    ResponseEnvelope response = handler.handle(request, session);

    assertFalse(response.success());
    assertEquals(ErrorCode.ALREADY_EXISTS, response.errorCode());
  }

  @Test
  void rejectsShortPassword() {
    RegisterRequest register =
        new RegisterRequest(
            "shortpwd",
            "123",
            "shortpwd@example.com",
            "Short Pwd",
            "456 Street",
            LocalDate.of(2000, 1, 1),
            Gender.FEMALE);
    AdminCreateUserRequest payload = new AdminCreateUserRequest(register, UserRole.USER);

    RequestEnvelope request =
        new RequestEnvelope("req-create-4", ActionType.ADMIN_CREATE_USER, mapper.valueToTree(payload));
    SessionContext session = new SessionContext("conn-1");

    assertThrows(ProtocolValidationException.class, () -> handler.handle(request, session));
  }
}
