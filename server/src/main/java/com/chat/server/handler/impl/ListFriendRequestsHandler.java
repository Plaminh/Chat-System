package com.chat.server.handler.impl;

import com.chat.common.dto.RequestEnvelope;
import com.chat.common.dto.ResponseEnvelope;
import com.chat.common.dto.common.PageResult;
import com.chat.common.dto.social.FriendRequestInfo;
import com.chat.common.dto.social.FriendRequestListRequest;
import com.chat.common.enums.ActionType;
import com.chat.common.exception.ProtocolValidationException;
import com.chat.common.protocol.ProtocolValidator;
import com.chat.server.handler.ActionHandler;
import com.chat.server.model.FriendRequestView;
import com.chat.server.repository.FriendRequestRepository;
import com.chat.server.repository.UserRepository;
import com.chat.server.session.OnlineSessionRegistry;
import com.chat.server.session.SessionContext;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class ListFriendRequestsHandler implements ActionHandler {
  private final ObjectMapper mapper;
  private final FriendRequestRepository friendRequests;
  private final UserRepository users;
  private final OnlineSessionRegistry sessions;

  public ListFriendRequestsHandler(
      ObjectMapper mapper,
      FriendRequestRepository friendRequests,
      UserRepository users,
      OnlineSessionRegistry sessions) {
    this.mapper = mapper;
    this.friendRequests = friendRequests;
    this.users = users;
    this.sessions = sessions;
  }

  @Override
  public ActionType action() {
    return ActionType.LIST_FRIEND_REQUESTS;
  }

  @Override
  public ResponseEnvelope handle(RequestEnvelope request, SessionContext session)
      throws ProtocolValidationException {
    ResponseEnvelope authError = SocialSummarySupport.requireUserRole(request, session);
    if (authError != null) {
      return authError;
    }
    ResponseEnvelope accountError =
        SocialSummarySupport.activeAccountError(request, users.findById(session.getUserId()));
    if (accountError != null) {
      return accountError;
    }

    FriendRequestListRequest payload =
        ProtocolValidator.decodePayload(mapper, request, FriendRequestListRequest.class);
    String query = payload.query() == null ? null : payload.query().trim();
    PageResult<FriendRequestView> page =
        friendRequests.findForUser(
            session.getUserId(), payload.direction(), payload.status(), query, payload.page());
    List<FriendRequestInfo> items =
        page.items().stream()
            .map(
                item ->
                    new FriendRequestInfo(
                        item.friendRequestId(),
                        SocialSummarySupport.toSummary(item.sender(), sessions),
                        SocialSummarySupport.toSummary(item.receiver(), sessions),
                        item.status(),
                        item.createdAt(),
                        item.respondedAt()))
            .toList();
    PageResult<FriendRequestInfo> result =
        new PageResult<>(items, page.page(), page.size(), page.totalItems(), page.totalPages());
    return new ResponseEnvelope(request.requestId(), true, mapper.valueToTree(result), null, null);
  }
}
