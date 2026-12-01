package com.chat.admin.view;

import com.chat.admin.controller.AdminAuthController;
import com.chat.admin.network.SocketClient;
import com.chat.common.dto.ResponseEnvelope;
import com.chat.common.dto.common.DateRange;
import com.chat.common.dto.common.NumericFilter;
import com.chat.common.dto.common.PageRequest;
import com.chat.common.dto.common.PageResult;
import com.chat.common.dto.common.SortSpec;
import com.chat.common.dto.statistics.UserActivityStatistic;
import com.chat.common.dto.statistics.UserActivityStatisticsRequest;
import com.chat.common.enums.ActionType;
import com.chat.common.enums.ComparisonOperator;
import com.chat.common.enums.SortDirection;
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
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.BiFunction;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;

/**
 * User Engagement & Chat Activity Panel (Issue #24 [A8] / Requirement 1.2.8).
 *
 * <p>Displays live USER activity statistics from PostgreSQL via {@link SocketClient}, supporting
 * Vietnam-timezone date-range filtering, name/username filtering, numeric comparisons ({@code =},
 * {@code >}, {@code <}) on app opens, distinct chatted users, or distinct chatted groups, sorting
 * by full name or account creation time, and pagination.
 */
public final class UserActivityPanel extends JPanel {
  private static final String[] COLUMNS = {
    "USERNAME", "FULL NAME", "CREATED AT", "APP OPENS", "CHATTED USERS", "CHATTED GROUPS", "STATUS"
  };

  /** Account timestamps are displayed in Vietnam time, matching server date filters. */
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

  private int currentPage;
  private int totalPages;

  private final DateRangePickerBar dateRangePickerBar =
      new DateRangePickerBar(
          LocalDate.of(2025, 1, 1), LocalDate.now(), (start, end) -> reloadFromFirstPage());
  private final JTextField nameSearchField =
      ChatTheme.createSearchField("Filter by full name or username...", 15);
  private final JComboBox<String> metricCombo =
      ChatTheme.createComboBox(new String[] {"App Opens", "Chatted Users", "Chatted Groups"});
  private final JComboBox<String> operatorCombo =
      ChatTheme.createComboBox(
          new String[] {"All Activity", "= (Equal to)", "> (Greater than)", "< (Less than)"});
  private final JTextField thresholdField = new JTextField("", 5);
  private final JComboBox<String> sortCombo =
      ChatTheme.createComboBox(
          new String[] {
            "Sort: Full Name (A-Z)",
            "Sort: Full Name (Z-A)",
            "Sort: Created Date (Newest)",
            "Sort: Created Date (Oldest)"
          });

  private final DefaultTableModel tableModel =
      new DefaultTableModel(COLUMNS, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
          return false;
        }
      };
  private final JTable activityTable = new JTable(tableModel);

  private final JLabel activeUsersCountValueLabel = new JLabel("0 users");
  private final JLabel totalAppOpensValueLabel = new JLabel("0 opens");
  private final JLabel totalChatInteractionsValueLabel = new JLabel("0 users / 0 groups");
  private final JLabel footerSummaryLabel = new JLabel("Showing 0 active user records");
  private final JLabel statusLabel = new JLabel(" ");
  private final JLabel pageLabel = new JLabel("Page 0 / 0");
  private final JButton prevPageButton = ChatTheme.createSecondaryButton("< Prev");
  private final JButton nextPageButton = ChatTheme.createSecondaryButton("Next >");
  private final Timer filterTimer = new Timer(300, event -> reloadFromFirstPage());

  public UserActivityPanel() {
    this(AdminAuthController.getSharedSocketClient());
  }

  public UserActivityPanel(SocketClient socketClient) {
    this(socketClient == null ? null : socketClient::sendAsync);
  }

  UserActivityPanel(
      BiFunction<ActionType, Object, CompletableFuture<ResponseEnvelope>> requestSender) {
    this.requestSender = requestSender;
    filterTimer.setRepeats(false);

    setLayout(new BorderLayout(0, 10));
    setBackground(ChatTheme.CANVAS_BG);

    JPanel topSection = new JPanel(new BorderLayout(0, 10));
    topSection.setOpaque(false);
    topSection.add(buildKpiSummaryRow(), BorderLayout.NORTH);
    topSection.add(buildFilterToolbar(), BorderLayout.SOUTH);

    add(topSection, BorderLayout.NORTH);
    add(buildTableCard(), BorderLayout.CENTER);
    add(buildFooterBar(), BorderLayout.SOUTH);

    wireEvents();
    updatePaginationControls();
  }

  public void refreshActivity() {
    filterTimer.stop();
    applyFiltersAndRefresh();
  }

  public void setActive(boolean active) {
    if (active) {
      refreshActivity();
    } else {
      filterTimer.stop();
    }
  }

  public void setDateRange(String from, String to) {
    try {
      LocalDate start = LocalDate.parse(from, ChatTheme.DATE_FMT);
      LocalDate end = LocalDate.parse(to, ChatTheme.DATE_FMT);
      dateRangePickerBar.setDateRange(start, end, true);
    } catch (Exception ignored) {
    }
  }

  JTable getActivityTable() {
    return activityTable;
  }

  JLabel getFooterSummaryLabel() {
    return footerSummaryLabel;
  }

  JLabel getStatusLabel() {
    return statusLabel;
  }

  JLabel getPageLabel() {
    return pageLabel;
  }

  JButton getPrevPageButton() {
    return prevPageButton;
  }

  JButton getNextPageButton() {
    return nextPageButton;
  }

  DateRangePickerBar getDateRangePickerBar() {
    return dateRangePickerBar;
  }

  JTextField getNameSearchField() {
    return nameSearchField;
  }

  JComboBox<String> getMetricCombo() {
    return metricCombo;
  }

  JComboBox<String> getOperatorCombo() {
    return operatorCombo;
  }

  JTextField getThresholdField() {
    return thresholdField;
  }

  JComboBox<String> getSortCombo() {
    return sortCombo;
  }

  private JPanel buildKpiSummaryRow() {
    JPanel row = new JPanel(new GridLayout(1, 3, 14, 0));
    row.setOpaque(false);

    row.add(
        AdminUIComponents.createKpiCard(
            "Active Users in Period",
            activeUsersCountValueLabel,
            "USER accounts matching date window & filters",
            ChatTheme.PRIMARY));
    row.add(
        AdminUIComponents.createKpiCard(
            "Page App Opens",
            totalAppOpensValueLabel,
            "Cumulative app launches on current page",
            ChatTheme.SUCCESS_DOT));
    row.add(
        AdminUIComponents.createKpiCard(
            "Page Chat Reach",
            totalChatInteractionsValueLabel,
            "Distinct direct chat partners & groups on page",
            new Color(0x6366F1)));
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

    JLabel nameLbl = new JLabel("Name:");
    nameLbl.setFont(ChatTheme.FONT_BODY_BOLD);
    nameLbl.setForeground(ChatTheme.TEXT_SECONDARY);

    JLabel metricLbl = new JLabel("Filter:");
    metricLbl.setFont(ChatTheme.FONT_BODY_BOLD);
    metricLbl.setForeground(ChatTheme.TEXT_SECONDARY);

    thresholdField.setFont(ChatTheme.FONT_MONO);
    thresholdField.putClientProperty("JTextField.placeholderText", "Value");
    thresholdField.setEnabled(false);

    leftFilters.add(nameLbl);
    leftFilters.add(nameSearchField);
    leftFilters.add(metricLbl);
    leftFilters.add(metricCombo);
    leftFilters.add(operatorCombo);
    leftFilters.add(thresholdField);

    JPanel rightControls = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 2));
    rightControls.setOpaque(false);

    JButton resetBtn = ChatTheme.createSecondaryButton("Reset All");
    resetBtn.addActionListener(
        event -> {
          dateRangePickerBar.setDateRange(LocalDate.of(2025, 1, 1), LocalDate.now(), false);
          nameSearchField.setText("");
          metricCombo.setSelectedIndex(0);
          operatorCombo.setSelectedIndex(0);
          thresholdField.setText("");
          thresholdField.setEnabled(false);
          sortCombo.setSelectedIndex(0);
          reloadFromFirstPage();
        });
    JButton refreshBtn = ChatTheme.createSecondaryButton("Refresh");
    refreshBtn.addActionListener(event -> refreshActivity());

    rightControls.add(sortCombo);
    rightControls.add(resetBtn);
    rightControls.add(refreshBtn);

    bottomRow.add(leftFilters, BorderLayout.CENTER);
    bottomRow.add(rightControls, BorderLayout.EAST);

    card.add(dateRow, BorderLayout.NORTH);
    card.add(bottomRow, BorderLayout.SOUTH);
    return card;
  }

  private JPanel buildTableCard() {
    JPanel card = new JPanel(new BorderLayout());
    card.setBackground(ChatTheme.SURFACE_WHITE);

    AdminUIComponents.styleTable(activityTable);
    activityTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
    int[] widths = {120, 155, 145, 115, 130, 130, 95};
    for (int col = 0; col < widths.length; col++) {
      activityTable.getColumnModel().getColumn(col).setPreferredWidth(widths[col]);
    }

    DefaultTableCellRenderer metricRenderer =
        new DefaultTableCellRenderer() {
          @Override
          public java.awt.Component getTableCellRendererComponent(
              JTable table,
              Object value,
              boolean isSelected,
              boolean hasFocus,
              int row,
              int column) {
            JLabel cell =
                (JLabel)
                    super.getTableCellRendererComponent(
                        table, value, isSelected, hasFocus, row, column);
            cell.setHorizontalAlignment(SwingConstants.CENTER);
            cell.setFont(ChatTheme.FONT_BODY_BOLD);
            if (!isSelected) {
              if (column == 3) {
                cell.setForeground(ChatTheme.PRIMARY);
              } else if (column == 4) {
                cell.setForeground(new Color(0x0D9488));
              } else {
                cell.setForeground(new Color(0x4F46E5));
              }
            }
            return cell;
          }
        };
    activityTable.getColumnModel().getColumn(3).setCellRenderer(metricRenderer);
    activityTable.getColumnModel().getColumn(4).setCellRenderer(metricRenderer);
    activityTable.getColumnModel().getColumn(5).setCellRenderer(metricRenderer);
    activityTable
        .getColumnModel()
        .getColumn(6)
        .setCellRenderer(AdminUIComponents.createStatusBadgeRenderer());

    card.add(AdminUIComponents.wrapTableInScrollPane(activityTable), BorderLayout.CENTER);
    activityTable.setAutoResizeMode(JTable.AUTO_RESIZE_ALL_COLUMNS);
    return card;
  }

  private JPanel buildFooterBar() {
    JPanel bar = new JPanel(new BorderLayout(12, 0));
    bar.setBackground(ChatTheme.SURFACE_WHITE);
    bar.setBorder(
        BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(ChatTheme.BORDER, 1, true),
            BorderFactory.createEmptyBorder(8, 16, 8, 16)));

    JPanel leftInfo = new JPanel(new GridLayout(2, 1, 0, 2));
    leftInfo.setOpaque(false);
    footerSummaryLabel.setFont(ChatTheme.FONT_BODY_BOLD);
    footerSummaryLabel.setForeground(ChatTheme.TEXT_PRIMARY);
    statusLabel.setFont(ChatTheme.FONT_SMALL);
    statusLabel.setForeground(ChatTheme.TEXT_SECONDARY);
    leftInfo.add(footerSummaryLabel);
    leftInfo.add(statusLabel);

    JPanel pageControls = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
    pageControls.setOpaque(false);
    pageLabel.setFont(ChatTheme.FONT_BODY_BOLD);
    pageLabel.setForeground(ChatTheme.TEXT_SECONDARY);
    pageControls.add(prevPageButton);
    pageControls.add(pageLabel);
    pageControls.add(nextPageButton);

    bar.add(leftInfo, BorderLayout.CENTER);
    bar.add(pageControls, BorderLayout.EAST);
    return bar;
  }

  private void wireEvents() {
    DocumentListener docListener =
        new DocumentListener() {
          @Override
          public void insertUpdate(DocumentEvent event) {
            filterTimer.restart();
          }

          @Override
          public void removeUpdate(DocumentEvent event) {
            filterTimer.restart();
          }

          @Override
          public void changedUpdate(DocumentEvent event) {
            filterTimer.restart();
          }
        };
    nameSearchField.getDocument().addDocumentListener(docListener);
    thresholdField.getDocument().addDocumentListener(docListener);

    metricCombo.addActionListener(
        event -> {
          if (operatorCombo.getSelectedIndex() > 0) {
            reloadFromFirstPage();
          }
        });
    operatorCombo.addActionListener(
        event -> {
          boolean requiresValue = operatorCombo.getSelectedIndex() > 0;
          thresholdField.setEnabled(requiresValue);
          if (!requiresValue) {
            thresholdField.setText("");
          } else if (thresholdField.getText().isBlank()) {
            thresholdField.setText("1");
          }
          reloadFromFirstPage();
        });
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
  }

  private void reloadFromFirstPage() {
    filterTimer.stop();
    currentPage = 0;
    applyFiltersAndRefresh();
  }

  private void applyFiltersAndRefresh() {
    if (requestSender == null) {
      clearResults("Admin socket client is not available.");
      return;
    }

    LocalDate fromDate = dateRangePickerBar.getStartDate();
    LocalDate toDate = dateRangePickerBar.getEndDate();
    if (fromDate == null) {
      fromDate = LocalDate.of(2025, 1, 1);
    }
    if (toDate == null) {
      toDate = LocalDate.now();
    }
    if (fromDate.isAfter(toDate)) {
      LocalDate swap = fromDate;
      fromDate = toDate;
      toDate = swap;
    }
    DateRange range = new DateRange(fromDate, toDate);

    NumericFilter activeNumericFilter = null;
    ComparisonOperator operator = selectedOperator();
    if (operator != null) {
      String rawThreshold = thresholdField.getText() == null ? "" : thresholdField.getText().trim();
      if (rawThreshold.isEmpty()) {
        setStatusMessage("Enter a non-negative integer value for the comparison filter.", true);
        return;
      }
      long value;
      try {
        value = Long.parseLong(rawThreshold);
      } catch (NumberFormatException ex) {
        setStatusMessage("Invalid threshold: please enter a non-negative integer.", true);
        return;
      }
      if (value < 0) {
        setStatusMessage("Threshold must be 0 or greater.", true);
        return;
      }
      activeNumericFilter = new NumericFilter(operator, value);
    }

    int metricIdx = metricCombo.getSelectedIndex();
    NumericFilter appOpens = metricIdx == 0 ? activeNumericFilter : null;
    NumericFilter chattedUsers = metricIdx == 1 ? activeNumericFilter : null;
    NumericFilter chattedGroups = metricIdx == 2 ? activeNumericFilter : null;

    String rawName = nameSearchField.getText();
    String nameQuery = rawName == null || rawName.isBlank() ? null : rawName.strip();
    UserActivityStatisticsRequest payload =
        new UserActivityStatisticsRequest(
            range,
            nameQuery,
            appOpens,
            chattedUsers,
            chattedGroups,
            selectedSort(),
            new PageRequest(currentPage, PAGE_SIZE));

    long sequence = requestSequence.incrementAndGet();
    setStatusMessage("Loading user activity statistics...", false);
    try {
      requestSender
          .apply(ActionType.ADMIN_GET_USER_ACTIVITY, payload)
          .whenComplete(
              (response, error) ->
                  SwingUtilities.invokeLater(
                      () -> handleResponse(sequence, range, response, error)));
    } catch (RuntimeException error) {
      clearResults("Unable to request activity statistics: " + error.getMessage());
    }
  }

  private void handleResponse(
      long sequence, DateRange range, ResponseEnvelope response, Throwable error) {
    if (sequence != requestSequence.get()) {
      return;
    }
    if (error != null) {
      clearResults("Unable to load activity statistics: " + errorMessage(error));
      return;
    }
    if (!isSuccessful(response)) {
      clearResults(
          response == null || response.message() == null
              ? "Server rejected the activity statistics request."
              : response.message());
      return;
    }
    try {
      PageResult<UserActivityStatistic> page = decodePage(response);
      currentPage = page.page();
      totalPages = page.totalPages();
      displayStatistics(page, range);
      updatePaginationControls();
      setStatusMessage(
          "Showing " + page.items().size() + " of " + page.totalItems() + " active users", false);
    } catch (RuntimeException | JsonProcessingException exception) {
      clearResults("Unable to read activity statistics: " + exception.getMessage());
    }
  }

  private void displayStatistics(PageResult<UserActivityStatistic> page, DateRange range) {
    tableModel.setRowCount(0);
    long sumOpens = 0;
    long sumUsers = 0;
    long sumGroups = 0;

    for (UserActivityStatistic stat : page.items()) {
      sumOpens += stat.appOpenCount();
      sumUsers += stat.chattedUserCount();
      sumGroups += stat.chattedGroupCount();
      tableModel.addRow(
          new Object[] {
            "@" + stat.user().username(),
            stat.user().fullName(),
            formatTimestamp(stat.accountCreatedAt()),
            formatCount(stat.appOpenCount(), "open", "opens"),
            formatCount(stat.chattedUserCount(), "user", "users"),
            formatCount(stat.chattedGroupCount(), "group", "groups"),
            formatStatus(stat.user().accountStatus().name())
          });
    }

    activeUsersCountValueLabel.setText(formatCount(page.totalItems(), "user", "users"));
    totalAppOpensValueLabel.setText(formatCount(sumOpens, "open", "opens"));
    totalChatInteractionsValueLabel.setText(
        formatCount(sumUsers, "user", "users") + " / " + formatCount(sumGroups, "group", "groups"));
    footerSummaryLabel.setText(
        "Showing "
            + page.items().size()
            + " of "
            + page.totalItems()
            + " active user(s) in period ("
            + range.from().format(ChatTheme.DATE_FMT)
            + " → "
            + range.to().format(ChatTheme.DATE_FMT)
            + ")");

    if (tableModel.getRowCount() > 0) {
      activityTable.setRowSelectionInterval(0, 0);
    }
  }

  private ComparisonOperator selectedOperator() {
    return switch (operatorCombo.getSelectedIndex()) {
      case 1 -> ComparisonOperator.EQ;
      case 2 -> ComparisonOperator.GT;
      case 3 -> ComparisonOperator.LT;
      default -> null;
    };
  }

  private SortSpec selectedSort() {
    return switch (sortCombo.getSelectedIndex()) {
      case 1 -> new SortSpec("name", SortDirection.DESC);
      case 2 -> new SortSpec("createdAt", SortDirection.DESC);
      case 3 -> new SortSpec("createdAt", SortDirection.ASC);
      default -> new SortSpec("name", SortDirection.ASC);
    };
  }

  private void updatePaginationControls() {
    int displayPage = totalPages == 0 ? 0 : currentPage + 1;
    pageLabel.setText("Page " + displayPage + " / " + totalPages);
    prevPageButton.setEnabled(currentPage > 0);
    nextPageButton.setEnabled(currentPage + 1 < totalPages);
  }

  private void clearResults(String message) {
    tableModel.setRowCount(0);
    currentPage = 0;
    totalPages = 0;
    activeUsersCountValueLabel.setText("0 users");
    totalAppOpensValueLabel.setText("0 opens");
    totalChatInteractionsValueLabel.setText("0 users / 0 groups");
    footerSummaryLabel.setText("Showing 0 active user records");
    updatePaginationControls();
    setStatusMessage(message, true);
  }

  private void setStatusMessage(String message, boolean error) {
    statusLabel.setText(message);
    statusLabel.setForeground(error ? ChatTheme.DANGER_TEXT : ChatTheme.TEXT_SECONDARY);
  }

  private boolean isSuccessful(ResponseEnvelope response) {
    return response != null && response.success() && response.data() != null;
  }

  private PageResult<UserActivityStatistic> decodePage(ResponseEnvelope response)
      throws JsonProcessingException {
    return mapper.treeToValue(
        response.data(),
        mapper
            .getTypeFactory()
            .constructParametricType(PageResult.class, UserActivityStatistic.class));
  }

  private static String formatCount(long count, String singular, String plural) {
    return count + " " + (count == 1 ? singular : plural);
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
