package com.chat.server.handler.impl;

import com.chat.common.dto.EventEnvelope;
import com.chat.common.dto.RequestEnvelope;
import com.chat.common.dto.ResponseEnvelope;
import com.chat.common.dto.event.FriendRequestEvent;
import com.chat.common.dto.social.FriendRequestInfo;
import com.chat.common.dto.social.FriendRequestTarget;
import com.chat.common.enums.AccountStatus;
import com.chat.common.enums.ActionType;
import com.chat.common.enums.ErrorCode;
import com.chat.common.enums.FriendRequestStatus;
import com.chat.common.enums.MessageType;
import com.chat.common.exception.ProtocolValidationException;
import com.chat.common.protocol.ProtocolValidator;
import com.chat.server.handler.ActionHandler;
import com.chat.server.model.FriendRequest;
import com.chat.server.model.User;
import com.chat.server.repository.FriendRequestRepository;
import com.chat.server.repository.FriendshipRepository;
import com.chat.server.repository.UserBlockRepository;
import com.chat.server.repository.UserRepository;
import com.chat.server.session.OnlineSessionRegistry;
import com.chat.server.session.SessionContext;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;

@Component
public class SendFriendRequestHandler implements ActionHandler {
  private final ObjectMapper mapper;
  private final UserRepository users;
  private final FriendRequestRepository friendRequests;
  private final FriendshipRepository friendships;
  private final UserBlockRepository userBlocks;
  private final OnlineSessionRegistry sessions;

  public SendFriendRequestHandler(
      ObjectMapper mapper,
      UserRepository users,
      FriendRequestRepository friendRequests,
      FriendshipRepository friendships,
      UserBlockRepository userBlocks,
      OnlineSessionRegistry sessions) {
    this.mapper = mapper;
    this.users = users;
    this.friendRequests = friendRequests;
    this.friendships = friendships;
    this.userBlocks = userBlocks;
    this.sessions = sessions;
  }

  @Override
  public ActionType action() {
    return ActionType.SEND_FRIEND_REQUEST;
  }

  @Override
  public ResponseEnvelope handle(RequestEnvelope request, SessionContext session)
      throws ProtocolValidationException {
    ResponseEnvelope authError = SocialSummarySupport.requireUserRole(request, session);
    if (authError != null) {
      return authError;
    }

    FriendRequestTarget payload =
        ProtocolValidator.decodePayload(mapper, request, FriendRequestTarget.class);
    long senderId = session.getUserId();
    long targetUserId = payload.targetUserId();
    if (senderId == targetUserId) {
      return SocialSummarySupport.error(
          request, ErrorCode.VALIDATION_FAILED, "Cannot send a friend request to yourself");
    }

    Optional<User> senderOpt = users.findById(senderId);
    ResponseEnvelope accountError = SocialSummarySupport.activeAccountError(request, senderOpt);
    if (accountError != null) {
      return accountError;
    }

    User receiver = users.findById(targetUserId).orElse(null);
    if (receiver == null || receiver.accountStatus() == AccountStatus.DELETED) {
      return SocialSummarySupport.error(request, ErrorCode.NOT_FOUND, "Target user was not found");
    }

    if (userBlocks.isBlockedEitherWay(senderId, targetUserId)) {
      return SocialSummarySupport.error(
          request,
          ErrorCode.BLOCKED_RELATIONSHIP,
          "Cannot send friend request due to a blocked relationship");
    }
    if (friendships.areFriends(senderId, targetUserId)) {
      return SocialSummarySupport.error(
          request, ErrorCode.ALREADY_EXISTS, "Users are already friends");
    }
    if (friendRequests.findPendingBetween(senderId, targetUserId).isPresent()) {
      return SocialSummarySupport.error(
          request, ErrorCode.ALREADY_EXISTS, "A pending friend request already exists");
    }

    long friendRequestId = friendRequests.insertPending(senderId, targetUserId);
    OffsetDateTime createdAt =
        friendRequests
            .findById(friendRequestId)
            .map(FriendRequest::createdAt)
            .orElseGet(OffsetDateTime::now);

    FriendRequestInfo info =
        new FriendRequestInfo(
            friendRequestId,
            SocialSummarySupport.toSummary(senderOpt.orElseThrow(), sessions),
            SocialSummarySupport.toSummary(receiver, sessions),
            FriendRequestStatus.PENDING,
            createdAt,
            null);

    EventEnvelope event =
        new EventEnvelope(
            UUID.randomUUID().toString(),
            MessageType.FRIEND_REQUEST_CHANGED,
            mapper.valueToTree(new FriendRequestEvent(info)));
    sessions.sendToUser(targetUserId, event);

    return new ResponseEnvelope(request.requestId(), true, mapper.valueToTree(info), null, null);
  }
}
