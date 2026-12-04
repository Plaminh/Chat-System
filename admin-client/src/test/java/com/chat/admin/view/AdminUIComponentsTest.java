package com.chat.admin.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import com.chat.common.enums.AccountStatus;
import com.chat.common.enums.Gender;
import com.chat.common.ui.ChatTheme;
import java.awt.Component;
import java.time.LocalDate;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.table.DefaultTableCellRenderer;
import org.junit.jupiter.api.Test;

class AdminUIComponentsTest {
  @Test
  void dateFieldsUseTheSharedIsoDateFormat() {
    JTextField from = AdminUIComponents.createDateField("2025/05/01");
    JTextField to = AdminUIComponents.createDateField("2025-05-31");

    assertEquals("2025-05-01", from.getText());
    LocalDate[] range = AdminUIComponents.parseAndValidateDateRange(null, from, to, false);

    assertNotNull(range);
    assertEquals(LocalDate.of(2025, 5, 1), range[0]);
    assertEquals(LocalDate.of(2025, 5, 31), range[1]);
  }

  @Test
  void tableScrollPanesPreserveColumnWidthsForHorizontalScrolling() {
    JTable table = new JTable(1, 2);

    JScrollPane scrollPane = AdminUIComponents.wrapTableInScrollPane(table);

    assertEquals(JTable.AUTO_RESIZE_OFF, table.getAutoResizeMode());
    assertSame(table, scrollPane.getViewport().getView());
  }

  @Test
  void statusBadgeRendererStylesDeletedInGrayDistinctFromLockedAndActive() {
    JTable table = new JTable(3, 1);
    DefaultTableCellRenderer renderer = AdminUIComponents.createStatusBadgeRenderer();

    Component deletedCell =
        renderer.getTableCellRendererComponent(table, "Deleted", false, false, 0, 0);
    assertEquals(AdminUIComponents.DELETED_BADGE_TEXT, deletedCell.getForeground());

    Component lockedCell =
        renderer.getTableCellRendererComponent(table, "Locked", false, false, 1, 0);
    assertEquals(ChatTheme.DANGER_TEXT, lockedCell.getForeground());

    Component activeCell =
        renderer.getTableCellRendererComponent(table, "Active", false, false, 2, 0);
    assertEquals(ChatTheme.SUCCESS_TEXT, activeCell.getForeground());
  }

  @Test
  void formattersStandardizeGenderAccountStatusAndHalfUpAverages() {
    assertEquals("Male", AdminUIComponents.formatGender(Gender.MALE));
    assertEquals("Female", AdminUIComponents.formatGender(Gender.FEMALE));
    assertEquals("Other", AdminUIComponents.formatGender(Gender.OTHER));
    assertEquals("Other", AdminUIComponents.formatGender(null));

    assertEquals("Active", AdminUIComponents.formatAccountStatus(AccountStatus.ACTIVE));
    assertEquals("Locked", AdminUIComponents.formatAccountStatus(AccountStatus.LOCKED));
    assertEquals("Deleted", AdminUIComponents.formatAccountStatus(AccountStatus.DELETED));

    assertEquals("0.08", AdminUIComponents.formatAverageHalfUp(1, 12));
    assertEquals("0.17", AdminUIComponents.formatAverageHalfUp(2, 12));
    assertEquals("0.01", AdminUIComponents.formatAverageHalfUp(1, 200));
    assertEquals("0.00", AdminUIComponents.formatAverageHalfUp(0, 12));
    assertEquals("0.00", AdminUIComponents.formatAverageHalfUp(5, 0));
  }
}
