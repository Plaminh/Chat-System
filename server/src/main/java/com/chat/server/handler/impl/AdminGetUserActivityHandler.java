package com.chat.server.handler.impl;

import com.chat.common.dto.RequestEnvelope;
import com.chat.common.dto.ResponseEnvelope;
import com.chat.common.dto.common.DateRange;
import com.chat.common.dto.common.PageResult;
import com.chat.common.dto.statistics.UserActivityStatistic;
import com.chat.common.dto.statistics.UserActivityStatisticsRequest;
import com.chat.common.enums.ActionType;
import com.chat.common.exception.ProtocolValidationException;
import com.chat.common.protocol.ProtocolValidator;
import com.chat.server.exception.InvalidSortFieldException;
import com.chat.server.handler.ActionHandler;
import com.chat.server.model.ActivityStatisticRow;
import com.chat.server.repository.UserActivityLogRepository;
import com.chat.server.repository.UserRepository;
import com.chat.server.session.OnlineSessionRegistry;
import com.chat.server.session.SessionContext;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Component;

@Component
public class AdminGetUserActivityHandler implements ActionHandler {
  private static final List<String> ALLOWED_SORT_FIELDS = List.of("name", "createdAt");
  private static final Set<String> ALLOWED_SORT_SET = Set.copyOf(ALLOWED_SORT_FIELDS);

  private final ObjectMapper mapper;
  private final UserActivityLogRepository activityLogs;
  private final UserRepository users;
  private final OnlineSessionRegistry sessions;

  public AdminGetUserActivityHandler(
      ObjectMapper mapper,
      UserActivityLogRepository activityLogs,
      UserRepository users,
      OnlineSessionRegistry sessions) {
    this.mapper = mapper;
    this.activityLogs = activityLogs;
    this.users = users;
    this.sessions = sessions;
  }

  @Override
  public ActionType action() {
    return ActionType.ADMIN_GET_USER_ACTIVITY;
  }

  @Override
  public ResponseEnvelope handle(RequestEnvelope request, SessionContext session)
      throws ProtocolValidationException {
    ResponseEnvelope authError = AdminListGroupsHandler.requireActiveAdmin(request, session, users);
    if (authError != null) {
      return authError;
    }

    UserActivityStatisticsRequest payload =
        ProtocolValidator.decodePayload(mapper, request, UserActivityStatisticsRequest.class);
    String sortField = payload.sort().field();
    if (!ALLOWED_SORT_SET.contains(sortField)) {
      throw new InvalidSortFieldException(sortField, ALLOWED_SORT_FIELDS);
    }

    PageResult<ActivityStatisticRow> found =
        activityLogs.findStatistics(
            payload.range(),
            payload.nameQuery(),
            payload.appOpens(),
            payload.chattedUsers(),
            payload.chattedGroups(),
            payload.sort(),
            payload.page());
    List<UserActivityStatistic> items =
        found.items().stream().map(row -> toStatistic(row, payload.range())).toList();
    PageResult<UserActivityStatistic> result =
        new PageResult<>(items, found.page(), found.size(), found.totalItems(), found.totalPages());
    return new ResponseEnvelope(request.requestId(), true, mapper.valueToTree(result), null, null);
  }

  private UserActivityStatistic toStatistic(ActivityStatisticRow row, DateRange range) {
    return new UserActivityStatistic(
        SocialSummarySupport.toSummary(row.user(), sessions),
        row.user().createdAt(),
        range,
        row.appOpens(),
        row.chattedUsers(),
        row.chattedGroups());
  }
}
