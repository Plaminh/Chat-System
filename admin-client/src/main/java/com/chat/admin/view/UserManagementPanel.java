package com.chat.admin.view;

import com.chat.admin.controller.AdminAuthController;
import com.chat.admin.model.AdminUser;
import com.chat.admin.network.SocketClient;
import com.chat.common.dto.ResponseEnvelope;
import com.chat.common.dto.admin.AccountStatusUpdate;
import com.chat.common.dto.admin.AdminCreateUserRequest;
import com.chat.common.dto.admin.AdminPasswordResetRequest;
import com.chat.common.dto.admin.AdminUpdateUserRequest;
import com.chat.common.dto.admin.AdminUserFilter;
import com.chat.common.dto.admin.AdminUserInfo;
import com.chat.common.dto.auth.RegisterRequest;
import com.chat.common.dto.common.PageRequest;
import com.chat.common.dto.common.PageResult;
import com.chat.common.dto.common.SortSpec;
import com.chat.common.dto.social.UserTarget;
import com.chat.common.dto.user.UpdateProfileRequest;
import com.chat.common.dto.user.UserAccountDetail;
import com.chat.common.dto.user.UserSummary;
import com.chat.common.enums.AccountStatus;
import com.chat.common.enums.ActionType;
import com.chat.common.enums.Gender;
import com.chat.common.enums.SortDirection;
import com.chat.common.enums.UserRole;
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
import java.awt.Frame;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JPopupMenu;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableModel;

/**
 * User Account Directory & Management Panel (Task 3 / Screen 3).
 *
 * <p>Covers Requirement 1.2.1: View user list, filter by name/username/status, sort by name or
 * creation date, Add/Edit/Delete accounts, Lock/Unlock accounts, Update password, and trigger Login
 * History & Friends inspection.
 */
public final class UserManagementPanel extends JPanel {
  private static final String[] COLUMNS = {
    "USER ID",
    "USERNAME",
    "FULL NAME",
    "EMAIL ADDRESS",
    "GENDER",
    "DATE OF BIRTH",
    "ADDRESS",
    "CREATED DATE",
    "STATUS"
  };

  private static final long RESPONSE_TIMEOUT_SECONDS = 5;
  static final int PAGE_SIZE = 20;
  private static final String NOT_CONNECTED_MESSAGE =
      "Not connected to the server. Please sign in again.";

  private final SocketClient socketClient;
  private final ObjectMapper mapper;

  private final List<AdminUser> loadedUsers = new ArrayList<>();
  private int currentPage;
  private int totalPages;
  private final JButton prevPageBtn = ChatTheme.createSecondaryButton("< Prev");
  private final JButton nextPageBtn = ChatTheme.createSecondaryButton("Next >");
  private final JLabel pageLabel = new JLabel("Page 0 / 0");

  private final JTextField searchField =
      ChatTheme.createSearchField("Search by username, full name, or email...", 18);
  private final JComboBox<String> statusCombo =
      ChatTheme.createComboBox(new String[] {"All Statuses", "Active", "Locked", "Deleted"});
  private final JComboBox<String> sortCombo =
      ChatTheme.createComboBox(
          new String[] {
            "Sort: Created Date (Newest)",
            "Sort: Created Date (Oldest)",
            "Sort: Full Name (A-Z)",
            "Sort: Full Name (Z-A)"
          });

  private final DefaultTableModel tableModel =
      new DefaultTableModel(COLUMNS, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
          return false;
        }
      };
  private final JTable userTable = new JTable(tableModel);
  private final JLabel countSummaryLabel = new JLabel("Showing 0 accounts");
  private final JLabel selectedUserLabel = new JLabel("SELECTED: None");
  private final JButton lockToggleBtn = ChatTheme.createSecondaryButton("Lock / Unlock");
  private final JButton resetPassBtn = ChatTheme.createSecondaryButton("Reset Password");
  private final JButton deleteBtn = ChatTheme.createDangerButton("Deactivate User");
  private final JMenuItem lockContextItem = new JMenuItem("Toggle Lock Status");
  private final JMenuItem resetContextItem = new JMenuItem("Reset Password");
  private final JMenuItem deleteContextItem = new JMenuItem("Deactivate User");
  private Consumer<AdminUser> historyInspectorCallback;

  public UserManagementPanel() {
    this(AdminAuthController.getSharedSocketClient());
  }

  public UserManagementPanel(SocketClient socketClient) {
    this.socketClient = socketClient;
    this.mapper =
        JsonMapper.builder()
            .addModule(new JavaTimeModule())
            .disable(DeserializationFeature.ADJUST_DATES_TO_CONTEXT_TIME_ZONE)
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
            .build();

    setLayout(new BorderLayout(0, 14));
    setBackground(ChatTheme.CANVAS_BG);

    add(buildTopFilterToolbar(), BorderLayout.NORTH);
    add(buildTableCenterCard(), BorderLayout.CENTER);
    add(buildBottomActionBar(), BorderLayout.SOUTH);

    wireEvents();
    refreshTableData();
  }

  JTable getUserTable() {
    return userTable;
  }

  JLabel getCountSummaryLabel() {
    return countSummaryLabel;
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

  JComboBox<String> getStatusCombo() {
    return statusCombo;
  }

  JButton getLockToggleButton() {
    return lockToggleBtn;
  }

  JButton getResetPasswordButton() {
    return resetPassBtn;
  }

  JButton getDeleteButton() {
    return deleteBtn;
  }

  private boolean isConnected() {
    return socketClient != null && socketClient.isConnected();
  }

  private void showNotConnected(java.awt.Component parent) {
    JOptionPane.showMessageDialog(
        parent, NOT_CONNECTED_MESSAGE, "Not Connected", JOptionPane.ERROR_MESSAGE);
  }

  /** Filters or sorting changed: start again from the first page. */
  private void reloadFromFirstPage() {
    currentPage = 0;
    refreshTableData();
  }

  private void updatePaginationControls() {
    pageLabel.setText("Page " + (totalPages == 0 ? 0 : currentPage + 1) + " / " + totalPages);
    prevPageBtn.setEnabled(currentPage > 0);
    nextPageBtn.setEnabled(currentPage + 1 < totalPages);
  }

  public void setHistoryInspectorCallback(Consumer<AdminUser> callback) {
    this.historyInspectorCallback = callback;
  }

  private JPanel buildTopFilterToolbar() {
    JPanel card = ChatTheme.createCardPanel(new BorderLayout());

    JPanel controls = new JPanel(AdminUIComponents.createWrapFlowLayout(FlowLayout.LEFT, 10, 2));
    controls.setOpaque(false);

    JLabel searchLbl = new JLabel("Filter:");
    searchLbl.setFont(ChatTheme.FONT_BODY_BOLD);
    searchLbl.setForeground(ChatTheme.TEXT_SECONDARY);

    controls.add(searchLbl);
    controls.add(searchField);
    controls.add(statusCombo);
    controls.add(sortCombo);

    JButton resetBtn = ChatTheme.createSecondaryButton("Reset");
    resetBtn.addActionListener(
        e -> {
          searchField.setText("");
          statusCombo.setSelectedIndex(0);
          sortCombo.setSelectedIndex(0);
          reloadFromFirstPage();
        });

    JButton addUserBtn = ChatTheme.createPrimaryButton("+ Add New User");
    addUserBtn.addActionListener(e -> showAddOrEditUserDialog(null));

    controls.add(resetBtn);
    controls.add(addUserBtn);

    card.add(controls, BorderLayout.CENTER);
    return card;
  }

  private JPanel buildTableCenterCard() {
    JPanel card = new JPanel(new BorderLayout(0, 0));
    card.setBackground(ChatTheme.SURFACE_WHITE);

    AdminUIComponents.styleTable(userTable);
    userTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
    userTable.getColumnModel().getColumn(0).setPreferredWidth(95);
    userTable.getColumnModel().getColumn(1).setPreferredWidth(125);
    userTable.getColumnModel().getColumn(2).setPreferredWidth(140);
    userTable.getColumnModel().getColumn(3).setPreferredWidth(180);
    userTable.getColumnModel().getColumn(4).setPreferredWidth(75);
    userTable.getColumnModel().getColumn(5).setPreferredWidth(105);
    userTable.getColumnModel().getColumn(6).setPreferredWidth(145);
    userTable.getColumnModel().getColumn(7).setPreferredWidth(135);
    userTable.getColumnModel().getColumn(8).setPreferredWidth(105);
    userTable
        .getColumnModel()
        .getColumn(8)
        .setCellRenderer(AdminUIComponents.createStatusBadgeRenderer());

    card.add(AdminUIComponents.wrapTableInScrollPane(userTable), BorderLayout.CENTER);
    userTable.setAutoResizeMode(JTable.AUTO_RESIZE_ALL_COLUMNS);

    JPanel tableFooter = new JPanel(new BorderLayout());
    tableFooter.setBackground(ChatTheme.SURFACE_WHITE);
    tableFooter.setBorder(
        BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(0, 1, 1, 1, ChatTheme.BORDER),
            BorderFactory.createEmptyBorder(8, 14, 8, 14)));
    countSummaryLabel.setFont(ChatTheme.FONT_SMALL);
    countSummaryLabel.setForeground(ChatTheme.TEXT_SECONDARY);
    tableFooter.add(countSummaryLabel, BorderLayout.WEST);

    JPanel pager = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
    pager.setOpaque(false);
    pageLabel.setFont(ChatTheme.FONT_SMALL);
    pageLabel.setForeground(ChatTheme.TEXT_SECONDARY);
    prevPageBtn.addActionListener(
        e -> {
          if (currentPage > 0) {
            currentPage--;
            refreshTableData();
          }
        });
    nextPageBtn.addActionListener(
        e -> {
          if (currentPage + 1 < totalPages) {
            currentPage++;
            refreshTableData();
          }
        });
    pager.add(prevPageBtn);
    pager.add(pageLabel);
    pager.add(nextPageBtn);
    tableFooter.add(pager, BorderLayout.EAST);
    updatePaginationControls();

    card.add(tableFooter, BorderLayout.SOUTH);
    return card;
  }

  private JPanel buildBottomActionBar() {
    JPanel bar = new JPanel(new BorderLayout(0, 6));
    bar.setBackground(ChatTheme.SIDEBAR_BG);
    bar.setBorder(BorderFactory.createEmptyBorder(10, 16, 10, 16));

    selectedUserLabel.setFont(ChatTheme.FONT_BODY_BOLD);
    selectedUserLabel.setForeground(Color.WHITE);

    JPanel actionButtons =
        new JPanel(AdminUIComponents.createWrapFlowLayout(FlowLayout.RIGHT, 8, 2));
    actionButtons.setOpaque(false);

    JButton editBtn = ChatTheme.createSecondaryButton("Edit Profile");
    editBtn.addActionListener(
        e -> getSelectedUser().ifPresent(this::showAddOrEditUserDialog));

    lockToggleBtn.addActionListener(e -> handleLockToggle());

    resetPassBtn.addActionListener(e -> handlePasswordReset());

    deleteBtn.addActionListener(e -> handleDeleteUser());

    JButton historyBtn = ChatTheme.createPrimaryButton("View History & Network");
    historyBtn.addActionListener(e -> handleViewHistoryAndFriends());

    actionButtons.add(editBtn);
    actionButtons.add(lockToggleBtn);
    actionButtons.add(resetPassBtn);
    actionButtons.add(deleteBtn);
    actionButtons.add(historyBtn);

    bar.add(selectedUserLabel, BorderLayout.NORTH);
    bar.add(actionButtons, BorderLayout.CENTER);
    return bar;
  }

  private void wireEvents() {
    searchField
        .getDocument()
        .addDocumentListener(
            new DocumentListener() {
              @Override
              public void insertUpdate(DocumentEvent e) {
                reloadFromFirstPage();
              }

              @Override
              public void removeUpdate(DocumentEvent e) {
                reloadFromFirstPage();
              }

              @Override
              public void changedUpdate(DocumentEvent e) {
                reloadFromFirstPage();
              }
            });

    statusCombo.addActionListener(e -> reloadFromFirstPage());
    sortCombo.addActionListener(e -> reloadFromFirstPage());

    userTable
        .getSelectionModel()
        .addListSelectionListener(
            e -> {
              if (!e.getValueIsAdjusting()) {
                updateSelectedUserBanner();
              }
            });

    setupTableContextMenu();
  }

  private void setupTableContextMenu() {
    JPopupMenu contextMenu = new JPopupMenu();
    JMenuItem editItem = new JMenuItem("Edit User Profile");
    JMenuItem historyItem = new JMenuItem("View Login History & Friends");

    editItem.addActionListener(
        e -> getSelectedUser().ifPresent(this::showAddOrEditUserDialog));
    lockContextItem.addActionListener(e -> handleLockToggle());
    resetContextItem.addActionListener(e -> handlePasswordReset());
    deleteContextItem.addActionListener(e -> handleDeleteUser());
    historyItem.addActionListener(e -> handleViewHistoryAndFriends());

    contextMenu.add(editItem);
    contextMenu.add(lockContextItem);
    contextMenu.add(resetContextItem);
    contextMenu.addSeparator();
    contextMenu.add(deleteContextItem);
    contextMenu.addSeparator();
    contextMenu.add(historyItem);

    userTable.addMouseListener(
        new MouseAdapter() {
          @Override
          public void mousePressed(MouseEvent e) {
            handlePopup(e);
          }

          @Override
          public void mouseReleased(MouseEvent e) {
            handlePopup(e);
          }

          private void handlePopup(MouseEvent e) {
            if (e.isPopupTrigger()) {
              int row = userTable.rowAtPoint(e.getPoint());
              if (row >= 0 && row < userTable.getRowCount()) {
                userTable.setRowSelectionInterval(row, row);
              }
              contextMenu.show(e.getComponent(), e.getX(), e.getY());
            }
          }
        });
  }

  public void refreshTableData() {
    String selectedUsername =
        getSelectedUserWithoutPrompt().map(AdminUser::getUsername).orElse(null);

    String query =
        searchField.getText() == null ? "" : searchField.getText().trim();
    String statusFilter = (String) statusCombo.getSelectedItem();
    int sortIdx = sortCombo.getSelectedIndex();

    if (!isConnected()) {
      loadedUsers.clear();
      tableModel.setRowCount(0);
      totalPages = 0;
      currentPage = 0;
      updatePaginationControls();
      updateSelectedUserBanner();
      countSummaryLabel.setText(NOT_CONNECTED_MESSAGE);
      return;
    }

    AccountStatus status = null;
    if ("Active".equalsIgnoreCase(statusFilter)) {
      status = AccountStatus.ACTIVE;
    } else if ("Locked".equalsIgnoreCase(statusFilter)) {
      status = AccountStatus.LOCKED;
    } else if ("Deleted".equalsIgnoreCase(statusFilter)) {
      status = AccountStatus.DELETED;
    }

    SortSpec sortSpec =
        switch (sortIdx) {
          case 1 -> new SortSpec("createdAt", SortDirection.ASC);
          case 2 -> new SortSpec("name", SortDirection.ASC);
          case 3 -> new SortSpec("name", SortDirection.DESC);
          default -> new SortSpec("createdAt", SortDirection.DESC);
        };

    AdminUserFilter filter =
        new AdminUserFilter(
            query.isEmpty() ? null : query,
            status,
            null,
            sortSpec,
            new PageRequest(currentPage, PAGE_SIZE));
    int requestedPage = currentPage;

    socketClient
        .sendAsync(ActionType.ADMIN_LIST_USERS, filter)
        .orTimeout(RESPONSE_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .whenComplete(
            (response, ex) ->
                SwingUtilities.invokeLater(
                    () -> {
                      if (ex != null) {
                        countSummaryLabel.setText("Error loading users: " + ex.getMessage());
                        return;
                      }
                      if (response == null || !response.success() || response.data() == null) {
                        String msg = response != null ? response.message() : "Unknown error";
                        countSummaryLabel.setText("Server error: " + msg);
                        return;
                      }
                      try {
                        PageResult<AdminUserInfo> page =
                            mapper.convertValue(
                                response.data(),
                                new TypeReference<PageResult<AdminUserInfo>>() {});
                        if (requestedPage != currentPage) {
                          return; // the user moved to another page meanwhile
                        }
                        totalPages = page.totalPages();
                        if (currentPage > 0 && currentPage >= totalPages) {
                          // The last page became empty, for example after a delete.
                          currentPage = Math.max(0, totalPages - 1);
                          refreshTableData();
                          return;
                        }
                        updatePaginationControls();
                        loadedUsers.clear();
                        if (page.items() != null) {
                          for (AdminUserInfo info : page.items()) {
                            loadedUsers.add(toAdminUser(info));
                          }
                        }
                        renderUsersToTable(loadedUsers, page.totalItems(), selectedUsername);
                      } catch (Exception parseEx) {
                        countSummaryLabel.setText("Data parsing error");
                      }
                    }));
  }

  private void renderUsersToTable(
      List<AdminUser> users, long totalCount, String selectedUsername) {
    tableModel.setRowCount(0);
    int rowToSelect = -1;
    for (int i = 0; i < users.size(); i++) {
      AdminUser u = users.get(i);
      tableModel.addRow(
          new Object[] {
            u.getId(),
            "@" + u.getUsername(),
            u.getFullName(),
            u.getEmail(),
            u.getGender(),
            u.getDateOfBirth().format(ChatTheme.DATE_FMT),
            u.getAddress(),
            u.getCreatedAt().format(ChatTheme.DATETIME_FMT),
            u.getStatusText()
          });
      if (selectedUsername != null && u.getUsername().equalsIgnoreCase(selectedUsername)) {
        rowToSelect = i;
      }
    }

    countSummaryLabel.setText("Showing " + users.size() + " of " + totalCount + " total user accounts");

    if (rowToSelect >= 0) {
      userTable.setRowSelectionInterval(rowToSelect, rowToSelect);
    } else if (tableModel.getRowCount() > 0) {
      userTable.setRowSelectionInterval(0, 0);
    }
    updateSelectedUserBanner();
  }

  private AdminUser toAdminUser(AdminUserInfo info) {
    UserAccountDetail acc = info.account();
    UserSummary sum = acc.summary();
    LocalDateTime created =
        acc.createdAt() != null
            ? acc.createdAt().atZoneSameInstant(ZoneId.of("Asia/Ho_Chi_Minh")).toLocalDateTime()
            : LocalDateTime.now();
    AccountStatus accountStatus = sum.accountStatus();
    return new AdminUser(
        String.valueOf(sum.userId()),
        sum.username(),
        sum.fullName(),
        acc.email(),
        acc.address(),
        acc.dateOfBirth(),
        AdminUIComponents.formatGender(acc.gender()),
        created,
        accountStatus,
        0,
        0,
        0,
        0,
        0);
  }

  private void updateSelectedUserBanner() {
    Optional<AdminUser> selected = getSelectedUserWithoutPrompt();
    if (selected.isPresent()) {
      AdminUser u = selected.get();
      String selectedUserText =
          "SELECTED: @"
              + u.getUsername()
              + " ("
              + u.getFullName()
              + " • "
              + u.getId()
              + " • "
              + u.getStatusText()
              + ")";
      selectedUserLabel.setText(selectedUserText);
      selectedUserLabel.setToolTipText(selectedUserText);
      boolean deleted = u.isDeleted();
      lockToggleBtn.setText(u.isLocked() ? "Unlock Account" : "Lock Account");
      lockToggleBtn.setEnabled(!deleted);
      resetPassBtn.setEnabled(!deleted);
      deleteBtn.setEnabled(!deleted);
      lockContextItem.setEnabled(!deleted);
      resetContextItem.setEnabled(!deleted);
      deleteContextItem.setEnabled(!deleted);
    } else {
      selectedUserLabel.setText("SELECTED: None (Select a row to manage account)");
      selectedUserLabel.setToolTipText(null);
      lockToggleBtn.setText("Lock / Unlock");
      lockToggleBtn.setEnabled(false);
      resetPassBtn.setEnabled(false);
      deleteBtn.setEnabled(false);
      lockContextItem.setEnabled(false);
      resetContextItem.setEnabled(false);
      deleteContextItem.setEnabled(false);
    }
  }

  private Optional<AdminUser> getSelectedUserWithoutPrompt() {
    int row = userTable.getSelectedRow();
    if (row < 0 || row >= loadedUsers.size()) {
      return Optional.empty();
    }
    return Optional.of(loadedUsers.get(row));
  }

  private Optional<AdminUser> getSelectedUser() {
    Optional<AdminUser> selected = getSelectedUserWithoutPrompt();
    if (selected.isEmpty()) {
      JOptionPane.showMessageDialog(
          this,
          "Please select a user account from the table first.",
          "No User Selected",
          JOptionPane.WARNING_MESSAGE);
    }
    return selected;
  }

  private void showAddOrEditUserDialog(AdminUser existingUser) {
    boolean isEdit = existingUser != null;
    Frame owner = (Frame) SwingUtilities.getWindowAncestor(this);
    JDialog dialog =
        new JDialog(owner, isEdit ? "Edit User Profile" : "Add New User Account", true);
    dialog.setSize(460, isEdit ? 440 : 490);
    dialog.setLocationRelativeTo(this);

    JPanel form = new JPanel(new GridBagLayout());
    form.setBackground(ChatTheme.SURFACE_WHITE);
    form.setBorder(BorderFactory.createEmptyBorder(18, 24, 18, 24));

    JTextField usernameInput = new JTextField(isEdit ? existingUser.getUsername() : "", 20);
    usernameInput.setEnabled(!isEdit);
    JPasswordField passwordInput = new JPasswordField(20);
    JTextField fullNameInput = new JTextField(isEdit ? existingUser.getFullName() : "", 20);
    JTextField emailInput = new JTextField(isEdit ? existingUser.getEmail() : "", 20);
    JTextField addressInput = new JTextField(isEdit ? existingUser.getAddress() : "TP.HCM", 20);
    JTextField dobInput =
        AdminUIComponents.createDateField(
            isEdit ? existingUser.getDateOfBirth().format(ChatTheme.DATE_FMT) : "2002-01-15");
    JComboBox<String> genderInput = new JComboBox<>(new String[] {"Male", "Female", "Other"});
    if (isEdit) {
      genderInput.setSelectedItem(AdminUIComponents.formatGender(parseGender(existingUser.getGender())));
    }

    JPanel dobRow = new JPanel(new BorderLayout(4, 0));
    dobRow.setOpaque(false);
    dobRow.add(dobInput, BorderLayout.CENTER);
    dobRow.add(AdminUIComponents.createCalendarButton(dobInput, null), BorderLayout.EAST);

    List<String> labels = new ArrayList<>();
    List<java.awt.Component> fields = new ArrayList<>();

    labels.add("Username (*):");
    fields.add(usernameInput);

    if (!isEdit) {
      labels.add("Password (*):");
      fields.add(passwordInput);
    }

    labels.add("Full Name (*):");
    fields.add(fullNameInput);

    labels.add("Email Address (*):");
    fields.add(emailInput);

    labels.add("Address (*):");
    fields.add(addressInput);

    labels.add("Date of Birth (YYYY-MM-DD):");
    fields.add(dobRow);

    labels.add("Gender:");
    fields.add(genderInput);

    GridBagConstraints gbc = new GridBagConstraints();
    gbc.insets = new Insets(6, 6, 6, 6);
    gbc.fill = GridBagConstraints.HORIZONTAL;
    for (int i = 0; i < labels.size(); i++) {
      gbc.gridx = 0;
      gbc.gridy = i;
      gbc.weightx = 0.35;
      JLabel lbl = new JLabel(labels.get(i));
      lbl.setFont(ChatTheme.FONT_BODY_BOLD);
      form.add(lbl, gbc);

      gbc.gridx = 1;
      gbc.weightx = 0.65;
      if (fields.get(i) != dobInput) {
        fields.get(i).setFont(ChatTheme.FONT_BODY);
      }
      form.add(fields.get(i), gbc);
    }

    JPanel footer = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 10));
    footer.setBackground(ChatTheme.CANVAS_BG);
    footer.setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, ChatTheme.BORDER));

    JButton cancelBtn = ChatTheme.createSecondaryButton("Cancel");
    cancelBtn.addActionListener(e -> dialog.dispose());

    JButton saveBtn =
        ChatTheme.createPrimaryButton(isEdit ? "Save Changes" : "Create Account");

    saveBtn.addActionListener(
        e -> {
          String username = usernameInput.getText().trim();
          String password = new String(passwordInput.getPassword()).trim();
          String fullName = fullNameInput.getText().trim();
          String email = emailInput.getText().trim();
          String address = addressInput.getText().trim();
          String dobStr = dobInput.getText().trim();
          String genderStr = String.valueOf(genderInput.getSelectedItem());

          if (username.isEmpty()
              || (!isEdit && password.isEmpty())
              || fullName.isEmpty()
              || email.isEmpty()
              || address.isEmpty()
              || AdminUIComponents.isDateMaskBlank(dobStr)) {
            JOptionPane.showMessageDialog(
                dialog,
                "All fields marked with (*) are required.",
                "Validation Error",
                JOptionPane.ERROR_MESSAGE);
            return;
          }
          if (!isEdit && password.length() < 6) {
            JOptionPane.showMessageDialog(
                dialog,
                "Password must be at least 6 characters long.",
                "Validation Error",
                JOptionPane.ERROR_MESSAGE);
            return;
          }
          if (!email.contains("@")) {
            JOptionPane.showMessageDialog(
                dialog,
                "Please enter a valid email address containing '@'.",
                "Validation Error",
                JOptionPane.ERROR_MESSAGE);
            return;
          }
          LocalDate dob;
          try {
            if (!AdminUIComponents.isDateMaskComplete(dobStr)) {
              throw new DateTimeParseException("Incomplete date mask", dobStr, 0);
            }
            dob = LocalDate.parse(dobStr, ChatTheme.DATE_INPUT_FMT);
            if (!dob.isBefore(LocalDate.now())) {
              AdminUIComponents.setDateFieldError(
                  dobInput, true, "Date of birth must be in the past");
              JOptionPane.showMessageDialog(
                  dialog,
                  "Date of birth must be in the past.",
                  "Validation Error",
                  JOptionPane.ERROR_MESSAGE);
              return;
            }
            AdminUIComponents.setDateFieldError(dobInput, false, null);
          } catch (DateTimeParseException ex) {
            AdminUIComponents.setDateFieldError(
                dobInput, true, "Invalid calendar date: " + dobStr);
            JOptionPane.showMessageDialog(
                dialog,
                "Invalid Date of Birth ('"
                    + dobStr
                    + "'). Please enter a valid calendar date in YYYY-MM-DD format.",
                "Validation Error",
                JOptionPane.ERROR_MESSAGE);
            return;
          }

          Gender genderEnum = parseGender(genderStr);

          if (socketClient != null && socketClient.isConnected()) {
            if (isEdit) {
              long userId = Long.parseLong(existingUser.getId());
              UpdateProfileRequest profile =
                  new UpdateProfileRequest(fullName, email, address, dob, genderEnum);
              AdminUpdateUserRequest req =
                  new AdminUpdateUserRequest(userId, profile, UserRole.USER);
              socketClient
                  .sendAsync(ActionType.ADMIN_UPDATE_USER, req)
                  .orTimeout(RESPONSE_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                  .whenComplete(
                      (response, ex) ->
                          SwingUtilities.invokeLater(
                              () -> {
                                if (ex != null) {
                                  JOptionPane.showMessageDialog(
                                      dialog,
                                      "Network error: " + ex.getMessage(),
                                      "Error",
                                      JOptionPane.ERROR_MESSAGE);
                                  return;
                                }
                                if (response != null && response.success()) {
                                  dialog.dispose();
                                  JOptionPane.showMessageDialog(
                                      this,
                                      "User profile updated successfully.",
                                      "Success",
                                      JOptionPane.INFORMATION_MESSAGE);
                                  refreshTableData();
                                } else {
                                  String msg =
                                      response != null ? response.message() : "Update failed";
                                  JOptionPane.showMessageDialog(
                                      dialog, msg, "Error", JOptionPane.ERROR_MESSAGE);
                                }
                              }));
            } else {
              RegisterRequest register =
                  new RegisterRequest(
                      username, password, email, fullName, address, dob, genderEnum);
              AdminCreateUserRequest req = new AdminCreateUserRequest(register, UserRole.USER);
              socketClient
                  .sendAsync(ActionType.ADMIN_CREATE_USER, req)
                  .orTimeout(RESPONSE_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                  .whenComplete(
                      (response, ex) ->
                          SwingUtilities.invokeLater(
                              () -> {
                                if (ex != null) {
                                  JOptionPane.showMessageDialog(
                                      dialog,
                                      "Network error: " + ex.getMessage(),
                                      "Error",
                                      JOptionPane.ERROR_MESSAGE);
                                  return;
                                }
                                if (response != null && response.success()) {
                                  dialog.dispose();
                                  JOptionPane.showMessageDialog(
                                      this,
                                      "User account @" + username + " created successfully.",
                                      "Success",
                                      JOptionPane.INFORMATION_MESSAGE);
                                  refreshTableData();
                                } else {
                                  String msg =
                                      response != null ? response.message() : "Creation failed";
                                  JOptionPane.showMessageDialog(
                                      dialog, msg, "Error", JOptionPane.ERROR_MESSAGE);
                                }
                              }));
            }
          } else {
            showNotConnected(dialog);
          }
        });

    footer.add(cancelBtn);
    footer.add(saveBtn);

    dialog.setLayout(new BorderLayout());
    dialog.add(form, BorderLayout.CENTER);
    dialog.add(footer, BorderLayout.SOUTH);
    dialog.setVisible(true);
  }

  private Gender parseGender(String str) {
    if (str == null) return Gender.OTHER;
    try {
      return Gender.valueOf(str.trim().toUpperCase());
    } catch (Exception e) {
      return Gender.OTHER;
    }
  }

  private void handleLockToggle() {
    getSelectedUser()
        .ifPresent(
            user -> {
              if (user.isDeleted()) {
                JOptionPane.showMessageDialog(
                    this,
                    "Cannot change lock status of a deactivated account.",
                    "Account Deactivated",
                    JOptionPane.WARNING_MESSAGE);
                return;
              }
              long userId;
              try {
                userId = Long.parseLong(user.getId());
              } catch (NumberFormatException ex) {
                userId = -1;
              }

              if (socketClient != null && socketClient.isConnected() && userId > 0) {
                AccountStatus newStatus =
                    user.isLocked() ? AccountStatus.ACTIVE : AccountStatus.LOCKED;
                AccountStatusUpdate update = new AccountStatusUpdate(userId, newStatus);
                socketClient
                    .sendAsync(ActionType.ADMIN_SET_ACCOUNT_STATUS, update)
                    .orTimeout(RESPONSE_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                    .whenComplete(
                        (response, ex) ->
                            SwingUtilities.invokeLater(
                                () -> {
                                  if (ex != null) {
                                    JOptionPane.showMessageDialog(
                                        this,
                                        "Network error: " + ex.getMessage(),
                                        "Error",
                                        JOptionPane.ERROR_MESSAGE);
                                    return;
                                  }
                                  if (response != null && response.success()) {
                                    JOptionPane.showMessageDialog(
                                        this,
                                        "Account @" + user.getUsername() + " is now " + newStatus + ".",
                                        "Account Status Updated",
                                        JOptionPane.INFORMATION_MESSAGE);
                                    refreshTableData();
                                  } else {
                                    String msg =
                                        response != null ? response.message() : "Failed to update status";
                                    JOptionPane.showMessageDialog(
                                        this, msg, "Error", JOptionPane.ERROR_MESSAGE);
                                  }
                                }));
              } else {
                showNotConnected(this);
              }
            });
  }

  private void handlePasswordReset() {
    getSelectedUser()
        .ifPresent(
            user -> {
              if (user.isDeleted()) {
                JOptionPane.showMessageDialog(
                    this,
                    "Cannot reset password for a deactivated account.",
                    "Account Deactivated",
                    JOptionPane.WARNING_MESSAGE);
                return;
              }
              JPasswordField newPassField = new JPasswordField(18);
              int result =
                  JOptionPane.showConfirmDialog(
                      this,
                      new Object[] {
                        "Enter new password for @"
                            + user.getUsername()
                            + " ("
                            + user.getFullName()
                            + "):",
                        newPassField
                      },
                      "Update / Reset User Password",
                      JOptionPane.OK_CANCEL_OPTION,
                      JOptionPane.PLAIN_MESSAGE);
              if (result == JOptionPane.OK_OPTION) {
                String newPass = new String(newPassField.getPassword()).trim();
                if (newPass.length() < 6) {
                  JOptionPane.showMessageDialog(
                      this,
                      "Password must be at least 6 characters long.",
                      "Invalid Password",
                      JOptionPane.ERROR_MESSAGE);
                  return;
                }

                long userId;
                try {
                  userId = Long.parseLong(user.getId());
                } catch (NumberFormatException ex) {
                  userId = -1;
                }

                if (socketClient != null && socketClient.isConnected() && userId > 0) {
                  AdminPasswordResetRequest req = new AdminPasswordResetRequest(userId, newPass);
                  socketClient
                      .sendAsync(ActionType.ADMIN_RESET_PASSWORD, req)
                      .orTimeout(RESPONSE_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                      .whenComplete(
                          (response, ex) ->
                              SwingUtilities.invokeLater(
                                  () -> {
                                    if (ex != null) {
                                      JOptionPane.showMessageDialog(
                                          this,
                                          "Network error: " + ex.getMessage(),
                                          "Error",
                                          JOptionPane.ERROR_MESSAGE);
                                      return;
                                    }
                                    if (response != null && response.success()) {
                                      JOptionPane.showMessageDialog(
                                          this,
                                          "Password for @"
                                              + user.getUsername()
                                              + " has been updated successfully.",
                                          "Password Updated",
                                          JOptionPane.INFORMATION_MESSAGE);
                                      refreshTableData();
                                    } else {
                                      String msg =
                                          response != null ? response.message() : "Failed to reset password";
                                      JOptionPane.showMessageDialog(
                                          this, msg, "Error", JOptionPane.ERROR_MESSAGE);
                                    }
                                  }));
                } else {
                  showNotConnected(this);
                }
              }
            });
  }

  private void handleDeleteUser() {
    getSelectedUser()
        .ifPresent(
            user -> {
              if (user.isDeleted()) {
                JOptionPane.showMessageDialog(
                    this,
                    "Account @" + user.getUsername() + " is already deactivated.",
                    "Already Deactivated",
                    JOptionPane.INFORMATION_MESSAGE);
                return;
              }
              int confirm =
                  JOptionPane.showConfirmDialog(
                      this,
                      "Are you sure you want to deactivate user account @"
                          + user.getUsername()
                          + " ("
                          + user.getFullName()
                          + ")? The account will be soft-deleted, not permanently erased.",
                      "Confirm Account Deactivation",
                      JOptionPane.YES_NO_OPTION,
                      JOptionPane.WARNING_MESSAGE);
              if (confirm == JOptionPane.YES_OPTION) {
                long userId;
                try {
                  userId = Long.parseLong(user.getId());
                } catch (NumberFormatException ex) {
                  userId = -1;
                }

                if (socketClient != null && socketClient.isConnected() && userId > 0) {
                  UserTarget target = new UserTarget(userId);
                  socketClient
                      .sendAsync(ActionType.ADMIN_DELETE_USER, target)
                      .orTimeout(RESPONSE_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                      .whenComplete(
                          (response, ex) ->
                              SwingUtilities.invokeLater(
                                  () -> {
                                    if (ex != null) {
                                      JOptionPane.showMessageDialog(
                                          this,
                                          "Network error: " + ex.getMessage(),
                                          "Error",
                                          JOptionPane.ERROR_MESSAGE);
                                      return;
                                    }
                                    if (response != null && response.success()) {
                                      JOptionPane.showMessageDialog(
                                          this,
                                          "Account @" + user.getUsername() + " has been deactivated.",
                                          "Account Deactivated",
                                          JOptionPane.INFORMATION_MESSAGE);
                                      refreshTableData();
                                    } else {
                                      String msg =
                                          response != null ? response.message() : "Failed to delete user";
                                      JOptionPane.showMessageDialog(
                                          this, msg, "Error", JOptionPane.ERROR_MESSAGE);
                                    }
                                  }));
                } else {
                  showNotConnected(this);
                }
              }
            });
  }

  private void handleViewHistoryAndFriends() {
    getSelectedUser()
        .ifPresent(
            user -> {
              if (historyInspectorCallback != null) {
                historyInspectorCallback.accept(user);
              } else {
                Frame owner = (Frame) SwingUtilities.getWindowAncestor(this);
                UserDetailHistoryDialog dialog = new UserDetailHistoryDialog(owner, user);
                dialog.setVisible(true);
              }
            });
  }
}
