package com.chat.user.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.chat.common.dto.admin.SpamReportInfo;
import com.chat.common.dto.user.UserSummary;
import com.chat.common.enums.AccountStatus;
import com.chat.common.enums.PresenceStatus;
import com.chat.common.enums.SpamReportStatus;
import java.time.OffsetDateTime;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicLong;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.Test;

class SpamReportDialogTest {
  @Test
  void reportRequiresAReason() {
    SpamReportDialog blankReason =
        new SpamReportDialog(42, "reported.user", "Reported User", (id, reason) -> {
          throw new AssertionError("Blank reasons must not be sent");
        });
    blankReason.getReasonField().setText("   ");
    blankReason.submitReport();
    assertFalse(blankReason.isReportSubmitted());
    assertTrue(blankReason.getFeedbackLabel().getText().contains("reason"));
  }

  @Test
  void submitsReportToServerAndDisplaysItsIdentifier() throws Exception {
    AtomicLong submittedUserId = new AtomicLong();
    SpamReportDialog dialog =
        new SpamReportDialog(
            42,
            "reported.user",
            "Reported User",
            (userId, reason) -> {
              submittedUserId.set(userId);
              assertEquals("Repeated unsolicited messages", reason);
              return CompletableFuture.completedFuture(reportInfo());
            });
    dialog.getReasonField().setText("  Repeated unsolicited messages  ");

    dialog.submitReport();
    flushSwingEvents();

    assertEquals(42, submittedUserId.get());
    assertTrue(dialog.isReportSubmitted());
    assertTrue(dialog.getFeedbackLabel().getText().contains("#17"));
  }

  @Test
  void showsServerRejectionAndAllowsRetry() throws Exception {
    SpamReportDialog dialog =
        new SpamReportDialog(
            42,
            "reported.user",
            "Reported User",
            (userId, reason) ->
                CompletableFuture.failedFuture(
                    new IllegalStateException("A report requires a prior received message")));
    dialog.getReasonField().setText("Unsolicited messages");

    dialog.submitReport();
    flushSwingEvents();

    assertFalse(dialog.isReportSubmitted());
    assertTrue(dialog.getFeedbackLabel().getText().contains("prior received message"));
  }

  private SpamReportInfo reportInfo() {
    UserSummary user =
        new UserSummary(42, "reported.user", "Reported User", AccountStatus.ACTIVE, PresenceStatus.OFFLINE);
    return new SpamReportInfo(
        17,
        new UserSummary(7, "reporter.user", "Reporter User", AccountStatus.ACTIVE, PresenceStatus.ONLINE),
        user,
        null,
        "Repeated unsolicited messages",
        SpamReportStatus.PENDING,
        null,
        null,
        OffsetDateTime.now(),
        null);
  }

  private void flushSwingEvents() throws Exception {
    SwingUtilities.invokeAndWait(() -> {});
  }
}
