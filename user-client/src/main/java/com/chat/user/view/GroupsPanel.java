package com.chat.user.view;

import com.chat.common.ui.ChatTheme;
import com.chat.user.model.GroupConversation;
import com.chat.user.model.UserProfile;
import com.chat.user.controller.GroupChatController;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.BiPredicate;
import java.util.function.Consumer;
import java.util.concurrent.CompletionException;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.SwingConstants;

public final class GroupsPanel extends JPanel {
  private final UserProfile currentUser;
  private final List<GroupConversation> groups;
  private final List<UserProfile> directory;
  private final Set<String> blockedUsernames;
  private final BiPredicate<GroupConversation, GroupMembersDialog.MemberAction>
      memberConfirmationHandler;
  private final Consumer<GroupConversation> openChatHandler;
  private final GroupChatController remoteController;
  private final JPanel groupList = new JPanel();

  public GroupsPanel(
      UserProfile currentUser,
      List<GroupConversation> groups,
      List<UserProfile> directory,
      Set<String> blockedUsernames,
      BiPredicate<GroupConversation, GroupMembersDialog.MemberAction> memberConfirmationHandler,
      Consumer<GroupConversation> openChatHandler) {
    this(
        currentUser,
        groups,
        directory,
        blockedUsernames,
        memberConfirmationHandler,
        openChatHandler,
        null);
  }

  public GroupsPanel(
      UserProfile currentUser,
      List<GroupConversation> groups,
      List<UserProfile> directory,
      Set<String> blockedUsernames,
      BiPredicate<GroupConversation, GroupMembersDialog.MemberAction> memberConfirmationHandler,
      Consumer<GroupConversation> openChatHandler,
      GroupChatController remoteController) {
    super(new BorderLayout(ChatTheme.SPACE_MD, ChatTheme.SPACE_MD));
    this.currentUser = Objects.requireNonNull(currentUser, "currentUser");
    this.groups = new ArrayList<>(Objects.requireNonNull(groups, "groups"));
    this.directory = new ArrayList<>(Objects.requireNonNull(directory, "directory"));
    this.blockedUsernames = Objects.requireNonNull(blockedUsernames, "blockedUsernames");
    this.memberConfirmationHandler =
        Objects.requireNonNull(memberConfirmationHandler, "memberConfirmationHandler");
    this.openChatHandler = Objects.requireNonNull(openChatHandler, "openChatHandler");
    this.remoteController = remoteController;
    buildContent();
    renderGroups();
    if (remoteController != null) {
      refreshGroups();
    }
  }

  public static List<GroupConversation> createSampleGroups(
      UserProfile currentUser, List<UserProfile> directory) {
    UserProfile other =
        directory.stream()
            .filter(profile -> !profile.username().equalsIgnoreCase(currentUser.username()))
            .findFirst()
            .orElseThrow(() -> new IllegalArgumentException("Sample group needs another user"));
    return List.of(
        new GroupConversation(
            "group-design-team",
            "Design Team",
            List.of(
                new com.chat.user.model.GroupMember(
                    currentUser, com.chat.user.model.GroupMember.Role.ADMIN),
                new com.chat.user.model.GroupMember(
                    other, com.chat.user.model.GroupMember.Role.MEMBER)),
            List.of()));
  }

  List<GroupConversation> getGroups() {
    return List.copyOf(groups);
  }

  void addGroup(GroupConversation group) {
    Objects.requireNonNull(group, "group");
    if (groups.stream().anyMatch(existing -> existing.groupId().equals(group.groupId()))) {
      return;
    }
    groups.add(group);
    renderGroups();
  }

  void renameGroup(GroupConversation group, String name) {
    Objects.requireNonNull(group, "group");
    group.rename(name);
    renderGroups();
  }

  public void refreshGroups() {
    if (remoteController == null) {
      return;
    }
    remoteController
        .listGroups()
        .whenComplete(
            (found, error) ->
                javax.swing.SwingUtilities.invokeLater(
                    () -> {
                      if (error != null) {
                        JOptionPane.showMessageDialog(
                            this,
                            failureMessage(error),
                            "Could not load groups",
                            JOptionPane.ERROR_MESSAGE);
                        return;
                      }
                      groups.clear();
                      groups.addAll(found);
                      renderGroups();
                    }));
  }

  public void startGroupCreationWith(UserProfile selectedMember) {
    openCreateDialog(List.of(Objects.requireNonNull(selectedMember, "selectedMember")));
  }

  private void buildContent() {
    setBackground(ChatTheme.CANVAS_BG);
    setBorder(BorderFactory.createEmptyBorder(
        ChatTheme.SPACE_MD, ChatTheme.SPACE_MD, ChatTheme.SPACE_MD, ChatTheme.SPACE_MD));
    JLabel title = new JLabel("Groups");
    title.setFont(ChatTheme.FONT_TITLE);
    title.setForeground(ChatTheme.TEXT_PRIMARY);
    JButton create = ChatTheme.createPrimaryButton("Create Group");
    create.addActionListener(event -> openCreateDialog());
    JPanel heading = new JPanel(new BorderLayout());
    heading.setOpaque(false);
    heading.add(title, BorderLayout.WEST);
    heading.add(create, BorderLayout.EAST);
    groupList.setLayout(new javax.swing.BoxLayout(groupList, javax.swing.BoxLayout.Y_AXIS));
    groupList.setBackground(ChatTheme.CANVAS_BG);
    JScrollPane scroll = new JScrollPane(groupList);
    scroll.setBorder(BorderFactory.createEmptyBorder());
    scroll.getViewport().setBackground(ChatTheme.CANVAS_BG);
    add(heading, BorderLayout.NORTH);
    add(scroll, BorderLayout.CENTER);
  }

  private void openCreateDialog() {
    openCreateDialog(List.of());
  }

  private void openCreateDialog(List<UserProfile> preselectedMembers) {
    List<UserProfile> allowedDirectory =
        directory.stream().filter(profile -> !isBlocked(profile.username())).toList();
    CreateGroupDialog dialog =
        new CreateGroupDialog(
            currentUser,
            allowedDirectory,
            preselectedMembers,
            this::addGroup,
            remoteController);
    dialog.createDialog(javax.swing.SwingUtilities.getWindowAncestor(this)).setVisible(true);
  }

  private void renderGroups() {
    groupList.removeAll();
    if (groups.isEmpty()) {
      JLabel empty = new JLabel("No groups yet.", SwingConstants.CENTER);
      empty.setFont(ChatTheme.FONT_BODY);
      empty.setForeground(ChatTheme.TEXT_MUTED);
      groupList.add(empty);
    } else {
      for (GroupConversation group : groups) {
        groupList.add(createGroupRow(group));
        groupList.add(javax.swing.Box.createVerticalStrut(ChatTheme.SPACE_SM));
      }
    }
    groupList.revalidate();
    groupList.repaint();
  }

  private JPanel createGroupRow(GroupConversation group) {
    JPanel row = ChatTheme.createCardPanel();
    row.setLayout(new BorderLayout(ChatTheme.SPACE_MD, ChatTheme.SPACE_MD));
    JLabel info = new JLabel(
        group.name() + "  •  " + group.members().size() + " members");
    info.setFont(ChatTheme.FONT_BODY_BOLD);
    info.setForeground(ChatTheme.TEXT_PRIMARY);
    JButton chat = ChatTheme.createPrimaryButton("Open Chat");
    chat.addActionListener(event -> openChatHandler.accept(group));
    JButton members = ChatTheme.createSecondaryButton("Members");
    members.addActionListener(event -> openMembersDialog(group));
    JButton rename = ChatTheme.createSecondaryButton("Rename");
    rename.addActionListener(event -> promptRename(group));
    rename.setEnabled(remoteController == null || isCurrentUserAdmin(group));
    JButton leave = ChatTheme.createDangerButton("Leave");
    leave.addActionListener(event -> leaveGroup(group));
    JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT));
    actions.setOpaque(false);
    actions.add(chat);
    actions.add(members);
    actions.add(rename);
    if (remoteController != null) {
      actions.add(leave);
    }
    row.add(info, BorderLayout.CENTER);
    row.add(actions, BorderLayout.EAST);
    Dimension preferred = row.getPreferredSize();
    row.setMaximumSize(new Dimension(Integer.MAX_VALUE, preferred.height));
    return row;
  }

  private void openMembersDialog(GroupConversation group) {
    GroupMembersDialog dialog =
        new GroupMembersDialog(
            group,
            currentUser,
            directory.stream().filter(profile -> !isBlocked(profile.username())).toList(),
            (member, action) -> memberConfirmationHandler.test(group, action),
            remoteController);
    dialog.createDialog(javax.swing.SwingUtilities.getWindowAncestor(this)).setVisible(true);
  }

  private void promptRename(GroupConversation group) {
    String name =
        JOptionPane.showInputDialog(this, "Enter a new group name:", group.name());
    if (name == null) {
      return;
    }
    try {
      if (remoteController != null) {
        remoteController
            .renameGroup(Long.parseLong(group.groupId()), name)
            .whenComplete(
                (updated, error) ->
                    javax.swing.SwingUtilities.invokeLater(
                        () -> {
                          if (error != null) {
                            JOptionPane.showMessageDialog(
                                this,
                                failureMessage(error),
                                "Could not rename group",
                                JOptionPane.ERROR_MESSAGE);
                            return;
                          }
                          remoteController.replaceGroup(group, updated);
                          group.rename(updated.name());
                          renderGroups();
                        }));
        return;
      }
      renameGroup(group, name);
    } catch (IllegalArgumentException exception) {
      JOptionPane.showMessageDialog(
          this, exception.getMessage(), "Invalid Group Name", JOptionPane.WARNING_MESSAGE);
    }
  }

  private boolean isBlocked(String username) {
    return blockedUsernames.stream().anyMatch(blocked -> blocked.equalsIgnoreCase(username));
  }

  private boolean isCurrentUserAdmin(GroupConversation group) {
    return group.members().stream()
        .anyMatch(
            member ->
                member.user().username().equalsIgnoreCase(currentUser.username())
                    && member.role() == com.chat.user.model.GroupMember.Role.ADMIN);
  }

  private void leaveGroup(GroupConversation group) {
    if (JOptionPane.showConfirmDialog(
            this,
            "Leave the group \"" + group.name() + "\"?",
            "Leave Group",
            JOptionPane.YES_NO_OPTION)
        != JOptionPane.YES_OPTION) {
      return;
    }
    remoteController
        .leaveGroup(Long.parseLong(group.groupId()))
        .whenComplete(
            (ignored, error) ->
                javax.swing.SwingUtilities.invokeLater(
                    () -> {
                      if (error != null) {
                        JOptionPane.showMessageDialog(
                            this,
                            failureMessage(error),
                            "Could not leave group",
                            JOptionPane.ERROR_MESSAGE);
                        return;
                      }
                      groups.remove(group);
                      renderGroups();
                    }));
  }

  private static String failureMessage(Throwable error) {
    Throwable cause = error;
    while ((cause instanceof CompletionException || cause.getCause() != null)
        && cause.getCause() != null) {
      cause = cause.getCause();
    }
    return cause.getMessage() == null ? "The group request failed." : cause.getMessage();
  }
}
