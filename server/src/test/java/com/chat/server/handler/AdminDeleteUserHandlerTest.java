package com.chat.server.handler;

import static org.junit.jupiter.api.Assertions.*;

import com.chat.common.dto.RequestEnvelope;
import com.chat.common.dto.ResponseEnvelope;
import com.chat.common.dto.social.UserTarget;
import com.chat.common.enums.AccountStatus;
import com.chat.common.enums.ActionType;
import com.chat.common.enums.ErrorCode;
import com.chat.common.enums.UserRole;
import com.chat.server.handler.impl.AdminDeleteUserHandler;
import com.chat.server.model.User;
import com.chat.server.session.OnlineSessionRegistry;
import com.chat.server.session.SessionContext;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class AdminDeleteUserHandlerTest {
  private final ObjectMapper mapper = AuthHandlerTestSupport.MAPPER;
  private AuthHandlerTestSupport.StubUserRepository userRepository;
  private OnlineSessionRegistry sessionRegistry;
  private AdminDeleteUserHandler handler;

  @BeforeEach
  void setUp() {
    userRepository = AuthHandlerTestSupport.stubUserRepository();
    sessionRegistry = new OnlineSessionRegistry(mapper);
    handler = new AdminDeleteUserHandler(mapper, userRepository, sessionRegistry);
  }

  @Test
  void actionIsAdminDeleteUser() {
    assertEquals(ActionType.ADMIN_DELETE_USER, handler.action());
  }

  @Test
  void deletesUserSuccessfully() throws Exception {
    User user =
        AuthHandlerTestSupport.createTestUser(20L, "target", UserRole.USER, AccountStatus.ACTIVE);
    userRepository.addUser(user);

    UserTarget target = new UserTarget(20L);
    RequestEnvelope request =
        new RequestEnvelope("req-delete-1", ActionType.ADMIN_DELETE_USER, mapper.valueToTree(target));
    SessionContext session = new SessionContext("conn-1");

    ResponseEnvelope response = handler.handle(request, session);

    assertTrue(response.success());
    assertEquals("req-delete-1", response.requestId());

    User deleted = userRepository.findById(20L).orElseThrow();
    assertEquals(AccountStatus.DELETED, deleted.accountStatus());
    assertNotNull(deleted.deletedAt());
  }

  @Test
  void returnsNotFoundForNonExistentUser() throws Exception {
    UserTarget target = new UserTarget(999L);
    RequestEnvelope request =
        new RequestEnvelope("req-delete-2", ActionType.ADMIN_DELETE_USER, mapper.valueToTree(target));
    SessionContext session = new SessionContext("conn-1");

    ResponseEnvelope response = handler.handle(request, session);

    assertFalse(response.success());
    assertEquals(ErrorCode.NOT_FOUND, response.errorCode());
  }

  @Test
  void returnsConflictIfAlreadyDeleted() throws Exception {
    User user =
        AuthHandlerTestSupport.createTestUser(21L, "already_deleted", UserRole.USER, AccountStatus.DELETED);
    userRepository.addUser(user);

    UserTarget target = new UserTarget(21L);
    RequestEnvelope request =
        new RequestEnvelope("req-delete-3", ActionType.ADMIN_DELETE_USER, mapper.valueToTree(target));
    SessionContext session = new SessionContext("conn-1");

    ResponseEnvelope response = handler.handle(request, session);

    assertFalse(response.success());
    assertEquals(ErrorCode.CONFLICT, response.errorCode());
  }
}
