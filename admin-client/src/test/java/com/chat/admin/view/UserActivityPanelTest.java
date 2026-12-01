package com.chat.admin.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.chat.common.dto.ResponseEnvelope;
import com.chat.common.dto.common.DateRange;
import com.chat.common.dto.common.NumericFilter;
import com.chat.common.dto.common.PageResult;
import com.chat.common.dto.common.SortSpec;
import com.chat.common.dto.statistics.UserActivityStatistic;
import com.chat.common.dto.statistics.UserActivityStatisticsRequest;
import com.chat.common.dto.user.UserSummary;
import com.chat.common.enums.AccountStatus;
import com.chat.common.enums.ActionType;
import com.chat.common.enums.ComparisonOperator;
import com.chat.common.enums.ErrorCode;
import com.chat.common.enums.PresenceStatus;
import com.chat.common.enums.SortDirection;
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

class UserActivityPanelTest {
  private static final OffsetDateTime UTC_CREATED = OffsetDateTime.parse("2026-02-01T18:30:00Z");
  private static final DateRange RANGE =
      new DateRange(LocalDate.of(2026, 3, 1), LocalDate.of(2026, 3, 31));

  private final ObjectMapper mapper = JsonMapper.builder().addModule(new JavaTimeModule()).build();

  @Test
  void loadsUserActivityStatisticsAndFormatsVietnamTime() throws Exception {
    UserActivityStatistic stat =
        statistic(10, "alice", "Alice Nguyen", AccountStatus.LOCKED, 7, 3, 1);
    UserActivityPanel panel =
        new UserActivityPanel(
            (action, payload) -> {
              assertEquals(ActionType.ADMIN_GET_USER_ACTIVITY, action);
              return ok(
                  "activity",
                  new PageResult<>(List.of(stat), 0, UserActivityPanel.PAGE_SIZE, 1, 1));
            });

    panel.refreshActivity();
    flushEdt();

    assertEquals(1, panel.getActivityTable().getRowCount());
    assertEquals("@alice", panel.getActivityTable().getValueAt(0, 0));
    assertEquals("Alice Nguyen", panel.getActivityTable().getValueAt(0, 1));
    assertEquals("2026-02-02 01:30", panel.getActivityTable().getValueAt(0, 2));
    assertEquals("7 opens", panel.getActivityTable().getValueAt(0, 3));
    assertEquals("3 users", panel.getActivityTable().getValueAt(0, 4));
    assertEquals("1 group", panel.getActivityTable().getValueAt(0, 5));
    assertEquals("Locked", panel.getActivityTable().getValueAt(0, 6));
    assertEquals("Page 1 / 1", panel.getPageLabel().getText());
    assertTrue(panel.getFooterSummaryLabel().getText().contains("1 of 1"));
  }

  @Test
  void dispatchesDateRangeNameMetricNumericFiltersAndSort() throws Exception {
    AtomicReference<UserActivityStatisticsRequest> lastRequest = new AtomicReference<>();
    UserActivityPanel panel =
        new UserActivityPanel(
            (action, payload) -> {
              lastRequest.set((UserActivityStatisticsRequest) payload);
              return ok("list", new PageResult<>(List.of(), 0, UserActivityPanel.PAGE_SIZE, 0, 0));
            });

    SwingUtilities.invokeAndWait(
        () -> {
          panel.getDateRangePickerBar().setDateRange(RANGE.from(), RANGE.to(), false);
          panel.getNameSearchField().setText("  alice  ");
          panel.getMetricCombo().setSelectedIndex(0); // App Opens
          panel.getOperatorCombo().setSelectedIndex(2); // >
          panel.getThresholdField().setText("5");
          panel.refreshActivity();
        });
    flushEdt();

    UserActivityStatisticsRequest req1 = lastRequest.get();
    assertEquals(RANGE, req1.range());
    assertEquals("alice", req1.nameQuery());
    assertEquals(new NumericFilter(ComparisonOperator.GT, 5), req1.appOpens());
    assertNull(req1.chattedUsers());
    assertNull(req1.chattedGroups());
    assertEquals(new SortSpec("name", SortDirection.ASC), req1.sort());

    SwingUtilities.invokeAndWait(
        () -> {
          panel.getMetricCombo().setSelectedIndex(1); // Chatted Users
          panel.getOperatorCombo().setSelectedIndex(1); // =
          panel.getThresholdField().setText("2");
          panel.refreshActivity();
        });
    flushEdt();

    UserActivityStatisticsRequest req2 = lastRequest.get();
    assertNull(req2.appOpens());
    assertEquals(new NumericFilter(ComparisonOperator.EQ, 2), req2.chattedUsers());
    assertNull(req2.chattedGroups());

    SwingUtilities.invokeAndWait(
        () -> {
          panel.getMetricCombo().setSelectedIndex(2); // Chatted Groups
          panel.getOperatorCombo().setSelectedIndex(3); // <
          panel.getThresholdField().setText("4");
          panel.getSortCombo().setSelectedIndex(2); // Created Date Newest
          panel.refreshActivity();
        });
    flushEdt();

    UserActivityStatisticsRequest req3 = lastRequest.get();
    assertNull(req3.appOpens());
    assertNull(req3.chattedUsers());
    assertEquals(new NumericFilter(ComparisonOperator.LT, 4), req3.chattedGroups());
    assertEquals(new SortSpec("createdAt", SortDirection.DESC), req3.sort());
  }

  @Test
  void rejectsNegativeAndNonNumericThresholdsBeforeSending() throws Exception {
    AtomicInteger calls = new AtomicInteger();
    UserActivityPanel panel =
        new UserActivityPanel(
            (action, payload) -> {
              calls.incrementAndGet();
              return ok("list", new PageResult<>(List.of(), 0, UserActivityPanel.PAGE_SIZE, 0, 0));
            });

    SwingUtilities.invokeAndWait(
        () -> {
          panel.getOperatorCombo().setSelectedIndex(1); // =
        });
    flushEdt();
    calls.set(0);

    SwingUtilities.invokeAndWait(
        () -> {
          panel.getThresholdField().setText("-2");
          panel.refreshActivity();
        });
    flushEdt();
    assertEquals(0, calls.get());
    assertTrue(panel.getStatusLabel().getText().contains("0 or greater"));

    SwingUtilities.invokeAndWait(
        () -> {
          panel.getThresholdField().setText("abc");
          panel.refreshActivity();
        });
    flushEdt();
    assertEquals(0, calls.get());
    assertTrue(panel.getStatusLabel().getText().contains("non-negative integer"));
  }

  @Test
  void paginatesBetweenPages() throws Exception {
    List<Integer> requestedPages = Collections.synchronizedList(new ArrayList<>());
    UserActivityStatistic page0 = statistic(10, "alice", "Alice", AccountStatus.ACTIVE, 5, 2, 1);
    UserActivityStatistic page1 = statistic(11, "bob", "Bob", AccountStatus.ACTIVE, 3, 1, 0);

    UserActivityPanel panel =
        new UserActivityPanel(
            (action, payload) -> {
              UserActivityStatisticsRequest req = (UserActivityStatisticsRequest) payload;
              requestedPages.add(req.page().page());
              UserActivityStatistic row = req.page().page() == 0 ? page0 : page1;
              return ok(
                  "page",
                  new PageResult<>(
                      List.of(row), req.page().page(), UserActivityPanel.PAGE_SIZE, 25, 2));
            });

    panel.refreshActivity();
    flushEdt();

    assertEquals("Page 1 / 2", panel.getPageLabel().getText());
    assertFalse(panel.getPrevPageButton().isEnabled());
    assertTrue(panel.getNextPageButton().isEnabled());
    assertEquals("@alice", panel.getActivityTable().getValueAt(0, 0));

    SwingUtilities.invokeAndWait(() -> panel.getNextPageButton().doClick());
    flushEdt();

    assertEquals("Page 2 / 2", panel.getPageLabel().getText());
    assertTrue(panel.getPrevPageButton().isEnabled());
    assertFalse(panel.getNextPageButton().isEnabled());
    assertEquals("@bob", panel.getActivityTable().getValueAt(0, 0));

    SwingUtilities.invokeAndWait(() -> panel.getPrevPageButton().doClick());
    flushEdt();

    assertEquals(List.of(0, 1, 0), requestedPages);
  }

  @Test
  void displaysServerRejectionCleanly() throws Exception {
    UserActivityPanel panel =
        new UserActivityPanel(
            (action, payload) ->
                CompletableFuture.completedFuture(
                    new ResponseEnvelope(
                        "err", false, null, ErrorCode.UNAUTHORIZED, "Admin privileges required")));

    panel.refreshActivity();
    flushEdt();

    assertEquals(0, panel.getActivityTable().getRowCount());
    assertEquals("Page 0 / 0", panel.getPageLabel().getText());
    assertEquals("Admin privileges required", panel.getStatusLabel().getText());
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

  private static UserActivityStatistic statistic(
      long userId,
      String username,
      String fullName,
      AccountStatus status,
      long opens,
      long users,
      long groups) {
    UserSummary summary =
        new UserSummary(userId, username, fullName, status, PresenceStatus.ONLINE);
    return new UserActivityStatistic(summary, UTC_CREATED, RANGE, opens, users, groups);
  }
}
