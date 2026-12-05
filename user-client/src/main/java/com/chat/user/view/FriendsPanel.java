package com.chat.user.view;

import com.chat.common.dto.ResponseEnvelope;
import com.chat.common.dto.common.PageRequest;
import com.chat.common.dto.common.PageResult;
import com.chat.common.dto.social.FriendInfo;
import com.chat.common.dto.social.FriendListRequest;
import com.chat.common.dto.social.FriendRequestTarget;
import com.chat.common.dto.social.UserTarget;
import com.chat.common.dto.user.UserSearchRequest;
import com.chat.common.dto.user.UserSummary;
import com.chat.common.enums.ActionType;
import com.chat.common.enums.PresenceStatus;
import com.chat.common.ui.ChatTheme;
import com.chat.user.controller.FriendsController;
import com.chat.user.model.FriendEntry;
import com.chat.user.model.UserProfile;
import com.chat.user.network.SocketClient;
import com.fasterxml.jackson.core.JsonProcessingException;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.function.BiFunction;
import java.util.function.BiPredicate;
import java.util.function.Consumer;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

public final class FriendsPanel extends JPanel {
  public enum RelationshipAction {
    UNFRIEND,
    BLOCK
  }

  private static final int FRIENDS_PAGE_SIZE = 100;
  private static final int SEARCH_PAGE_SIZE = 50;

  private final SocketClient decoder;
  private final BiFunction<ActionType, Object, CompletableFuture<ResponseEnvelope>> requestSender;
  private final BiPredicate<FriendEntry, RelationshipAction> confirmationHandler;
  private final Consumer<FriendEntry> openChatHandler;
  private final Consumer<FriendEntry> createGroupHandler;
  private final Set<String> sharedFriendUsernames;
  private final FriendsController controller = new FriendsController();

  private final List<FriendEntry> friends = new ArrayList<>();
  private final List<UserSummary> userSearchResults = new ArrayList<>();
  private final List<UserSummary> blockedUsers = new ArrayList<>();
  private final Set<Long> sentRequestUserIds = new HashSet<>();
  private final Set<Long> onlineFriendIds = new HashSet<>();

  private final JTabbedPane tabs = new JTabbedPane();
  private final JTextField searchField = ChatTheme.createTextField(24);
  private final JCheckBox onlineOnly = new JCheckBox("Show online only");
  private final JButton refreshButton = ChatTheme.createSecondaryButton("Refresh");
  private final JLabel friendsFeedbackLabel = new JLabel(" ", SwingConstants.LEFT);
  private final JPanel friendList = new JPanel();

  private final JTextField userSearchField = ChatTheme.createTextField(24);
  private final JButton userSearchButton = ChatTheme.createPrimaryButton("Search");
  private final JLabel searchFeedbackLabel = new JLabel(" ", SwingConstants.LEFT);
  private final JPanel userSearchList = new JPanel();
  private final JPanel blockedUserList = new JPanel();
  private final JLabel blockedFeedbackLabel = new JLabel(" ", SwingConstants.LEFT);

  private final Timer filterRefreshTimer;
  private List<FriendEntry> visibleFriends = List.of();
  private long friendsRequestSeq;
  private long searchRequestSeq;
  private boolean hasLoadedFriends;
  private boolean hasSearchedUsers;

  public FriendsPanel(
      SocketClient socketClient,
      BiPredicate<FriendEntry, RelationshipAction> confirmationHandler,
      Consumer<FriendEntry> openChatHandler,
      Consumer<FriendEntry> createGroupHandler) {
    this(
        socketClient,
        socketClient == null
            ? (action, payload) ->
                CompletableFuture.failedFuture(
                    new IllegalStateException("Socket client is not configured"))
            : socketClient::sendAsync,
        confirmationHandler,
        openChatHandler,
        createGroupHandler,
        new HashSet<>());
  }

  public FriendsPanel(
      SocketClient socketClient,
      BiPredicate<FriendEntry, RelationshipAction> confirmationHandler,
      Consumer<FriendEntry> openChatHandler,
      Consumer<FriendEntry> createGroupHandler,
      Set<String> sharedFriendUsernames) {
    this(
        socketClient,
        socketClient == null
            ? (action, payload) ->
                CompletableFuture.failedFuture(
                    new IllegalStateException("Socket client is not configured"))
            : socketClient::sendAsync,
        confirmationHandler,
        openChatHandler,
        createGroupHandler,
        sharedFriendUsernames);
  }

  FriendsPanel(
      SocketClient socketClient,
      BiFunction<ActionType, Object, CompletableFuture<ResponseEnvelope>> requestSender,
      BiPredicate<FriendEntry, RelationshipAction> confirmationHandler,
      Consumer<FriendEntry> openChatHandler,
      Consumer<FriendEntry> createGroupHandler) {
    this(
        socketClient,
        requestSender,
        confirmationHandler,
        openChatHandler,
        createGroupHandler,
        new HashSet<>());
  }

  FriendsPanel(
      SocketClient socketClient,
      BiFunction<ActionType, Object, CompletableFuture<ResponseEnvelope>> requestSender,
      BiPredicate<FriendEntry, RelationshipAction> confirmationHandler,
      Consumer<FriendEntry> openChatHandler,
      Consumer<FriendEntry> createGroupHandler,
      Set<String> sharedFriendUsernames) {
    super(new BorderLayout(ChatTheme.SPACE_MD, ChatTheme.SPACE_MD));
    this.decoder = socketClient != null ? socketClient : new SocketClient();
    this.requestSender = Objects.requireNonNull(requestSender, "requestSender");
    this.confirmationHandler =
        Objects.requireNonNull(confirmationHandler, "confirmationHandler");
    this.openChatHandler = Objects.requireNonNull(openChatHandler, "openChatHandler");
    this.createGroupHandler = Objects.requireNonNull(createGroupHandler, "createGroupHandler");
    this.sharedFriendUsernames =
        Objects.requireNonNull(sharedFriendUsernames, "sharedFriendUsernames");
    this.filterRefreshTimer = new Timer(250, event -> refreshFriends());
    this.filterRefreshTimer.setRepeats(false);
    buildContent();
    renderFriends();
    renderSearchResults();
  }

  JTabbedPane getTabs() {
    return tabs;
  }

  JTextField getSearchField() {
    return searchField;
  }

  JCheckBox getOnlineOnlyToggle() {
    return onlineOnly;
  }

  JButton getRefreshButton() {
    return refreshButton;
  }

  JLabel getFriendsFeedbackLabel() {
    return friendsFeedbackLabel;
  }

  List<FriendEntry> getVisibleFriends() {
    return visibleFriends;
  }

  JTextField getUserSearchField() {
    return userSearchField;
  }

  JButton getUserSearchButton() {
    return userSearchButton;
  }

  JLabel getSearchFeedbackLabel() {
    return searchFeedbackLabel;
  }

  List<UserSummary> getUserSearchResults() {
    return List.copyOf(userSearchResults);
  }

  public void refreshFriends() {
    String raw = searchField.getText().trim();
    String query = raw.isEmpty() ? null : raw;
    long seq = ++friendsRequestSeq;
    boolean onlyOnline = onlineOnly.isSelected();
    showFriendsFeedback("Loading friends...", ChatTheme.TEXT_MUTED);
    requestSender
        .apply(
            onlyOnline ? ActionType.LIST_ONLINE_FRIENDS : ActionType.LIST_FRIENDS,
            new FriendListRequest(query, new PageRequest(0, FRIENDS_PAGE_SIZE)))
        .whenComplete(
            (response, error) ->
                SwingUtilities.invokeLater(
                    () -> handleFriendsListResponse(seq, onlyOnline, response, error)));
  }

  public void searchUsers() {
    String query = userSearchField.getText().trim();
    if (query.startsWith("@")) {
      query = query.substring(1).trim();
    }
    long seq = ++searchRequestSeq;
    showSearchFeedback(query.isEmpty() ? "Loading users..." : "Searching users...", ChatTheme.TEXT_MUTED);
    requestSender
        .apply(ActionType.SEARCH_USERS, new UserSearchRequest(query.isEmpty() ? null : query, new PageRequest(0, SEARCH_PAGE_SIZE)))
        .whenComplete(
            (response, error) ->
                SwingUtilities.invokeLater(
                    () -> handleSearchUsersResponse(seq, response, error)));
  }

  public void updatePresence(long userId, boolean online) {
    if (online) {
      onlineFriendIds.add(userId);
    } else {
      onlineFriendIds.remove(userId);
    }
    for (int index = 0; index < friends.size(); index++) {
      FriendEntry current = friends.get(index);
      if (current.userId() == userId && current.online() != online) {
        friends.set(index, current.withOnline(online));
      }
    }
    renderFriends();

    PresenceStatus nextStatus = online ? PresenceStatus.ONLINE : PresenceStatus.OFFLINE;
    boolean searchUpdated = false;
    for (int index = 0; index < userSearchResults.size(); index++) {
      UserSummary current = userSearchResults.get(index);
      if (current.userId() == userId && current.presence() != nextStatus) {
        userSearchResults.set(
            index,
            new UserSummary(
                current.userId(),
                current.username(),
                current.fullName(),
                current.accountStatus(),
                nextStatus));
        searchUpdated = true;
      }
    }
    if (searchUpdated) {
      renderSearchResults();
    }
  }

  private void handleFriendsListResponse(
      long seq, boolean onlineOnlyQuery, ResponseEnvelope response, Throwable error) {
    if (seq != friendsRequestSeq) {
      return;
    }
    if (error != null) {
      showFriendsFeedback("Could not load friends from the server.", ChatTheme.DANGER);
      return;
    }
    if (response == null || !response.success() || response.data() == null) {
      showFriendsFeedback(
          response != null && response.message() != null
              ? response.message()
              : "Could not load friends from the server.",
          ChatTheme.DANGER);
      return;
    }
    try {
      PageResult<FriendInfo> page = decoder.decodePage(response.data(), FriendInfo.class);
      onlineFriendIds.clear();
      if (!onlineOnlyQuery) {
        friends.clear();
      }
      if (page != null) {
        for (FriendInfo info : page.items()) {
          FriendEntry entry = toFriendEntry(info);
          int existingIndex = indexOfFriend(entry.userId());
          if (existingIndex >= 0) {
            friends.set(existingIndex, entry);
          } else {
            friends.add(entry);
          }
          if (entry.online()) {
            onlineFriendIds.add(entry.userId());
          } else {
            onlineFriendIds.remove(entry.userId());
          }
        }
      }
      hasLoadedFriends = true;
      sharedFriendUsernames.clear();
      friends.forEach(friend -> sharedFriendUsernames.add(friend.username()));
      renderFriends();
      renderSearchResults();
      showFriendsFeedback("Loaded " + friends.size() + " friend(s).", ChatTheme.TEXT_MUTED);
    } catch (JsonProcessingException exception) {
      showFriendsFeedback("The server returned an invalid friends list.", ChatTheme.DANGER);
    }
  }

  private void handleSearchUsersResponse(long seq, ResponseEnvelope response, Throwable error) {
    if (seq != searchRequestSeq) {
      return;
    }
    if (error != null) {
      showSearchFeedback("Could not search users on the server.", ChatTheme.DANGER);
      return;
    }
    if (response == null || !response.success() || response.data() == null) {
      showSearchFeedback(
          response != null && response.message() != null
              ? response.message()
              : "Could not search users on the server.",
          ChatTheme.DANGER);
      return;
    }
    try {
      PageResult<UserSummary> page = decoder.decodePage(response.data(), UserSummary.class);
      userSearchResults.clear();
      if (page != null) {
        userSearchResults.addAll(page.items());
      }
      hasSearchedUsers = true;
      renderSearchResults();
      showSearchFeedback("Found " + userSearchResults.size() + " user(s).", ChatTheme.TEXT_MUTED);
    } catch (JsonProcessingException exception) {
      showSearchFeedback("The server returned an invalid search response.", ChatTheme.DANGER);
    }
  }

  private void buildContent() {
    setBackground(ChatTheme.CANVAS_BG);
    setBorder(
        BorderFactory.createEmptyBorder(
            ChatTheme.SPACE_MD, ChatTheme.SPACE_MD, ChatTheme.SPACE_MD, ChatTheme.SPACE_MD));

    tabs.setFont(ChatTheme.FONT_BODY_BOLD);
    tabs.addTab("My Friends", buildFriendsTab());
    tabs.addTab("Find & Add Friends", buildFindFriendsTab());
    tabs.addTab("Block List", buildBlockedUsersTab());
    tabs.addChangeListener(event -> {
      if (tabs.getSelectedIndex() == 1 && !hasSearchedUsers) {
        searchUsers();
      } else if (tabs.getSelectedIndex() == 2) {
        refreshBlockedUsers();
      }
    });
    add(tabs, BorderLayout.CENTER);
  }

  private JPanel buildFriendsTab() {
    JPanel panel = new JPanel(new BorderLayout(ChatTheme.SPACE_MD, ChatTheme.SPACE_MD));
    panel.setBackground(ChatTheme.CANVAS_BG);
    panel.setBorder(BorderFactory.createEmptyBorder(ChatTheme.SPACE_MD, 0, 0, 0));

    JLabel title = new JLabel("Friends");
    title.setFont(ChatTheme.FONT_TITLE);
    title.setForeground(ChatTheme.TEXT_PRIMARY);
    JLabel subtitle =
        new JLabel("Filter friends by name, check online/offline status, and manage relationships.");
    subtitle.setFont(ChatTheme.FONT_BODY);
    subtitle.setForeground(ChatTheme.TEXT_MUTED);
    JPanel headingText = new JPanel(new GridLayout(0, 1, 0, ChatTheme.SPACE_XS));
    headingText.setOpaque(false);
    headingText.add(title);
    headingText.add(subtitle);

    refreshButton.addActionListener(event -> refreshFriends());
    JPanel heading = new JPanel(new BorderLayout(ChatTheme.SPACE_MD, 0));
    heading.setOpaque(false);
    heading.add(headingText, BorderLayout.CENTER);
    heading.add(refreshButton, BorderLayout.EAST);

    searchField.putClientProperty("JTextField.placeholderText", "Search by name or username");
    searchField.addActionListener(event -> refreshFriends());
    onlineOnly.setFont(ChatTheme.FONT_BODY);
    onlineOnly.setForeground(ChatTheme.TEXT_SECONDARY);
    onlineOnly.setOpaque(false);
    friendsFeedbackLabel.setFont(ChatTheme.FONT_SMALL);
    friendsFeedbackLabel.setForeground(ChatTheme.TEXT_MUTED);

    JPanel filters = new JPanel(new FlowLayout(FlowLayout.LEFT, ChatTheme.SPACE_SM, 0));
    filters.setOpaque(false);
    filters.add(searchField);
    filters.add(onlineOnly);

    JPanel filterBar = new JPanel(new BorderLayout(0, ChatTheme.SPACE_XS));
    filterBar.setOpaque(false);
    filterBar.add(filters, BorderLayout.NORTH);
    filterBar.add(friendsFeedbackLabel, BorderLayout.SOUTH);

    JPanel top = new JPanel(new BorderLayout(ChatTheme.SPACE_MD, ChatTheme.SPACE_MD));
    top.setOpaque(false);
    top.add(heading, BorderLayout.NORTH);
    top.add(filterBar, BorderLayout.SOUTH);

    friendList.setLayout(new BoxLayout(friendList, BoxLayout.Y_AXIS));
    friendList.setBackground(ChatTheme.CANVAS_BG);
    JScrollPane scrollPane = new JScrollPane(friendList);
    scrollPane.setBorder(BorderFactory.createEmptyBorder());
    scrollPane.getViewport().setBackground(ChatTheme.CANVAS_BG);

    panel.add(top, BorderLayout.NORTH);
    panel.add(scrollPane, BorderLayout.CENTER);

    searchField
        .getDocument()
        .addDocumentListener(
            new DocumentListener() {
              @Override
              public void insertUpdate(DocumentEvent event) {
                onFriendFilterChanged();
              }

              @Override
              public void removeUpdate(DocumentEvent event) {
                onFriendFilterChanged();
              }

              @Override
              public void changedUpdate(DocumentEvent event) {
                onFriendFilterChanged();
              }
            });
    onlineOnly.addActionListener(event -> refreshFriends());
    return panel;
  }

  private JPanel buildFindFriendsTab() {
    JPanel panel = new JPanel(new BorderLayout(ChatTheme.SPACE_MD, ChatTheme.SPACE_MD));
    panel.setBackground(ChatTheme.CANVAS_BG);
    panel.setBorder(BorderFactory.createEmptyBorder(ChatTheme.SPACE_MD, 0, 0, 0));

    JLabel title = new JLabel("Find & Add Friends");
    title.setFont(ChatTheme.FONT_TITLE);
    title.setForeground(ChatTheme.TEXT_PRIMARY);
    JLabel subtitle =
        new JLabel("Search users by username or full name and send a friend request.");
    subtitle.setFont(ChatTheme.FONT_BODY);
    subtitle.setForeground(ChatTheme.TEXT_MUTED);
    JPanel headingText = new JPanel(new GridLayout(0, 1, 0, ChatTheme.SPACE_XS));
    headingText.setOpaque(false);
    headingText.add(title);
    headingText.add(subtitle);

    userSearchField.putClientProperty("JTextField.placeholderText", "Username or full name");
    userSearchField.addActionListener(event -> searchUsers());
    userSearchButton.addActionListener(event -> searchUsers());
    searchFeedbackLabel.setFont(ChatTheme.FONT_SMALL);
    searchFeedbackLabel.setForeground(ChatTheme.TEXT_MUTED);

    JPanel searchControls = new JPanel(new FlowLayout(FlowLayout.LEFT, ChatTheme.SPACE_SM, 0));
    searchControls.setOpaque(false);
    searchControls.add(userSearchField);
    searchControls.add(userSearchButton);

    JPanel searchBar = new JPanel(new BorderLayout(0, ChatTheme.SPACE_XS));
    searchBar.setOpaque(false);
    searchBar.add(searchControls, BorderLayout.NORTH);
    searchBar.add(searchFeedbackLabel, BorderLayout.SOUTH);

    JPanel top = new JPanel(new BorderLayout(ChatTheme.SPACE_MD, ChatTheme.SPACE_MD));
    top.setOpaque(false);
    top.add(headingText, BorderLayout.NORTH);
    top.add(searchBar, BorderLayout.SOUTH);

    userSearchList.setLayout(new BoxLayout(userSearchList, BoxLayout.Y_AXIS));
    userSearchList.setBackground(ChatTheme.CANVAS_BG);
    JScrollPane scrollPane = new JScrollPane(userSearchList);
    scrollPane.setBorder(BorderFactory.createEmptyBorder());
    scrollPane.getViewport().setBackground(ChatTheme.CANVAS_BG);

    panel.add(top, BorderLayout.NORTH);
    panel.add(scrollPane, BorderLayout.CENTER);
    return panel;
  }

  private JPanel buildBlockedUsersTab() {
    JPanel panel = new JPanel(new BorderLayout(ChatTheme.SPACE_MD, ChatTheme.SPACE_MD));
    panel.setBackground(ChatTheme.CANVAS_BG);
    panel.setBorder(BorderFactory.createEmptyBorder(ChatTheme.SPACE_MD, 0, 0, 0));
    JLabel title = new JLabel("Block List");
    title.setFont(ChatTheme.FONT_TITLE);
    title.setForeground(ChatTheme.TEXT_PRIMARY);
    JLabel subtitle = new JLabel("Users you blocked. Unblock someone to restore contact.");
    subtitle.setFont(ChatTheme.FONT_BODY);
    subtitle.setForeground(ChatTheme.TEXT_MUTED);
    JPanel heading = new JPanel(new GridLayout(0, 1, 0, ChatTheme.SPACE_XS));
    heading.setOpaque(false);
    heading.add(title);
    heading.add(subtitle);
    blockedFeedbackLabel.setFont(ChatTheme.FONT_SMALL);
    blockedFeedbackLabel.setForeground(ChatTheme.TEXT_MUTED);
    heading.add(blockedFeedbackLabel);
    blockedUserList.setLayout(new BoxLayout(blockedUserList, BoxLayout.Y_AXIS));
    blockedUserList.setBackground(ChatTheme.CANVAS_BG);
    JScrollPane scroll = new JScrollPane(blockedUserList);
    scroll.setBorder(BorderFactory.createEmptyBorder());
    scroll.getViewport().setBackground(ChatTheme.CANVAS_BG);
    panel.add(heading, BorderLayout.NORTH);
    panel.add(scroll, BorderLayout.CENTER);
    return panel;
  }

  private void refreshBlockedUsers() {
    blockedFeedbackLabel.setText("Loading blocked users...");
    requestSender.apply(ActionType.LIST_BLOCKED_USERS, null).whenComplete(
        (response, error) -> SwingUtilities.invokeLater(() -> {
          if (error != null || response == null || !response.success() || response.data() == null) {
            blockedFeedbackLabel.setText("Could not load the block list.");
            return;
          }
          try {
            blockedUsers.clear();
            blockedUsers.addAll(decoder.decodeList(response.data(), UserSummary.class));
            blockedFeedbackLabel.setText(blockedUsers.size() + " blocked user(s).");
            renderBlockedUsers();
          } catch (JsonProcessingException exception) {
            blockedFeedbackLabel.setText("The server returned an invalid block list.");
          }
        }));
  }

  private void renderBlockedUsers() {
    blockedUserList.removeAll();
    if (blockedUsers.isEmpty()) {
      blockedUserList.add(emptyLabel("Your block list is empty."));
    } else {
      for (UserSummary user : blockedUsers) {
        JPanel row = ChatTheme.createCardPanel();
        row.setLayout(new BorderLayout(ChatTheme.SPACE_MD, ChatTheme.SPACE_MD));
        JLabel identity = new JLabel(user.fullName() + "  •  @" + user.username());
        identity.setFont(ChatTheme.FONT_BODY_BOLD);
        identity.setForeground(ChatTheme.TEXT_PRIMARY);
        JButton unblock = ChatTheme.createSecondaryButton("Unblock");
        unblock.addActionListener(event -> unblockUser(user, unblock));
        row.add(identity, BorderLayout.CENTER);
        row.add(unblock, BorderLayout.EAST);
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, row.getPreferredSize().height));
        blockedUserList.add(row);
        blockedUserList.add(Box.createVerticalStrut(ChatTheme.SPACE_SM));
      }
    }
    blockedUserList.revalidate();
    blockedUserList.repaint();
  }

  private void unblockUser(UserSummary user, JButton button) {
    button.setEnabled(false);
    requestSender.apply(ActionType.UNBLOCK_USER, new UserTarget(user.userId())).whenComplete(
        (response, error) -> SwingUtilities.invokeLater(() -> {
          if (error != null || response == null || !response.success()) {
            button.setEnabled(true);
            blockedFeedbackLabel.setText("Could not unblock @" + user.username() + ".");
            return;
          }
          blockedUsers.removeIf(item -> item.userId() == user.userId());
          renderBlockedUsers();
          blockedFeedbackLabel.setText("Unblocked @" + user.username() + ".");
        }));
  }

  private void onFriendFilterChanged() {
    renderFriends();
    if (isShowing()) {
      filterRefreshTimer.restart();
    }
  }

  private void renderFriends() {
    String filter = searchField.getText().trim().toLowerCase(Locale.ROOT);
    boolean onlyOnline = onlineOnly.isSelected();
    visibleFriends =
        controller.filterFriends(friends, Set.of(), filter, false).stream()
            .filter(friend -> !onlyOnline || onlineFriendIds.contains(friend.userId()))
            .toList();

    friendList.removeAll();
    if (visibleFriends.isEmpty()) {
      String message =
          hasLoadedFriends ? "No matching friends found." : "No friends loaded yet.";
      friendList.add(emptyLabel(message));
    } else {
      for (FriendEntry friend : visibleFriends) {
        friendList.add(createFriendRow(friend));
        friendList.add(Box.createVerticalStrut(ChatTheme.SPACE_SM));
      }
    }
    friendList.revalidate();
    friendList.repaint();
  }

  private void renderSearchResults() {
    userSearchList.removeAll();
    if (!hasSearchedUsers) {
      userSearchList.add(emptyLabel("Enter a username or full name and click Search."));
    } else if (userSearchResults.isEmpty()) {
      userSearchList.add(emptyLabel("No matching users found."));
    } else {
      for (UserSummary user : userSearchResults) {
        userSearchList.add(createSearchRow(user));
        userSearchList.add(Box.createVerticalStrut(ChatTheme.SPACE_SM));
      }
    }
    userSearchList.revalidate();
    userSearchList.repaint();
  }

  private JPanel createFriendRow(FriendEntry friend) {
    JPanel row = ChatTheme.createCardPanel();
    row.setLayout(new BorderLayout(ChatTheme.SPACE_MD, ChatTheme.SPACE_MD));
    JPanel identity = new JPanel(new GridLayout(0, 1, 0, ChatTheme.SPACE_XS));
    identity.setOpaque(false);
    JLabel name = new JLabel(friend.fullName());
    name.setFont(ChatTheme.FONT_BODY_BOLD);
    name.setForeground(ChatTheme.TEXT_PRIMARY);
    JLabel handle =
        new JLabel(
            "@" + friend.username() + "  •  " + (friend.online() ? "Online" : "Offline"));
    handle.setFont(ChatTheme.FONT_SMALL);
    handle.setForeground(friend.online() ? ChatTheme.SUCCESS : ChatTheme.TEXT_SECONDARY);
    identity.add(name);
    identity.add(handle);

    JButton chatButton = ChatTheme.createPrimaryButton("Message");
    chatButton.addActionListener(event -> openChatHandler.accept(friend));
    JButton unfriendButton = ChatTheme.createDangerButton("Remove Friend");
    unfriendButton.addActionListener(
        event -> handleRelationshipAction(friend, RelationshipAction.UNFRIEND));
    JButton blockButton = ChatTheme.createDangerButton("Block");
    blockButton.addActionListener(
        event -> handleRelationshipAction(friend, RelationshipAction.BLOCK));

    JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, ChatTheme.SPACE_XS, 0));
    actions.setOpaque(false);
    if (friend.online()) {
      JButton createGroupButton = ChatTheme.createSecondaryButton("Create Group");
      createGroupButton.addActionListener(event -> createGroupHandler.accept(friend));
      actions.add(createGroupButton);
    }
    actions.add(chatButton);
    actions.add(unfriendButton);
    actions.add(blockButton);
    row.add(identity, BorderLayout.CENTER);
    row.add(actions, BorderLayout.EAST);
    Dimension preferred = row.getPreferredSize();
    row.setMaximumSize(new Dimension(Integer.MAX_VALUE, preferred.height));
    return row;
  }

  private JPanel createSearchRow(UserSummary user) {
    JPanel row = ChatTheme.createCardPanel();
    row.setLayout(new BorderLayout(ChatTheme.SPACE_MD, ChatTheme.SPACE_MD));
    JPanel identity = new JPanel(new GridLayout(0, 1, 0, ChatTheme.SPACE_XS));
    identity.setOpaque(false);
    JLabel name = new JLabel(user.fullName());
    name.setFont(ChatTheme.FONT_BODY_BOLD);
    name.setForeground(ChatTheme.TEXT_PRIMARY);
    boolean isOnline = user.presence() == PresenceStatus.ONLINE;
    JLabel handle =
        new JLabel("@" + user.username() + "  •  " + (isOnline ? "Online" : "Offline"));
    handle.setFont(ChatTheme.FONT_SMALL);
    handle.setForeground(isOnline ? ChatTheme.SUCCESS : ChatTheme.TEXT_SECONDARY);
    identity.add(name);
    identity.add(handle);

    JButton addFriendButton = ChatTheme.createPrimaryButton("Add Friend");
    if (isFriend(user.userId())) {
      addFriendButton.setText("Friends");
      addFriendButton.setEnabled(false);
    } else if (sentRequestUserIds.contains(user.userId())) {
      addFriendButton.setText("Request Sent");
      addFriendButton.setEnabled(false);
    } else {
      addFriendButton.addActionListener(event -> sendFriendRequest(user));
    }

    JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, ChatTheme.SPACE_XS, 0));
    actions.setOpaque(false);
    actions.add(addFriendButton);
    row.add(identity, BorderLayout.CENTER);
    row.add(actions, BorderLayout.EAST);
    Dimension preferred = row.getPreferredSize();
    row.setMaximumSize(new Dimension(Integer.MAX_VALUE, preferred.height));
    return row;
  }

  private void handleRelationshipAction(FriendEntry friend, RelationshipAction action) {
    if (!confirmationHandler.test(friend, action)) {
      return;
    }
    ActionType actionType =
        action == RelationshipAction.BLOCK ? ActionType.BLOCK_USER : ActionType.REMOVE_FRIEND;
    String pendingMessage =
        action == RelationshipAction.BLOCK
            ? "Blocking @" + friend.username() + "..."
            : "Removing @" + friend.username() + "...";
    showFriendsFeedback(pendingMessage, ChatTheme.TEXT_MUTED);
    requestSender
        .apply(actionType, new UserTarget(friend.userId()))
        .whenComplete(
            (response, error) ->
                SwingUtilities.invokeLater(
                    () -> handleRelationshipResponse(friend, action, response, error)));
  }

  private void handleRelationshipResponse(
      FriendEntry friend,
      RelationshipAction action,
      ResponseEnvelope response,
      Throwable error) {
    if (error != null) {
      showFriendsFeedback("Could not complete the request.", ChatTheme.DANGER);
      return;
    }
    if (response == null || !response.success()) {
      showFriendsFeedback(
          response != null && response.message() != null
              ? response.message()
              : "Could not complete the request.",
          ChatTheme.DANGER);
      return;
    }
    friends.removeIf(entry -> entry.userId() == friend.userId());
    sharedFriendUsernames.removeIf(
        username -> username.equalsIgnoreCase(friend.username()));
    onlineFriendIds.remove(friend.userId());
    sentRequestUserIds.remove(friend.userId());
    if (action == RelationshipAction.BLOCK) {
      userSearchResults.removeIf(user -> user.userId() == friend.userId());
      showFriendsFeedback("Blocked @" + friend.username() + ".", ChatTheme.SUCCESS);
    } else {
      showFriendsFeedback(
          "Removed @" + friend.username() + " from your friends list.", ChatTheme.SUCCESS);
    }
    renderFriends();
    renderSearchResults();
  }

  private void sendFriendRequest(UserSummary target) {
    showSearchFeedback("Sending friend request to @" + target.username() + "...", ChatTheme.TEXT_MUTED);
    requestSender
        .apply(ActionType.SEND_FRIEND_REQUEST, new FriendRequestTarget(target.userId()))
        .whenComplete(
            (response, error) ->
                SwingUtilities.invokeLater(
                    () -> handleSendFriendRequestResponse(target, response, error)));
  }

  private void handleSendFriendRequestResponse(
      UserSummary target, ResponseEnvelope response, Throwable error) {
    if (error != null) {
      showSearchFeedback("Could not send friend request.", ChatTheme.DANGER);
      return;
    }
    if (response == null || !response.success()) {
      showSearchFeedback(
          response != null && response.message() != null
              ? response.message()
              : "Could not send friend request.",
          ChatTheme.DANGER);
      return;
    }
    sentRequestUserIds.add(target.userId());
    renderSearchResults();
    showSearchFeedback("Friend request sent to @" + target.username() + ".", ChatTheme.SUCCESS);
  }

  private boolean isFriend(long userId) {
    return friends.stream().anyMatch(friend -> friend.userId() == userId);
  }

  private int indexOfFriend(long userId) {
    for (int index = 0; index < friends.size(); index++) {
      if (friends.get(index).userId() == userId) {
        return index;
      }
    }
    return -1;
  }

  private static FriendEntry toFriendEntry(FriendInfo info) {
    UserSummary user = info.user();
    UserProfile profile =
        new UserProfile(
            user.username(),
            user.fullName(),
            user.username() + "@example.test",
            "Not available",
            LocalDate.of(2000, 1, 1),
            "Not specified",
            user.userId());
    return new FriendEntry(profile, user.presence() == PresenceStatus.ONLINE, user.userId());
  }

  private static JLabel emptyLabel(String text) {
    JLabel empty = new JLabel(text);
    empty.setFont(ChatTheme.FONT_BODY);
    empty.setForeground(ChatTheme.TEXT_MUTED);
    empty.setBorder(
        BorderFactory.createEmptyBorder(
            ChatTheme.SPACE_LG, ChatTheme.SPACE_MD, ChatTheme.SPACE_LG, ChatTheme.SPACE_MD));
    return empty;
  }

  private void showFriendsFeedback(String message, Color color) {
    friendsFeedbackLabel.setText(message);
    friendsFeedbackLabel.setForeground(color);
  }

  private void showSearchFeedback(String message, Color color) {
    searchFeedbackLabel.setText(message);
    searchFeedbackLabel.setForeground(color);
  }
}
