package com.chat.server.handler.impl;

import com.chat.common.dto.RequestEnvelope;
import com.chat.common.dto.ResponseEnvelope;
import com.chat.common.dto.common.PageResult;
import com.chat.common.dto.statistics.FriendStatistic;
import com.chat.common.dto.statistics.FriendStatisticsRequest;
import com.chat.common.dto.user.UserSummary;
import com.chat.common.enums.ActionType;
import com.chat.common.enums.PresenceStatus;
import com.chat.common.exception.ProtocolValidationException;
import com.chat.common.protocol.ProtocolValidator;
import com.chat.server.exception.InvalidSortFieldException;
import com.chat.server.handler.ActionHandler;
import com.chat.server.model.FriendStatisticRow;
import com.chat.server.repository.FriendshipRepository;
import com.chat.server.session.OnlineSessionRegistry;
import com.chat.server.session.SessionContext;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Component;

@Component
public class AdminGetFriendStatisticsHandler implements ActionHandler {
  private static final Set<String> ALLOWED_SORT_FIELDS = Set.of("name", "createdAt");

  private final ObjectMapper mapper;
  private final FriendshipRepository friendshipRepository;
  private final OnlineSessionRegistry sessionRegistry;

  public AdminGetFriendStatisticsHandler(
      ObjectMapper mapper,
      FriendshipRepository friendshipRepository,
      OnlineSessionRegistry sessionRegistry) {
    this.mapper = mapper;
    this.friendshipRepository = friendshipRepository;
    this.sessionRegistry = sessionRegistry;
  }

  @Override
  public ActionType action() {
    return ActionType.ADMIN_GET_FRIEND_STATISTICS;
  }

  @Override
  public ResponseEnvelope handle(RequestEnvelope request, SessionContext session)
      throws ProtocolValidationException {
    String requestId = request.requestId();
    FriendStatisticsRequest payload =
        ProtocolValidator.decodePayload(mapper, request, FriendStatisticsRequest.class);

    if (payload.sort() != null && !ALLOWED_SORT_FIELDS.contains(payload.sort().field())) {
      throw new InvalidSortFieldException(payload.sort().field(), List.of("name", "createdAt"));
    }

    PageResult<FriendStatisticRow> pageResult =
        friendshipRepository.findStatistics(
            payload.nameQuery(),
            payload.directFriends(),
            payload.friendsOfFriends(),
            payload.sort(),
            payload.page());

    List<FriendStatistic> items = new ArrayList<>();
    if (pageResult.items() != null) {
      for (FriendStatisticRow row : pageResult.items()) {
        PresenceStatus presence =
            (sessionRegistry != null && sessionRegistry.isUserOnline(row.user().userId()))
                ? PresenceStatus.ONLINE
                : PresenceStatus.OFFLINE;

        UserSummary summary =
            new UserSummary(
                row.user().userId(),
                row.user().username(),
                row.user().fullName(),
                row.user().accountStatus(),
                presence);

        items.add(
            new FriendStatistic(
                summary,
                row.user().createdAt(),
                (int) row.directFriends(),
                (int) row.friendsOfFriends()));
      }
    }

    PageResult<FriendStatistic> result =
        new PageResult<>(
            items,
            pageResult.page(),
            pageResult.size(),
            pageResult.totalItems(),
            pageResult.totalPages());

    return new ResponseEnvelope(requestId, true, mapper.valueToTree(result), null, null);
  }
}
