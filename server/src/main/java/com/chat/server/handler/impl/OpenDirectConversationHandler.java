package com.chat.server.handler.impl;

import com.chat.common.dto.RequestEnvelope;
import com.chat.common.dto.ResponseEnvelope;
import com.chat.common.dto.chat.ConversationSummary;
import com.chat.common.dto.social.UserTarget;
import com.chat.common.enums.AccountStatus;
import com.chat.common.enums.ActionType;
import com.chat.common.enums.ConversationType;
import com.chat.common.enums.ErrorCode;
import com.chat.common.exception.ProtocolValidationException;
import com.chat.common.protocol.ProtocolValidator;
import com.chat.server.handler.ActionHandler;
import com.chat.server.model.Conversation;
import com.chat.server.model.User;
import com.chat.server.repository.ConversationRepository;
import com.chat.server.repository.UserBlockRepository;
import com.chat.server.repository.UserRepository;
import com.chat.server.session.OnlineSessionRegistry;
import com.chat.server.session.SessionContext;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.OffsetDateTime;
import java.util.Optional;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Component;

/**
 * Returns the direct conversation between the caller and another user, creating it (with both
 * memberships) when it does not exist yet. Sending messages is handled by the chat actions (U11).
 *
 * <p>Not {@code @Transactional}: {@code createDirect} is one atomic statement. When two requests
 * race to create the same pair, the loser gets a unique violation and reads the winner's row;
 * inside a transaction PostgreSQL would reject that follow-up read.
 */
@Component
public class OpenDirectConversationHandler implements ActionHandler {
  private final ObjectMapper mapper;
  private final UserRepository users;
  private final UserBlockRepository userBlocks;
  private final ConversationRepository conversations;
  private final OnlineSessionRegistry sessions;

  public OpenDirectConversationHandler(
      ObjectMapper mapper,
      UserRepository users,
      UserBlockRepository userBlocks,
      ConversationRepository conversations,
      OnlineSessionRegistry sessions) {
    this.mapper = mapper;
    this.users = users;
    this.userBlocks = userBlocks;
    this.conversations = conversations;
    this.sessions = sessions;
  }

  @Override
  public ActionType action() {
    return ActionType.OPEN_DIRECT_CONVERSATION;
  }

  @Override
  public ResponseEnvelope handle(RequestEnvelope request, SessionContext session)
      throws ProtocolValidationException {
    ResponseEnvelope authError = SocialSummarySupport.requireUserRole(request, session);
    if (authError != null) {
      return authError;
    }

    UserTarget payload = ProtocolValidator.decodePayload(mapper, request, UserTarget.class);
    long userId = session.getUserId();
    long targetUserId = payload.targetUserId();
    if (userId == targetUserId) {
      return SocialSummarySupport.error(
          request, ErrorCode.VALIDATION_FAILED, "Cannot open a conversation with yourself");
    }

    ResponseEnvelope accountError =
        SocialSummarySupport.activeAccountError(request, users.findById(userId));
    if (accountError != null) {
      return accountError;
    }

    Optional<User> target = users.findById(targetUserId);
    if (target.isEmpty() || target.orElseThrow().accountStatus() == AccountStatus.DELETED) {
      return SocialSummarySupport.error(request, ErrorCode.NOT_FOUND, "Target user was not found");
    }

    if (userBlocks.isBlockedEitherWay(userId, targetUserId)) {
      return SocialSummarySupport.error(
          request,
          ErrorCode.BLOCKED_RELATIONSHIP,
          "Cannot open a conversation due to a blocked relationship");
    }

    Conversation conversation = findOrCreate(userId, targetUserId);
    ConversationSummary summary =
        new ConversationSummary(
            conversation.conversationId(),
            ConversationType.DIRECT,
            null,
            SocialSummarySupport.toSummary(target.orElseThrow(), sessions),
            false,
            null,
            conversation.updatedAt() != null ? conversation.updatedAt() : OffsetDateTime.now());
    return new ResponseEnvelope(request.requestId(), true, mapper.valueToTree(summary), null, null);
  }

  private Conversation findOrCreate(long userId, long targetUserId) {
    Optional<Conversation> existing = conversations.findDirectBetween(userId, targetUserId);
    if (existing.isPresent()) {
      return existing.orElseThrow();
    }
    try {
      long conversationId = conversations.createDirect(userId, targetUserId);
      return conversations
          .findById(conversationId)
          .orElseThrow(() -> new IllegalStateException("Created conversation was not found"));
    } catch (DuplicateKeyException raced) {
      return conversations.findDirectBetween(userId, targetUserId).orElseThrow(() -> raced);
    }
  }
}
