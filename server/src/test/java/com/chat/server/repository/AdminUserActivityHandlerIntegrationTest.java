package com.chat.server.repository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.chat.common.dto.RequestEnvelope;
import com.chat.common.dto.ResponseEnvelope;
import com.chat.common.dto.common.DateRange;
import com.chat.common.dto.common.NumericFilter;
import com.chat.common.dto.common.PageResult;
import com.chat.common.dto.common.SortSpec;
import com.chat.common.dto.statistics.UserActivityStatistic;
import com.chat.common.dto.statistics.UserActivityStatisticsRequest;
import com.chat.common.enums.AccountStatus;
import com.chat.common.enums.ActionType;
import com.chat.common.enums.ComparisonOperator;
import com.chat.common.enums.ErrorCode;
import com.chat.common.enums.GroupRole;
import com.chat.common.enums.SortDirection;
import com.chat.common.enums.UserRole;
import com.chat.server.config.ProtocolConfig;
import com.chat.server.handler.ActionDispatcher;
import com.chat.server.handler.impl.AdminGetUserActivityHandler;
import com.chat.server.session.OnlineSessionRegistry;
import com.chat.server.session.SessionContext;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;

@Import({ProtocolConfig.class, OnlineSessionRegistry.class, AdminGetUserActivityHandler.class})
class AdminUserActivityHandlerIntegrationTest extends RepositoryTestSupport {
  @Autowired ObjectMapper mapper;
  @Autowired ConversationRepository conversations;
  @Autowired ConversationMemberRepository members;
  @Autowired UserActivityLogRepository activity;
  @Autowired AdminGetUserActivityHandler handler;

  @Test
  void computesDistinctUserOnlyMetricsFiltersAndRejectsInvalidSort() {
    inRollback(
        () -> {
          long adminId = newUser("a8Admin", UserRole.ADMIN);
          long alphaId = newUser("a8Alpha");
          long betaId = newUser("a8Beta");
          long peer1 = newUser("a8PeerOne");
          long peer2 = newUser("a8PeerTwo");

          long chat1 = conversations.createDirect(alphaId, peer1);
          long chat2 = conversations.createDirect(alphaId, peer2);
          long group1 = conversations.createGroup("A8 Group 1", alphaId, false);
          long group2 = conversations.createGroup("A8 Group 2", alphaId, false);
          members.addOrReactivate(group1, alphaId, GroupRole.ADMIN);
          members.addOrReactivate(group2, alphaId, GroupRole.ADMIN);

          activity.recordAppOpen(alphaId);
          activity.recordAppOpen(alphaId);
          activity.recordAppOpen(alphaId);
          activity.recordDirectChat(alphaId, chat1, peer1);
          activity.recordDirectChat(alphaId, chat1, peer1);
          activity.recordDirectChat(alphaId, chat2, peer2);
          activity.recordGroupChat(alphaId, group1);
          activity.recordGroupChat(alphaId, group1);
          activity.recordGroupChat(alphaId, group2);

          activity.recordAppOpen(betaId);
          users.lock(betaId);

          activity.recordGroupChat(adminId, group1);
          activity.recordDirectChat(adminId, chat1, alphaId);

          LocalDate today = today();
          DateRange range = new DateRange(today.minusDays(1), today.plusDays(1));
          PageResult<UserActivityStatistic> all =
              decodePage(
                  call(
                      new UserActivityStatisticsRequest(
                          range,
                          "a8",
                          null,
                          null,
                          null,
                          new SortSpec("name", SortDirection.ASC),
                          FIRST_PAGE),
                      adminSession(adminId)));

          assertEquals(
              List.of(alphaId, betaId),
              all.items().stream().map(item -> item.user().userId()).toList(),
              "ADMIN must be excluded while locked USER beta remains");
          UserActivityStatistic alpha = all.items().get(0);
          assertEquals(3, alpha.appOpenCount());
          assertEquals(2, alpha.chattedUserCount());
          assertEquals(2, alpha.chattedGroupCount());
          assertEquals(AccountStatus.LOCKED, all.items().get(1).user().accountStatus());

          PageResult<UserActivityStatistic> byGroupsEq2 =
              decodePage(
                  call(
                      new UserActivityStatisticsRequest(
                          range,
                          "a8",
                          null,
                          null,
                          new NumericFilter(ComparisonOperator.EQ, 2),
                          new SortSpec("createdAt", SortDirection.DESC),
                          FIRST_PAGE),
                      adminSession(adminId)));
          assertEquals(
              List.of(alphaId),
              byGroupsEq2.items().stream().map(item -> item.user().userId()).toList());

          ActionDispatcher dispatcher = new ActionDispatcher(mapper, List.of(handler));
          ResponseEnvelope badSort =
              dispatcher.dispatch(
                  new RequestEnvelope(
                      "a8-bad-sort",
                      ActionType.ADMIN_GET_USER_ACTIVITY,
                      mapper.valueToTree(
                          new UserActivityStatisticsRequest(
                              range,
                              null,
                              null,
                              null,
                              null,
                              new SortSpec("appOpens", SortDirection.DESC),
                              FIRST_PAGE))),
                  adminSession(adminId));
          assertFalse(badSort.success());
          assertEquals(ErrorCode.VALIDATION_FAILED, badSort.errorCode());
        });
  }

  private ResponseEnvelope call(Object payload, SessionContext session) {
    try {
      return handler.handle(
          new RequestEnvelope(
              "a8-it", ActionType.ADMIN_GET_USER_ACTIVITY, mapper.valueToTree(payload)),
          session);
    } catch (Exception exception) {
      throw new IllegalStateException(exception);
    }
  }

  private PageResult<UserActivityStatistic> decodePage(ResponseEnvelope response) {
    assertTrue(response.success(), () -> String.valueOf(response.message()));
    try {
      return mapper.treeToValue(
          response.data(),
          mapper
              .getTypeFactory()
              .constructParametricType(PageResult.class, UserActivityStatistic.class));
    } catch (Exception exception) {
      throw new IllegalStateException(exception);
    }
  }

  private SessionContext adminSession(long userId) {
    SessionContext session = new SessionContext("a8-admin-" + userId);
    session.authenticate(userId, "admin" + userId, UserRole.ADMIN);
    return session;
  }
}
