package com.chat.server.repository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.chat.common.dto.RequestEnvelope;
import com.chat.common.dto.ResponseEnvelope;
import com.chat.common.dto.chat.ConversationSummary;
import com.chat.common.dto.social.UserTarget;
import com.chat.common.enums.ActionType;
import com.chat.common.enums.ConversationType;
import com.chat.common.enums.ErrorCode;
import com.chat.common.enums.UserRole;
import com.chat.server.config.ProtocolConfig;
import com.chat.server.handler.impl.OpenDirectConversationHandler;
import com.chat.server.session.OnlineSessionRegistry;
import com.chat.server.session.SessionContext;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;

@Import({ProtocolConfig.class, OpenDirectConversationHandler.class, OnlineSessionRegistry.class})
class OpenDirectConversationHandlerIntegrationTest extends RepositoryTestSupport {
  @Autowired ObjectMapper mapper;
  @Autowired UserBlockRepository userBlocks;
  @Autowired ConversationRepository conversations;
  @Autowired OpenDirectConversationHandler handler;

  @Test
  void createsTheDirectConversationOnceWithBothMembersAndReusesIt() {
    inRollback(
        () -> {
          long alice = newUser("u9OpenA");
          long bob = newUser("u9OpenB");

          ResponseEnvelope first = open(alice, bob);
          assertTrue(first.success(), () -> String.valueOf(first.message()));
          ConversationSummary created = decode(first);
          assertEquals(ConversationType.DIRECT, created.type());
          assertNull(created.name());
          assertFalse(created.encryptionEnabled());
          assertEquals(
              2,
              jdbc.queryForObject(
                  "SELECT count(*) FROM conversation_members WHERE conversation_id = ?"
                      + " AND user_id IN (?, ?)",
                  Integer.class,
                  created.conversationId(),
                  alice,
                  bob));

          ConversationSummary fromBob = decode(open(bob, alice));
          assertEquals(created.conversationId(), fromBob.conversationId());
          assertEquals(
              1,
              jdbc.queryForObject(
                  "SELECT count(*) FROM direct_conversations"
                      + " WHERE user_low_id = ? AND user_high_id = ?",
                  Integer.class,
                  Math.min(alice, bob),
                  Math.max(alice, bob)));
        });
  }

  @Test
  void refusesBlockedPairsInEitherDirection() {
    inRollback(
        () -> {
          long alice = newUser("u9BlockA");
          long bob = newUser("u9BlockB");
          userBlocks.block(alice, bob);

          assertEquals(ErrorCode.BLOCKED_RELATIONSHIP, open(alice, bob).errorCode());
          assertEquals(ErrorCode.BLOCKED_RELATIONSHIP, open(bob, alice).errorCode());
          assertTrue(conversations.findDirectBetween(alice, bob).isEmpty());
        });
  }

  @Test
  void rejectsSelfAndDeletedTargets() {
    inRollback(
        () -> {
          long alice = newUser("u9SelfA");
          long deleted = newUser("u9Deleted");
          users.softDelete(deleted);

          assertEquals(ErrorCode.VALIDATION_FAILED, open(alice, alice).errorCode());
          assertEquals(ErrorCode.NOT_FOUND, open(alice, deleted).errorCode());
        });
  }

  private ResponseEnvelope open(long callerId, long targetId) {
    try {
      SessionContext session = new SessionContext("u9-" + callerId);
      session.authenticate(callerId, "user" + callerId, UserRole.USER);
      return handler.handle(
          new RequestEnvelope(
              "u9-open",
              ActionType.OPEN_DIRECT_CONVERSATION,
              mapper.valueToTree(new UserTarget(targetId))),
          session);
    } catch (Exception exception) {
      throw new IllegalStateException(exception);
    }
  }

  private ConversationSummary decode(ResponseEnvelope response) {
    try {
      return mapper.treeToValue(response.data(), ConversationSummary.class);
    } catch (Exception exception) {
      throw new IllegalStateException(exception);
    }
  }
}
