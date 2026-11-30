package com.chat.server.handler.impl;

import com.chat.common.dto.EventEnvelope;
import com.chat.common.dto.RequestEnvelope;
import com.chat.common.dto.ResponseEnvelope;
import com.chat.common.dto.event.FriendRequestEvent;
import com.chat.common.dto.social.FriendRequestDecisionRequest;
import com.chat.common.dto.social.FriendRequestInfo;
import com.chat.common.enums.ActionType;
import com.chat.common.enums.ErrorCode;
import com.chat.common.enums.FriendRequestDecision;
import com.chat.common.enums.FriendRequestStatus;
import com.chat.common.enums.MessageType;
import com.chat.common.exception.ProtocolValidationException;
import com.chat.common.protocol.ProtocolValidator;
import com.chat.server.handler.ActionHandler;
import com.chat.server.model.FriendRequest;
import com.chat.server.model.User;
import com.chat.server.repository.FriendRequestRepository;
import com.chat.server.repository.FriendshipRepository;
import com.chat.server.repository.UserRepository;
import com.chat.server.session.OnlineSessionRegistry;
import com.chat.server.session.SessionContext;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class RespondFriendRequestHandler implements ActionHandler {
  private final ObjectMapper mapper;
  private final UserRepository users;
  private final FriendRequestRepository friendRequests;
  private final FriendshipRepository friendships;
  private final OnlineSessionRegistry sessions;

  public RespondFriendRequestHandler(
      ObjectMapper mapper,
      UserRepository users,
      FriendRequestRepository friendRequests,
      FriendshipRepository friendships,
      OnlineSessionRegistry sessions) {
    this.mapper = mapper;
    this.users = users;
    this.friendRequests = friendRequests;
    this.friendships = friendships;
    this.sessions = sessions;
  }

  @Override
  public ActionType action() {
    return ActionType.RESPOND_FRIEND_REQUEST;
  }

  @Override
  @Transactional
  public ResponseEnvelope handle(RequestEnvelope request, SessionContext session)
      throws ProtocolValidationException {
    ResponseEnvelope authError = SocialSummarySupport.requireUserRole(request, session);
    if (authError != null) {
      return authError;
    }

    FriendRequestDecisionRequest payload =
        ProtocolValidator.decodePayload(mapper, request, FriendRequestDecisionRequest.class);
    long userId = session.getUserId();
    Optional<User> currentUser = users.findById(userId);
    ResponseEnvelope accountError = SocialSummarySupport.activeAccountError(request, currentUser);
    if (accountError != null) {
      return accountError;
    }

    FriendRequest existing = friendRequests.findById(payload.friendRequestId()).orElse(null);
    if (existing == null || existing.receiverUserId() != userId) {
      return SocialSummarySupport.error(
          request, ErrorCode.NOT_FOUND, "Incoming friend request was not found");
    }

    FriendRequestStatus status =
        payload.decision() == FriendRequestDecision.ACCEPT
            ? FriendRequestStatus.ACCEPTED
            : FriendRequestStatus.DECLINED;
    if (!friendRequests.resolve(existing.friendRequestId(), status)) {
      return SocialSummarySupport.error(
          request, ErrorCode.CONFLICT, "Friend request is no longer pending");
    }
    if (status == FriendRequestStatus.ACCEPTED
        && !friendships.insert(
            existing.senderUserId(), existing.receiverUserId(), existing.friendRequestId())) {
      throw new DuplicateKeyException("Users are already friends");
    }

    FriendRequest resolved =
        friendRequests.findById(existing.friendRequestId()).orElseThrow();
    User sender = users.findById(existing.senderUserId()).orElseThrow();
    User receiver = currentUser.orElseThrow();
    FriendRequestInfo info =
        SocialSummarySupport.toFriendRequestInfo(resolved, sender, receiver, sessions);
    SocialSummarySupport.afterCommit(() -> publish(existing.senderUserId(), info));
    return new ResponseEnvelope(request.requestId(), true, mapper.valueToTree(info), null, null);
  }

  private void publish(long targetUserId, FriendRequestInfo info) {
    EventEnvelope event =
        new EventEnvelope(
            UUID.randomUUID().toString(),
            MessageType.FRIEND_REQUEST_CHANGED,
            mapper.valueToTree(new FriendRequestEvent(info)));
    sessions.sendToUser(targetUserId, event);
  }
}
