package com.chat.server.handler;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.chat.common.dto.EventEnvelope;
import com.chat.common.dto.RequestEnvelope;
import com.chat.common.dto.ResponseEnvelope;
import com.chat.common.dto.social.UserTarget;
import com.chat.common.enums.AccountStatus;
import com.chat.common.enums.ActionType;
import com.chat.common.enums.ConversationType;
import com.chat.common.enums.ErrorCode;
import com.chat.common.enums.GroupRole;
import com.chat.common.enums.MessageType;
import com.chat.common.enums.UserRole;
import com.chat.server.handler.impl.AdminDeleteUserHandler;
import com.chat.server.model.Conversation;
import com.chat.server.model.User;
import com.chat.server.repository.ConversationKeyRepository;
import com.chat.server.repository.ConversationMemberRepository;
import com.chat.server.repository.ConversationRepository;
import com.chat.server.session.OnlineSessionRegistry;
import com.chat.server.session.SessionContext;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class AdminDeleteUserHandlerTest {
  private final ObjectMapper mapper = AuthHandlerTestSupport.MAPPER;
  private AuthHandlerTestSupport.StubUserRepository userRepository;
  private ConversationRepository conversationRepository;
  private ConversationMemberRepository memberRepository;
  private ConversationKeyRepository conversationKeyRepository;
  private OnlineSessionRegistry sessionRegistry;
  private AdminDeleteUserHandler handler;

  @BeforeEach
  void setUp() {
    userRepository = AuthHandlerTestSupport.stubUserRepository();
    conversationRepository = mock(ConversationRepository.class);
    memberRepository = mock(ConversationMemberRepository.class);
    conversationKeyRepository = mock(ConversationKeyRepository.class);
    sessionRegistry = mock(OnlineSessionRegistry.class);
    when(memberRepository.findActiveGroupIds(any(Long.class))).thenReturn(List.of());
    handler =
        new AdminDeleteUserHandler(
            mapper,
            userRepository,
            conversationRepository,
            memberRepository,
            conversationKeyRepository,
            sessionRegistry);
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
        new RequestEnvelope(
            "req-delete-1", ActionType.ADMIN_DELETE_USER, mapper.valueToTree(target));
    SessionContext session = new SessionContext("conn-1");

    ResponseEnvelope response = handler.handle(request, session);

    assertTrue(response.success());
    assertEquals("req-delete-1", response.requestId());

    User deleted = userRepository.findById(20L).orElseThrow();
    assertEquals(AccountStatus.DELETED, deleted.accountStatus());
    assertNotNull(deleted.deletedAt());
    verify(sessionRegistry).disconnectUser(20L);
  }

  @Test
  void removesDeletedUserFromActiveGroupsPromotesReplacementAdminAndRotatesEncryptedGroupKeys()
      throws Exception {
    User deletedTarget =
        AuthHandlerTestSupport.createTestUser(20L, "target", UserRole.USER, AccountStatus.ACTIVE);
    User remainingMember =
        AuthHandlerTestSupport.createTestUser(21L, "alice", UserRole.USER, AccountStatus.ACTIVE);
    userRepository.addUser(deletedTarget);
    userRepository.addUser(remainingMember);

    OffsetDateTime now = OffsetDateTime.now();
    Conversation encryptedGroup =
        new Conversation(500L, ConversationType.GROUP, "Study", 20L, true, now.minusDays(1), now);
    when(memberRepository.findActiveGroupIds(20L)).thenReturn(List.of(500L));
    when(conversationRepository.lockGroup(500L)).thenReturn(Optional.of(encryptedGroup));
    when(memberRepository.markLeft(500L, 20L)).thenReturn(true);
    when(memberRepository.findActiveMemberIds(500L)).thenReturn(List.of(21L));
    when(memberRepository.countActiveAdmins(500L)).thenReturn(0L);
    when(conversationKeyRepository.findLatestVersionNumber(500L)).thenReturn(1);

    RequestEnvelope request =
        new RequestEnvelope(
            "req-delete-group",
            ActionType.ADMIN_DELETE_USER,
            mapper.valueToTree(new UserTarget(20L)));
    ResponseEnvelope response = handler.handle(request, new SessionContext("conn-admin"));

    assertTrue(response.success());
    verify(memberRepository).markLeft(500L, 20L);
    verify(memberRepository).updateRole(500L, 21L, GroupRole.ADMIN);
    verify(conversationRepository).touch(500L);
    verify(conversationKeyRepository).retireActiveVersions(500L);

    ArgumentCaptor<EventEnvelope> events = ArgumentCaptor.forClass(EventEnvelope.class);
    verify(sessionRegistry, org.mockito.Mockito.times(3))
        .sendToUsers(eq(List.of(21L)), events.capture());
    List<MessageType> pushedTypes =
        events.getAllValues().stream().map(EventEnvelope::type).toList();
    assertEquals(
        List.of(
            MessageType.GROUP_ROLE_CHANGED,
            MessageType.GROUP_MEMBERSHIP_CHANGED,
            MessageType.GROUP_KEY_ROTATION_REQUIRED),
        pushedTypes);
    verify(sessionRegistry).disconnectUser(20L);
  }

  @Test
  void returnsNotFoundForNonExistentUser() throws Exception {
    UserTarget target = new UserTarget(999L);
    RequestEnvelope request =
        new RequestEnvelope(
            "req-delete-2", ActionType.ADMIN_DELETE_USER, mapper.valueToTree(target));
    SessionContext session = new SessionContext("conn-1");

    ResponseEnvelope response = handler.handle(request, session);

    assertFalse(response.success());
    assertEquals(ErrorCode.NOT_FOUND, response.errorCode());
  }

  @Test
  void returnsConflictIfAlreadyDeleted() throws Exception {
    User user =
        AuthHandlerTestSupport.createTestUser(
            21L, "already_deleted", UserRole.USER, AccountStatus.DELETED);
    userRepository.addUser(user);

    UserTarget target = new UserTarget(21L);
    RequestEnvelope request =
        new RequestEnvelope(
            "req-delete-3", ActionType.ADMIN_DELETE_USER, mapper.valueToTree(target));
    SessionContext session = new SessionContext("conn-1");

    ResponseEnvelope response = handler.handle(request, session);

    assertFalse(response.success());
    assertEquals(ErrorCode.CONFLICT, response.errorCode());
  }
}
