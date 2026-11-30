package com.chat.server.handler.impl;

import com.chat.common.dto.EventEnvelope;
import com.chat.common.dto.RequestEnvelope;
import com.chat.common.dto.ResponseEnvelope;
import com.chat.common.dto.event.FriendRequestEvent;
import com.chat.common.dto.social.FriendRequestIdTarget;
import com.chat.common.dto.social.FriendRequestInfo;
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
import com.chat.server.repository.UserRepository;
import com.chat.server.session.OnlineSessionRegistry;
import com.chat.server.session.SessionContext;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class CancelFriendRequestHandler implements ActionHandler {
  private final ObjectMapper mapper;
  private final UserRepository users;
  private final FriendRequestRepository friendRequests;
  private final OnlineSessionRegistry sessions;

  public CancelFriendRequestHandler(
      ObjectMapper mapper,
      UserRepository users,
      FriendRequestRepository friendRequests,
      OnlineSessionRegistry sessions) {
    this.mapper = mapper;
    this.users = users;
    this.friendRequests = friendRequests;
    this.sessions = sessions;
  }

  @Override
  public ActionType action() {
    return ActionType.CANCEL_FRIEND_REQUEST;
  }

  @Override
  @Transactional
  public ResponseEnvelope handle(RequestEnvelope request, SessionContext session)
      throws ProtocolValidationException {
    ResponseEnvelope authError = SocialSummarySupport.requireUserRole(request, session);
    if (authError != null) {
      return authError;
    }

    FriendRequestIdTarget payload =
        ProtocolValidator.decodePayload(mapper, request, FriendRequestIdTarget.class);
    long userId = session.getUserId();
    Optional<User> currentUser = users.findById(userId);
    ResponseEnvelope accountError = SocialSummarySupport.activeAccountError(request, currentUser);
    if (accountError != null) {
      return accountError;
    }

    FriendRequest existing = friendRequests.findById(payload.friendRequestId()).orElse(null);
    if (existing == null || existing.senderUserId() != userId) {
      return SocialSummarySupport.error(
          request, ErrorCode.NOT_FOUND, "Outgoing friend request was not found");
    }
    if (!friendRequests.resolve(existing.friendRequestId(), FriendRequestStatus.CANCELED)) {
      return SocialSummarySupport.error(
          request, ErrorCode.CONFLICT, "Friend request is no longer pending");
    }

    FriendRequest resolved =
        friendRequests.findById(existing.friendRequestId()).orElseThrow();
    User sender = currentUser.orElseThrow();
    User receiver = users.findById(existing.receiverUserId()).orElseThrow();
    FriendRequestInfo info =
        SocialSummarySupport.toFriendRequestInfo(resolved, sender, receiver, sessions);
    SocialSummarySupport.afterCommit(() -> publish(existing.receiverUserId(), info));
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
