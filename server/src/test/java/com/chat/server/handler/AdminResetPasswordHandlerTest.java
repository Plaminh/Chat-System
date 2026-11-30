package com.chat.server.handler;

import static org.junit.jupiter.api.Assertions.*;

import com.chat.common.dto.RequestEnvelope;
import com.chat.common.dto.ResponseEnvelope;
import com.chat.common.dto.admin.AdminPasswordResetRequest;
import com.chat.common.enums.AccountStatus;
import com.chat.common.enums.ActionType;
import com.chat.common.enums.ErrorCode;
import com.chat.common.enums.UserRole;
import com.chat.common.exception.ProtocolValidationException;
import com.chat.server.handler.impl.AdminResetPasswordHandler;
import com.chat.server.model.User;
import com.chat.server.session.SessionContext;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mindrot.jbcrypt.BCrypt;

class AdminResetPasswordHandlerTest {
  private final ObjectMapper mapper = AuthHandlerTestSupport.MAPPER;
  private AuthHandlerTestSupport.StubUserRepository userRepository;
  private AdminResetPasswordHandler handler;

  @BeforeEach
  void setUp() {
    userRepository = AuthHandlerTestSupport.stubUserRepository();
    handler = new AdminResetPasswordHandler(mapper, userRepository);
  }

  @Test
  void actionIsAdminResetPassword() {
    assertEquals(ActionType.ADMIN_RESET_PASSWORD, handler.action());
  }

  @Test
  void resetsPasswordSuccessfully() throws Exception {
    User user =
        AuthHandlerTestSupport.createTestUser(40L, "frank", UserRole.USER, AccountStatus.ACTIVE);
    userRepository.addUser(user);

    AdminPasswordResetRequest payload = new AdminPasswordResetRequest(40L, "brandNewPass789");
    RequestEnvelope request =
        new RequestEnvelope("req-reset-1", ActionType.ADMIN_RESET_PASSWORD, mapper.valueToTree(payload));
    SessionContext session = new SessionContext("conn-1");

    ResponseEnvelope response = handler.handle(request, session);

    assertTrue(response.success());
    assertEquals("req-reset-1", response.requestId());

    User updated = userRepository.findById(40L).orElseThrow();
    assertTrue(BCrypt.checkpw("brandNewPass789", updated.passwordHash()));
  }

  @Test
  void rejectsShortPassword() {
    AdminPasswordResetRequest payload = new AdminPasswordResetRequest(40L, "12345");
    RequestEnvelope request =
        new RequestEnvelope("req-reset-2", ActionType.ADMIN_RESET_PASSWORD, mapper.valueToTree(payload));
    SessionContext session = new SessionContext("conn-1");

    assertThrows(ProtocolValidationException.class, () -> handler.handle(request, session));
  }

  @Test
  void returnsNotFoundForNonExistentUser() throws Exception {
    AdminPasswordResetRequest payload = new AdminPasswordResetRequest(999L, "validPassword123");
    RequestEnvelope request =
        new RequestEnvelope("req-reset-3", ActionType.ADMIN_RESET_PASSWORD, mapper.valueToTree(payload));
    SessionContext session = new SessionContext("conn-1");

    ResponseEnvelope response = handler.handle(request, session);

    assertFalse(response.success());
    assertEquals(ErrorCode.NOT_FOUND, response.errorCode());
  }
}
