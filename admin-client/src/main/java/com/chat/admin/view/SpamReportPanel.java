package com.chat.admin.view;

import com.chat.admin.controller.AdminAuthController;
import com.chat.admin.network.SocketClient;
import com.chat.common.dto.ResponseEnvelope;
import com.chat.common.dto.admin.AccountStatusUpdate;
import com.chat.common.dto.admin.SpamReportFilter;
import com.chat.common.dto.admin.SpamReportInfo;
import com.chat.common.dto.common.DateRange;
import com.chat.common.dto.common.PageRequest;
import com.chat.common.dto.common.PageResult;
import com.chat.common.dto.common.SortSpec;
import com.chat.common.dto.user.UserSummary;
import com.chat.common.enums.AccountStatus;
import com.chat.common.enums.ActionType;
import com.chat.common.enums.SortDirection;
import com.chat.common.enums.SpamReportStatus;
import com.chat.common.ui.ChatTheme;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.BiFunction;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableModel;

/** Displays spam reports read from the server through the admin socket connection. */
public final class SpamReportPanel extends JPanel {
  private static final String[] COLUMNS = {
    "REPORT ID",
    "REPORTING USER",
    "REPORTED USER",
    "REASON",
    "REPORT TIMESTAMP",
    "STATUS"
  };
  private static final int PAGE_SIZE = 100;

  private final BiFunction<ActionType, Object, CompletableFuture<ResponseEnvelope>> requestSender;
  private final ObjectMapper mapper =
      JsonMapper.builder()
          .addModule(new JavaTimeModule())
          .disable(DeserializationFeature.ADJUST_DATES_TO_CONTEXT_TIME_ZONE)
          .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
          .build();
  private final AtomicLong requestSequence = new AtomicLong();
  private final JTextField usernameFilterField =
      ChatTheme.createSearchField("Filter by reported username...", 20);
  private final DateRangePickerBar dateRangePickerBar =
      new DateRangePickerBar(
          LocalDate.of(2025, 1, 1), LocalDate.now(), (start, end) -> applyFiltersAndRefresh());
  private final JComboBox<String> sortCombo =
      ChatTheme.createComboBox(
          new String[] {
            "Sort: Time (Newest First)",
            "Sort: Time (Oldest First)",
            "Sort: Reported Username (A-Z)",
            "Sort: Reported Username (Z-A)"
          });
  private final DefaultTableModel tableModel =
      new DefaultTableModel(COLUMNS, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
          return false;
        }
      };
  private final JTable reportTable = new JTable(tableModel);
  private final JLabel totalReportsValueLabel = new JLabel("0 reports");
  private final JLabel pendingReportsValueLabel = new JLabel("0 pending");
  private final JLabel pageReportsValueLabel = new JLabel("0 reports");
  private final JLabel selectedIncidentLabel = new JLabel("SELECTED REPORT: None");
  private final JLabel statusLabel = new JLabel(" ");
  private final JButton lockOffenderButton = ChatTheme.createDangerButton("Lock Offending Account");
  private final List<SpamReportInfo> displayedReports = new ArrayList<>();
  private final Timer filterTimer = new Timer(300, event -> applyFiltersAndRefresh());
  private final Timer autoRefreshTimer = new Timer(5000, event -> applyFiltersAndRefresh());

  public SpamReportPanel() {
    this(AdminAuthController.getSharedSocketClient());
  }

  public SpamReportPanel(SocketClient socketClient) {
    this(socketClient == null ? null : socketClient::sendAsync);
  }

  SpamReportPanel(
      BiFunction<ActionType, Object, CompletableFuture<ResponseEnvelope>> requestSender) {
    this.requestSender = requestSender;
    setLayout(new BorderLayout(0, 14));
    setBackground(ChatTheme.CANVAS_BG);

    JPanel topSection = new JPanel(new BorderLayout(0, 12));
    topSection.setOpaque(false);
    topSection.add(buildKpiSummaryRow(), BorderLayout.NORTH);
    topSection.add(buildFilterToolbar(), BorderLayout.SOUTH);

    add(topSection, BorderLayout.NORTH);
    add(buildReportsTableCard(), BorderLayout.CENTER);
    add(buildBottomBar(), BorderLayout.SOUTH);

    wireEvents();
  }

  public void refreshReports() {
    filterTimer.stop();
    applyFiltersAndRefresh();
  }

  public void setActive(boolean active) {
    if (active) {
      refreshReports();
      autoRefreshTimer.start();
    } else {
      autoRefreshTimer.stop();
      filterTimer.stop();
    }
  }

  JTable getReportTable() {
    return reportTable;
  }

  JLabel getStatusLabel() {
    return statusLabel;
  }

  JButton getLockOffenderButton() {
    return lockOffenderButton;
  }

  private JPanel buildKpiSummaryRow() {
    JPanel row = new JPanel(new GridLayout(1, 3, 14, 0));
    row.setOpaque(false);
    row.add(
        AdminUIComponents.createKpiCard(
            "Total Spam Reports",
            totalReportsValueLabel,
            "Matching server records",
            ChatTheme.PRIMARY));
    row.add(
        AdminUIComponents.createKpiCard(
            "Pending Review",
            pendingReportsValueLabel,
            "Awaiting administrator action",
            new Color(0xF59E0B)));
    row.add(
        AdminUIComponents.createKpiCard(
            "Current Page",
            pageReportsValueLabel,
            "Reports displayed below",
            ChatTheme.DANGER));
    return row;
  }

  private JPanel buildFilterToolbar() {
    JPanel card = ChatTheme.createCardPanel(new BorderLayout(0, 10));
    JPanel dateRow = new JPanel(new BorderLayout(10, 4));
    dateRow.setOpaque(false);
    dateRow.add(dateRangePickerBar, BorderLayout.CENTER);

    JPanel bottomRow = new JPanel(new BorderLayout(10, 4));
    bottomRow.setOpaque(false);
    JPanel leftFilters = new JPanel(AdminUIComponents.createWrapFlowLayout(FlowLayout.LEFT, 8, 2));
    leftFilters.setOpaque(false);
    JLabel userLabel = new JLabel("Reported username:");
    userLabel.setFont(ChatTheme.FONT_BODY_BOLD);
    userLabel.setForeground(ChatTheme.TEXT_SECONDARY);
    leftFilters.add(userLabel);
    leftFilters.add(usernameFilterField);

    JPanel rightControls = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 2));
    rightControls.setOpaque(false);
    JButton refreshButton = ChatTheme.createSecondaryButton("Refresh");
    refreshButton.addActionListener(event -> refreshReports());
    JButton resetButton = ChatTheme.createSecondaryButton("Reset All");
    resetButton.addActionListener(
        event -> {
          usernameFilterField.setText("");
          dateRangePickerBar.setDateRange(LocalDate.of(2025, 1, 1), LocalDate.now(), false);
          sortCombo.setSelectedIndex(0);
          filterTimer.stop();
          applyFiltersAndRefresh();
        });
    rightControls.add(sortCombo);
    rightControls.add(resetButton);
    rightControls.add(refreshButton);

    bottomRow.add(leftFilters, BorderLayout.CENTER);
    bottomRow.add(rightControls, BorderLayout.EAST);
    card.add(dateRow, BorderLayout.NORTH);
    card.add(bottomRow, BorderLayout.SOUTH);
    return card;
  }

  private JPanel buildReportsTableCard() {
    JPanel card = new JPanel(new BorderLayout());
    card.setBackground(ChatTheme.SURFACE_WHITE);
    AdminUIComponents.styleTable(reportTable);
    reportTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
    int[] widths = {90, 125, 125, 310, 150, 135};
    for (int column = 0; column < widths.length; column++) {
      reportTable.getColumnModel().getColumn(column).setPreferredWidth(widths[column]);
    }
    reportTable
        .getColumnModel()
        .getColumn(5)
        .setCellRenderer(AdminUIComponents.createStatusBadgeRenderer());
    reportTable.setAutoResizeMode(JTable.AUTO_RESIZE_ALL_COLUMNS);
    card.add(AdminUIComponents.wrapTableInScrollPane(reportTable), BorderLayout.CENTER);
    return card;
  }

  private JPanel buildBottomBar() {
    JPanel bar = new JPanel(new BorderLayout(12, 6));
    bar.setBackground(ChatTheme.SIDEBAR_BG);
    bar.setBorder(BorderFactory.createEmptyBorder(10, 16, 10, 16));
    selectedIncidentLabel.setFont(ChatTheme.FONT_BODY_BOLD);
    selectedIncidentLabel.setForeground(Color.WHITE);
    statusLabel.setFont(ChatTheme.FONT_SMALL);
    statusLabel.setForeground(Color.WHITE);
    lockOffenderButton.setEnabled(false);
    lockOffenderButton.addActionListener(event -> handleLockOffendingAccount());
    JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 2));
    actions.setOpaque(false);
    actions.add(statusLabel);
    actions.add(lockOffenderButton);
    bar.add(selectedIncidentLabel, BorderLayout.CENTER);
    bar.add(actions, BorderLayout.EAST);
    return bar;
  }

  private void wireEvents() {
    DocumentListener documentListener =
        new DocumentListener() {
          @Override
          public void insertUpdate(DocumentEvent event) {
            scheduleRefresh();
          }

          @Override
          public void removeUpdate(DocumentEvent event) {
            scheduleRefresh();
          }

          @Override
          public void changedUpdate(DocumentEvent event) {
            scheduleRefresh();
          }
        };
    usernameFilterField.getDocument().addDocumentListener(documentListener);
    sortCombo.addActionListener(event -> applyFiltersAndRefresh());
    reportTable
        .getSelectionModel()
        .addListSelectionListener(
            event -> {
              if (!event.getValueIsAdjusting()) {
                updateSelectedReportBanner();
              }
            });
  }

  private void scheduleRefresh() {
    filterTimer.restart();
  }

  private void applyFiltersAndRefresh() {
    if (requestSender == null) {
      clearReports("Admin socket client is not available.");
      return;
    }
    LocalDate fromDate = dateRangePickerBar.getStartDate();
    LocalDate toDate = dateRangePickerBar.getEndDate();
    if (fromDate != null && toDate != null && fromDate.isAfter(toDate)) {
      LocalDate swap = fromDate;
      fromDate = toDate;
      toDate = swap;
    }
    DateRange dateRange =
        fromDate == null || toDate == null ? null : new DateRange(fromDate, toDate);
    String username = usernameFilterField.getText().trim();
    SortSpec sort = selectedSort();
    SpamReportFilter filter =
        new SpamReportFilter(
            dateRange, username.isBlank() ? null : username, null, sort, new PageRequest(0, PAGE_SIZE));
    SpamReportFilter pendingFilter =
        new SpamReportFilter(
            dateRange,
            username.isBlank() ? null : username,
            SpamReportStatus.PENDING,
            sort,
            new PageRequest(0, 1));
    long sequence = requestSequence.incrementAndGet();
    statusLabel.setText("Loading reports...");
    try {
      CompletableFuture<ResponseEnvelope> reports =
          requestSender.apply(ActionType.ADMIN_LIST_SPAM_REPORTS, filter);
      CompletableFuture<ResponseEnvelope> pending =
          requestSender.apply(ActionType.ADMIN_LIST_SPAM_REPORTS, pendingFilter);
      CompletableFuture.allOf(reports, pending)
          .whenComplete(
              (ignored, error) ->
                  SwingUtilities.invokeLater(
                      () -> handleResponses(sequence, reports, pending, error)));
    } catch (RuntimeException error) {
      clearReports("Unable to request reports: " + error.getMessage());
    }
  }

  private void handleResponses(
      long sequence,
      CompletableFuture<ResponseEnvelope> reports,
      CompletableFuture<ResponseEnvelope> pending,
      Throwable error) {
    if (sequence != requestSequence.get()) {
      return;
    }
    if (error != null) {
      clearReports("Unable to load reports: " + errorMessage(error));
      return;
    }
    try {
      ResponseEnvelope reportResponse = reports.join();
      ResponseEnvelope pendingResponse = pending.join();
      if (!isSuccessful(reportResponse) || !isSuccessful(pendingResponse)) {
        ResponseEnvelope failure = !isSuccessful(reportResponse) ? reportResponse : pendingResponse;
        clearReports(
            failure == null || failure.message() == null
                ? "The server rejected the report-list request."
                : failure.message());
        return;
      }
      PageResult<SpamReportInfo> reportPage =
          decodePage(reportResponse, SpamReportInfo.class);
      PageResult<SpamReportInfo> pendingPage =
          decodePage(pendingResponse, SpamReportInfo.class);
      displayReports(reportPage);
      totalReportsValueLabel.setText(reportPage.totalItems() + " reports");
      pendingReportsValueLabel.setText(pendingPage.totalItems() + " pending");
      pageReportsValueLabel.setText(reportPage.items().size() + " reports");
      statusLabel.setText("Showing " + reportPage.items().size() + " of " + reportPage.totalItems());
    } catch (RuntimeException | JsonProcessingException exception) {
      clearReports("Unable to read server report data: " + exception.getMessage());
    }
  }

  private boolean isSuccessful(ResponseEnvelope response) {
    return response != null && response.success() && response.data() != null;
  }

  private PageResult<SpamReportInfo> decodePage(
      ResponseEnvelope response, Class<SpamReportInfo> itemType) throws JsonProcessingException {
    return mapper.treeToValue(
        response.data(),
        mapper.getTypeFactory().constructParametricType(PageResult.class, itemType));
  }

  private void displayReports(PageResult<SpamReportInfo> page) {
    tableModel.setRowCount(0);
    displayedReports.clear();
    displayedReports.addAll(page.items());
    for (SpamReportInfo report : page.items()) {
      tableModel.addRow(
          new Object[] {
            "#" + report.spamReportId(),
            report.reporter() == null ? "[deleted]" : "@" + report.reporter().username(),
            report.reportedUser() == null ? "[deleted]" : "@" + report.reportedUser().username(),
            report.reason(),
            report.createdAt().format(ChatTheme.FULL_DATETIME_FMT),
            isLocked(report.reportedUser())
                ? "Account Locked"
                : report.status().name().replace('_', ' ')
          });
    }
    if (tableModel.getRowCount() > 0) {
      reportTable.setRowSelectionInterval(0, 0);
    } else {
      updateSelectedReportBanner();
    }
  }

  private SortSpec selectedSort() {
    int sortIndex = sortCombo.getSelectedIndex();
    return switch (sortIndex) {
      case 1 -> new SortSpec("createdAt", SortDirection.ASC);
      case 2 -> new SortSpec("username", SortDirection.ASC);
      case 3 -> new SortSpec("username", SortDirection.DESC);
      default -> new SortSpec("createdAt", SortDirection.DESC);
    };
  }

  private void updateSelectedReportBanner() {
    int row = reportTable.getSelectedRow();
    selectedIncidentLabel.setText(
        row < 0
            ? "SELECTED REPORT: None"
            : "SELECTED REPORT: "
                + tableModel.getValueAt(row, 0)
                + "  •  Reported user: "
                + tableModel.getValueAt(row, 2));
    UserSummary offender = selectedReportedUser();
    if (offender == null) {
      lockOffenderButton.setEnabled(false);
      lockOffenderButton.setText("Lock Offending Account");
      return;
    }
    boolean alreadyLocked = isLocked(offender);
    lockOffenderButton.setEnabled(!alreadyLocked);
    lockOffenderButton.setText(
        alreadyLocked
            ? "Account Already Locked"
            : "Lock Offending Account (@" + offender.username() + ")");
  }

  private UserSummary selectedReportedUser() {
    int row = reportTable.getSelectedRow();
    if (row < 0 || row >= displayedReports.size()) {
      return null;
    }
    return displayedReports.get(row).reportedUser();
  }

  private static boolean isLocked(UserSummary user) {
    return user != null && user.accountStatus() == AccountStatus.LOCKED;
  }

  private void handleLockOffendingAccount() {
    UserSummary offender = selectedReportedUser();
    if (offender == null || isLocked(offender)) {
      return;
    }
    int confirm =
        JOptionPane.showConfirmDialog(
            this,
            "Are you sure you want to lock the reported account @"
                + offender.username()
                + " for spam violations?",
            "Confirm Account Lock",
            JOptionPane.YES_NO_OPTION,
            JOptionPane.WARNING_MESSAGE);
    if (confirm == JOptionPane.YES_OPTION) {
      lockSelectedReportedUser();
    }
  }

  /** Sends ADMIN_SET_ACCOUNT_STATUS (LOCKED) for the reported user of the selected report. */
  void lockSelectedReportedUser() {
    UserSummary offender = selectedReportedUser();
    if (offender == null || isLocked(offender)) {
      return;
    }
    if (requestSender == null) {
      statusLabel.setText("Admin socket client is not available.");
      return;
    }
    lockOffenderButton.setEnabled(false);
    statusLabel.setText("Locking @" + offender.username() + "...");
    try {
      requestSender
          .apply(
              ActionType.ADMIN_SET_ACCOUNT_STATUS,
              new AccountStatusUpdate(offender.userId(), AccountStatus.LOCKED))
          .whenComplete(
              (response, error) ->
                  SwingUtilities.invokeLater(
                      () -> {
                        if (error != null) {
                          statusLabel.setText("Unable to lock account: " + errorMessage(error));
                          updateSelectedReportBanner();
                        } else if (response == null || !response.success()) {
                          statusLabel.setText(
                              response == null || response.message() == null
                                  ? "The server rejected the account lock."
                                  : response.message());
                          updateSelectedReportBanner();
                        } else {
                          statusLabel.setText(
                              "Account @" + offender.username() + " has been locked.");
                          refreshReports();
                        }
                      }));
    } catch (RuntimeException error) {
      statusLabel.setText("Unable to lock account: " + error.getMessage());
      updateSelectedReportBanner();
    }
  }

  private void clearReports(String message) {
    tableModel.setRowCount(0);
    displayedReports.clear();
    totalReportsValueLabel.setText("0 reports");
    pendingReportsValueLabel.setText("0 pending");
    pageReportsValueLabel.setText("0 reports");
    updateSelectedReportBanner();
    statusLabel.setText(message);
  }

  private static String errorMessage(Throwable error) {
    Throwable cause = error;
    while (cause instanceof CompletionException && cause.getCause() != null) {
      cause = cause.getCause();
    }
    return cause.getMessage() == null ? cause.toString() : cause.getMessage();
  }
}
