package com.chat.server.handler.impl;

import com.chat.common.dto.RequestEnvelope;
import com.chat.common.dto.ResponseEnvelope;
import com.chat.common.dto.common.PageResult;
import com.chat.common.dto.social.FriendInfo;
import com.chat.common.dto.social.FriendListRequest;
import com.chat.common.enums.ActionType;
import com.chat.common.exception.ProtocolValidationException;
import com.chat.common.protocol.ProtocolValidator;
import com.chat.server.handler.ActionHandler;
import com.chat.server.model.UserBrief;
import com.chat.server.repository.FriendshipRepository;
import com.chat.server.session.OnlineSessionRegistry;
import com.chat.server.session.SessionContext;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.OffsetDateTime;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class ListFriendsHandler implements ActionHandler {
  private final ObjectMapper mapper;
  private final FriendshipRepository friendships;
  private final OnlineSessionRegistry sessions;

  public ListFriendsHandler(
      ObjectMapper mapper, FriendshipRepository friendships, OnlineSessionRegistry sessions) {
    this.mapper = mapper;
    this.friendships = friendships;
    this.sessions = sessions;
  }

  @Override
  public ActionType action() {
    return ActionType.LIST_FRIENDS;
  }

  @Override
  public ResponseEnvelope handle(RequestEnvelope request, SessionContext session)
      throws ProtocolValidationException {
    ResponseEnvelope authError = SocialSummarySupport.requireUserRole(request, session);
    if (authError != null) {
      return authError;
    }

    FriendListRequest payload =
        ProtocolValidator.decodePayload(mapper, request, FriendListRequest.class);
    String query = payload.query() == null ? null : payload.query().trim();
    PageResult<UserBrief> page =
        friendships.findFriends(session.getUserId(), query, payload.page());

    List<FriendInfo> items =
        page.items().stream()
            .map(
                brief ->
                    new FriendInfo(
                        SocialSummarySupport.toSummary(brief, sessions),
                        brief.createdAt() != null ? brief.createdAt() : OffsetDateTime.now()))
            .toList();
    PageResult<FriendInfo> result =
        new PageResult<>(items, page.page(), page.size(), page.totalItems(), page.totalPages());
    return new ResponseEnvelope(request.requestId(), true, mapper.valueToTree(result), null, null);
  }
}
