package com.chat.server.handler.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.chat.common.dto.RequestEnvelope;
import com.chat.common.dto.ResponseEnvelope;
import com.chat.common.dto.common.DateRange;
import com.chat.common.dto.common.NumericFilter;
import com.chat.common.dto.common.PageRequest;
import com.chat.common.dto.common.PageResult;
import com.chat.common.dto.common.SortSpec;
import com.chat.common.dto.statistics.UserActivityStatistic;
import com.chat.common.dto.statistics.UserActivityStatisticsRequest;
import com.chat.common.enums.AccountStatus;
import com.chat.common.enums.ActionType;
import com.chat.common.enums.ComparisonOperator;
import com.chat.common.enums.ErrorCode;
import com.chat.common.enums.Gender;
import com.chat.common.enums.SortDirection;
import com.chat.common.enums.UserRole;
import com.chat.server.config.ProtocolConfig;
import com.chat.server.exception.InvalidSortFieldException;
import com.chat.server.handler.ActionDispatcher;
import com.chat.server.model.ActivityStatisticRow;
import com.chat.server.model.User;
import com.chat.server.model.UserBrief;
import com.chat.server.repository.UserActivityLogRepository;
import com.chat.server.repository.UserRepository;
import com.chat.server.session.OnlineSessionRegistry;
import com.chat.server.session.SessionContext;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

class AdminGetUserActivityHandlerTest {
  private static final OffsetDateTime CREATED_AT = OffsetDateTime.parse("2026-02-01T02:00:00Z");
  private static final DateRange RANGE =
      new DateRange(LocalDate.of(2026, 3, 1), LocalDate.of(2026, 3, 31));

  private final ObjectMapper mapper = new ProtocolConfig().objectMapper();
  private FakeUserRepository users;
  private FakeUserActivityLogRepository activityLogs;
  private AdminGetUserActivityHandler handler;

  @BeforeEach
  void setUp() {
    users = new FakeUserRepository();
    users.put(user(1, "admin", UserRole.ADMIN, AccountStatus.ACTIVE));
    users.put(user(2, "locked_admin", UserRole.ADMIN, AccountStatus.LOCKED));
    users.put(user(3, "deleted_admin", UserRole.ADMIN, AccountStatus.DELETED));
    users.put(user(10, "alice", UserRole.USER, AccountStatus.ACTIVE));

    activityLogs = new FakeUserActivityLogRepository();
    OnlineSessionRegistry sessions = new OnlineSessionRegistry(mapper);
    handler = new AdminGetUserActivityHandler(mapper, activityLogs, users, sessions);
  }

  @Test
  void actionIsAdminGetUserActivity() {
    assertEquals(ActionType.ADMIN_GET_USER_ACTIVITY, handler.action());
  }

  @Test
  void returnsPagedActivityStatisticsAndForwardsAllFilters() throws Exception {
    ActivityStatisticRow row =
        new ActivityStatisticRow(
            new UserBrief(10, "alice", "Alice Nguyen", AccountStatus.LOCKED, CREATED_AT), 12, 4, 2);
    activityLogs.pageResult = new PageResult<>(List.of(row), 1, 20, 21, 2);

    NumericFilter appOpens = new NumericFilter(ComparisonOperator.GT, 5);
    NumericFilter chattedUsers = new NumericFilter(ComparisonOperator.EQ, 4);
    NumericFilter chattedGroups = new NumericFilter(ComparisonOperator.LT, 10);
    UserActivityStatisticsRequest payload =
        new UserActivityStatisticsRequest(
            RANGE,
            "alice",
            appOpens,
            chattedUsers,
            chattedGroups,
            new SortSpec("name", SortDirection.ASC),
            new PageRequest(1, 20));

    ResponseEnvelope response = handler.handle(request(payload), authenticated(1, UserRole.ADMIN));

    assertTrue(response.success());
    assertEquals(RANGE, activityLogs.lastRange);
    assertEquals("alice", activityLogs.lastNameQuery);
    assertEquals(appOpens, activityLogs.lastAppOpens);
    assertEquals(chattedUsers, activityLogs.lastChattedUsers);
    assertEquals(chattedGroups, activityLogs.lastChattedGroups);
    assertEquals(new SortSpec("name", SortDirection.ASC), activityLogs.lastSort);
    assertEquals(new PageRequest(1, 20), activityLogs.lastPage);

    UserActivityStatistic item =
        mapper.treeToValue(response.data().get("items").get(0), UserActivityStatistic.class);
    assertEquals(10, item.user().userId());
    assertEquals("alice", item.user().username());
    assertEquals(AccountStatus.LOCKED, item.user().accountStatus());
    assertEquals(CREATED_AT, item.accountCreatedAt());
    assertEquals(RANGE, item.range());
    assertEquals(12, item.appOpenCount());
    assertEquals(4, item.chattedUserCount());
    assertEquals(2, item.chattedGroupCount());
  }

  @Test
  void rejectsInvalidSortFieldWithValidationFailedThroughDispatcher() {
    UserActivityStatisticsRequest invalid =
        new UserActivityStatisticsRequest(
            RANGE,
            null,
            null,
            null,
            null,
            new SortSpec("appOpens", SortDirection.DESC),
            new PageRequest(0, 20));
    RequestEnvelope req = request(invalid);
    SessionContext admin = authenticated(1, UserRole.ADMIN);

    assertThrows(InvalidSortFieldException.class, () -> handler.handle(req, admin));
    assertEquals(0, activityLogs.findCalls);

    ActionDispatcher dispatcher = new ActionDispatcher(mapper, List.of(handler));
    ResponseEnvelope response = dispatcher.dispatch(req, admin);
    assertFalse(response.success());
    assertEquals(ErrorCode.VALIDATION_FAILED, response.errorCode());
  }

  @Test
  void enforcesAuthenticationRoleAndActiveAccount() throws Exception {
    RequestEnvelope req =
        request(
            new UserActivityStatisticsRequest(
                RANGE,
                null,
                null,
                null,
                null,
                new SortSpec("createdAt", SortDirection.DESC),
                new PageRequest(0, 20)));

    assertEquals(
        ErrorCode.UNAUTHENTICATED, handler.handle(req, new SessionContext("anon")).errorCode());
    assertEquals(
        ErrorCode.UNAUTHORIZED, handler.handle(req, authenticated(10, UserRole.USER)).errorCode());
    assertEquals(
        ErrorCode.ACCOUNT_LOCKED,
        handler.handle(req, authenticated(2, UserRole.ADMIN)).errorCode());
    assertEquals(
        ErrorCode.ACCOUNT_DELETED,
        handler.handle(req, authenticated(3, UserRole.ADMIN)).errorCode());
    assertEquals(0, activityLogs.findCalls);
  }

  private RequestEnvelope request(Object payload) {
    return new RequestEnvelope(
        "a8-test", ActionType.ADMIN_GET_USER_ACTIVITY, mapper.valueToTree(payload));
  }

  private SessionContext authenticated(long userId, UserRole role) {
    SessionContext session = new SessionContext("conn-" + userId);
    session.authenticate(userId, "user" + userId, role);
    return session;
  }

  private User user(long id, String username, UserRole role, AccountStatus status) {
    return new User(
        id,
        username,
        "unused-hash",
        username + "@example.test",
        username,
        "Address",
        LocalDate.of(2000, 1, 1),
        Gender.OTHER,
        role,
        status,
        null,
        null,
        null,
        CREATED_AT,
        CREATED_AT);
  }

  private static final class FakeUserRepository extends UserRepository {
    private final Map<Long, User> accounts = new HashMap<>();

    private FakeUserRepository() {
      super(new JdbcTemplate());
    }

    private void put(User user) {
      accounts.put(user.userId(), user);
    }

    @Override
    public Optional<User> findById(long userId) {
      return Optional.ofNullable(accounts.get(userId));
    }
  }

  private static final class FakeUserActivityLogRepository extends UserActivityLogRepository {
    private int findCalls;
    private DateRange lastRange;
    private String lastNameQuery;
    private NumericFilter lastAppOpens;
    private NumericFilter lastChattedUsers;
    private NumericFilter lastChattedGroups;
    private SortSpec lastSort;
    private PageRequest lastPage;
    private PageResult<ActivityStatisticRow> pageResult = new PageResult<>(List.of(), 0, 20, 0, 0);

    private FakeUserActivityLogRepository() {
      super(new JdbcTemplate());
    }

    @Override
    public PageResult<ActivityStatisticRow> findStatistics(
        DateRange range,
        String nameQuery,
        NumericFilter appOpens,
        NumericFilter chattedUsers,
        NumericFilter chattedGroups,
        SortSpec sort,
        PageRequest page) {
      findCalls++;
      lastRange = range;
      lastNameQuery = nameQuery;
      lastAppOpens = appOpens;
      lastChattedUsers = chattedUsers;
      lastChattedGroups = chattedGroups;
      lastSort = sort;
      lastPage = page;
      return pageResult;
    }
  }
}
