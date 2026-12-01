package com.chat.server.repository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.chat.common.dto.EventEnvelope;
import com.chat.common.dto.RequestEnvelope;
import com.chat.common.dto.ResponseEnvelope;
import com.chat.common.dto.admin.AccountStatusUpdate;
import com.chat.common.dto.admin.SpamReportCreateRequest;
import com.chat.common.dto.admin.SpamReportFilter;
import com.chat.common.dto.admin.SpamReportInfo;
import com.chat.common.dto.admin.SpamReportUpdate;
import com.chat.common.dto.common.DateRange;
import com.chat.common.dto.common.PageResult;
import com.chat.common.dto.common.SortSpec;
import com.chat.common.dto.event.AccountStatusEvent;
import com.chat.common.enums.AccountStatus;
import com.chat.common.enums.ActionType;
import com.chat.common.enums.ErrorCode;
import com.chat.common.enums.MessageType;
import com.chat.common.enums.SortDirection;
import com.chat.common.enums.SpamReportStatus;
import com.chat.common.enums.UserRole;
import com.chat.server.config.ProtocolConfig;
import com.chat.server.handler.ActionDispatcher;
import com.chat.server.handler.ActionHandler;
import com.chat.server.handler.impl.AdminListSpamReportsHandler;
import com.chat.server.handler.impl.AdminSetAccountStatusHandler;
import com.chat.server.handler.impl.AdminUpdateSpamReportHandler;
import com.chat.server.handler.impl.CreateSpamReportHandler;
import com.chat.server.session.OnlineSessionRegistry;
import com.chat.server.session.SessionContext;
import com.chat.server.socket.ClientConnection;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.BufferedWriter;
import java.io.StringWriter;
import java.net.Socket;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;

@Import({
  ProtocolConfig.class,
  OnlineSessionRegistry.class,
  CreateSpamReportHandler.class,
  AdminListSpamReportsHandler.class,
  AdminUpdateSpamReportHandler.class,
  AdminSetAccountStatusHandler.class
})
class SpamReportHandlersIntegrationTest extends RepositoryTestSupport {
  @Autowired ObjectMapper mapper;
  @Autowired ConversationRepository conversations;
  @Autowired MessageRepository messages;
  @Autowired SpamReportRepository spamReports;
  @Autowired OnlineSessionRegistry sessions;
  @Autowired CreateSpamReportHandler createReport;
  @Autowired AdminListSpamReportsHandler listReports;
  @Autowired AdminUpdateSpamReportHandler updateReport;
  @Autowired AdminSetAccountStatusHandler setAccountStatus;

  @Test
  void receivedMessageAllowsReportAndAdminCanSeeItInTheReportList() {
    inRollback(
        () -> {
          long reporterId = newUser("u10Reporter");
          long reportedId = newUser("u10Reported");
          long adminId = newUser("u10Admin", UserRole.ADMIN);
          long conversationId = conversations.createDirect(reporterId, reportedId);
          messages.insertPlain(conversationId, reportedId, "unsolicited message");

          ResponseEnvelope created =
              call(
                  createReport,
                  ActionType.CREATE_SPAM_REPORT,
                  new SpamReportCreateRequest(reportedId, null, "Repeated unsolicited messages"),
                  userSession(reporterId));
          assertTrue(created.success(), () -> String.valueOf(created.message()));
          SpamReportInfo info = decode(created, SpamReportInfo.class);
          assertEquals(reporterId, info.reporter().userId());
          assertEquals(reportedId, info.reportedUser().userId());
          assertEquals(SpamReportStatus.PENDING, info.status());

          PageResult<SpamReportInfo> page =
              decodePage(
                  call(
                      listReports,
                      ActionType.ADMIN_LIST_SPAM_REPORTS,
                      new SpamReportFilter(
                          null,
                          null,
                          null,
                          new SortSpec("createdAt", SortDirection.DESC),
                          FIRST_PAGE),
                      adminSession(adminId)),
                  SpamReportInfo.class);
          assertTrue(
              page.items().stream()
                  .anyMatch(report -> report.spamReportId() == info.spamReportId()));
        });
  }

  @Test
  void reportWithoutReceivingAMessageIsUnauthorized() {
    inRollback(
        () -> {
          long reporterId = newUser("u10NoMessageReporter");
          long reportedId = newUser("u10NoMessageReported");

          ResponseEnvelope response =
              call(
                  createReport,
                  ActionType.CREATE_SPAM_REPORT,
                  new SpamReportCreateRequest(reportedId, null, "No prior message"),
                  userSession(reporterId));

          assertEquals(ErrorCode.UNAUTHORIZED, response.errorCode());
        });
  }

  @Test
  void adminFiltersByVietnamDateRangeUsernameStatusAndSortsReports() {
    inRollback(
        () -> {
          long reporterId = newUser("a4Reporter");
          long alphaId = newUser("a4AlphaTarget");
          long zetaId = newUser("a4ZetaTarget");
          long adminId = newUser("a4Admin", UserRole.ADMIN);

          long beforeWindowId = spamReports.insert(reporterId, alphaId, null, "Before window");
          long startBoundaryId = spamReports.insert(reporterId, zetaId, null, "Start boundary");
          long endBoundaryId = spamReports.insert(reporterId, alphaId, null, "End boundary");
          long afterWindowId = spamReports.insert(reporterId, zetaId, null, "After window");

          setReportCreatedAt(beforeWindowId, OffsetDateTime.parse("2026-03-15T16:59:59Z"));
          setReportCreatedAt(startBoundaryId, OffsetDateTime.parse("2026-03-15T17:00:00Z"));
          setReportCreatedAt(endBoundaryId, OffsetDateTime.parse("2026-03-16T16:59:59Z"));
          setReportCreatedAt(afterWindowId, OffsetDateTime.parse("2026-03-16T17:00:00Z"));

          DateRange vnDay = new DateRange(LocalDate.of(2026, 3, 16), LocalDate.of(2026, 3, 16));
          PageResult<SpamReportInfo> byNewest =
              decodePage(
                  call(
                      listReports,
                      ActionType.ADMIN_LIST_SPAM_REPORTS,
                      new SpamReportFilter(
                          vnDay,
                          "a4",
                          SpamReportStatus.PENDING,
                          new SortSpec("createdAt", SortDirection.DESC),
                          FIRST_PAGE),
                      adminSession(adminId)),
                  SpamReportInfo.class);
          assertEquals(
              List.of(endBoundaryId, startBoundaryId),
              byNewest.items().stream().map(SpamReportInfo::spamReportId).toList());

          PageResult<SpamReportInfo> byUsernameAsc =
              decodePage(
                  call(
                      listReports,
                      ActionType.ADMIN_LIST_SPAM_REPORTS,
                      new SpamReportFilter(
                          vnDay,
                          "a4",
                          null,
                          new SortSpec("username", SortDirection.ASC),
                          FIRST_PAGE),
                      adminSession(adminId)),
                  SpamReportInfo.class);
          assertEquals(
              List.of(endBoundaryId, startBoundaryId),
              byUsernameAsc.items().stream().map(SpamReportInfo::spamReportId).toList());

          PageResult<SpamReportInfo> byUsernameFilter =
              decodePage(
                  call(
                      listReports,
                      ActionType.ADMIN_LIST_SPAM_REPORTS,
                      new SpamReportFilter(
                          vnDay,
                          "ZETATARGET",
                          null,
                          new SortSpec("createdAt", SortDirection.ASC),
                          FIRST_PAGE),
                      adminSession(adminId)),
                  SpamReportInfo.class);
          assertEquals(
              List.of(startBoundaryId),
              byUsernameFilter.items().stream().map(SpamReportInfo::spamReportId).toList());

          ActionDispatcher dispatcher =
              new ActionDispatcher(mapper, List.of(listReports, updateReport, setAccountStatus));
          ResponseEnvelope invalidSort =
              dispatcher.dispatch(
                  new RequestEnvelope(
                      "a4-bad-sort",
                      ActionType.ADMIN_LIST_SPAM_REPORTS,
                      mapper.valueToTree(
                          new SpamReportFilter(
                              null,
                              null,
                              null,
                              new SortSpec("reason", SortDirection.DESC),
                              FIRST_PAGE))),
                  adminSession(adminId));
          assertFalse(invalidSort.success());
          assertEquals(ErrorCode.VALIDATION_FAILED, invalidSort.errorCode());
        });
  }

  @Test
  void adminReviewsSpamReportAndLocksOnlineReportedAccount() {
    inRollback(
        () -> {
          long reporterId = newUser("a4LockReporter");
          long offenderId = newUser("a4LockOffender");
          long adminId = newUser("a4LockAdmin", UserRole.ADMIN);
          long reportId = spamReports.insert(reporterId, offenderId, null, "Phishing links");

          SpamReportInfo resolved =
              decode(
                  call(
                      updateReport,
                      ActionType.ADMIN_UPDATE_SPAM_REPORT,
                      new SpamReportUpdate(reportId, SpamReportStatus.RESOLVED, "  Confirmed  "),
                      adminSession(adminId)),
                  SpamReportInfo.class);
          assertEquals(SpamReportStatus.RESOLVED, resolved.status());
          assertEquals("Confirmed", resolved.resolutionNote());
          assertEquals(adminId, resolved.reviewedBy().userId());
          assertNotNull(resolved.resolvedAt());

          SpamReportInfo reopened =
              decode(
                  call(
                      updateReport,
                      ActionType.ADMIN_UPDATE_SPAM_REPORT,
                      new SpamReportUpdate(reportId, SpamReportStatus.REVIEWING, "   "),
                      adminSession(adminId)),
                  SpamReportInfo.class);
          assertEquals(SpamReportStatus.REVIEWING, reopened.status());
          assertNull(reopened.resolutionNote());
          assertNull(reopened.resolvedAt());

          ResponseEnvelope missing =
              call(
                  updateReport,
                  ActionType.ADMIN_UPDATE_SPAM_REPORT,
                  new SpamReportUpdate(999_999_999L, SpamReportStatus.DISMISSED, null),
                  adminSession(adminId));
          assertEquals(ErrorCode.NOT_FOUND, missing.errorCode());

          SessionContext offenderSession = userSession(offenderId);
          StringWriter offenderOutput = new StringWriter();
          ClientConnection connection =
              new ClientConnection(
                  new Socket(), new BufferedWriter(offenderOutput), offenderSession);
          sessions.registerConnection(connection);
          sessions.bindSession(offenderSession);
          assertTrue(sessions.isUserOnline(offenderId));

          ResponseEnvelope lockResponse =
              call(
                  setAccountStatus,
                  ActionType.ADMIN_SET_ACCOUNT_STATUS,
                  new AccountStatusUpdate(offenderId, AccountStatus.LOCKED),
                  adminSession(adminId));
          assertTrue(lockResponse.success(), () -> String.valueOf(lockResponse.message()));
          assertFalse(sessions.isUserOnline(offenderId));
          assertEquals(
              AccountStatus.LOCKED, users.findById(offenderId).orElseThrow().accountStatus());
          try {
            EventEnvelope event =
                mapper.readValue(offenderOutput.toString().trim(), EventEnvelope.class);
            assertEquals(MessageType.ACCOUNT_STATUS_CHANGED, event.type());
            AccountStatusEvent statusEvent =
                mapper.treeToValue(event.data(), AccountStatusEvent.class);
            assertEquals(offenderId, statusEvent.userId());
            assertEquals(AccountStatus.LOCKED, statusEvent.status());
          } catch (Exception exception) {
            throw new IllegalStateException(exception);
          }

          PageResult<SpamReportInfo> afterLock =
              decodePage(
                  call(
                      listReports,
                      ActionType.ADMIN_LIST_SPAM_REPORTS,
                      new SpamReportFilter(
                          null,
                          "a4LockOffender",
                          null,
                          new SortSpec("createdAt", SortDirection.DESC),
                          FIRST_PAGE),
                      adminSession(adminId)),
                  SpamReportInfo.class);
          SpamReportInfo listed =
              afterLock.items().stream()
                  .filter(item -> item.spamReportId() == reportId)
                  .findFirst()
                  .orElseThrow();
          assertEquals(AccountStatus.LOCKED, listed.reportedUser().accountStatus());
        });
  }

  private void setReportCreatedAt(long reportId, OffsetDateTime createdAt) {
    jdbc.update(
        "UPDATE spam_reports SET created_at = ? WHERE spam_report_id = ?", createdAt, reportId);
  }

  private ResponseEnvelope call(
      ActionHandler handler, ActionType action, Object payload, SessionContext session) {
    try {
      return handler.handle(
          new RequestEnvelope("u10-request", action, mapper.valueToTree(payload)), session);
    } catch (Exception exception) {
      throw new IllegalStateException(exception);
    }
  }

  private <T> T decode(ResponseEnvelope response, Class<T> type) {
    assertTrue(response.success(), () -> String.valueOf(response.message()));
    try {
      return mapper.treeToValue(response.data(), type);
    } catch (Exception exception) {
      throw new IllegalStateException(exception);
    }
  }

  private <T> PageResult<T> decodePage(ResponseEnvelope response, Class<T> itemType) {
    assertTrue(response.success(), () -> String.valueOf(response.message()));
    try {
      return mapper.treeToValue(
          response.data(),
          mapper.getTypeFactory().constructParametricType(PageResult.class, itemType));
    } catch (Exception exception) {
      throw new IllegalStateException(exception);
    }
  }

  private SessionContext userSession(long userId) {
    return session(userId, UserRole.USER);
  }

  private SessionContext adminSession(long userId) {
    return session(userId, UserRole.ADMIN);
  }

  private SessionContext session(long userId, UserRole role) {
    SessionContext session = new SessionContext("u10-" + userId);
    session.authenticate(userId, "user" + userId, role);
    return session;
  }
}
