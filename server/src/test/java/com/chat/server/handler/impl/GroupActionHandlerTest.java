package com.chat.server.handler.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.chat.common.dto.RequestEnvelope;
import com.chat.common.dto.ResponseEnvelope;
import com.chat.common.dto.group.GroupMemberTarget;
import com.chat.common.enums.AccountStatus;
import com.chat.common.enums.ActionType;
import com.chat.common.enums.ConversationType;
import com.chat.common.enums.ErrorCode;
import com.chat.common.enums.Gender;
import com.chat.common.enums.GroupRole;
import com.chat.common.enums.UserRole;
import com.chat.server.config.ProtocolConfig;
import com.chat.server.handler.ActionDispatcher;
import com.chat.server.model.Conversation;
import com.chat.server.model.ConversationMember;
import com.chat.server.model.User;
import com.chat.server.repository.ConversationKeyRepository;
import com.chat.server.repository.ConversationMemberRepository;
import com.chat.server.repository.ConversationRepository;
import com.chat.server.repository.UserPublicKeyRepository;
import com.chat.server.repository.UserRepository;
import com.chat.server.session.OnlineSessionRegistry;
import com.chat.server.session.SessionContext;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class GroupActionHandlerTest {
  private static final long USER_ID = 17;
  private static final long GROUP_ID = 23;

  private final ObjectMapper mapper = new ProtocolConfig().objectMapper();
  private final ConversationRepository conversations = mock(ConversationRepository.class);
  private final ConversationMemberRepository members = mock(ConversationMemberRepository.class);
  private final ConversationKeyRepository conversationKeys = mock(ConversationKeyRepository.class);
  private final UserPublicKeyRepository publicKeys = mock(UserPublicKeyRepository.class);
  private final UserRepository users = mock(UserRepository.class);
  private final OnlineSessionRegistry sessions = new OnlineSessionRegistry(mapper);
  private final GroupActionHandler handler =
      new GroupActionHandler(
          mapper, conversations, members, conversationKeys, publicKeys, users, sessions);

  @Test
  void regularMemberCannotRemoveAnotherGroupMember() throws Exception {
    when(users.findById(USER_ID)).thenReturn(Optional.of(activeUser(USER_ID)));
    when(conversations.lockGroup(GROUP_ID)).thenReturn(Optional.of(group()));
    when(members.findActive(GROUP_ID, USER_ID))
        .thenReturn(
            Optional.of(
                new ConversationMember(
                    1, GROUP_ID, USER_ID, GroupRole.MEMBER, OffsetDateTime.now(), null, null)));

    ResponseEnvelope response =
        handler.handle(
            request(
                ActionType.REMOVE_GROUP_MEMBER,
                mapper.valueToTree(new GroupMemberTarget(GROUP_ID, 18))),
            session());

    assertFalse(response.success());
    assertEquals(ErrorCode.INVALID_GROUP_ROLE, response.errorCode());
    verify(members, never()).markLeft(GROUP_ID, 18);
  }

  @Test
  void compositeHandlerRegistersAllGroupAndEncryptionActions() {
    assertTrue(handler.actions().contains(ActionType.CREATE_GROUP));
    assertTrue(handler.actions().contains(ActionType.LEAVE_GROUP));
    assertTrue(handler.actions().contains(ActionType.REGISTER_PUBLIC_KEY));
    assertTrue(handler.actions().contains(ActionType.GET_GROUP_KEY_ENVELOPE));
  }

  @Test
  void createGroupWithoutInitialMembersIsRejectedBeforePersistence() {
    when(users.findById(USER_ID)).thenReturn(Optional.of(activeUser(USER_ID)));
    var data = mapper.createObjectNode();
    data.put("name", "Project");
    data.putArray("initialMemberUserIds");
    data.put("encryptionEnabled", false);
    ActionDispatcher dispatcher = new ActionDispatcher(mapper, java.util.List.of(handler));

    ResponseEnvelope response =
        dispatcher.dispatch(request(ActionType.CREATE_GROUP, data), session());

    assertFalse(response.success());
    assertEquals(ErrorCode.VALIDATION_FAILED, response.errorCode());
    verify(conversations, never()).createGroup("Project", USER_ID, false);
  }

  private RequestEnvelope request(ActionType action, com.fasterxml.jackson.databind.JsonNode data) {
    return new RequestEnvelope("group-test", action, data);
  }

  private SessionContext session() {
    SessionContext session = new SessionContext("test-connection");
    session.authenticate(USER_ID, "member", UserRole.USER);
    return session;
  }

  private Conversation group() {
    return new Conversation(
        GROUP_ID,
        ConversationType.GROUP,
        "Project",
        19L,
        false,
        OffsetDateTime.now().minusMinutes(1),
        OffsetDateTime.now());
  }

  private User activeUser(long id) {
    return new User(
        id,
        "member",
        "redacted",
        "member@example.test",
        "Member",
        "",
        LocalDate.of(2000, 1, 1),
        Gender.OTHER,
        UserRole.USER,
        AccountStatus.ACTIVE,
        null,
        null,
        null,
        OffsetDateTime.now().minusDays(1),
        OffsetDateTime.now());
  }
}
