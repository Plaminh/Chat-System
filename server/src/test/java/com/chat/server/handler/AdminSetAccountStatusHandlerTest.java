package com.chat.server.handler;

import static org.junit.jupiter.api.Assertions.*;

import com.chat.common.dto.RequestEnvelope;
import com.chat.common.dto.ResponseEnvelope;
import com.chat.common.dto.admin.AccountStatusUpdate;
import com.chat.common.dto.admin.AdminUserInfo;
import com.chat.common.enums.AccountStatus;
import com.chat.common.enums.ActionType;
import com.chat.common.enums.ErrorCode;
import com.chat.common.enums.UserRole;
import com.chat.server.handler.impl.AdminSetAccountStatusHandler;
import com.chat.server.model.User;
import com.chat.server.session.OnlineSessionRegistry;
import com.chat.server.session.SessionContext;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class AdminSetAccountStatusHandlerTest {
  private final ObjectMapper mapper = AuthHandlerTestSupport.MAPPER;
  private AuthHandlerTestSupport.StubUserRepository userRepository;
  private OnlineSessionRegistry sessionRegistry;
  private AdminSetAccountStatusHandler handler;

  @BeforeEach
  void setUp() {
    userRepository = AuthHandlerTestSupport.stubUserRepository();
    sessionRegistry = new OnlineSessionRegistry(mapper);
    handler = new AdminSetAccountStatusHandler(mapper, userRepository, sessionRegistry);
  }

  @Test
  void actionIsAdminSetAccountStatus() {
    assertEquals(ActionType.ADMIN_SET_ACCOUNT_STATUS, handler.action());
  }

  @Test
  void locksUserSuccessfully() throws Exception {
    User user =
        AuthHandlerTestSupport.createTestUser(30L, "charlie", UserRole.USER, AccountStatus.ACTIVE);
    userRepository.addUser(user);

    AccountStatusUpdate payload = new AccountStatusUpdate(30L, AccountStatus.LOCKED);
    RequestEnvelope request =
        new RequestEnvelope("req-status-1", ActionType.ADMIN_SET_ACCOUNT_STATUS, mapper.valueToTree(payload));
    SessionContext session = new SessionContext("conn-1");

    ResponseEnvelope response = handler.handle(request, session);

    assertTrue(response.success());
    assertEquals("req-status-1", response.requestId());

    AdminUserInfo info = mapper.treeToValue(response.data(), AdminUserInfo.class);
    assertEquals(AccountStatus.LOCKED, info.account().summary().accountStatus());

    User updated = userRepository.findById(30L).orElseThrow();
    assertEquals(AccountStatus.LOCKED, updated.accountStatus());
    assertNotNull(updated.lockedAt());
  }

  @Test
  void unlocksUserSuccessfully() throws Exception {
    User user =
        AuthHandlerTestSupport.createTestUser(31L, "dave", UserRole.USER, AccountStatus.LOCKED);
    userRepository.addUser(user);

    AccountStatusUpdate payload = new AccountStatusUpdate(31L, AccountStatus.ACTIVE);
    RequestEnvelope request =
        new RequestEnvelope("req-status-2", ActionType.ADMIN_SET_ACCOUNT_STATUS, mapper.valueToTree(payload));
    SessionContext session = new SessionContext("conn-1");

    ResponseEnvelope response = handler.handle(request, session);

    assertTrue(response.success());

    AdminUserInfo info = mapper.treeToValue(response.data(), AdminUserInfo.class);
    assertEquals(AccountStatus.ACTIVE, info.account().summary().accountStatus());

    User updated = userRepository.findById(31L).orElseThrow();
    assertEquals(AccountStatus.ACTIVE, updated.accountStatus());
    assertNull(updated.lockedAt());
  }

  @Test
  void returnsNotFoundForNonExistentUser() throws Exception {
    AccountStatusUpdate payload = new AccountStatusUpdate(999L, AccountStatus.LOCKED);
    RequestEnvelope request =
        new RequestEnvelope("req-status-3", ActionType.ADMIN_SET_ACCOUNT_STATUS, mapper.valueToTree(payload));
    SessionContext session = new SessionContext("conn-1");

    ResponseEnvelope response = handler.handle(request, session);

    assertFalse(response.success());
    assertEquals(ErrorCode.NOT_FOUND, response.errorCode());
  }

  @Test
  void rejectsStatusChangeOnDeletedUser() throws Exception {
    User user =
        AuthHandlerTestSupport.createTestUser(32L, "eve", UserRole.USER, AccountStatus.DELETED);
    userRepository.addUser(user);

    AccountStatusUpdate payload = new AccountStatusUpdate(32L, AccountStatus.ACTIVE);
    RequestEnvelope request =
        new RequestEnvelope("req-status-4", ActionType.ADMIN_SET_ACCOUNT_STATUS, mapper.valueToTree(payload));
    SessionContext session = new SessionContext("conn-1");

    ResponseEnvelope response = handler.handle(request, session);

    assertFalse(response.success());
    assertEquals(ErrorCode.CONFLICT, response.errorCode());
  }
}
