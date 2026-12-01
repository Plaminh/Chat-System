package com.chat.server.handler.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.chat.common.dto.EventEnvelope;
import com.chat.common.dto.RequestEnvelope;
import com.chat.common.dto.ResponseEnvelope;
import com.chat.common.dto.chat.SendMessageRequest;
import com.chat.common.enums.AccountStatus;
import com.chat.common.enums.ActionType;
import com.chat.common.enums.ConversationType;
import com.chat.common.enums.ErrorCode;
import com.chat.common.enums.Gender;
import com.chat.common.enums.GroupRole;
import com.chat.common.enums.UserRole;
import com.chat.server.config.ProtocolConfig;
import com.chat.server.model.Conversation;
import com.chat.server.model.ConversationMember;
import com.chat.server.model.Message;
import com.chat.server.model.MessageView;
import com.chat.server.model.User;
import com.chat.server.model.UserBrief;
import com.chat.server.repository.ConversationKeyRepository;
import com.chat.server.repository.ConversationMemberRepository;
import com.chat.server.repository.ConversationRepository;
import com.chat.server.repository.MessageRepository;
import com.chat.server.repository.UserActivityLogRepository;
import com.chat.server.repository.UserBlockRepository;
import com.chat.server.repository.UserRepository;
import com.chat.server.session.OnlineSessionRegistry;
import com.chat.server.session.SessionContext;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class SendGroupMessageHandlerTest {
  private static final long SENDER_ID = 11;
  private static final long CONVERSATION_ID = 31;
  private static final OffsetDateTime NOW = OffsetDateTime.now();

  private final ObjectMapper mapper = new ProtocolConfig().objectMapper();
  private final ConversationRepository conversations = mock(ConversationRepository.class);
  private final ConversationKeyRepository conversationKeys = mock(ConversationKeyRepository.class);
  private final ConversationMemberRepository members = mock(ConversationMemberRepository.class);
  private final MessageRepository messages = mock(MessageRepository.class);
  private final UserActivityLogRepository activityLogs = mock(UserActivityLogRepository.class);
  private final UserBlockRepository blocks = mock(UserBlockRepository.class);
  private final UserRepository users = mock(UserRepository.class);
  private final OnlineSessionRegistry sessions = mock(OnlineSessionRegistry.class);

  @Test
  void groupMessageIsPersistedAndPushedToEveryActiveMember() throws Exception {
    SendMessageHandler handler = handler();
    Conversation group = conversation(false);
    when(users.findById(SENDER_ID)).thenReturn(Optional.of(activeUser()));
    when(conversations.findById(CONVERSATION_ID)).thenReturn(Optional.of(group));
    when(conversations.lockGroup(CONVERSATION_ID)).thenReturn(Optional.of(group));
    when(members.findActive(CONVERSATION_ID, SENDER_ID))
        .thenReturn(Optional.of(activeMember()));
    when(members.findActiveMemberIds(CONVERSATION_ID)).thenReturn(List.of(11L, 12L, 13L));
    when(messages.insertPlain(CONVERSATION_ID, SENDER_ID, "Hello team")).thenReturn(41L);
    when(messages.findVisible(41L, SENDER_ID))
        .thenReturn(
            Optional.of(
                new MessageView(
                    new Message(
                        41,
                        CONVERSATION_ID,
                        SENDER_ID,
                        "Hello team",
                        false,
                        null,
                        null,
                        null,
                        null,
                        NOW,
                        null,
                        null),
                    new UserBrief(
                        SENDER_ID, "sender", "Sender", AccountStatus.ACTIVE, NOW))));

    ResponseEnvelope response =
        handler.handle(
            request(new SendMessageRequest(CONVERSATION_ID, "Hello team", null)), session());

    assertTrue(response.success());
    verify(activityLogs).recordGroupChat(SENDER_ID, CONVERSATION_ID);
    verify(sessions).sendToUsers(eq(List.of(11L, 12L, 13L)), any(EventEnvelope.class));
  }

  @Test
  void encryptedGroupRejectsPlaintextBeforeDatabaseInsert() throws Exception {
    SendMessageHandler handler = handler();
    Conversation group = conversation(true);
    when(users.findById(SENDER_ID)).thenReturn(Optional.of(activeUser()));
    when(conversations.findById(CONVERSATION_ID)).thenReturn(Optional.of(group));
    when(conversations.lockGroup(CONVERSATION_ID)).thenReturn(Optional.of(group));
    when(members.findActive(CONVERSATION_ID, SENDER_ID))
        .thenReturn(Optional.of(activeMember()));

    ResponseEnvelope response =
        handler.handle(
            request(new SendMessageRequest(CONVERSATION_ID, "plaintext", null)), session());

    assertFalse(response.success());
    assertEquals(ErrorCode.ENCRYPTION_REQUIRED, response.errorCode());
    verify(messages, never()).insertPlain(CONVERSATION_ID, SENDER_ID, "plaintext");
  }

  private SendMessageHandler handler() {
    return new SendMessageHandler(
        mapper,
        conversations,
        conversationKeys,
        members,
        messages,
        activityLogs,
        blocks,
        users,
        sessions);
  }

  private RequestEnvelope request(SendMessageRequest payload) {
    return new RequestEnvelope(
        "group-message", ActionType.SEND_MESSAGE, mapper.valueToTree(payload));
  }

  private SessionContext session() {
    SessionContext session = new SessionContext("sender-connection");
    session.authenticate(SENDER_ID, "sender", UserRole.USER);
    return session;
  }

  private Conversation conversation(boolean encrypted) {
    return new Conversation(
        CONVERSATION_ID,
        ConversationType.GROUP,
        "Team",
        SENDER_ID,
        encrypted,
        NOW.minusMinutes(1),
        NOW);
  }

  private ConversationMember activeMember() {
    return new ConversationMember(
        1, CONVERSATION_ID, SENDER_ID, GroupRole.ADMIN, NOW.minusMinutes(1), null, null);
  }

  private User activeUser() {
    return new User(
        SENDER_ID,
        "sender",
        "redacted",
        "sender@example.test",
        "Sender",
        "",
        LocalDate.of(2000, 1, 1),
        Gender.OTHER,
        UserRole.USER,
        AccountStatus.ACTIVE,
        null,
        null,
        null,
        NOW.minusDays(1),
        NOW);
  }
}
