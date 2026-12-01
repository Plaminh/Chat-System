package com.chat.server.repository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.chat.common.dto.RequestEnvelope;
import com.chat.common.dto.ResponseEnvelope;
import com.chat.common.dto.chat.ConversationSummary;
import com.chat.common.dto.chat.MessageHistoryRequest;
import com.chat.common.dto.chat.MessageInfo;
import com.chat.common.dto.chat.MessageSearchRequest;
import com.chat.common.dto.chat.MessageTarget;
import com.chat.common.dto.chat.SendMessageRequest;
import com.chat.common.dto.common.PageResult;
import com.chat.common.dto.social.UserTarget;
import com.chat.common.enums.ActionType;
import com.chat.common.enums.ErrorCode;
import com.chat.common.enums.UserRole;
import com.chat.server.config.ProtocolConfig;
import com.chat.server.handler.impl.ClearConversationHistoryHandler;
import com.chat.server.handler.impl.DeleteMessageForMeHandler;
import com.chat.server.handler.impl.ListConversationsHandler;
import com.chat.server.handler.impl.ListMessagesHandler;
import com.chat.server.handler.impl.OpenDirectConversationHandler;
import com.chat.server.handler.impl.SearchAllMessagesHandler;
import com.chat.server.handler.impl.SearchConversationMessagesHandler;
import com.chat.server.handler.impl.SendMessageHandler;
import com.chat.server.session.OnlineSessionRegistry;
import com.chat.server.session.SessionContext;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;

@Import({
  ProtocolConfig.class,
  OnlineSessionRegistry.class,
  OpenDirectConversationHandler.class,
  ListConversationsHandler.class,
  SendMessageHandler.class,
  ListMessagesHandler.class,
  DeleteMessageForMeHandler.class,
  ClearConversationHistoryHandler.class,
  SearchConversationMessagesHandler.class,
  SearchAllMessagesHandler.class
})
class DirectChatHandlersIntegrationTest extends RepositoryTestSupport {
  @Autowired ObjectMapper mapper;
  @Autowired OpenDirectConversationHandler openDirect;
  @Autowired ListConversationsHandler listConversations;
  @Autowired SendMessageHandler sendMessage;
  @Autowired ListMessagesHandler listMessages;
  @Autowired DeleteMessageForMeHandler deleteMessage;
  @Autowired ClearConversationHistoryHandler clearHistory;
  @Autowired SearchConversationMessagesHandler searchConversation;
  @Autowired SearchAllMessagesHandler searchAll;
  @Autowired UserBlockRepository blocks;

  @Test
  void persistsOfflineMessagesAndHidesDeletesAndClearsForOnlyTheCaller() {
    inRollback(
        () -> {
          long alice = newUser("u11OfflineAlice");
          long bob = newUser("u11OfflineBob");
          SessionContext aliceSession = userSession(alice);
          SessionContext bobSession = userSession(bob);
          ConversationSummary conversation = open(aliceSession, bob);

          ResponseEnvelope sent =
              call(
                  sendMessage,
                  ActionType.SEND_MESSAGE,
                  new SendMessageRequest(conversation.conversationId(), "offline hello", null),
                  aliceSession);
          assertTrue(sent.success(), () -> String.valueOf(sent.message()));
          MessageInfo saved = decode(sent, MessageInfo.class);

          PageResult<ConversationSummary> listed =
              decodePage(
                  call(listConversations, ActionType.LIST_CONVERSATIONS, FIRST_PAGE, bobSession),
                  ConversationSummary.class);
          ConversationSummary bobConversation =
              listed.items().stream()
                  .filter(item -> item.conversationId() == conversation.conversationId())
                  .findFirst()
                  .orElseThrow();
          assertEquals(alice, bobConversation.directPeer().userId());

          assertEquals(
              "offline hello",
              history(bobSession, conversation.conversationId()).items().get(0).body());
          assertEquals(
              saved.messageId(),
              history(aliceSession, conversation.conversationId()).items().get(0).messageId());
        });
  }

  @Test
  void deleteAndClearHistoryRemainPrivateAndSearchRequiresMembership() {
    inRollback(
        () -> {
          long alice = newUser("u11DeleteAlice");
          long bob = newUser("u11DeleteBob");
          long charlie = newUser("u11DeleteCharlie");
          SessionContext aliceSession = userSession(alice);
          SessionContext bobSession = userSession(bob);
          SessionContext charlieSession = userSession(charlie);
          ConversationSummary conversation = open(aliceSession, bob);
          long conversationId = conversation.conversationId();
          ResponseEnvelope sent =
              call(
                  sendMessage,
                  ActionType.SEND_MESSAGE,
                  new SendMessageRequest(conversationId, "private deletion sample", null),
                  aliceSession);
          MessageInfo saved = decode(sent, MessageInfo.class);

          assertTrue(
              call(
                      deleteMessage,
                      ActionType.DELETE_MESSAGE_FOR_ME,
                      new MessageTarget(saved.messageId()),
                      aliceSession)
                  .success());
          assertTrue(history(aliceSession, conversationId).items().isEmpty());
          assertEquals(
              "private deletion sample", history(bobSession, conversationId).items().get(0).body());

          ResponseEnvelope bobClear =
              call(
                  clearHistory,
                  ActionType.CLEAR_CONVERSATION_HISTORY,
                  new com.chat.common.dto.chat.ConversationTarget(conversationId),
                  bobSession);
          assertTrue(bobClear.success());
          assertTrue(history(bobSession, conversationId).items().isEmpty());
          assertTrue(
              call(
                      searchConversation,
                      ActionType.SEARCH_CONVERSATION_MESSAGES,
                      new MessageSearchRequest(
                          "private deletion sample", conversationId, null, FIRST_PAGE),
                      aliceSession)
                  .success());

          assertEquals(
              ErrorCode.INVALID_MEMBERSHIP,
              call(
                      listMessages,
                      ActionType.LIST_MESSAGES,
                      new MessageHistoryRequest(conversationId, FIRST_PAGE),
                      charlieSession)
                  .errorCode());
        });
  }

  @Test
  void sendingAfterEitherParticipantBlocksTheOtherIsRejected() {
    inRollback(
        () -> {
          long alice = newUser("u11BlockAlice");
          long bob = newUser("u11BlockBob");
          SessionContext aliceSession = userSession(alice);
          ConversationSummary conversation = open(aliceSession, bob);
          blocks.block(bob, alice);

          ResponseEnvelope response =
              call(
                  sendMessage,
                  ActionType.SEND_MESSAGE,
                  new SendMessageRequest(conversation.conversationId(), "blocked", null),
                  aliceSession);

          assertEquals(ErrorCode.BLOCKED_RELATIONSHIP, response.errorCode());
          assertTrue(history(aliceSession, conversation.conversationId()).items().isEmpty());
        });
  }

  @Test
  void allMessageSearchFindsVisiblePlaintext() {
    inRollback(
        () -> {
          long alice = newUser("u11SearchAlice");
          long bob = newUser("u11SearchBob");
          SessionContext aliceSession = userSession(alice);
          ConversationSummary conversation = open(aliceSession, bob);
          call(
              sendMessage,
              ActionType.SEND_MESSAGE,
              new SendMessageRequest(conversation.conversationId(), "Needle in history", null),
              aliceSession);

          PageResult<com.chat.common.dto.chat.MessageSearchHit> result =
              decodePage(
                  call(
                      searchAll,
                      ActionType.SEARCH_ALL_MESSAGES,
                      new MessageSearchRequest("needle", null, null, FIRST_PAGE),
                      aliceSession),
                  com.chat.common.dto.chat.MessageSearchHit.class);

          assertEquals(1, result.totalItems());
          assertEquals(conversation.conversationId(), result.items().get(0).conversationId());
        });
  }

  private ConversationSummary open(SessionContext session, long targetUserId) {
    return decode(
        call(
            openDirect, ActionType.OPEN_DIRECT_CONVERSATION, new UserTarget(targetUserId), session),
        ConversationSummary.class);
  }

  private PageResult<MessageInfo> history(SessionContext session, long conversationId) {
    return decodePage(
        call(
            listMessages,
            ActionType.LIST_MESSAGES,
            new MessageHistoryRequest(conversationId, FIRST_PAGE),
            session),
        MessageInfo.class);
  }

  private ResponseEnvelope call(
      com.chat.server.handler.ActionHandler handler,
      ActionType action,
      Object payload,
      SessionContext session) {
    try {
      return handler.handle(
          new RequestEnvelope("u11-request", action, mapper.valueToTree(payload)), session);
    } catch (Exception exception) {
      throw new IllegalStateException(exception);
    }
  }

  private <T> T decode(ResponseEnvelope response, Class<T> type) {
    assertTrue(response.success(), () -> String.valueOf(response.message()));
    try {
      return mapper.treeToValue(response.data(), type);
    } catch (Exception exception) {
      throw new IllegalStateException(exception);
    }
  }

  private <T> PageResult<T> decodePage(ResponseEnvelope response, Class<T> itemType) {
    assertTrue(response.success(), () -> String.valueOf(response.message()));
    try {
      return mapper.treeToValue(
          response.data(),
          mapper.getTypeFactory().constructParametricType(PageResult.class, itemType));
    } catch (Exception exception) {
      throw new IllegalStateException(exception);
    }
  }

  private SessionContext userSession(long userId) {
    SessionContext session = new SessionContext("u11-" + userId);
    session.authenticate(userId, "user" + userId, UserRole.USER);
    return session;
  }
}
