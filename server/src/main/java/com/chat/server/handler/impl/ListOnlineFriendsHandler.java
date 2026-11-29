package com.chat.server.handler.impl;

import com.chat.common.dto.RequestEnvelope;
import com.chat.common.dto.ResponseEnvelope;
import com.chat.common.dto.common.PageRequest;
import com.chat.common.dto.common.PageResult;
import com.chat.common.dto.social.FriendInfo;
import com.chat.common.dto.social.FriendListRequest;
import com.chat.common.enums.AccountStatus;
import com.chat.common.enums.ActionType;
import com.chat.common.exception.ProtocolValidationException;
import com.chat.common.protocol.ProtocolValidator;
import com.chat.server.handler.ActionHandler;
import com.chat.server.model.UserBrief;
import com.chat.server.repository.FriendshipRepository;
import com.chat.server.repository.UserRepository;
import com.chat.server.session.OnlineSessionRegistry;
import com.chat.server.session.SessionContext;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.OffsetDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import org.springframework.stereotype.Component;

@Component
public class ListOnlineFriendsHandler implements ActionHandler {
  private final ObjectMapper mapper;
  private final FriendshipRepository friendships;
  private final UserRepository users;
  private final OnlineSessionRegistry sessions;

  public ListOnlineFriendsHandler(
      ObjectMapper mapper,
      FriendshipRepository friendships,
      UserRepository users,
      OnlineSessionRegistry sessions) {
    this.mapper = mapper;
    this.friendships = friendships;
    this.users = users;
    this.sessions = sessions;
  }

  @Override
  public ActionType action() {
    return ActionType.LIST_ONLINE_FRIENDS;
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

    FriendListRequest payload =
        ProtocolValidator.decodePayload(mapper, request, FriendListRequest.class);
    List<Long> onlineFriendIds =
        friendships.findFriendIds(session.getUserId()).stream()
            .filter(sessions::isUserOnline)
            .toList();
    String query = payload.query() == null ? "" : payload.query().trim().toLowerCase(Locale.ROOT);
    List<UserBrief> matchingFriends =
        users.findBriefsByIds(onlineFriendIds).stream()
            .filter(brief -> brief.accountStatus() != AccountStatus.DELETED)
            .filter(
                brief ->
                    query.isEmpty()
                        || brief.username().toLowerCase(Locale.ROOT).contains(query)
                        || brief.fullName().toLowerCase(Locale.ROOT).contains(query))
            .sorted(
                Comparator.comparing(
                        (UserBrief brief) -> brief.fullName().toLowerCase(Locale.ROOT))
                    .thenComparingLong(UserBrief::userId))
            .toList();
    PageResult<UserBrief> page = page(matchingFriends, payload.page());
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

  private PageResult<UserBrief> page(List<UserBrief> items, PageRequest request) {
    int from = (int) Math.min((long) request.page() * request.size(), items.size());
    int to = Math.min(from + request.size(), items.size());
    long total = items.size();
    int totalPages = (int) ((total + request.size() - 1) / request.size());
    return new PageResult<>(
        items.subList(from, to), request.page(), request.size(), total, totalPages);
  }
}
