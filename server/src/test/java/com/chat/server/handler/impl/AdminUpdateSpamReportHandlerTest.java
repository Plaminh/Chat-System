package com.chat.server.handler.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.chat.common.dto.RequestEnvelope;
import com.chat.common.dto.ResponseEnvelope;
import com.chat.common.dto.admin.SpamReportInfo;
import com.chat.common.dto.admin.SpamReportUpdate;
import com.chat.common.enums.AccountStatus;
import com.chat.common.enums.ActionType;
import com.chat.common.enums.ErrorCode;
import com.chat.common.enums.Gender;
import com.chat.common.enums.SpamReportStatus;
import com.chat.common.enums.UserRole;
import com.chat.server.config.ProtocolConfig;
import com.chat.server.model.SpamReport;
import com.chat.server.model.User;
import com.chat.server.model.UserBrief;
import com.chat.server.repository.SpamReportRepository;
import com.chat.server.repository.UserRepository;
import com.chat.server.session.OnlineSessionRegistry;
import com.chat.server.session.SessionContext;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

class AdminUpdateSpamReportHandlerTest {
  private static final OffsetDateTime CREATED_AT = OffsetDateTime.parse("2026-03-15T06:00:00Z");
  private static final OffsetDateTime RESOLVED_AT = OffsetDateTime.parse("2026-03-16T01:00:00Z");

  private final ObjectMapper mapper = new ProtocolConfig().objectMapper();
  private FakeUserRepository users;
  private FakeSpamReportRepository spamReports;
  private AdminUpdateSpamReportHandler handler;

  @BeforeEach
  void setUp() {
    users = new FakeUserRepository();
    users.put(user(1, "admin", UserRole.ADMIN, AccountStatus.ACTIVE));
    users.put(user(2, "locked_admin", UserRole.ADMIN, AccountStatus.LOCKED));
    users.put(user(3, "deleted_admin", UserRole.ADMIN, AccountStatus.DELETED));
    users.put(user(7, "reporter", UserRole.USER, AccountStatus.ACTIVE));
    users.put(user(42, "reported", UserRole.USER, AccountStatus.ACTIVE));
    spamReports = new FakeSpamReportRepository();
    spamReports.put(pendingReport(17));
    OnlineSessionRegistry sessions = new OnlineSessionRegistry(mapper);
    handler = new AdminUpdateSpamReportHandler(mapper, spamReports, users, sessions);
  }

  @Test
  void actionIsAdminUpdateSpamReport() {
    assertEquals(ActionType.ADMIN_UPDATE_SPAM_REPORT, handler.action());
  }

  @Test
  void updatesReviewStatusAndTrimsResolutionNote() throws Exception {
    ResponseEnvelope response =
        handler.handle(
            request(new SpamReportUpdate(17, SpamReportStatus.RESOLVED, "  Confirmed spam  ")),
            authenticated(1, UserRole.ADMIN));

    assertTrue(response.success());
    SpamReportInfo info = mapper.treeToValue(response.data(), SpamReportInfo.class);
    assertEquals(17, info.spamReportId());
    assertEquals(SpamReportStatus.RESOLVED, info.status());
    assertEquals("Confirmed spam", info.resolutionNote());
    assertEquals("Confirmed spam", spamReports.lastNote);
    assertNotNull(info.reviewedBy());
    assertEquals(1, info.reviewedBy().userId());
    assertNotNull(info.resolvedAt());
  }

  @Test
  void normalizesBlankResolutionNoteToNull() throws Exception {
    ResponseEnvelope response =
        handler.handle(
            request(new SpamReportUpdate(17, SpamReportStatus.DISMISSED, "   \t  ")),
            authenticated(1, UserRole.ADMIN));

    assertTrue(response.success());
    SpamReportInfo info = mapper.treeToValue(response.data(), SpamReportInfo.class);
    assertEquals(SpamReportStatus.DISMISSED, info.status());
    assertNull(info.resolutionNote());
    assertNull(spamReports.lastNote);
  }

  @Test
  void reopeningReportClearsResolvedAt() throws Exception {
    handler.handle(
        request(new SpamReportUpdate(17, SpamReportStatus.RESOLVED, "Locked")),
        authenticated(1, UserRole.ADMIN));

    ResponseEnvelope response =
        handler.handle(
            request(new SpamReportUpdate(17, SpamReportStatus.REVIEWING, null)),
            authenticated(1, UserRole.ADMIN));

    assertTrue(response.success());
    SpamReportInfo info = mapper.treeToValue(response.data(), SpamReportInfo.class);
    assertEquals(SpamReportStatus.REVIEWING, info.status());
    assertNull(info.resolvedAt());
    assertNull(info.resolutionNote());
  }

  @Test
  void returnsNotFoundForMissingReport() throws Exception {
    ResponseEnvelope response =
        handler.handle(
            request(new SpamReportUpdate(999, SpamReportStatus.RESOLVED, "Missing")),
            authenticated(1, UserRole.ADMIN));

    assertFalse(response.success());
    assertEquals(ErrorCode.NOT_FOUND, response.errorCode());
    assertEquals(0, spamReports.updateCalls);
  }

  @Test
  void enforcesAuthenticationRoleAndActiveAccount() throws Exception {
    SpamReportUpdate payload = new SpamReportUpdate(17, SpamReportStatus.REVIEWING, null);

    ResponseEnvelope unauth = handler.handle(request(payload), new SessionContext("anon"));
    assertEquals(ErrorCode.UNAUTHENTICATED, unauth.errorCode());

    ResponseEnvelope userDenied = handler.handle(request(payload), authenticated(7, UserRole.USER));
    assertEquals(ErrorCode.UNAUTHORIZED, userDenied.errorCode());

    ResponseEnvelope lockedAdmin =
        handler.handle(request(payload), authenticated(2, UserRole.ADMIN));
    assertEquals(ErrorCode.ACCOUNT_LOCKED, lockedAdmin.errorCode());

    ResponseEnvelope deletedAdmin =
        handler.handle(request(payload), authenticated(3, UserRole.ADMIN));
    assertEquals(ErrorCode.ACCOUNT_DELETED, deletedAdmin.errorCode());

    assertEquals(0, spamReports.updateCalls);
  }

  private SpamReport pendingReport(long id) {
    return new SpamReport(
        id,
        new UserBrief(7, "reporter", "Reporter", AccountStatus.ACTIVE, CREATED_AT),
        new UserBrief(42, "reported", "Reported", AccountStatus.ACTIVE, CREATED_AT),
        null,
        "Repeated unsolicited messages",
        SpamReportStatus.PENDING,
        null,
        null,
        CREATED_AT,
        null);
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

  private RequestEnvelope request(Object payload) {
    return new RequestEnvelope(
        "spam-update-test", ActionType.ADMIN_UPDATE_SPAM_REPORT, mapper.valueToTree(payload));
  }

  private SessionContext authenticated(long userId, UserRole role) {
    SessionContext session = new SessionContext("connection-" + userId);
    session.authenticate(userId, "user" + userId, role);
    return session;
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

  private static final class FakeSpamReportRepository extends SpamReportRepository {
    private final Map<Long, SpamReport> reports = new HashMap<>();
    private int updateCalls;
    private String lastNote;

    private FakeSpamReportRepository() {
      super(new JdbcTemplate());
    }

    private void put(SpamReport report) {
      reports.put(report.spamReportId(), report);
    }

    @Override
    public Optional<SpamReport> findById(long spamReportId) {
      return Optional.ofNullable(reports.get(spamReportId));
    }

    @Override
    public boolean updateReview(
        long spamReportId, SpamReportStatus status, long reviewerUserId, String resolutionNote) {
      updateCalls++;
      lastNote = resolutionNote;
      SpamReport current = reports.get(spamReportId);
      if (current == null) {
        return false;
      }
      boolean closed = status == SpamReportStatus.RESOLVED || status == SpamReportStatus.DISMISSED;
      SpamReport updated =
          new SpamReport(
              current.spamReportId(),
              current.reporter(),
              current.reportedUser(),
              current.messageId(),
              current.reason(),
              status,
              new UserBrief(reviewerUserId, "admin", "Admin", AccountStatus.ACTIVE, CREATED_AT),
              resolutionNote,
              current.createdAt(),
              closed ? RESOLVED_AT : null);
      reports.put(spamReportId, updated);
      return true;
    }
  }
}
