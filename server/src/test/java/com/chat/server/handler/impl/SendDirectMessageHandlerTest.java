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

class SendDirectMessageHandlerTest {
  private static final long SENDER_ID = 11L;
  private static final long RECIPIENT_ID = 12L;
  private static final long CONVERSATION_ID = 71L;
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
  void rejectsDirectMessageWhenRecipientAccountIsDeleted() throws Exception {
    SendMessageHandler handler = handler();
    setupDirectConversation(AccountStatus.DELETED);

    ResponseEnvelope response =
        handler.handle(request(new SendMessageRequest(CONVERSATION_ID, "hello?", null)), session());

    assertFalse(response.success());
    assertEquals(ErrorCode.ACCOUNT_DELETED, response.errorCode());
    verify(messages, never()).insertPlain(CONVERSATION_ID, SENDER_ID, "hello?");
  }

  @Test
  void allowsDirectMessageWhenRecipientAccountIsLocked() throws Exception {
    SendMessageHandler handler = handler();
    setupDirectConversation(AccountStatus.LOCKED);
    when(messages.insertPlain(CONVERSATION_ID, SENDER_ID, "still allowed")).thenReturn(99L);
    when(messages.findVisible(99L, SENDER_ID))
        .thenReturn(
            Optional.of(
                new MessageView(
                    new Message(
                        99L,
                        CONVERSATION_ID,
                        SENDER_ID,
                        "still allowed",
                        false,
                        null,
                        null,
                        null,
                        null,
                        NOW,
                        null,
                        null),
                    new UserBrief(SENDER_ID, "sender", "Sender", AccountStatus.ACTIVE, NOW))));

    ResponseEnvelope response =
        handler.handle(
            request(new SendMessageRequest(CONVERSATION_ID, "still allowed", null)), session());

    assertTrue(response.success());
    verify(sessions).sendToUser(eq(RECIPIENT_ID), any(EventEnvelope.class));
  }

  private void setupDirectConversation(AccountStatus recipientStatus) {
    Conversation direct =
        new Conversation(
            CONVERSATION_ID, ConversationType.DIRECT, null, null, false, NOW.minusDays(1), NOW);
    when(users.findById(SENDER_ID)).thenReturn(Optional.of(user(SENDER_ID, AccountStatus.ACTIVE)));
    when(users.findById(RECIPIENT_ID)).thenReturn(Optional.of(user(RECIPIENT_ID, recipientStatus)));
    when(conversations.findById(CONVERSATION_ID)).thenReturn(Optional.of(direct));
    when(members.findActive(CONVERSATION_ID, SENDER_ID))
        .thenReturn(
            Optional.of(
                new ConversationMember(
                    1L,
                    CONVERSATION_ID,
                    SENDER_ID,
                    GroupRole.MEMBER,
                    NOW.minusDays(1),
                    null,
                    null)));
    when(members.findActiveMemberIds(CONVERSATION_ID)).thenReturn(List.of(SENDER_ID, RECIPIENT_ID));
    when(blocks.isBlockedEitherWay(SENDER_ID, RECIPIENT_ID)).thenReturn(false);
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
        "direct-message", ActionType.SEND_MESSAGE, mapper.valueToTree(payload));
  }

  private SessionContext session() {
    SessionContext session = new SessionContext("sender-connection");
    session.authenticate(SENDER_ID, "sender", UserRole.USER);
    return session;
  }

  private User user(long id, AccountStatus status) {
    return new User(
        id,
        "user" + id,
        "redacted",
        "user" + id + "@example.test",
        "User " + id,
        "Hanoi",
        LocalDate.of(2000, 1, 1),
        Gender.OTHER,
        UserRole.USER,
        status,
        status == AccountStatus.LOCKED ? NOW : null,
        status == AccountStatus.DELETED ? NOW : null,
        NOW.minusDays(2),
        NOW.minusDays(2),
        NOW);
  }
}
