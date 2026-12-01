package com.chat.admin.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.chat.common.dto.ResponseEnvelope;
import com.chat.common.dto.admin.AccountStatusUpdate;
import com.chat.common.dto.admin.AdminUserInfo;
import com.chat.common.dto.admin.SpamReportFilter;
import com.chat.common.dto.admin.SpamReportInfo;
import com.chat.common.dto.admin.SpamReportUpdate;
import com.chat.common.dto.common.DateRange;
import com.chat.common.dto.common.PageResult;
import com.chat.common.dto.common.SortSpec;
import com.chat.common.dto.user.UserAccountDetail;
import com.chat.common.dto.user.UserSummary;
import com.chat.common.enums.AccountStatus;
import com.chat.common.enums.ActionType;
import com.chat.common.enums.ErrorCode;
import com.chat.common.enums.Gender;
import com.chat.common.enums.PresenceStatus;
import com.chat.common.enums.SortDirection;
import com.chat.common.enums.SpamReportStatus;
import com.chat.common.enums.UserRole;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.Test;

class SpamReportPanelTest {
  private static final OffsetDateTime UTC_SAMPLE = OffsetDateTime.parse("2026-03-15T18:30:00Z");

  private final ObjectMapper mapper = JsonMapper.builder().addModule(new JavaTimeModule()).build();

  @Test
  void loadsReportsFromAdminListActionAndFormatsVietnamTime() throws Exception {
    AtomicInteger requestCount = new AtomicInteger();
    SpamReportInfo info = report(17, AccountStatus.ACTIVE, SpamReportStatus.PENDING);
    SpamReportPanel panel =
        new SpamReportPanel(
            (action, payload) -> {
              assertEquals(ActionType.ADMIN_LIST_SPAM_REPORTS, action);
              assertTrue(payload instanceof SpamReportFilter);
              SpamReportFilter filter = (SpamReportFilter) payload;
              requestCount.incrementAndGet();
              boolean pendingQuery =
                  filter.status() == SpamReportStatus.PENDING && filter.page().size() == 1;
              PageResult<SpamReportInfo> page =
                  new PageResult<>(
                      List.of(info), 0, pendingQuery ? 1 : SpamReportPanel.PAGE_SIZE, 1, 1);
              return ok("admin-report-list", page);
            });

    panel.refreshReports();
    flushEdt();

    assertEquals(2, requestCount.get());
    assertEquals(1, panel.getReportTable().getRowCount());
    assertEquals("#17", panel.getReportTable().getValueAt(0, 0));
    assertEquals("@reporter.user", panel.getReportTable().getValueAt(0, 1));
    assertEquals("@reported.user", panel.getReportTable().getValueAt(0, 2));
    assertEquals("Active", panel.getReportTable().getValueAt(0, 3));
    assertEquals("2026-03-16 01:30", panel.getReportTable().getValueAt(0, 5));
    assertEquals("Pending", panel.getReportTable().getValueAt(0, 6));
    assertEquals("Page 1 / 1", panel.getPageLabel().getText());
    assertTrue(panel.getStatusLabel().getText().contains("Showing 1 of 1"));
    assertTrue(panel.getLockAccountButton().isEnabled());
    assertTrue(panel.getReviewReportButton().isEnabled());
  }

  @Test
  void dispatchesDateRangeUsernameStatusAndSortFilters() throws Exception {
    AtomicReference<SpamReportFilter> lastPrimaryFilter = new AtomicReference<>();
    SpamReportPanel panel =
        new SpamReportPanel(
            (action, payload) -> {
              SpamReportFilter filter = (SpamReportFilter) payload;
              if (filter.page().size() == SpamReportPanel.PAGE_SIZE) {
                lastPrimaryFilter.set(filter);
              }
              return ok("list", new PageResult<>(List.of(), 0, filter.page().size(), 0, 0));
            });

    LocalDate start = LocalDate.of(2026, 3, 1);
    LocalDate end = LocalDate.of(2026, 3, 31);
    SwingUtilities.invokeAndWait(
        () -> {
          panel.getDateRangePickerBar().setDateRange(start, end, false);
          panel.getUsernameFilterField().setText("spammer");
          panel.getStatusFilterCombo().setSelectedIndex(3); // Resolved
          panel.getSortCombo().setSelectedIndex(2); // Reported Username (A-Z)
          panel.refreshReports();
        });
    flushEdt();

    SpamReportFilter sent = lastPrimaryFilter.get();
    assertEquals(new DateRange(start, end), sent.dateRange());
    assertEquals("spammer", sent.reportedUsername());
    assertEquals(SpamReportStatus.RESOLVED, sent.status());
    assertEquals(new SortSpec("username", SortDirection.ASC), sent.sort());
    assertEquals(0, sent.page().page());
    assertEquals(SpamReportPanel.PAGE_SIZE, sent.page().size());
  }

  @Test
  void paginatesBetweenPages() throws Exception {
    List<Integer> requestedPages = Collections.synchronizedList(new ArrayList<>());
    SpamReportPanel panel =
        new SpamReportPanel(
            (action, payload) -> {
              SpamReportFilter filter = (SpamReportFilter) payload;
              if (filter.page().size() == SpamReportPanel.PAGE_SIZE) {
                requestedPages.add(filter.page().page());
                long reportId = filter.page().page() == 0 ? 101 : 202;
                return ok(
                    "list-page",
                    new PageResult<>(
                        List.of(report(reportId, AccountStatus.ACTIVE, SpamReportStatus.PENDING)),
                        filter.page().page(),
                        SpamReportPanel.PAGE_SIZE,
                        25,
                        2));
              }
              return ok("pending", new PageResult<>(List.of(), 0, 1, 25, 25));
            });

    panel.refreshReports();
    flushEdt();

    assertEquals("Page 1 / 2", panel.getPageLabel().getText());
    assertFalse(panel.getPrevPageButton().isEnabled());
    assertTrue(panel.getNextPageButton().isEnabled());
    assertEquals("#101", panel.getReportTable().getValueAt(0, 0));

    SwingUtilities.invokeAndWait(() -> panel.getNextPageButton().doClick());
    flushEdt();

    assertEquals("Page 2 / 2", panel.getPageLabel().getText());
    assertTrue(panel.getPrevPageButton().isEnabled());
    assertFalse(panel.getNextPageButton().isEnabled());
    assertEquals("#202", panel.getReportTable().getValueAt(0, 0));

    SwingUtilities.invokeAndWait(() -> panel.getPrevPageButton().doClick());
    flushEdt();

    assertEquals(List.of(0, 1, 0), requestedPages);
  }

  @Test
  void preservesSelectedReportAcrossRefresh() throws Exception {
    List<SpamReportInfo> rows =
        List.of(
            report(17, AccountStatus.ACTIVE, SpamReportStatus.PENDING),
            report(18, AccountStatus.ACTIVE, SpamReportStatus.REVIEWING));
    SpamReportPanel panel =
        new SpamReportPanel(
            (action, payload) -> {
              SpamReportFilter filter = (SpamReportFilter) payload;
              return ok("list", new PageResult<>(rows, 0, filter.page().size(), rows.size(), 1));
            });

    panel.refreshReports();
    flushEdt();

    SwingUtilities.invokeAndWait(() -> panel.getReportTable().setRowSelectionInterval(1, 1));
    assertEquals(1, panel.getReportTable().getSelectedRow());

    panel.refreshReports();
    flushEdt();

    assertEquals(1, panel.getReportTable().getSelectedRow());
    assertTrue(panel.getSelectedIncidentLabel().getText().contains("#18"));
  }

  @Test
  void enablesLockButtonOnlyForActiveReportedAccounts() throws Exception {
    SpamReportInfo deletedRefReport =
        new SpamReportInfo(
            20,
            new UserSummary(7, "reporter", "Reporter", AccountStatus.ACTIVE, PresenceStatus.ONLINE),
            null,
            null,
            "Deleted user report",
            SpamReportStatus.PENDING,
            null,
            null,
            UTC_SAMPLE,
            null);
    List<SpamReportInfo> rows =
        List.of(
            report(17, AccountStatus.ACTIVE, SpamReportStatus.PENDING),
            report(18, AccountStatus.LOCKED, SpamReportStatus.PENDING),
            report(19, AccountStatus.DELETED, SpamReportStatus.DISMISSED),
            deletedRefReport);
    SpamReportPanel panel =
        new SpamReportPanel(
            (action, payload) -> {
              SpamReportFilter filter = (SpamReportFilter) payload;
              return ok("list", new PageResult<>(rows, 0, filter.page().size(), rows.size(), 1));
            });

    panel.refreshReports();
    flushEdt();

    assertTrue(panel.getLockAccountButton().isEnabled());

    SwingUtilities.invokeAndWait(() -> panel.getReportTable().setRowSelectionInterval(1, 1));
    assertFalse(panel.getLockAccountButton().isEnabled());
    assertTrue(panel.getReviewReportButton().isEnabled());

    SwingUtilities.invokeAndWait(() -> panel.getReportTable().setRowSelectionInterval(2, 2));
    assertFalse(panel.getLockAccountButton().isEnabled());

    SwingUtilities.invokeAndWait(() -> panel.getReportTable().setRowSelectionInterval(3, 3));
    assertFalse(panel.getLockAccountButton().isEnabled());
    assertEquals("Deleted", panel.getReportTable().getValueAt(3, 3));
  }

  @Test
  void locksReportedAccountWithoutImplicitReviewMutation() throws Exception {
    List<ActionType> actions = Collections.synchronizedList(new ArrayList<>());
    AtomicReference<AccountStatusUpdate> sentLock = new AtomicReference<>();
    SpamReportInfo target = report(17, AccountStatus.ACTIVE, SpamReportStatus.PENDING);

    SpamReportPanel panel =
        new SpamReportPanel(
            (action, payload) -> {
              actions.add(action);
              if (action == ActionType.ADMIN_SET_ACCOUNT_STATUS) {
                sentLock.set((AccountStatusUpdate) payload);
                return ok("lock", lockedAdminUserInfo());
              }
              SpamReportFilter filter = (SpamReportFilter) payload;
              return ok(
                  "list",
                  new PageResult<>(
                      List.of(report(17, AccountStatus.LOCKED, SpamReportStatus.PENDING)),
                      0,
                      filter.page().size(),
                      1,
                      1));
            });

    SwingUtilities.invokeAndWait(() -> panel.submitLockAccount(target, false));
    flushEdt();

    assertEquals(new AccountStatusUpdate(42, AccountStatus.LOCKED), sentLock.get());
    assertFalse(actions.contains(ActionType.ADMIN_UPDATE_SPAM_REPORT));
    assertTrue(actions.contains(ActionType.ADMIN_LIST_SPAM_REPORTS));
    assertEquals("Locked", panel.getReportTable().getValueAt(0, 3));
  }

  @Test
  void locksReportedAccountAndExplicitlyMarksResolvedWhenChecked() throws Exception {
    List<ActionType> actions = Collections.synchronizedList(new ArrayList<>());
    AtomicReference<SpamReportUpdate> sentReview = new AtomicReference<>();
    SpamReportInfo target = report(17, AccountStatus.ACTIVE, SpamReportStatus.PENDING);

    SpamReportPanel panel =
        new SpamReportPanel(
            (action, payload) -> {
              actions.add(action);
              if (action == ActionType.ADMIN_SET_ACCOUNT_STATUS) {
                return ok("lock", lockedAdminUserInfo());
              }
              if (action == ActionType.ADMIN_UPDATE_SPAM_REPORT) {
                sentReview.set((SpamReportUpdate) payload);
                return ok("review", report(17, AccountStatus.LOCKED, SpamReportStatus.RESOLVED));
              }
              SpamReportFilter filter = (SpamReportFilter) payload;
              return ok(
                  "list",
                  new PageResult<>(
                      List.of(report(17, AccountStatus.LOCKED, SpamReportStatus.RESOLVED)),
                      0,
                      filter.page().size(),
                      1,
                      1));
            });

    SwingUtilities.invokeAndWait(() -> panel.submitLockAccount(target, true));
    flushEdt();

    assertEquals(ActionType.ADMIN_SET_ACCOUNT_STATUS, actions.get(0));
    assertEquals(ActionType.ADMIN_UPDATE_SPAM_REPORT, actions.get(1));
    assertEquals(17, sentReview.get().spamReportId());
    assertEquals(SpamReportStatus.RESOLVED, sentReview.get().status());
    assertEquals("Resolved", panel.getReportTable().getValueAt(0, 6));
  }

  @Test
  void submitsReviewUpdateAndNormalizesBlankNoteToNull() throws Exception {
    AtomicReference<SpamReportUpdate> sentUpdate = new AtomicReference<>();
    SpamReportPanel panel =
        new SpamReportPanel(
            (action, payload) -> {
              if (action == ActionType.ADMIN_UPDATE_SPAM_REPORT) {
                sentUpdate.set((SpamReportUpdate) payload);
                return ok("review", report(17, AccountStatus.ACTIVE, SpamReportStatus.DISMISSED));
              }
              SpamReportFilter filter = (SpamReportFilter) payload;
              return ok(
                  "list",
                  new PageResult<>(
                      List.of(report(17, AccountStatus.ACTIVE, SpamReportStatus.DISMISSED)),
                      0,
                      filter.page().size(),
                      1,
                      1));
            });

    SwingUtilities.invokeAndWait(
        () -> panel.submitReviewUpdate(17, SpamReportStatus.DISMISSED, "   "));
    flushEdt();

    assertEquals(17, sentUpdate.get().spamReportId());
    assertEquals(SpamReportStatus.DISMISSED, sentUpdate.get().status());
    assertNull(sentUpdate.get().resolutionNote());
    assertEquals("Dismissed", panel.getReportTable().getValueAt(0, 6));
  }

  @Test
  void displaysServerRejectionCleanly() throws Exception {
    SpamReportPanel panel =
        new SpamReportPanel(
            (action, payload) ->
                CompletableFuture.completedFuture(
                    new ResponseEnvelope(
                        "err", false, null, ErrorCode.UNAUTHORIZED, "Admin privileges required")));

    panel.refreshReports();
    flushEdt();

    assertEquals(0, panel.getReportTable().getRowCount());
    assertEquals("Page 0 / 0", panel.getPageLabel().getText());
    assertEquals("Admin privileges required", panel.getStatusLabel().getText());
    assertFalse(panel.getLockAccountButton().isEnabled());
    assertFalse(panel.getReviewReportButton().isEnabled());
  }

  private CompletableFuture<ResponseEnvelope> ok(String requestId, Object data) {
    return CompletableFuture.completedFuture(
        new ResponseEnvelope(requestId, true, mapper.valueToTree(data), null, null));
  }

  private static void flushEdt() throws Exception {
    for (int i = 0; i < 4; i++) {
      SwingUtilities.invokeAndWait(() -> {});
    }
  }

  private SpamReportInfo report(
      long id, AccountStatus reportedStatus, SpamReportStatus reviewStatus) {
    UserSummary reporter =
        new UserSummary(
            7, "reporter.user", "Reporter User", AccountStatus.ACTIVE, PresenceStatus.ONLINE);
    UserSummary reported =
        new UserSummary(
            42, "reported.user", "Reported User", reportedStatus, PresenceStatus.OFFLINE);
    return new SpamReportInfo(
        id,
        reporter,
        reported,
        null,
        "Repeated unsolicited messages",
        reviewStatus,
        null,
        null,
        UTC_SAMPLE,
        null);
  }

  private AdminUserInfo lockedAdminUserInfo() {
    UserSummary summary =
        new UserSummary(
            42, "reported.user", "Reported User", AccountStatus.LOCKED, PresenceStatus.OFFLINE);
    UserAccountDetail detail =
        new UserAccountDetail(
            summary,
            "reported@example.test",
            "Address",
            LocalDate.of(2000, 1, 1),
            Gender.OTHER,
            UserRole.USER,
            UTC_SAMPLE,
            UTC_SAMPLE);
    return new AdminUserInfo(detail);
  }
}
