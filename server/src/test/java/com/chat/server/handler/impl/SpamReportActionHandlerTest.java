package com.chat.server.handler.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.chat.common.dto.RequestEnvelope;
import com.chat.common.dto.ResponseEnvelope;
import com.chat.common.dto.admin.SpamReportCreateRequest;
import com.chat.common.dto.admin.SpamReportFilter;
import com.chat.common.dto.admin.SpamReportInfo;
import com.chat.common.dto.common.DateRange;
import com.chat.common.dto.common.PageRequest;
import com.chat.common.dto.common.PageResult;
import com.chat.common.dto.common.SortSpec;
import com.chat.common.enums.AccountStatus;
import com.chat.common.enums.ActionType;
import com.chat.common.enums.ErrorCode;
import com.chat.common.enums.Gender;
import com.chat.common.enums.SortDirection;
import com.chat.common.enums.SpamReportStatus;
import com.chat.common.enums.UserRole;
import com.chat.server.config.ProtocolConfig;
import com.chat.server.exception.InvalidSortFieldException;
import com.chat.server.handler.ActionDispatcher;
import com.chat.server.model.SpamReport;
import com.chat.server.model.User;
import com.chat.server.model.UserBrief;
import com.chat.server.repository.MessageRepository;
import com.chat.server.repository.SpamReportRepository;
import com.chat.server.repository.UserRepository;
import com.chat.server.session.OnlineSessionRegistry;
import com.chat.server.session.SessionContext;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

class SpamReportActionHandlerTest {
  private static final OffsetDateTime CREATED_AT = OffsetDateTime.parse("2026-01-02T03:04:05Z");

  private final ObjectMapper mapper = new ProtocolConfig().objectMapper();
  private FakeUserRepository users;
  private FakeMessageRepository messages;
  private FakeSpamReportRepository spamReports;
  private CreateSpamReportHandler createHandler;
  private AdminListSpamReportsHandler listHandler;

  @BeforeEach
  void setUp() {
    users = new FakeUserRepository();
    users.put(user(7, "reporter", UserRole.USER));
    users.put(user(42, "reported", UserRole.USER));
    users.put(user(1, "admin", UserRole.ADMIN));
    messages = new FakeMessageRepository();
    spamReports = new FakeSpamReportRepository();
    OnlineSessionRegistry sessions = new OnlineSessionRegistry(mapper);
    createHandler = new CreateSpamReportHandler(mapper, messages, spamReports, users, sessions);
    listHandler = new AdminListSpamReportsHandler(mapper, spamReports, users, sessions);
  }

  @Test
  void createsReportAfterAReceivedMessage() throws Exception {
    messages.hasReceivedMessage = true;
    spamReports.createdReport = report();

    ResponseEnvelope response =
        createHandler.handle(
            request(
                ActionType.CREATE_SPAM_REPORT,
                new SpamReportCreateRequest(42, null, "Repeated messages")),
            authenticated(7, UserRole.USER));

    assertTrue(response.success());
    SpamReportInfo info = mapper.treeToValue(response.data(), SpamReportInfo.class);
    assertEquals(17, info.spamReportId());
    assertEquals("Repeated messages", info.reason());
    assertEquals(SpamReportStatus.PENDING, info.status());
    assertEquals(1, spamReports.insertCalls);
  }

  @Test
  void rejectsReportWhenNoMessageWasReceivedFromTheTarget() throws Exception {
    ResponseEnvelope response =
        createHandler.handle(
            request(
                ActionType.CREATE_SPAM_REPORT,
                new SpamReportCreateRequest(42, null, "Repeated messages")),
            authenticated(7, UserRole.USER));

    assertEquals(ErrorCode.UNAUTHORIZED, response.errorCode());
    assertEquals(0, spamReports.insertCalls);
  }

  @Test
  void adminCanListReportsAndNonAdminCannot() throws Exception {
    SpamReportFilter filter =
        new SpamReportFilter(
            null,
            null,
            null,
            new SortSpec("createdAt", SortDirection.DESC),
            new PageRequest(0, 20));
    spamReports.adminPage = new PageResult<>(List.of(report()), 0, 20, 1, 1);

    ResponseEnvelope response =
        listHandler.handle(
            request(ActionType.ADMIN_LIST_SPAM_REPORTS, filter), authenticated(1, UserRole.ADMIN));
    SpamReportInfo listed =
        mapper.treeToValue(response.data().get("items").get(0), SpamReportInfo.class);
    assertEquals(17, listed.spamReportId());
    assertEquals(1, spamReports.adminListCalls);

    spamReports.adminListCalls = 0;
    ResponseEnvelope denied =
        listHandler.handle(
            request(ActionType.ADMIN_LIST_SPAM_REPORTS, filter), authenticated(7, UserRole.USER));
    assertEquals(ErrorCode.UNAUTHORIZED, denied.errorCode());
    assertEquals(0, spamReports.adminListCalls);
  }

  @Test
  void rejectsInvalidSortFieldWithValidationFailedThroughDispatcher() {
    SpamReportFilter invalidFilter =
        new SpamReportFilter(
            null, null, null, new SortSpec("reason", SortDirection.ASC), new PageRequest(0, 20));
    RequestEnvelope req = request(ActionType.ADMIN_LIST_SPAM_REPORTS, invalidFilter);
    SessionContext admin = authenticated(1, UserRole.ADMIN);

    assertThrows(InvalidSortFieldException.class, () -> listHandler.handle(req, admin));
    assertEquals(0, spamReports.adminListCalls);

    ActionDispatcher dispatcher = new ActionDispatcher(mapper, List.of(listHandler));
    ResponseEnvelope response = dispatcher.dispatch(req, admin);
    assertFalse(response.success());
    assertEquals(ErrorCode.VALIDATION_FAILED, response.errorCode());
  }

  @Test
  void forwardsDateRangeUsernameStatusAndUsernameSortToRepository() throws Exception {
    DateRange range = new DateRange(LocalDate.of(2026, 3, 1), LocalDate.of(2026, 3, 31));
    SpamReportFilter filter =
        new SpamReportFilter(
            range,
            "reported",
            SpamReportStatus.PENDING,
            new SortSpec("username", SortDirection.ASC),
            new PageRequest(1, 20));
    spamReports.adminPage = new PageResult<>(List.of(report()), 1, 20, 21, 2);

    ResponseEnvelope response =
        listHandler.handle(
            request(ActionType.ADMIN_LIST_SPAM_REPORTS, filter), authenticated(1, UserRole.ADMIN));

    assertTrue(response.success());
    assertEquals(range, spamReports.lastDateRange);
    assertEquals("reported", spamReports.lastReportedUsername);
    assertEquals(SpamReportStatus.PENDING, spamReports.lastStatus);
    assertEquals(new SortSpec("username", SortDirection.ASC), spamReports.lastSort);
    assertEquals(new PageRequest(1, 20), spamReports.lastPage);
  }

  private SpamReport report() {
    UserBrief reporter = new UserBrief(7, "reporter", "Reporter", AccountStatus.ACTIVE, CREATED_AT);
    UserBrief reported =
        new UserBrief(42, "reported", "Reported", AccountStatus.ACTIVE, CREATED_AT);
    return new SpamReport(
        17,
        reporter,
        reported,
        null,
        "Repeated messages",
        SpamReportStatus.PENDING,
        null,
        null,
        CREATED_AT,
        null);
  }

  private User user(long id, String username, UserRole role) {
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
        AccountStatus.ACTIVE,
        null,
        null,
        null,
        CREATED_AT,
        CREATED_AT);
  }

  private RequestEnvelope request(ActionType action, Object payload) {
    return new RequestEnvelope("spam-report-test", action, mapper.valueToTree(payload));
  }

  private SessionContext authenticated(long userId, UserRole role) {
    SessionContext session = new SessionContext("connection-" + userId);
    session.authenticate(userId, role == UserRole.ADMIN ? "admin" : "user" + userId, role);
    return session;
  }

  private static final class FakeUserRepository extends UserRepository {
    private final java.util.Map<Long, User> accounts = new java.util.HashMap<>();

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

  private static final class FakeMessageRepository extends MessageRepository {
    private boolean hasReceivedMessage;

    private FakeMessageRepository() {
      super(new JdbcTemplate());
    }

    @Override
    public boolean hasReceivedMessageFrom(long receiverId, long senderId) {
      return hasReceivedMessage && receiverId == 7 && senderId == 42;
    }
  }

  private static final class FakeSpamReportRepository extends SpamReportRepository {
    private int insertCalls;
    private int adminListCalls;
    private SpamReport createdReport;
    private PageResult<SpamReport> adminPage = new PageResult<>(List.of(), 0, 20, 0, 0);
    private DateRange lastDateRange;
    private String lastReportedUsername;
    private SpamReportStatus lastStatus;
    private SortSpec lastSort;
    private PageRequest lastPage;

    private FakeSpamReportRepository() {
      super(new JdbcTemplate());
    }

    @Override
    public long insert(long reporterUserId, long reportedUserId, Long messageId, String reason) {
      insertCalls++;
      return createdReport.spamReportId();
    }

    @Override
    public Optional<SpamReport> findById(long spamReportId) {
      return Optional.ofNullable(createdReport);
    }

    @Override
    public PageResult<SpamReport> findForAdmin(
        DateRange dateRange,
        String reportedUsername,
        SpamReportStatus status,
        SortSpec sort,
        PageRequest page) {
      adminListCalls++;
      lastDateRange = dateRange;
      lastReportedUsername = reportedUsername;
      lastStatus = status;
      lastSort = sort;
      lastPage = page;
      return adminPage;
    }
  }
}
