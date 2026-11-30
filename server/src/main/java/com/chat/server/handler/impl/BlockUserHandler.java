package com.chat.server.handler.impl;

import com.chat.common.dto.RequestEnvelope;
import com.chat.common.dto.ResponseEnvelope;
import com.chat.common.dto.social.UserTarget;
import com.chat.common.enums.AccountStatus;
import com.chat.common.enums.ActionType;
import com.chat.common.enums.ErrorCode;
import com.chat.common.exception.ProtocolValidationException;
import com.chat.common.protocol.ProtocolValidator;
import com.chat.server.handler.ActionHandler;
import com.chat.server.model.User;
import com.chat.server.repository.FriendRequestRepository;
import com.chat.server.repository.FriendshipRepository;
import com.chat.server.repository.UserBlockRepository;
import com.chat.server.repository.UserRepository;
import com.chat.server.session.SessionContext;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Optional;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class BlockUserHandler implements ActionHandler {
  private final ObjectMapper mapper;
  private final UserRepository users;
  private final UserBlockRepository userBlocks;
  private final FriendshipRepository friendships;
  private final FriendRequestRepository friendRequests;

  public BlockUserHandler(
      ObjectMapper mapper,
      UserRepository users,
      UserBlockRepository userBlocks,
      FriendshipRepository friendships,
      FriendRequestRepository friendRequests) {
    this.mapper = mapper;
    this.users = users;
    this.userBlocks = userBlocks;
    this.friendships = friendships;
    this.friendRequests = friendRequests;
  }

  @Override
  public ActionType action() {
    return ActionType.BLOCK_USER;
  }

  @Override
  @Transactional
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
          request, ErrorCode.VALIDATION_FAILED, "Cannot block yourself");
    }

    Optional<User> callerOpt = users.findById(userId);
    ResponseEnvelope accountError = SocialSummarySupport.activeAccountError(request, callerOpt);
    if (accountError != null) {
      return accountError;
    }

    User target = users.findById(targetUserId).orElse(null);
    if (target == null || target.accountStatus() == AccountStatus.DELETED) {
      return SocialSummarySupport.error(request, ErrorCode.NOT_FOUND, "Target user was not found");
    }

    if (!userBlocks.block(userId, targetUserId)) {
      return SocialSummarySupport.error(
          request, ErrorCode.ALREADY_EXISTS, "User is already blocked");
    }

    friendships.delete(userId, targetUserId);
    friendRequests.cancelPendingBetween(userId, targetUserId);

    return new ResponseEnvelope(request.requestId(), true, mapper.createObjectNode(), null, null);
  }
}
