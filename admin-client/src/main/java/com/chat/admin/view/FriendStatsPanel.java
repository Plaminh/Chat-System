package com.chat.admin.view;

import com.chat.admin.controller.AdminAuthController;
import com.chat.admin.network.SocketClient;
import com.chat.common.dto.ResponseEnvelope;
import com.chat.common.dto.common.NumericFilter;
import com.chat.common.dto.common.PageRequest;
import com.chat.common.dto.common.PageResult;
import com.chat.common.dto.common.SortSpec;
import com.chat.common.dto.statistics.FriendStatistic;
import com.chat.common.dto.statistics.FriendStatisticsRequest;
import com.chat.common.enums.ActionType;
import com.chat.common.enums.ComparisonOperator;
import com.chat.common.enums.SortDirection;
import com.chat.common.ui.ChatTheme;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.time.ZoneId;
import java.util.List;
import java.util.concurrent.TimeUnit;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;

/**
 * Friend Network Statistics Panel (Task 8 / Screen 8).
 *
 * <p>Covers Requirement 1.2.7: View user list with direct friend counts and friends-of-friends
 * counts, sort by name or creation timestamp, filter by name, and filter by direct friend count
 * using comparison operators ({@code =}, {@code >}, {@code <}).
 */
public final class FriendStatsPanel extends JPanel {
  private static final String[] COLUMNS = {
    "USERNAME",
    "FULL NAME",
    "CREATED DATE",
    "DIRECT FRIENDS",
    "FRIENDS OF FRIENDS (2ND-DEGREE)",
    "STATUS"
  };

  private static final long RESPONSE_TIMEOUT_SECONDS = 5;
  static final int PAGE_SIZE = 20;
  private static final String NOT_CONNECTED_MESSAGE =
      "Not connected to the server. Please sign in again.";

  private final SocketClient socketClient;
  private final ObjectMapper mapper;

  private int currentPage;
  private int totalPages;
  private int requestSeq;
  private final JButton prevPageBtn = ChatTheme.createSecondaryButton("< Prev");
  private final JButton nextPageBtn = ChatTheme.createSecondaryButton("Next >");
  private final JLabel pageLabel = new JLabel("Page 0 / 0");

  private final JTextField nameSearchField =
      ChatTheme.createSearchField("Filter by full name or username...", 15);
  private final JComboBox<String> operatorCombo =
      ChatTheme.createComboBox(
          new String[] {
            "All Counts",
            "= (Equal to)",
            "> (Greater than)",
            "< (Less than)"
          });
  private final JTextField thresholdField = new JTextField("", 6);
  private final JComboBox<String> sortCombo =
      ChatTheme.createComboBox(
          new String[] {
            "Sort: Full Name (A-Z)",
            "Sort: Full Name (Z-A)",
            "Sort: Created Date (Newest First)",
            "Sort: Created Date (Oldest First)"
          });

  private final DefaultTableModel tableModel =
      new DefaultTableModel(COLUMNS, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
          return false;
        }
      };
  private final JTable friendStatsTable = new JTable(tableModel);

  private final JLabel matchedUsersValueLabel = new JLabel("0 users");
  private final JLabel avgDirectFriendsValueLabel = new JLabel("0.00 friends");
  private final JLabel maxExtendedReachValueLabel = new JLabel("0 connections");
  private final JLabel footerSummaryLabel = new JLabel("Showing 0 user friend statistics records");

  public FriendStatsPanel() {
    this(AdminAuthController.getSharedSocketClient());
  }

  public FriendStatsPanel(SocketClient socketClient) {
    this.socketClient = socketClient;
    this.mapper =
        JsonMapper.builder()
            .addModule(new JavaTimeModule())
            .disable(DeserializationFeature.ADJUST_DATES_TO_CONTEXT_TIME_ZONE)
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
            .build();

    setLayout(new BorderLayout(0, 14));
    setBackground(ChatTheme.CANVAS_BG);

    JPanel topSection = new JPanel(new BorderLayout(0, 12));
    topSection.setOpaque(false);
    topSection.add(buildKpiSummaryRow(), BorderLayout.NORTH);
    topSection.add(buildFilterToolbar(), BorderLayout.SOUTH);

    add(topSection, BorderLayout.NORTH);
    add(buildTableCard(), BorderLayout.CENTER);
    add(buildFooterBar(), BorderLayout.SOUTH);

    wireEvents();
    applyFiltersAndRefresh(false);
  }

  JTable getFriendStatsTable() {
    return friendStatsTable;
  }

  JLabel getFooterSummaryLabel() {
    return footerSummaryLabel;
  }

  JLabel getPageLabel() {
    return pageLabel;
  }

  JButton getNextPageButton() {
    return nextPageBtn;
  }

  JButton getPrevPageButton() {
    return prevPageBtn;
  }

  JLabel getAvgDirectFriendsValueLabel() {
    return avgDirectFriendsValueLabel;
  }

  private void updatePaginationControls() {
    pageLabel.setText("Page " + (totalPages == 0 ? 0 : currentPage + 1) + " / " + totalPages);
    prevPageBtn.setEnabled(currentPage > 0);
    nextPageBtn.setEnabled(currentPage + 1 < totalPages);
  }

  private JPanel buildKpiSummaryRow() {
    JPanel row = new JPanel(new GridLayout(1, 3, 14, 0));
    row.setOpaque(false);

    row.add(
        createStatCard(
            "MATCHED USER ACCOUNTS",
            matchedUsersValueLabel,
            ChatTheme.PRIMARY,
            "Total accounts meeting the active filter criteria"));
    row.add(
        createStatCard(
            "AVG DIRECT FRIENDS",
            avgDirectFriendsValueLabel,
            new Color(0x0D9488),
            "Mean direct friends of the accounts on this page"));
    row.add(
        createStatCard(
            "MAX EXTENDED REACH",
            maxExtendedReachValueLabel,
            new Color(0x7C3AED),
            "Highest 2nd-degree friend network size on this page"));

    return row;
  }

  private JPanel createStatCard(
      String title, JLabel valueLabel, Color accentColor, String subtitle) {
    JPanel card = ChatTheme.createCardPanel(new BorderLayout(0, 4));
    card.setBorder(
        BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(0, 4, 0, 0, accentColor),
            BorderFactory.createEmptyBorder(12, 14, 12, 14)));

    JLabel titleLbl = new JLabel(title);
    titleLbl.setFont(ChatTheme.FONT_SMALL);
    titleLbl.setForeground(ChatTheme.TEXT_MUTED);

    valueLabel.setFont(ChatTheme.FONT_TITLE);
    valueLabel.setForeground(ChatTheme.TEXT_PRIMARY);

    JLabel subLbl = new JLabel(subtitle);
    subLbl.setFont(ChatTheme.FONT_SMALL);
    subLbl.setForeground(ChatTheme.TEXT_SECONDARY);

    card.add(titleLbl, BorderLayout.NORTH);
    card.add(valueLabel, BorderLayout.CENTER);
    card.add(subLbl, BorderLayout.SOUTH);
    return card;
  }

  private JPanel buildFilterToolbar() {
    JPanel card = ChatTheme.createCardPanel(new BorderLayout());

    JPanel controls = new JPanel(AdminUIComponents.createWrapFlowLayout(FlowLayout.LEFT, 10, 2));
    controls.setOpaque(false);

    JLabel filterLbl = new JLabel("Filter:");
    filterLbl.setFont(ChatTheme.FONT_BODY_BOLD);
    filterLbl.setForeground(ChatTheme.TEXT_SECONDARY);

    controls.add(filterLbl);
    controls.add(nameSearchField);

    JLabel directLbl = new JLabel("Direct Friends:");
    directLbl.setFont(ChatTheme.FONT_BODY_BOLD);
    directLbl.setForeground(ChatTheme.TEXT_SECONDARY);
    controls.add(directLbl);
    controls.add(operatorCombo);

    thresholdField.setFont(ChatTheme.FONT_BODY);
    thresholdField.setEnabled(false);
    controls.add(thresholdField);

    controls.add(sortCombo);

    JButton applyBtn = ChatTheme.createPrimaryButton("Apply Filter");
    applyBtn.addActionListener(e -> applyFiltersAndRefresh(true));
    controls.add(applyBtn);

    JButton resetBtn = ChatTheme.createSecondaryButton("Reset");
    resetBtn.addActionListener(
        e -> {
          nameSearchField.setText("");
          operatorCombo.setSelectedIndex(0);
          thresholdField.setText("");
          thresholdField.setEnabled(false);
          sortCombo.setSelectedIndex(0);
          applyFiltersAndRefresh(false);
        });
    controls.add(resetBtn);

    card.add(controls, BorderLayout.CENTER);
    return card;
  }

  private JPanel buildTableCard() {
    JPanel card = new JPanel(new BorderLayout());
    card.setBackground(ChatTheme.SURFACE_WHITE);

    AdminUIComponents.styleTable(friendStatsTable);
    friendStatsTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
    friendStatsTable.getColumnModel().getColumn(0).setPreferredWidth(120);
    friendStatsTable.getColumnModel().getColumn(1).setPreferredWidth(170);
    friendStatsTable.getColumnModel().getColumn(2).setPreferredWidth(135);
    friendStatsTable.getColumnModel().getColumn(3).setPreferredWidth(130);
    friendStatsTable.getColumnModel().getColumn(4).setPreferredWidth(160);
    friendStatsTable.getColumnModel().getColumn(5).setPreferredWidth(95);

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
            cell.setHorizontalAlignment(SwingConstants.RIGHT);
            cell.setFont(ChatTheme.FONT_BODY_BOLD);
            if (!isSelected) {
              cell.setForeground(
                  column == 3 ? ChatTheme.PRIMARY : new Color(0x4F46E5));
            }
            return cell;
          }
        };
    friendStatsTable.getColumnModel().getColumn(3).setCellRenderer(metricRenderer);
    friendStatsTable.getColumnModel().getColumn(4).setCellRenderer(metricRenderer);
    friendStatsTable
        .getColumnModel()
        .getColumn(5)
        .setCellRenderer(AdminUIComponents.createStatusBadgeRenderer());

    card.add(AdminUIComponents.wrapTableInScrollPane(friendStatsTable), BorderLayout.CENTER);
    friendStatsTable.setAutoResizeMode(JTable.AUTO_RESIZE_ALL_COLUMNS);
    return card;
  }

  private JPanel buildFooterBar() {
    JPanel bar = new JPanel(new BorderLayout(12, 0));
    bar.setBackground(ChatTheme.SURFACE_WHITE);
    bar.setBorder(
        BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(ChatTheme.BORDER, 1, true),
            BorderFactory.createEmptyBorder(9, 16, 9, 16)));

    footerSummaryLabel.setFont(ChatTheme.FONT_BODY_BOLD);
    footerSummaryLabel.setForeground(ChatTheme.TEXT_PRIMARY);

    bar.add(footerSummaryLabel, BorderLayout.CENTER);

    JPanel pager = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
    pager.setOpaque(false);
    pageLabel.setFont(ChatTheme.FONT_SMALL);
    pageLabel.setForeground(ChatTheme.TEXT_SECONDARY);
    prevPageBtn.addActionListener(
        e -> {
          if (currentPage > 0) {
            currentPage--;
            loadStatistics(false);
          }
        });
    nextPageBtn.addActionListener(
        e -> {
          if (currentPage + 1 < totalPages) {
            currentPage++;
            loadStatistics(false);
          }
        });
    pager.add(prevPageBtn);
    pager.add(pageLabel);
    pager.add(nextPageBtn);
    bar.add(pager, BorderLayout.EAST);
    updatePaginationControls();
    return bar;
  }

  private void wireEvents() {
    DocumentListener docListener =
        new DocumentListener() {
          @Override
          public void insertUpdate(DocumentEvent e) {
            applyFiltersAndRefresh(false);
          }

          @Override
          public void removeUpdate(DocumentEvent e) {
            applyFiltersAndRefresh(false);
          }

          @Override
          public void changedUpdate(DocumentEvent e) {
            applyFiltersAndRefresh(false);
          }
        };
    nameSearchField.getDocument().addDocumentListener(docListener);
    thresholdField.getDocument().addDocumentListener(docListener);

    operatorCombo.addActionListener(
        e -> {
          boolean requiresValue = operatorCombo.getSelectedIndex() > 0;
          thresholdField.setEnabled(requiresValue);
          if (!requiresValue) {
            thresholdField.setText("");
          } else if (thresholdField.getText().isBlank()) {
            thresholdField.setText("15");
          }
          applyFiltersAndRefresh(false);
        });

    sortCombo.addActionListener(e -> applyFiltersAndRefresh(false));
  }

  /** Filters or sorting changed: start again from the first page. */
  private void applyFiltersAndRefresh(boolean showValidationAlert) {
    currentPage = 0;
    loadStatistics(showValidationAlert);
  }

  private void loadStatistics(boolean showValidationAlert) {
    int opIdx = operatorCombo.getSelectedIndex();
    Integer threshold = null;

    if (opIdx > 0) {
      String raw = thresholdField.getText() == null ? "" : thresholdField.getText().trim();
      if (raw.isEmpty()) {
        if (showValidationAlert) {
          JOptionPane.showMessageDialog(
              this,
              "Please enter a non-negative integer value for the Direct Friends comparison filter.",
              "Missing Comparison Value",
              JOptionPane.WARNING_MESSAGE);
        }
        return;
      }
      try {
        threshold = Integer.parseInt(raw);
        if (threshold < 0) {
          if (showValidationAlert) {
            JOptionPane.showMessageDialog(
                this,
                "Friend count threshold must be a non-negative integer (>= 0).",
                "Invalid Comparison Value",
                JOptionPane.WARNING_MESSAGE);
          }
          return;
        }
      } catch (NumberFormatException ex) {
        if (showValidationAlert) {
          JOptionPane.showMessageDialog(
              this,
              "Invalid friend count threshold. Please enter a valid integer (e.g. 15).",
              "Invalid Number Format",
              JOptionPane.ERROR_MESSAGE);
        }
        return;
      }
    }

    String query =
        nameSearchField.getText() == null ? "" : nameSearchField.getText().trim();
    int sortIdx = sortCombo.getSelectedIndex();

    if (socketClient == null || !socketClient.isConnected()) {
      showNotConnected();
      return;
    }

    NumericFilter directFriendsFilter = null;
    if (opIdx > 0 && threshold != null) {
      ComparisonOperator op =
          switch (opIdx) {
            case 1 -> ComparisonOperator.EQ;
            case 2 -> ComparisonOperator.GT;
            case 3 -> ComparisonOperator.LT;
            default -> ComparisonOperator.EQ;
          };
      directFriendsFilter = new NumericFilter(op, threshold);
    }

    SortSpec sortSpec =
        switch (sortIdx) {
          case 1 -> new SortSpec("name", SortDirection.DESC);
          case 2 -> new SortSpec("createdAt", SortDirection.DESC);
          case 3 -> new SortSpec("createdAt", SortDirection.ASC);
          default -> new SortSpec("name", SortDirection.ASC);
        };

    FriendStatisticsRequest req =
        new FriendStatisticsRequest(
            query.isEmpty() ? null : query,
            directFriendsFilter,
            null,
            sortSpec,
            new PageRequest(currentPage, PAGE_SIZE));
    int seq = ++requestSeq; // a late response to an older request is ignored

    socketClient
        .sendAsync(ActionType.ADMIN_GET_FRIEND_STATISTICS, req)
        .orTimeout(RESPONSE_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .whenComplete(
            (response, ex) ->
                SwingUtilities.invokeLater(
                    () -> {
                      if (seq != requestSeq) {
                        return;
                      }
                      if (ex != null) {
                        footerSummaryLabel.setText("Error loading statistics: " + ex.getMessage());
                        return;
                      }
                      if (response == null || !response.success() || response.data() == null) {
                        String msg = response != null ? response.message() : "Unknown error";
                        footerSummaryLabel.setText("Server error: " + msg);
                        return;
                      }
                      try {
                        PageResult<FriendStatistic> page =
                            mapper.convertValue(
                                response.data(),
                                new TypeReference<PageResult<FriendStatistic>>() {});
                        renderLiveStatistics(page);
                      } catch (Exception parseEx) {
                        footerSummaryLabel.setText("Data parsing error");
                      }
                    }));
  }

  /** Shows an empty table and a message; no sample statistics are shown in place of real ones. */
  private void showNotConnected() {
    tableModel.setRowCount(0);
    currentPage = 0;
    totalPages = 0;
    updatePaginationControls();
    matchedUsersValueLabel.setText("0 users");
    avgDirectFriendsValueLabel.setText("0.00 friends");
    maxExtendedReachValueLabel.setText("0 connections");
    footerSummaryLabel.setText(NOT_CONNECTED_MESSAGE);
  }

  private void renderLiveStatistics(PageResult<FriendStatistic> page) {
    totalPages = page.totalPages();
    if (currentPage > 0 && currentPage >= totalPages) {
      // The last page became empty since it was loaded; show the new last page.
      currentPage = Math.max(0, totalPages - 1);
      loadStatistics(false);
      return;
    }
    updatePaginationControls();
    tableModel.setRowCount(0);
    int totalDirect = 0;
    int maxSecondDegree = 0;
    List<FriendStatistic> items = page.items() != null ? page.items() : List.of();

    for (FriendStatistic stat : items) {
      totalDirect += stat.directFriendCount();
      if (stat.friendsOfFriendsCount() > maxSecondDegree) {
        maxSecondDegree = stat.friendsOfFriendsCount();
      }
      String createdStr =
          stat.accountCreatedAt() != null
              ? stat.accountCreatedAt()
                  .atZoneSameInstant(ZoneId.of("Asia/Ho_Chi_Minh"))
                  .format(ChatTheme.DATETIME_FMT)
              : "—";

      tableModel.addRow(
          new Object[] {
            "@" + stat.user().username(),
            stat.user().fullName(),
            createdStr,
            stat.directFriendCount() + " friends",
            stat.friendsOfFriendsCount() + " network reach",
            AdminUIComponents.formatAccountStatus(stat.user().accountStatus())
          });
    }

    matchedUsersValueLabel.setText(page.totalItems() + " users");
    avgDirectFriendsValueLabel.setText(
        AdminUIComponents.formatAverageHalfUp(totalDirect, items.size()) + " friends");
    maxExtendedReachValueLabel.setText(maxSecondDegree + " connections");
    footerSummaryLabel.setText(
        "Showing "
            + items.size()
            + " of "
            + page.totalItems()
            + " accounts   |   Total Direct Friend Links: "
            + totalDirect);

    if (tableModel.getRowCount() > 0) {
      friendStatsTable.setRowSelectionInterval(0, 0);
    }
  }
}
