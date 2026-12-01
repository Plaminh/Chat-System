package com.chat.admin.view;

import com.chat.admin.controller.AdminAuthController;
import com.chat.admin.network.SocketClient;
import com.chat.common.dto.ResponseEnvelope;
import com.chat.common.dto.admin.AccountStatusUpdate;
import com.chat.common.dto.admin.SpamReportFilter;
import com.chat.common.dto.admin.SpamReportInfo;
import com.chat.common.dto.admin.SpamReportUpdate;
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
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.BiFunction;
import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableModel;

/**
 * Spam Reports Moderation Panel (Issue #13 [A4] / Requirement 1.2.4).
 *
 * <p>Displays live spam reports from PostgreSQL through {@link SocketClient}, supporting date-range
 * filtering (Vietnam timezone), reported username filtering, review status filtering, sorting by
 * creation timestamp or reported username, report review updates, and locking the reported user's
 * account directly.
 */
public final class SpamReportPanel extends JPanel {
  private static final String[] COLUMNS = {
    "REPORT ID",
    "REPORTING USER",
    "REPORTED USER",
    "ACCOUNT STATUS",
    "REASON",
    "REPORT TIMESTAMP",
    "REVIEW STATUS"
  };

  /** Report timestamps are displayed in Vietnam time, matching server-side date filters. */
  static final ZoneId DISPLAY_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

  static final int PAGE_SIZE = 20;

  private final BiFunction<ActionType, Object, CompletableFuture<ResponseEnvelope>> requestSender;
  private final ObjectMapper mapper =
      JsonMapper.builder()
          .addModule(new JavaTimeModule())
          .disable(DeserializationFeature.ADJUST_DATES_TO_CONTEXT_TIME_ZONE)
          .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
          .build();
  private final AtomicLong requestSequence = new AtomicLong();
  private final List<SpamReportInfo> displayedReports = new ArrayList<>();

  private int currentPage;
  private int totalPages;
  private boolean dialogOpen;
  private boolean actionInFlight;

  private final JTextField usernameFilterField =
      ChatTheme.createSearchField("Filter by reported username...", 18);
  private final DateRangePickerBar dateRangePickerBar =
      new DateRangePickerBar(
          LocalDate.of(2025, 1, 1), LocalDate.now(), (start, end) -> reloadFromFirstPage());
  private final JComboBox<String> statusFilterCombo =
      ChatTheme.createComboBox(
          new String[] {"All Statuses", "Pending", "Reviewing", "Resolved", "Dismissed"});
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
  private final JLabel pageLabel = new JLabel("Page 0 / 0");
  private final JButton prevPageButton = ChatTheme.createSecondaryButton("< Prev");
  private final JButton nextPageButton = ChatTheme.createSecondaryButton("Next >");
  private final JButton reviewReportButton = ChatTheme.createPrimaryButton("Review / Details");
  private final JButton lockAccountButton = ChatTheme.createDangerButton("Lock Reported Account");
  private final Timer filterTimer = new Timer(300, event -> reloadFromFirstPage());
  private final Timer autoRefreshTimer =
      new Timer(
          5000,
          event -> {
            if (!dialogOpen && !actionInFlight) {
              applyFiltersAndRefresh();
            }
          });

  public SpamReportPanel() {
    this(AdminAuthController.getSharedSocketClient());
  }

  public SpamReportPanel(SocketClient socketClient) {
    this(socketClient == null ? null : socketClient::sendAsync);
  }

  SpamReportPanel(
      BiFunction<ActionType, Object, CompletableFuture<ResponseEnvelope>> requestSender) {
    this.requestSender = requestSender;
    filterTimer.setRepeats(false);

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
    updatePaginationControls();
    updateSelectionControls();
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

  JLabel getPageLabel() {
    return pageLabel;
  }

  JLabel getSelectedIncidentLabel() {
    return selectedIncidentLabel;
  }

  JButton getPrevPageButton() {
    return prevPageButton;
  }

  JButton getNextPageButton() {
    return nextPageButton;
  }

  JButton getReviewReportButton() {
    return reviewReportButton;
  }

  JButton getLockAccountButton() {
    return lockAccountButton;
  }

  JComboBox<String> getStatusFilterCombo() {
    return statusFilterCombo;
  }

  JComboBox<String> getSortCombo() {
    return sortCombo;
  }

  JTextField getUsernameFilterField() {
    return usernameFilterField;
  }

  DateRangePickerBar getDateRangePickerBar() {
    return dateRangePickerBar;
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
            "Current Page", pageReportsValueLabel, "Reports displayed below", ChatTheme.DANGER));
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
    leftFilters.add(statusFilterCombo);

    JPanel rightControls = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 2));
    rightControls.setOpaque(false);
    JButton refreshButton = ChatTheme.createSecondaryButton("Refresh");
    refreshButton.addActionListener(event -> refreshReports());
    JButton resetButton = ChatTheme.createSecondaryButton("Reset All");
    resetButton.addActionListener(
        event -> {
          usernameFilterField.setText("");
          statusFilterCombo.setSelectedIndex(0);
          dateRangePickerBar.setDateRange(LocalDate.of(2025, 1, 1), LocalDate.now(), false);
          sortCombo.setSelectedIndex(0);
          reloadFromFirstPage();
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
    int[] widths = {80, 120, 120, 115, 285, 145, 115};
    for (int column = 0; column < widths.length; column++) {
      reportTable.getColumnModel().getColumn(column).setPreferredWidth(widths[column]);
    }
    reportTable
        .getColumnModel()
        .getColumn(3)
        .setCellRenderer(AdminUIComponents.createStatusBadgeRenderer());
    reportTable
        .getColumnModel()
        .getColumn(6)
        .setCellRenderer(AdminUIComponents.createStatusBadgeRenderer());

    card.add(AdminUIComponents.wrapTableInScrollPane(reportTable), BorderLayout.CENTER);
    reportTable.setAutoResizeMode(JTable.AUTO_RESIZE_ALL_COLUMNS);
    card.add(buildPaginationFooter(), BorderLayout.SOUTH);
    return card;
  }

  private JPanel buildPaginationFooter() {
    JPanel footer = new JPanel(new BorderLayout(12, 0));
    footer.setBackground(ChatTheme.SURFACE_WHITE);
    footer.setBorder(
        BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(0, 1, 1, 1, ChatTheme.BORDER),
            BorderFactory.createEmptyBorder(8, 14, 8, 14)));

    statusLabel.setFont(ChatTheme.FONT_SMALL);
    statusLabel.setForeground(ChatTheme.TEXT_SECONDARY);

    JPanel pageControls = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
    pageControls.setOpaque(false);
    pageLabel.setFont(ChatTheme.FONT_BODY_BOLD);
    pageLabel.setForeground(ChatTheme.TEXT_SECONDARY);
    pageControls.add(prevPageButton);
    pageControls.add(pageLabel);
    pageControls.add(nextPageButton);

    footer.add(statusLabel, BorderLayout.CENTER);
    footer.add(pageControls, BorderLayout.EAST);
    return footer;
  }

  private JPanel buildBottomBar() {
    JPanel bar = new JPanel(new BorderLayout(12, 6));
    bar.setBackground(ChatTheme.SIDEBAR_BG);
    bar.setBorder(BorderFactory.createEmptyBorder(10, 16, 10, 16));

    selectedIncidentLabel.setFont(ChatTheme.FONT_BODY_BOLD);
    selectedIncidentLabel.setForeground(Color.WHITE);

    JPanel actionButtons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
    actionButtons.setOpaque(false);
    actionButtons.add(reviewReportButton);
    actionButtons.add(lockAccountButton);

    bar.add(selectedIncidentLabel, BorderLayout.CENTER);
    bar.add(actionButtons, BorderLayout.EAST);
    return bar;
  }

  private void wireEvents() {
    DocumentListener documentListener =
        new DocumentListener() {
          @Override
          public void insertUpdate(DocumentEvent event) {
            scheduleFilterReload();
          }

          @Override
          public void removeUpdate(DocumentEvent event) {
            scheduleFilterReload();
          }

          @Override
          public void changedUpdate(DocumentEvent event) {
            scheduleFilterReload();
          }
        };
    usernameFilterField.getDocument().addDocumentListener(documentListener);
    statusFilterCombo.addActionListener(event -> reloadFromFirstPage());
    sortCombo.addActionListener(event -> reloadFromFirstPage());

    prevPageButton.addActionListener(
        event -> {
          if (currentPage > 0) {
            currentPage--;
            applyFiltersAndRefresh();
          }
        });
    nextPageButton.addActionListener(
        event -> {
          if (currentPage + 1 < totalPages) {
            currentPage++;
            applyFiltersAndRefresh();
          }
        });

    reportTable
        .getSelectionModel()
        .addListSelectionListener(
            event -> {
              if (!event.getValueIsAdjusting()) {
                updateSelectionControls();
              }
            });
    reportTable.addMouseListener(
        new MouseAdapter() {
          @Override
          public void mouseClicked(MouseEvent event) {
            if (event.getClickCount() == 2 && reportTable.getSelectedRow() >= 0) {
              openReviewDialog();
            }
          }
        });

    reviewReportButton.addActionListener(event -> openReviewDialog());
    lockAccountButton.addActionListener(event -> confirmAndLockReportedAccount());
  }

  private void scheduleFilterReload() {
    filterTimer.restart();
  }

  private void reloadFromFirstPage() {
    filterTimer.stop();
    currentPage = 0;
    applyFiltersAndRefresh();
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
    String normalizedUsername = username.isBlank() ? null : username;
    SpamReportStatus selectedStatus = selectedStatusFilter();
    SortSpec sort = selectedSort();

    SpamReportFilter filter =
        new SpamReportFilter(
            dateRange,
            normalizedUsername,
            selectedStatus,
            sort,
            new PageRequest(currentPage, PAGE_SIZE));
    SpamReportFilter pendingFilter =
        new SpamReportFilter(
            dateRange, normalizedUsername, SpamReportStatus.PENDING, sort, new PageRequest(0, 1));

    long sequence = requestSequence.incrementAndGet();
    setStatusMessage("Loading reports...", false);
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
      PageResult<SpamReportInfo> reportPage = decodePage(reportResponse, SpamReportInfo.class);
      PageResult<SpamReportInfo> pendingPage = decodePage(pendingResponse, SpamReportInfo.class);
      currentPage = reportPage.page();
      totalPages = reportPage.totalPages();
      displayReports(reportPage);
      totalReportsValueLabel.setText(reportPage.totalItems() + " reports");
      pendingReportsValueLabel.setText(pendingPage.totalItems() + " pending");
      pageReportsValueLabel.setText(reportPage.items().size() + " reports");
      updatePaginationControls();
      setStatusMessage(
          "Showing " + reportPage.items().size() + " of " + reportPage.totalItems() + " reports",
          false);
    } catch (RuntimeException | JsonProcessingException exception) {
      clearReports("Unable to read server report data: " + exception.getMessage());
    }
  }

  private void openReviewDialog() {
    Optional<SpamReportInfo> selectedOpt = getSelectedReport();
    if (selectedOpt.isEmpty() || actionInFlight) {
      return;
    }
    SpamReportInfo report = selectedOpt.get();
    JPanel content = new JPanel(new GridBagLayout());
    GridBagConstraints gbc = new GridBagConstraints();
    gbc.insets = new Insets(4, 4, 4, 8);
    gbc.anchor = GridBagConstraints.WEST;
    gbc.fill = GridBagConstraints.HORIZONTAL;

    int row = 0;
    addDetailRow(content, gbc, row++, "Report ID:", "#" + report.spamReportId());
    addDetailRow(content, gbc, row++, "Reporter:", formatUserLabel(report.reporter()));
    addDetailRow(
        content,
        gbc,
        row++,
        "Reported User:",
        formatUserLabel(report.reportedUser())
            + " ("
            + formatAccountStatus(report.reportedUser())
            + ")");
    addDetailRow(
        content,
        gbc,
        row++,
        "Message Ref:",
        report.messageId() == null ? "None" : "#" + report.messageId());
    addDetailRow(content, gbc, row++, "Reported At:", formatTimestamp(report.createdAt()));
    addDetailRow(
        content,
        gbc,
        row++,
        "Last Reviewer:",
        report.reviewedBy() == null ? "Not reviewed yet" : formatUserLabel(report.reviewedBy()));
    addDetailRow(
        content,
        gbc,
        row++,
        "Resolved At:",
        report.resolvedAt() == null ? "—" : formatTimestamp(report.resolvedAt()));

    JTextArea reasonArea = new JTextArea(report.reason(), 3, 32);
    reasonArea.setEditable(false);
    reasonArea.setLineWrap(true);
    reasonArea.setWrapStyleWord(true);
    reasonArea.setFont(ChatTheme.FONT_BODY);
    reasonArea.setBackground(ChatTheme.CANVAS_BG);
    JScrollPane reasonScroll = new JScrollPane(reasonArea);
    reasonScroll.setPreferredSize(new Dimension(340, 68));
    addComponentRow(content, gbc, row++, "Reason:", reasonScroll);

    JComboBox<SpamReportStatus> statusCombo = new JComboBox<>(SpamReportStatus.values());
    statusCombo.setFont(ChatTheme.FONT_BODY);
    statusCombo.setSelectedItem(report.status());
    addComponentRow(content, gbc, row++, "Review Status:", statusCombo);

    JTextArea noteArea =
        new JTextArea(report.resolutionNote() == null ? "" : report.resolutionNote(), 3, 32);
    noteArea.setLineWrap(true);
    noteArea.setWrapStyleWord(true);
    noteArea.setFont(ChatTheme.FONT_BODY);
    JScrollPane noteScroll = new JScrollPane(noteArea);
    noteScroll.setPreferredSize(new Dimension(340, 72));
    addComponentRow(content, gbc, row, "Resolution Note:", noteScroll);

    dialogOpen = true;
    int choice;
    try {
      choice =
          JOptionPane.showConfirmDialog(
              this,
              content,
              "Review Spam Report #" + report.spamReportId(),
              JOptionPane.OK_CANCEL_OPTION,
              JOptionPane.PLAIN_MESSAGE);
    } finally {
      dialogOpen = false;
    }

    if (choice == JOptionPane.OK_OPTION) {
      SpamReportStatus chosenStatus = (SpamReportStatus) statusCombo.getSelectedItem();
      if (chosenStatus != null) {
        submitReviewUpdate(report.spamReportId(), chosenStatus, noteArea.getText());
      }
    }
  }

  private void confirmAndLockReportedAccount() {
    Optional<SpamReportInfo> selectedOpt = getSelectedReport();
    if (selectedOpt.isEmpty() || actionInFlight) {
      return;
    }
    SpamReportInfo report = selectedOpt.get();
    UserSummary reported = report.reportedUser();
    if (reported == null || reported.accountStatus() != AccountStatus.ACTIVE) {
      return;
    }

    JPanel panel = new JPanel();
    panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
    JLabel prompt =
        new JLabel(
            "<html>Lock account <b>@"
                + reported.username()
                + "</b> ("
                + reported.fullName()
                + ")?<br/>"
                + "The user will be disconnected immediately if online and blocked from signing"
                + " in.</html>");
    prompt.setFont(ChatTheme.FONT_BODY);
    panel.add(prompt);

    JCheckBox resolveCheck =
        new JCheckBox("Also mark spam report #" + report.spamReportId() + " as RESOLVED");
    resolveCheck.setSelected(false);
    resolveCheck.setFont(ChatTheme.FONT_SMALL);
    resolveCheck.setBorder(BorderFactory.createEmptyBorder(10, 0, 0, 0));
    panel.add(resolveCheck);

    dialogOpen = true;
    int choice;
    try {
      choice =
          JOptionPane.showConfirmDialog(
              this,
              panel,
              "Confirm Lock Account",
              JOptionPane.YES_NO_OPTION,
              JOptionPane.WARNING_MESSAGE);
    } finally {
      dialogOpen = false;
    }

    if (choice == JOptionPane.YES_OPTION) {
      submitLockAccount(report, resolveCheck.isSelected());
    }
  }

  void submitReviewUpdate(long spamReportId, SpamReportStatus newStatus, String resolutionNote) {
    if (requestSender == null) {
      setStatusMessage("Admin socket client is not available.", true);
      return;
    }
    String normalizedNote =
        resolutionNote == null || resolutionNote.isBlank() ? null : resolutionNote.strip();
    SpamReportUpdate payload = new SpamReportUpdate(spamReportId, newStatus, normalizedNote);

    actionInFlight = true;
    updateSelectionControls();
    setStatusMessage("Updating report #" + spamReportId + "...", false);

    try {
      requestSender
          .apply(ActionType.ADMIN_UPDATE_SPAM_REPORT, payload)
          .whenComplete(
              (response, error) ->
                  SwingUtilities.invokeLater(
                      () -> {
                        actionInFlight = false;
                        updateSelectionControls();
                        if (error != null) {
                          setStatusMessage("Unable to update report: " + errorMessage(error), true);
                          return;
                        }
                        if (!isSuccessful(response)) {
                          setStatusMessage(
                              response == null || response.message() == null
                                  ? "Server rejected the report update."
                                  : response.message(),
                              true);
                          return;
                        }
                        setStatusMessage(
                            "Updated report #"
                                + spamReportId
                                + " to "
                                + formatStatus(newStatus.name())
                                + ".",
                            false);
                        applyFiltersAndRefresh();
                      }));
    } catch (RuntimeException error) {
      actionInFlight = false;
      updateSelectionControls();
      setStatusMessage("Unable to update report: " + error.getMessage(), true);
    }
  }

  void submitLockAccount(SpamReportInfo report, boolean alsoMarkResolved) {
    if (requestSender == null) {
      setStatusMessage("Admin socket client is not available.", true);
      return;
    }
    if (report == null || report.reportedUser() == null) {
      setStatusMessage("Reported user account is unavailable.", true);
      return;
    }
    UserSummary reported = report.reportedUser();
    if (reported.accountStatus() != AccountStatus.ACTIVE) {
      setStatusMessage(
          "Account @"
              + reported.username()
              + " is already "
              + formatStatus(reported.accountStatus().name())
              + ".",
          true);
      return;
    }

    AccountStatusUpdate payload = new AccountStatusUpdate(reported.userId(), AccountStatus.LOCKED);
    actionInFlight = true;
    updateSelectionControls();
    setStatusMessage("Locking account @" + reported.username() + "...", false);

    try {
      requestSender
          .apply(ActionType.ADMIN_SET_ACCOUNT_STATUS, payload)
          .whenComplete(
              (response, error) ->
                  SwingUtilities.invokeLater(
                      () -> {
                        if (error != null) {
                          actionInFlight = false;
                          updateSelectionControls();
                          setStatusMessage("Unable to lock account: " + errorMessage(error), true);
                          return;
                        }
                        if (!isSuccessful(response)) {
                          actionInFlight = false;
                          updateSelectionControls();
                          setStatusMessage(
                              response == null || response.message() == null
                                  ? "Server rejected the account lock request."
                                  : response.message(),
                              true);
                          return;
                        }
                        if (alsoMarkResolved) {
                          submitReviewUpdate(
                              report.spamReportId(),
                              SpamReportStatus.RESOLVED,
                              "Locked reported account @" + reported.username());
                          return;
                        }
                        actionInFlight = false;
                        updateSelectionControls();
                        setStatusMessage("Locked account @" + reported.username() + ".", false);
                        applyFiltersAndRefresh();
                      }));
    } catch (RuntimeException error) {
      actionInFlight = false;
      updateSelectionControls();
      setStatusMessage("Unable to lock account: " + error.getMessage(), true);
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
    Long previouslySelectedId = getSelectedReport().map(SpamReportInfo::spamReportId).orElse(null);

    displayedReports.clear();
    tableModel.setRowCount(0);

    int restoredRow = -1;
    List<SpamReportInfo> items = page.items();
    for (int i = 0; i < items.size(); i++) {
      SpamReportInfo report = items.get(i);
      displayedReports.add(report);
      if (previouslySelectedId != null && report.spamReportId() == previouslySelectedId) {
        restoredRow = i;
      }
      tableModel.addRow(
          new Object[] {
            "#" + report.spamReportId(),
            formatUserLabel(report.reporter()),
            formatUserLabel(report.reportedUser()),
            formatAccountStatus(report.reportedUser()),
            report.reason(),
            formatTimestamp(report.createdAt()),
            formatStatus(report.status().name())
          });
    }

    if (restoredRow >= 0) {
      reportTable.setRowSelectionInterval(restoredRow, restoredRow);
    } else if (tableModel.getRowCount() > 0) {
      reportTable.setRowSelectionInterval(0, 0);
    }
    updateSelectionControls();
  }

  private Optional<SpamReportInfo> getSelectedReport() {
    int row = reportTable.getSelectedRow();
    if (row < 0 || row >= displayedReports.size()) {
      return Optional.empty();
    }
    return Optional.of(displayedReports.get(row));
  }

  private SpamReportStatus selectedStatusFilter() {
    return switch (statusFilterCombo.getSelectedIndex()) {
      case 1 -> SpamReportStatus.PENDING;
      case 2 -> SpamReportStatus.REVIEWING;
      case 3 -> SpamReportStatus.RESOLVED;
      case 4 -> SpamReportStatus.DISMISSED;
      default -> null;
    };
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

  private void updatePaginationControls() {
    int displayPage = totalPages == 0 ? 0 : currentPage + 1;
    pageLabel.setText("Page " + displayPage + " / " + totalPages);
    prevPageButton.setEnabled(currentPage > 0);
    nextPageButton.setEnabled(currentPage + 1 < totalPages);
  }

  private void updateSelectionControls() {
    Optional<SpamReportInfo> selectedOpt = getSelectedReport();
    if (selectedOpt.isEmpty()) {
      selectedIncidentLabel.setText("SELECTED REPORT: None");
      reviewReportButton.setEnabled(false);
      lockAccountButton.setEnabled(false);
      lockAccountButton.setToolTipText("Select a spam report to lock the reported account.");
      return;
    }

    SpamReportInfo report = selectedOpt.get();
    UserSummary reported = report.reportedUser();
    String reportedLabel = formatUserLabel(reported);
    String accountStatusText = formatAccountStatus(reported);
    String reviewStatusText = formatStatus(report.status().name());

    selectedIncidentLabel.setText(
        "SELECTED REPORT: #"
            + report.spamReportId()
            + "  •  Reported: "
            + reportedLabel
            + " ("
            + accountStatusText
            + ")  •  Review: "
            + reviewStatusText);

    reviewReportButton.setEnabled(!actionInFlight);

    boolean canLock =
        !actionInFlight && reported != null && reported.accountStatus() == AccountStatus.ACTIVE;
    lockAccountButton.setEnabled(canLock);
    if (reported == null) {
      lockAccountButton.setToolTipText("Reported account reference is no longer available.");
    } else if (reported.accountStatus() == AccountStatus.LOCKED) {
      lockAccountButton.setToolTipText("Account @" + reported.username() + " is already locked.");
    } else if (reported.accountStatus() == AccountStatus.DELETED) {
      lockAccountButton.setToolTipText("Cannot lock a deleted account.");
    } else {
      lockAccountButton.setToolTipText(
          "Lock @" + reported.username() + " and disconnect active sessions.");
    }
  }

  private void clearReports(String message) {
    displayedReports.clear();
    tableModel.setRowCount(0);
    currentPage = 0;
    totalPages = 0;
    totalReportsValueLabel.setText("0 reports");
    pendingReportsValueLabel.setText("0 pending");
    pageReportsValueLabel.setText("0 reports");
    updatePaginationControls();
    updateSelectionControls();
    setStatusMessage(message, true);
  }

  private void setStatusMessage(String message, boolean error) {
    statusLabel.setText(message);
    statusLabel.setForeground(error ? ChatTheme.DANGER_TEXT : ChatTheme.TEXT_SECONDARY);
  }

  private static void addDetailRow(
      JPanel panel, GridBagConstraints gbc, int row, String label, String value) {
    JLabel valueLabel = new JLabel(value);
    valueLabel.setFont(ChatTheme.FONT_BODY);
    valueLabel.setForeground(ChatTheme.TEXT_PRIMARY);
    addComponentRow(panel, gbc, row, label, valueLabel);
  }

  private static void addComponentRow(
      JPanel panel, GridBagConstraints gbc, int row, String label, java.awt.Component component) {
    gbc.gridx = 0;
    gbc.gridy = row;
    gbc.weightx = 0;
    JLabel keyLabel = new JLabel(label);
    keyLabel.setFont(ChatTheme.FONT_BODY_BOLD);
    keyLabel.setForeground(ChatTheme.TEXT_SECONDARY);
    panel.add(keyLabel, gbc);

    gbc.gridx = 1;
    gbc.weightx = 1.0;
    panel.add(component, gbc);
  }

  private static String formatUserLabel(UserSummary user) {
    return user == null ? "[deleted]" : "@" + user.username();
  }

  private static String formatAccountStatus(UserSummary user) {
    return user == null ? "Deleted" : formatStatus(user.accountStatus().name());
  }

  private static String formatStatus(String raw) {
    String clean = raw.replace('_', ' ').toLowerCase(Locale.ROOT);
    return Character.toUpperCase(clean.charAt(0)) + clean.substring(1);
  }

  private static String formatTimestamp(OffsetDateTime timestamp) {
    return timestamp.atZoneSameInstant(DISPLAY_ZONE).format(ChatTheme.FULL_DATETIME_FMT);
  }

  private static String errorMessage(Throwable error) {
    Throwable cause = error;
    while (cause instanceof CompletionException && cause.getCause() != null) {
      cause = cause.getCause();
    }
    return cause.getMessage() == null ? cause.toString() : cause.getMessage();
  }
}
