package com.chat.server.handler.impl;

import com.chat.common.dto.RequestEnvelope;
import com.chat.common.dto.ResponseEnvelope;
import com.chat.common.dto.admin.FriendNetworkInfo;
import com.chat.common.dto.social.FriendInfo;
import com.chat.common.dto.social.UserTarget;
import com.chat.common.enums.ActionType;
import com.chat.common.enums.ErrorCode;
import com.chat.common.exception.ProtocolValidationException;
import com.chat.common.protocol.ProtocolValidator;
import com.chat.server.handler.ActionHandler;
import com.chat.server.repository.FriendshipRepository;
import com.chat.server.repository.UserRepository;
import com.chat.server.session.OnlineSessionRegistry;
import com.chat.server.session.SessionContext;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * Handles ADMIN_GET_FRIEND_NETWORK (A1 f): the selected user's direct friends, including deleted
 * accounts, and the number of distinct friends-of-friends. The dispatcher enforces the ADMIN role.
 */
@Component
public class AdminGetFriendNetworkHandler implements ActionHandler {
  private final ObjectMapper mapper;
  private final UserRepository users;
  private final FriendshipRepository friendships;
  private final OnlineSessionRegistry sessions;

  public AdminGetFriendNetworkHandler(
      ObjectMapper mapper,
      UserRepository users,
      FriendshipRepository friendships,
      OnlineSessionRegistry sessions) {
    this.mapper = mapper;
    this.users = users;
    this.friendships = friendships;
    this.sessions = sessions;
  }

  @Override
  public ActionType action() {
    return ActionType.ADMIN_GET_FRIEND_NETWORK;
  }

  @Override
  public ResponseEnvelope handle(RequestEnvelope request, SessionContext session)
      throws ProtocolValidationException {
    UserTarget target = ProtocolValidator.decodePayload(mapper, request, UserTarget.class);
    long userId = target.targetUserId();
    if (users.findById(userId).isEmpty()) {
      return new ResponseEnvelope(
          request.requestId(), false, null, ErrorCode.NOT_FOUND, "User not found");
    }

    List<FriendInfo> directFriends =
        friendships.findAllFriends(userId).stream()
            .map(
                link ->
                    new FriendInfo(
                        SocialSummarySupport.toSummary(link.friend(), sessions),
                        link.friendshipCreatedAt()))
            .toList();
    int friendsOfFriends = Math.toIntExact(friendships.countFriendsOfFriends(userId));
    FriendNetworkInfo info =
        new FriendNetworkInfo(userId, directFriends, directFriends.size(), friendsOfFriends);
    return new ResponseEnvelope(request.requestId(), true, mapper.valueToTree(info), null, null);
  }
}
