package com.chat.admin.view;

import com.chat.admin.controller.AdminAuthController;
import com.chat.admin.model.AdminMockDataStore;
import com.chat.admin.model.AdminUser;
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
import java.util.ArrayList;
import java.util.Comparator;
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
    "EMAIL ADDRESS",
    "CREATED DATE",
    "DIRECT FRIENDS",
    "FRIENDS OF FRIENDS (2ND-DEGREE)",
    "STATUS"
  };

  private static final long RESPONSE_TIMEOUT_SECONDS = 5;

  private final SocketClient socketClient;
  private final ObjectMapper mapper;
  private final AdminMockDataStore dataStore;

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
  private final JLabel avgDirectFriendsValueLabel = new JLabel("0.0 friends");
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
    this.dataStore = AdminMockDataStore.getInstance();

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
    dataStore.addChangeListener(() -> applyFiltersAndRefresh(false));
    applyFiltersAndRefresh(false);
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
            "Mean direct friends per matched account"));
    row.add(
        createStatCard(
            "MAX EXTENDED REACH",
            maxExtendedReachValueLabel,
            new Color(0x7C3AED),
            "Highest 2nd-degree friend network size in the cohort"));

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
    friendStatsTable.getColumnModel().getColumn(1).setPreferredWidth(140);
    friendStatsTable.getColumnModel().getColumn(2).setPreferredWidth(170);
    friendStatsTable.getColumnModel().getColumn(3).setPreferredWidth(135);
    friendStatsTable.getColumnModel().getColumn(4).setPreferredWidth(130);
    friendStatsTable.getColumnModel().getColumn(5).setPreferredWidth(160);
    friendStatsTable.getColumnModel().getColumn(6).setPreferredWidth(95);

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
                  column == 4 ? ChatTheme.PRIMARY : new Color(0x4F46E5));
            }
            return cell;
          }
        };
    friendStatsTable.getColumnModel().getColumn(4).setCellRenderer(metricRenderer);
    friendStatsTable.getColumnModel().getColumn(5).setCellRenderer(metricRenderer);
    friendStatsTable
        .getColumnModel()
        .getColumn(6)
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

  private void applyFiltersAndRefresh(boolean showValidationAlert) {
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

    if (socketClient != null && socketClient.isConnected()) {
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
              new PageRequest(0, 100));

      socketClient
          .sendAsync(ActionType.ADMIN_GET_FRIEND_STATISTICS, req)
          .orTimeout(RESPONSE_TIMEOUT_SECONDS, TimeUnit.SECONDS)
          .whenComplete(
              (response, ex) ->
                  SwingUtilities.invokeLater(
                      () -> {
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
    } else {
      renderMockStatistics(query, opIdx, threshold, sortIdx);
    }
  }

  private void renderLiveStatistics(PageResult<FriendStatistic> page) {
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
            "—",
            createdStr,
            stat.directFriendCount() + " friends",
            stat.friendsOfFriendsCount() + " network reach",
            stat.user().accountStatus().name()
          });
    }

    double avgDirect = items.isEmpty() ? 0.0 : (double) totalDirect / items.size();
    matchedUsersValueLabel.setText(page.totalItems() + " users");
    avgDirectFriendsValueLabel.setText(String.format("%.1f friends", avgDirect));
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

  private void renderMockStatistics(
      String query, int opIdx, Integer threshold, int sortIdx) {
    List<AdminUser> allUsers = dataStore.getUsers();
    List<AdminUser> filtered = new ArrayList<>();
    String q = query == null ? "" : query.toLowerCase();

    for (AdminUser user : allUsers) {
      if (!q.isEmpty()
          && !user.getFullName().toLowerCase().contains(q)
          && !user.getUsername().toLowerCase().contains(q)) {
        continue;
      }
      if (opIdx > 0 && threshold != null) {
        int direct = user.getDirectFriendCount();
        boolean matches =
            switch (opIdx) {
              case 1 -> direct == threshold;
              case 2 -> direct > threshold;
              case 3 -> direct < threshold;
              default -> true;
            };
        if (!matches) {
          continue;
        }
      }
      filtered.add(user);
    }

    Comparator<AdminUser> comparator =
        switch (sortIdx) {
          case 1 ->
              Comparator.comparing((AdminUser u) -> u.getFullName().toLowerCase()).reversed();
          case 2 -> Comparator.comparing(AdminUser::getCreatedAt).reversed();
          case 3 -> Comparator.comparing(AdminUser::getCreatedAt);
          default -> Comparator.comparing(u -> u.getFullName().toLowerCase());
        };
    filtered.sort(comparator);

    tableModel.setRowCount(0);
    int totalDirect = 0;
    int maxSecondDegree = 0;

    for (AdminUser user : filtered) {
      totalDirect += user.getDirectFriendCount();
      if (user.getFriendsOfFriendsCount() > maxSecondDegree) {
        maxSecondDegree = user.getFriendsOfFriendsCount();
      }
      tableModel.addRow(
          new Object[] {
            "@" + user.getUsername(),
            user.getFullName(),
            user.getEmail(),
            user.getCreatedAt().format(ChatTheme.DATETIME_FMT),
            user.getDirectFriendCount() + " friends",
            user.getFriendsOfFriendsCount() + " network reach",
            user.getStatusText()
          });
    }

    double avgDirect = filtered.isEmpty() ? 0.0 : (double) totalDirect / filtered.size();
    matchedUsersValueLabel.setText(filtered.size() + " users");
    avgDirectFriendsValueLabel.setText(String.format("%.1f friends", avgDirect));
    maxExtendedReachValueLabel.setText(maxSecondDegree + " connections");
    footerSummaryLabel.setText(
        "Showing "
            + filtered.size()
            + " of "
            + allUsers.size()
            + " accounts   |   Total Direct Friend Links: "
            + totalDirect);

    if (tableModel.getRowCount() > 0) {
      friendStatsTable.setRowSelectionInterval(0, 0);
    }
  }
}
