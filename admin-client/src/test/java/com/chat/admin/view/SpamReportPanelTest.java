package com.chat.admin.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.chat.common.dto.ResponseEnvelope;
import com.chat.common.dto.admin.SpamReportFilter;
import com.chat.common.dto.admin.SpamReportInfo;
import com.chat.common.dto.common.PageResult;
import com.chat.common.dto.user.UserSummary;
import com.chat.common.enums.AccountStatus;
import com.chat.common.enums.ActionType;
import com.chat.common.enums.PresenceStatus;
import com.chat.common.enums.SpamReportStatus;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.Test;

class SpamReportPanelTest {
  @Test
  void loadsReportsFromAdminListAction() throws Exception {
    ObjectMapper mapper = JsonMapper.builder().addModule(new JavaTimeModule()).build();
    AtomicInteger requestCount = new AtomicInteger();
    SpamReportInfo info = report();
    SpamReportPanel panel =
        new SpamReportPanel(
            (action, payload) -> {
              assertEquals(ActionType.ADMIN_LIST_SPAM_REPORTS, action);
              assertTrue(payload instanceof SpamReportFilter);
              SpamReportFilter filter = (SpamReportFilter) payload;
              requestCount.incrementAndGet();
              boolean pendingQuery = filter.status() == SpamReportStatus.PENDING;
              PageResult<SpamReportInfo> page =
                  new PageResult<>(List.of(info), 0, pendingQuery ? 1 : 100, 1, 1);
              return CompletableFuture.completedFuture(
                  new ResponseEnvelope(
                      "admin-report-list",
                      true,
                      mapper.valueToTree(page),
                      null,
                      null));
            });
    panel.refreshReports();

    SwingUtilities.invokeAndWait(() -> {});

    assertEquals(2, requestCount.get());
    assertEquals(1, panel.getReportTable().getRowCount());
    assertEquals("#17", panel.getReportTable().getValueAt(0, 0));
    assertTrue(panel.getStatusLabel().getText().contains("Showing 1 of 1"));
  }

  private SpamReportInfo report() {
    UserSummary reporter =
        new UserSummary(7, "reporter.user", "Reporter User", AccountStatus.ACTIVE, PresenceStatus.ONLINE);
    UserSummary reported =
        new UserSummary(42, "reported.user", "Reported User", AccountStatus.ACTIVE, PresenceStatus.OFFLINE);
    return new SpamReportInfo(
        17,
        reporter,
        reported,
        null,
        "Repeated unsolicited messages",
        SpamReportStatus.PENDING,
        null,
        null,
        OffsetDateTime.now(),
        null);
  }
}
