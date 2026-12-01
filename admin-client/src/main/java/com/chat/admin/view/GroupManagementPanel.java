package com.chat.admin.view;

import com.chat.admin.controller.AdminAuthController;
import com.chat.admin.network.SocketClient;
import com.chat.common.dto.ResponseEnvelope;
import com.chat.common.dto.admin.AdminGroupFilter;
import com.chat.common.dto.admin.GroupInspection;
import com.chat.common.dto.common.PageRequest;
import com.chat.common.dto.common.PageResult;
import com.chat.common.dto.common.SortSpec;
import com.chat.common.dto.group.GroupInfo;
import com.chat.common.dto.group.GroupMemberInfo;
import com.chat.common.dto.group.GroupTarget;
import com.chat.common.enums.ActionType;
import com.chat.common.enums.GroupRole;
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
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;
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
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableModel;

/**
 * Group Chat Oversight & Member Roles Panel (Issue #9 [A3] / Requirement 1.2.3).
 *
 * <p>Displays live group chats from PostgreSQL via {@link SocketClient}, supporting group name
 * filtering, sorting by group name or creation time, pagination, and live roster inspection for all
 * active members and Group Admins.
 */
public final class GroupManagementPanel extends JPanel {
  private static final String[] GROUP_COLUMNS = {
    "GROUP ID", "GROUP NAME", "CREATED AT", "MEMBERS", "GROUP ADMINS"
  };
  private static final String[] MEMBER_COLUMNS = {
    "USERNAME", "FULL NAME", "ROLE IN GROUP", "JOINED AT"
  };

  /** Group and membership timestamps are displayed in Vietnam time. */
  static final ZoneId DISPLAY_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

  static final int PAGE_SIZE = 20;

  private final BiFunction<ActionType, Object, CompletableFuture<ResponseEnvelope>> requestSender;
  private final ObjectMapper mapper =
      JsonMapper.builder()
          .addModule(new JavaTimeModule())
          .disable(DeserializationFeature.ADJUST_DATES_TO_CONTEXT_TIME_ZONE)
          .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
          .build();
  private final AtomicLong listSequence = new AtomicLong();
  private final AtomicLong detailSequence = new AtomicLong();
  private final List<GroupInspection> displayedGroups = new ArrayList<>();

  private GroupInspection inspectedGroup;
  private int currentPage;
  private int totalPages;
  private boolean updatingTable;

  private final JTextField searchGroupField =
      ChatTheme.createSearchField("Filter group chats by group name...", 18);
  private final JComboBox<String> sortCombo =
      ChatTheme.createComboBox(
          new String[] {
            "Sort: Created Date (Newest)",
            "Sort: Created Date (Oldest)",
            "Sort: Group Name (A-Z)",
            "Sort: Group Name (Z-A)"
          });

  private final DefaultTableModel groupTableModel =
      new DefaultTableModel(GROUP_COLUMNS, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
          return false;
        }
      };
  private final JTable groupTable = new JTable(groupTableModel);
  private final JLabel groupCountLabel = new JLabel("Showing 0 of 0 groups");
  private final JLabel statusLabel = new JLabel(" ");
  private final JLabel pageLabel = new JLabel("Page 0 / 0");
  private final JButton prevPageButton = ChatTheme.createSecondaryButton("< Prev");
  private final JButton nextPageButton = ChatTheme.createSecondaryButton("Next >");

  private final JLabel inspectorTitleLabel = new JLabel("Roster Inspector: Select a Group");
  private final JLabel inspectorMetaLabel =
      new JLabel("Select a group row on the left to inspect members and admins");
  private final JComboBox<String> roleFilterCombo =
      ChatTheme.createComboBox(new String[] {"View: All Group Members", "View: Group Admins Only"});
  private final JTextField memberSearchField =
      ChatTheme.createSearchField("Filter members by name or username...", 12);
  private final DefaultTableModel memberTableModel =
      new DefaultTableModel(MEMBER_COLUMNS, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
          return false;
        }
      };
  private final JTable memberTable = new JTable(memberTableModel);
  private final Timer filterTimer = new Timer(300, event -> reloadFromFirstPage());

  public GroupManagementPanel() {
    this(AdminAuthController.getSharedSocketClient());
  }

  public GroupManagementPanel(SocketClient socketClient) {
    this(socketClient == null ? null : socketClient::sendAsync);
  }

  GroupManagementPanel(
      BiFunction<ActionType, Object, CompletableFuture<ResponseEnvelope>> requestSender) {
    this.requestSender = requestSender;
    filterTimer.setRepeats(false);

    setLayout(new BorderLayout(0, 14));
    setBackground(ChatTheme.CANVAS_BG);

    add(buildTopFilterToolbar(), BorderLayout.NORTH);
    add(buildSplitWorkspace(), BorderLayout.CENTER);

    wireEvents();
    updatePaginationControls();
  }

  public void refreshGroups() {
    filterTimer.stop();
    applyFiltersAndRefresh();
  }

  public void setActive(boolean active) {
    if (active) {
      refreshGroups();
    } else {
      filterTimer.stop();
    }
  }

  JTable getGroupTable() {
    return groupTable;
  }

  JTable getMemberTable() {
    return memberTable;
  }

  JLabel getGroupCountLabel() {
    return groupCountLabel;
  }

  JLabel getStatusLabel() {
    return statusLabel;
  }

  JLabel getPageLabel() {
    return pageLabel;
  }

  JLabel getInspectorTitleLabel() {
    return inspectorTitleLabel;
  }

  JLabel getInspectorMetaLabel() {
    return inspectorMetaLabel;
  }

  JButton getPrevPageButton() {
    return prevPageButton;
  }

  JButton getNextPageButton() {
    return nextPageButton;
  }

  JTextField getSearchGroupField() {
    return searchGroupField;
  }

  JComboBox<String> getSortCombo() {
    return sortCombo;
  }

  JComboBox<String> getRoleFilterCombo() {
    return roleFilterCombo;
  }

  JTextField getMemberSearchField() {
    return memberSearchField;
  }

  private JPanel buildTopFilterToolbar() {
    JPanel card = ChatTheme.createCardPanel(new BorderLayout(12, 6));

    JPanel leftControls =
        new JPanel(AdminUIComponents.createWrapFlowLayout(FlowLayout.LEFT, 10, 2));
    leftControls.setOpaque(false);

    JLabel filterLbl = new JLabel("Group Filter:");
    filterLbl.setFont(ChatTheme.FONT_BODY_BOLD);
    filterLbl.setForeground(ChatTheme.TEXT_SECONDARY);

    leftControls.add(filterLbl);
    leftControls.add(searchGroupField);
    leftControls.add(sortCombo);

    JPanel rightControls = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 2));
    rightControls.setOpaque(false);

    JButton resetBtn = ChatTheme.createSecondaryButton("Reset Filter");
    resetBtn.addActionListener(
        event -> {
          searchGroupField.setText("");
          sortCombo.setSelectedIndex(0);
          roleFilterCombo.setSelectedIndex(0);
          memberSearchField.setText("");
          reloadFromFirstPage();
        });
    JButton refreshBtn = ChatTheme.createSecondaryButton("Refresh");
    refreshBtn.addActionListener(event -> refreshGroups());

    rightControls.add(resetBtn);
    rightControls.add(refreshBtn);

    card.add(leftControls, BorderLayout.CENTER);
    card.add(rightControls, BorderLayout.EAST);
    return card;
  }

  private JSplitPane buildSplitWorkspace() {
    JPanel leftPanel = buildLeftGroupListCard();
    JPanel rightPanel = buildRightMemberInspectorCard();
    leftPanel.setMinimumSize(new Dimension(340, 240));
    rightPanel.setMinimumSize(new Dimension(320, 240));

    JSplitPane splitPane = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, leftPanel, rightPanel);
    splitPane.setResizeWeight(0.54);
    splitPane.setContinuousLayout(true);
    splitPane.setDividerSize(10);
    splitPane.setBorder(BorderFactory.createEmptyBorder());
    splitPane.setOpaque(false);
    return splitPane;
  }

  private JPanel buildLeftGroupListCard() {
    JPanel panel = ChatTheme.createCardPanel(new BorderLayout(0, 10));
    panel.setPreferredSize(new Dimension(560, 500));

    JPanel header = new JPanel(new BorderLayout());
    header.setOpaque(false);
    JLabel title = new JLabel("Registered Group Chats");
    title.setFont(ChatTheme.FONT_SUBTITLE);
    title.setForeground(ChatTheme.TEXT_PRIMARY);
    groupCountLabel.setFont(ChatTheme.FONT_SMALL);
    groupCountLabel.setForeground(ChatTheme.TEXT_MUTED);
    header.add(title, BorderLayout.WEST);
    header.add(groupCountLabel, BorderLayout.EAST);

    AdminUIComponents.styleTable(groupTable);
    groupTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
    groupTable.getColumnModel().getColumn(0).setPreferredWidth(80);
    groupTable.getColumnModel().getColumn(1).setPreferredWidth(180);
    groupTable.getColumnModel().getColumn(2).setPreferredWidth(135);
    groupTable.getColumnModel().getColumn(3).setPreferredWidth(85);
    groupTable.getColumnModel().getColumn(4).setPreferredWidth(90);

    panel.add(header, BorderLayout.NORTH);
    panel.add(AdminUIComponents.wrapTableInScrollPane(groupTable), BorderLayout.CENTER);
    groupTable.setAutoResizeMode(JTable.AUTO_RESIZE_ALL_COLUMNS);
    panel.add(buildPaginationFooter(), BorderLayout.SOUTH);
    return panel;
  }

  private JPanel buildPaginationFooter() {
    JPanel footer = new JPanel(new BorderLayout(10, 0));
    footer.setOpaque(false);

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

  private JPanel buildRightMemberInspectorCard() {
    JPanel panel = ChatTheme.createCardPanel(new BorderLayout(0, 10));
    panel.setPreferredSize(new Dimension(430, 500));

    JPanel topSection = new JPanel(new BorderLayout(0, 8));
    topSection.setOpaque(false);

    JPanel metaBlock = new JPanel(new GridLayout(2, 1, 0, 3));
    metaBlock.setBackground(ChatTheme.SIDEBAR_BG);
    metaBlock.setBorder(BorderFactory.createEmptyBorder(10, 14, 10, 14));
    inspectorTitleLabel.setFont(ChatTheme.FONT_SUBTITLE);
    inspectorTitleLabel.setForeground(ChatTheme.SURFACE_WHITE);
    inspectorMetaLabel.setFont(ChatTheme.FONT_SMALL);
    inspectorMetaLabel.setForeground(new Color(0x93C5FD));
    metaBlock.add(inspectorTitleLabel);
    metaBlock.add(inspectorMetaLabel);

    JPanel filterRow = new JPanel(new BorderLayout(8, 0));
    filterRow.setOpaque(false);
    filterRow.add(memberSearchField, BorderLayout.CENTER);
    filterRow.add(roleFilterCombo, BorderLayout.EAST);

    topSection.add(metaBlock, BorderLayout.NORTH);
    topSection.add(filterRow, BorderLayout.SOUTH);

    AdminUIComponents.styleTable(memberTable);
    memberTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
    memberTable.getColumnModel().getColumn(0).setPreferredWidth(110);
    memberTable.getColumnModel().getColumn(1).setPreferredWidth(135);
    memberTable.getColumnModel().getColumn(2).setPreferredWidth(110);
    memberTable.getColumnModel().getColumn(3).setPreferredWidth(125);
    memberTable
        .getColumnModel()
        .getColumn(2)
        .setCellRenderer(AdminUIComponents.createStatusBadgeRenderer());

    panel.add(topSection, BorderLayout.NORTH);
    panel.add(AdminUIComponents.wrapTableInScrollPane(memberTable), BorderLayout.CENTER);
    memberTable.setAutoResizeMode(JTable.AUTO_RESIZE_ALL_COLUMNS);
    return panel;
  }

  private void wireEvents() {
    DocumentListener groupDocListener =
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
    searchGroupField.getDocument().addDocumentListener(groupDocListener);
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

    groupTable
        .getSelectionModel()
        .addListSelectionListener(
            event -> {
              if (!updatingTable && !event.getValueIsAdjusting()) {
                onGroupSelectionChanged();
              }
            });

    DocumentListener memberDocListener =
        new DocumentListener() {
          @Override
          public void insertUpdate(DocumentEvent event) {
            renderMemberTable();
          }

          @Override
          public void removeUpdate(DocumentEvent event) {
            renderMemberTable();
          }

          @Override
          public void changedUpdate(DocumentEvent event) {
            renderMemberTable();
          }
        };
    memberSearchField.getDocument().addDocumentListener(memberDocListener);
    roleFilterCombo.addActionListener(event -> renderMemberTable());
  }

  private void reloadFromFirstPage() {
    filterTimer.stop();
    currentPage = 0;
    applyFiltersAndRefresh();
  }

  private void applyFiltersAndRefresh() {
    if (requestSender == null) {
      clearGroups("Admin socket client is not available.");
      return;
    }

    String rawQuery = searchGroupField.getText();
    String normalizedQuery = rawQuery == null || rawQuery.isBlank() ? null : rawQuery.strip();
    AdminGroupFilter filter =
        new AdminGroupFilter(
            normalizedQuery, selectedSort(), new PageRequest(currentPage, PAGE_SIZE));

    long sequence = listSequence.incrementAndGet();
    setStatusMessage("Loading groups...", false);
    try {
      requestSender
          .apply(ActionType.ADMIN_LIST_GROUPS, filter)
          .whenComplete(
              (response, error) ->
                  SwingUtilities.invokeLater(
                      () -> handleGroupListResponse(sequence, response, error)));
    } catch (RuntimeException error) {
      clearGroups("Unable to request group list: " + error.getMessage());
    }
  }

  private void handleGroupListResponse(long sequence, ResponseEnvelope response, Throwable error) {
    if (sequence != listSequence.get()) {
      return;
    }
    if (error != null) {
      clearGroups("Unable to load groups: " + errorMessage(error));
      return;
    }
    if (!isSuccessful(response)) {
      clearGroups(
          response == null || response.message() == null
              ? "Server rejected the group list request."
              : response.message());
      return;
    }
    try {
      PageResult<GroupInspection> page = decodePage(response);
      currentPage = page.page();
      totalPages = page.totalPages();
      displayGroups(page);
      groupCountLabel.setText(
          "Showing " + page.items().size() + " of " + page.totalItems() + " groups");
      updatePaginationControls();
      setStatusMessage(
          "Showing " + page.items().size() + " of " + page.totalItems() + " groups", false);
    } catch (RuntimeException | JsonProcessingException exception) {
      clearGroups("Unable to read group data: " + exception.getMessage());
    }
  }

  private void displayGroups(PageResult<GroupInspection> page) {
    Long previouslySelectedId =
        getSelectedGroupFromTable().map(item -> item.group().groupId()).orElse(null);

    updatingTable = true;
    try {
      displayedGroups.clear();
      groupTableModel.setRowCount(0);

      int restoredRow = -1;
      List<GroupInspection> items = page.items();
      for (int i = 0; i < items.size(); i++) {
        GroupInspection inspection = items.get(i);
        GroupInfo group = inspection.group();
        displayedGroups.add(inspection);
        if (previouslySelectedId != null && group.groupId() == previouslySelectedId) {
          restoredRow = i;
        }
        long adminCount = countAdmins(group);
        groupTableModel.addRow(
            new Object[] {
              "#" + group.groupId(),
              group.name(),
              formatTimestamp(group.createdAt()),
              formatCount(inspection.memberCount(), "member", "members"),
              formatCount(adminCount, "admin", "admins")
            });
      }

      if (restoredRow >= 0) {
        groupTable.setRowSelectionInterval(restoredRow, restoredRow);
      } else if (groupTableModel.getRowCount() > 0) {
        groupTable.setRowSelectionInterval(0, 0);
      }
    } finally {
      updatingTable = false;
    }

    if (groupTable.getSelectedRow() >= 0) {
      onGroupSelectionChanged();
    } else {
      inspectedGroup = null;
      detailSequence.incrementAndGet();
      renderEmptyInspector();
    }
  }

  private void onGroupSelectionChanged() {
    Optional<GroupInspection> selectedOpt = getSelectedGroupFromTable();
    if (selectedOpt.isEmpty()) {
      inspectedGroup = null;
      detailSequence.incrementAndGet();
      renderEmptyInspector();
      return;
    }

    GroupInspection preview = selectedOpt.get();
    inspectedGroup = preview;
    renderMemberTable();
    fetchGroupDetail(preview.group().groupId());
  }

  private void fetchGroupDetail(long groupId) {
    if (requestSender == null) {
      return;
    }
    long sequence = detailSequence.incrementAndGet();
    try {
      requestSender
          .apply(ActionType.ADMIN_GET_GROUP, new GroupTarget(groupId))
          .whenComplete(
              (response, error) ->
                  SwingUtilities.invokeLater(
                      () -> handleGroupDetailResponse(sequence, groupId, response, error)));
    } catch (RuntimeException error) {
      setStatusMessage("Unable to load group roster: " + error.getMessage(), true);
    }
  }

  private void handleGroupDetailResponse(
      long sequence, long groupId, ResponseEnvelope response, Throwable error) {
    if (sequence != detailSequence.get()) {
      return;
    }
    if (error != null) {
      setStatusMessage("Unable to load group #" + groupId + ": " + errorMessage(error), true);
      return;
    }
    if (!isSuccessful(response)) {
      setStatusMessage(
          response == null || response.message() == null
              ? "Server rejected the group inspection request."
              : response.message(),
          true);
      return;
    }
    try {
      GroupInspection detail = mapper.treeToValue(response.data(), GroupInspection.class);
      inspectedGroup = detail;
      renderMemberTable();
    } catch (RuntimeException | JsonProcessingException exception) {
      setStatusMessage("Unable to read group roster: " + exception.getMessage(), true);
    }
  }

  private void renderMemberTable() {
    memberTableModel.setRowCount(0);
    if (inspectedGroup == null) {
      renderEmptyInspector();
      return;
    }

    GroupInfo group = inspectedGroup.group();
    long adminCount = countAdmins(group);
    inspectorTitleLabel.setText("Roster: #" + group.groupId() + " — " + group.name());
    inspectorMetaLabel.setText(
        "Created: "
            + formatTimestamp(group.createdAt())
            + "   •   Members: "
            + inspectedGroup.memberCount()
            + "   •   Group Admins: "
            + adminCount);

    boolean adminsOnly = roleFilterCombo.getSelectedIndex() == 1;
    String query =
        memberSearchField.getText() == null
            ? ""
            : memberSearchField.getText().trim().toLowerCase(Locale.ROOT);

    for (GroupMemberInfo member : group.members()) {
      if (adminsOnly && member.role() != GroupRole.ADMIN) {
        continue;
      }
      if (!query.isEmpty()) {
        String username = member.user().username().toLowerCase(Locale.ROOT);
        String fullName = member.user().fullName().toLowerCase(Locale.ROOT);
        if (!username.contains(query) && !fullName.contains(query)) {
          continue;
        }
      }
      memberTableModel.addRow(
          new Object[] {
            "@" + member.user().username(),
            member.user().fullName(),
            member.role() == GroupRole.ADMIN ? "Group Admin" : "Member",
            formatTimestamp(member.joinedAt())
          });
    }
  }

  private void renderEmptyInspector() {
    memberTableModel.setRowCount(0);
    inspectorTitleLabel.setText("Roster Inspector: No Group Selected");
    inspectorMetaLabel.setText("Select a group row on the left to inspect members and admins");
  }

  private Optional<GroupInspection> getSelectedGroupFromTable() {
    int row = groupTable.getSelectedRow();
    if (row < 0 || row >= displayedGroups.size()) {
      return Optional.empty();
    }
    return Optional.of(displayedGroups.get(row));
  }

  private SortSpec selectedSort() {
    return switch (sortCombo.getSelectedIndex()) {
      case 1 -> new SortSpec("createdAt", SortDirection.ASC);
      case 2 -> new SortSpec("name", SortDirection.ASC);
      case 3 -> new SortSpec("name", SortDirection.DESC);
      default -> new SortSpec("createdAt", SortDirection.DESC);
    };
  }

  private void updatePaginationControls() {
    int displayPage = totalPages == 0 ? 0 : currentPage + 1;
    pageLabel.setText("Page " + displayPage + " / " + totalPages);
    prevPageButton.setEnabled(currentPage > 0);
    nextPageButton.setEnabled(currentPage + 1 < totalPages);
  }

  private void clearGroups(String message) {
    displayedGroups.clear();
    groupTableModel.setRowCount(0);
    inspectedGroup = null;
    detailSequence.incrementAndGet();
    currentPage = 0;
    totalPages = 0;
    groupCountLabel.setText("Showing 0 of 0 groups");
    updatePaginationControls();
    renderEmptyInspector();
    setStatusMessage(message, true);
  }

  private void setStatusMessage(String message, boolean error) {
    statusLabel.setText(message);
    statusLabel.setForeground(error ? ChatTheme.DANGER_TEXT : ChatTheme.TEXT_SECONDARY);
  }

  private boolean isSuccessful(ResponseEnvelope response) {
    return response != null && response.success() && response.data() != null;
  }

  private PageResult<GroupInspection> decodePage(ResponseEnvelope response)
      throws JsonProcessingException {
    return mapper.treeToValue(
        response.data(),
        mapper.getTypeFactory().constructParametricType(PageResult.class, GroupInspection.class));
  }

  private static long countAdmins(GroupInfo group) {
    return group.members().stream().filter(member -> member.role() == GroupRole.ADMIN).count();
  }

  private static String formatCount(long count, String singular, String plural) {
    return count + " " + (count == 1 ? singular : plural);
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
