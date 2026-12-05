package com.chat.user.view;

import com.chat.common.dto.EventEnvelope;
import com.chat.common.dto.admin.SpamReportCreateRequest;
import com.chat.common.dto.admin.SpamReportInfo;
import com.chat.common.dto.chat.MessageSearchHit;
import com.chat.common.dto.chat.MessageSearchRequest;
import com.chat.common.dto.common.PageRequest;
import com.chat.common.dto.common.PageResult;
import com.chat.common.dto.event.FriendRequestEvent;
import com.chat.common.dto.event.MessageEvent;
import com.chat.common.dto.event.GroupMembershipEvent;
import com.chat.common.dto.event.GroupRoleEvent;
import com.chat.common.dto.event.GroupKeyRotationEvent;
import com.chat.common.dto.social.FriendRequestInfo;
import com.chat.common.dto.social.PresenceUpdate;
import com.chat.common.dto.user.UserSummary;
import com.chat.common.dto.writing.WritingAssistRequest;
import com.chat.common.dto.writing.WritingAssistResponse;
import com.chat.common.enums.ActionType;
import com.chat.common.enums.FriendRequestStatus;
import com.chat.common.enums.MessageType;
import com.chat.common.enums.PresenceStatus;
import com.chat.common.enums.WritingAssistMode;
import com.chat.common.ui.ChatTheme;
import com.chat.user.component.UserNavigationSidebar;
import com.chat.user.model.ChatMessage;
import com.chat.user.model.Conversation;
import com.chat.user.model.FriendEntry;
import com.chat.user.model.GroupConversation;
import com.chat.user.model.UserProfile;
import com.chat.user.model.UserSessionState;
import com.chat.user.controller.GroupChatController;
import com.chat.user.crypto.GroupCryptoManager;
import com.chat.user.network.SocketClient;
import com.fasterxml.jackson.core.JsonProcessingException;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;

public final class UserMainFrame extends JPanel {
  public enum Destination {
    CHATS("Chats"),
    FRIENDS("Friends"),
    REQUESTS("Requests"),
    GROUPS("Groups"),
    PROFILE("Profile");

    private final String label;

    Destination(String label) {
      this.label = label;
    }

    public String label() {
      return label;
    }
  }

  private final UserSessionState sessionState;
  private final SocketClient socketClient;
  private final GroupChatController groupChatController;
  private final CardLayout cardLayout = new CardLayout();
  private final JPanel cardContainer = new JPanel(cardLayout);
  private final UserNavigationSidebar navigationSidebar;
  private final Map<Destination, JComponent> views = new EnumMap<>(Destination.class);
  private final Set<String> blockedByMeUsernames = new HashSet<>();
  private final Set<String> friendUsernames = new HashSet<>();
  private final Set<String> outgoingRequestUsernames = new HashSet<>();
  private final JLabel headerTitle = new JLabel();
  private final JLabel headerBreadcrumb = new JLabel();
  private final JLabel footerStatusLabel = new JLabel("● Workspace Ready");
  private ChatWorkspacePanel chatWorkspace;
  private FriendsPanel friendsPanel;
  private FriendRequestsSearchPanel friendRequestsPanel;
  private GroupsPanel groupsPanel;
  private GroupChatPanel activeGroupChat;
  private Destination activeDestination;
  private Runnable signOutHandler = () -> {};

  public UserMainFrame(UserSessionState sessionState, Runnable signOutHandler) {
    this(sessionState, signOutHandler, null);
  }

  public UserMainFrame(UserSessionState sessionState) {
    this(sessionState, () -> {}, null);
  }

  public UserMainFrame(
      UserSessionState sessionState, Runnable signOutHandler, SocketClient socketClient) {
    super(new BorderLayout());
    this.sessionState = Objects.requireNonNull(sessionState, "sessionState");
    this.socketClient = socketClient;
    this.groupChatController = createGroupChatController(sessionState, socketClient);
    this.signOutHandler = Objects.requireNonNull(signOutHandler, "signOutHandler");
    navigationSidebar =
        new UserNavigationSidebar(
            sessionState.getProfile().fullName(),
            sessionState.getProfile().username(),
            this::showDestination);
    navigationSidebar
        .getSignOutButton()
        .addActionListener(
            event -> {
              if (this.socketClient != null) {
                this.socketClient.setEventListener(null);
              }
              this.signOutHandler.run();
            });
    ChatTheme.applyGlobalDefaults();
    buildLayout();
    for (Destination destination : Destination.values()) {
      registerView(destination, createPlaceholder(destination));
    }
    installSampleViews();
    if (this.socketClient != null) {
      this.socketClient.setEventListener(this::handleServerEvent);
      if (chatWorkspace != null) {
        chatWorkspace.refreshConversations();
      }
      if (this.socketClient.isConnected() && friendsPanel != null) {
        friendsPanel.refreshFriends();
      }
      if (groupChatController != null) {
        groupChatController
            .ensurePublicKeyRegistered()
            .whenComplete(
                (ignored, error) -> {
                  if (error != null) {
                    SwingUtilities.invokeLater(
                        () ->
                            footerStatusLabel.setText(
                                "● Encrypted groups are unavailable: " + failureMessage(error)));
                  }
                });
      }
    }
    showDestination(Destination.CHATS);
  }

  public void registerView(Destination destination, JComponent view) {
    Objects.requireNonNull(destination, "destination");
    Objects.requireNonNull(view, "view");
    JComponent previous = views.put(destination, view);
    if (previous != null) {
      cardContainer.remove(previous);
    }
    cardContainer.add(view, destination.name());
    cardContainer.revalidate();
    cardContainer.repaint();
  }

  public void showDestination(Destination destination) {
    Objects.requireNonNull(destination, "destination");
    if (!views.containsKey(destination)) {
      throw new IllegalArgumentException("No view registered for " + destination);
    }
    activeDestination = destination;
    cardLayout.show(cardContainer, destination.name());
    JComponent destinationView = views.get(destination);
    if (destinationView instanceof ProfileSettingsPanel profileSettingsPanel) {
      profileSettingsPanel.refreshProfile();
    } else if (destinationView instanceof FriendsPanel panel) {
      panel.refreshFriends();
    } else if (destinationView instanceof FriendRequestsSearchPanel panel) {
      if (friendsPanel != null) {
        friendsPanel.refreshFriends();
      }
      panel.refreshRequests();
    } else if (destinationView instanceof GroupsPanel panel) {
      panel.refreshGroups();
    }
    headerTitle.setText(destination.label());
    headerBreadcrumb.setText("Console  \u203a  Workspace  \u203a  " + destination.label());
    navigationSidebar.setActiveDestination(destination);
  }

  Destination getActiveDestination() {
    return activeDestination;
  }

  UserNavigationSidebar getNavigationSidebar() {
    return navigationSidebar;
  }

  javax.swing.JButton getNavigationButton(Destination destination) {
    return navigationSidebar.getButton(destination);
  }

  JComponent getRegisteredView(Destination destination) {
    return views.get(destination);
  }

  private void buildLayout() {
    setBackground(ChatTheme.CANVAS_BG);
    navigationSidebar.setPreferredSize(new Dimension(ChatTheme.SIDEBAR_WIDTH, 0));
    add(navigationSidebar, BorderLayout.WEST);

    JPanel workspace = new JPanel(new BorderLayout());
    workspace.setBackground(ChatTheme.CANVAS_BG);
    workspace.add(buildHeader(), BorderLayout.NORTH);

    cardContainer.setBackground(ChatTheme.CANVAS_BG);
    cardContainer.setBorder(
        BorderFactory.createEmptyBorder(
            ChatTheme.SPACE_LG, ChatTheme.SPACE_LG, ChatTheme.SPACE_LG, ChatTheme.SPACE_LG));
    workspace.add(cardContainer, BorderLayout.CENTER);
    workspace.add(buildStatusFooter(), BorderLayout.SOUTH);
    add(workspace, BorderLayout.CENTER);
  }

  private JPanel buildHeader() {
    JPanel header = new JPanel(new BorderLayout());
    header.setBackground(ChatTheme.SURFACE_WHITE);
    header.setBorder(
        BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(0, 0, 1, 0, ChatTheme.BORDER),
            BorderFactory.createEmptyBorder(
                ChatTheme.HEADER_PADDING_VERTICAL,
                ChatTheme.HEADER_PADDING_HORIZONTAL,
                ChatTheme.HEADER_PADDING_VERTICAL,
                ChatTheme.HEADER_PADDING_HORIZONTAL)));

    headerBreadcrumb.setFont(ChatTheme.FONT_SMALL);
    headerBreadcrumb.setForeground(ChatTheme.TEXT_MUTED);
    headerTitle.setFont(ChatTheme.FONT_TITLE);
    headerTitle.setForeground(ChatTheme.TEXT_PRIMARY);
    JPanel titleBlock = new JPanel(new BorderLayout(0, ChatTheme.SPACE_XS));
    titleBlock.setOpaque(false);
    titleBlock.add(headerBreadcrumb, BorderLayout.NORTH);
    titleBlock.add(headerTitle, BorderLayout.SOUTH);

    JLabel sessionDate =
        new JLabel("Session Date: " + ChatTheme.DATETIME_FMT.format(LocalDateTime.now()));
    sessionDate.setFont(ChatTheme.FONT_SMALL);
    sessionDate.setForeground(ChatTheme.TEXT_SECONDARY);
    sessionDate.setBorder(
        BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(ChatTheme.BORDER),
            BorderFactory.createEmptyBorder(5, 8, 5, 8)));
    JLabel role = new JLabel("Role: Member");
    role.setFont(ChatTheme.FONT_SMALL);
    role.setForeground(ChatTheme.PRIMARY);
    role.setBorder(
        BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(new Color(0xBFDBFE)),
            BorderFactory.createEmptyBorder(5, 8, 5, 8)));
    JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, ChatTheme.SPACE_SM, 0));
    right.setOpaque(false);
    right.add(sessionDate);
    right.add(role);

    header.add(titleBlock, BorderLayout.WEST);
    header.add(right, BorderLayout.EAST);
    return header;
  }

  private JPanel buildStatusFooter() {
    JPanel footer = new JPanel(new BorderLayout());
    footer.setBackground(ChatTheme.SURFACE_WHITE);
    footer.setBorder(
        BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(1, 0, 0, 0, ChatTheme.BORDER),
            BorderFactory.createEmptyBorder(
                ChatTheme.SPACE_SM, ChatTheme.SPACE_MD, ChatTheme.SPACE_SM, ChatTheme.SPACE_MD)));
    footerStatusLabel.setFont(ChatTheme.FONT_SMALL);
    footerStatusLabel.setForeground(ChatTheme.TEXT_SECONDARY);
    footer.add(footerStatusLabel, BorderLayout.WEST);
    return footer;
  }

  private void installSampleViews() {
    UserProfile currentUser = sessionState.getProfile();
    blockedByMeUsernames.add("blocked.user");
    List<UserProfile> directory = FriendRequestsSearchPanel.createSampleDirectory();

    chatWorkspace =
        socketClient == null
            ? new ChatWorkspacePanel(List.of(), currentUser.username())
            : new ChatWorkspacePanel(currentUser.username(), socketClient);
    chatWorkspace.setActionHandlers(this::openHistorySearch, this::openWritingAssist);
    chatWorkspace.setSpamReportHandler(this::openSpamReport);

    friendsPanel =
        new FriendsPanel(
            socketClient,
            this::confirmFriendAction,
            friend -> openChat(friend.userId(), friend.username(), friend.fullName()),
            friend -> {
              showDestination(Destination.GROUPS);
              groupsPanel.startGroupCreationWith(friend.profile());
            },
            friendUsernames);
    friendRequestsPanel =
        new FriendRequestsSearchPanel(
            socketClient,
            friendUsernames,
            outgoingRequestUsernames,
            user -> openChat(user.userId(), user.username(), user.fullName()),
            user -> {
              showDestination(Destination.GROUPS);
              groupsPanel.startGroupCreationWith(groupMemberProfile(user));
            },
            () -> {
              if (friendsPanel != null) {
                friendsPanel.refreshFriends();
              }
            });
    List<GroupConversation> sampleGroups =
        socketClient == null ? GroupsPanel.createSampleGroups(currentUser, directory) : List.of();
    groupsPanel =
        new GroupsPanel(
            currentUser,
            sampleGroups,
            socketClient == null ? directory : List.of(),
            blockedByMeUsernames,
            this::confirmGroupMemberAction,
            this::openGroupChat,
            groupChatController);
    ProfileSettingsPanel profilePanel =
        socketClient == null
            ? new ProfileSettingsPanel(sessionState, null)
            : new ProfileSettingsPanel(
                sessionState,
                socketClient,
                socketClient::sendAsync,
                groupChatController == null ? null : groupChatController::changeVaultPassword);

    registerView(Destination.CHATS, chatWorkspace);
    registerView(Destination.FRIENDS, friendsPanel);
    registerView(Destination.REQUESTS, friendRequestsPanel);
    registerView(Destination.GROUPS, groupsPanel);
    registerView(Destination.PROFILE, profilePanel);
  }

  /** Builds the limited profile projection used by group search results. */
  private static UserProfile groupMemberProfile(UserSummary user) {
    return new UserProfile(
        user.username(),
        user.fullName(),
        user.username() + "@example.test",
        "Not available",
        LocalDate.of(2000, 1, 1),
        "Not specified",
        user.userId());
  }

  private void openChat(long userId, String username, String displayName) {
    chatWorkspace.openConversationFor(userId, username, displayName);
    showChatWorkspace();
  }

  private void openGroupChat(GroupConversation group) {
    GroupChatPanel groupChat =
        new GroupChatPanel(
            group,
            sessionState.getProfile().username(),
            groupChatController);
    activeGroupChat = groupChat;
    groupChat.setBackHandler(
        () -> {
          activeGroupChat = null;
          registerView(Destination.GROUPS, groupsPanel);
          showDestination(Destination.GROUPS);
        });
    registerView(Destination.GROUPS, groupChat);
    showDestination(Destination.GROUPS);
  }

  private void openHistorySearch() {
    ChatHistorySearchPanel historyPanel =
        new ChatHistorySearchPanel(
            chatWorkspace.getConversations(),
            chatWorkspace.getSelectedConversation(),
            sessionState.getProfile().username(),
            this::navigateToSearchResult,
            this::confirmHistoryAction,
            this::searchMessages,
            chatWorkspace::deleteMessagesForMe,
            chatWorkspace::clearConversationHistory);
    historyPanel.setBackHandler(this::showChatWorkspace);
    registerView(Destination.CHATS, historyPanel);
    showDestination(Destination.CHATS);
  }

  private void navigateToSearchResult(ChatHistorySearchPanel.SearchResult result) {
    chatWorkspace.openSearchResult(result);
    showChatWorkspace();
  }

  private void showChatWorkspace() {
    registerView(Destination.CHATS, chatWorkspace);
    showDestination(Destination.CHATS);
  }

  private void openWritingAssist(String draft) {
    if (socketClient == null) {
      JOptionPane.showMessageDialog(
          this,
          "Writing assistance requires a connection to the server.",
          "Unavailable",
          JOptionPane.ERROR_MESSAGE);
      return;
    }
    new WritingAssistDialog(draft, this::requestWritingAssistance, chatWorkspace::setDraftText)
        .createDialog(javax.swing.SwingUtilities.getWindowAncestor(this))
        .setVisible(true);
  }

  private void openSpamReport(Conversation conversation) {
    if (socketClient == null || conversation.peerUserId() <= 0) {
      footerStatusLabel.setText("● Spam reports require a server-backed direct conversation.");
      return;
    }
    new SpamReportDialog(
            conversation.peerUserId(),
            conversation.username(),
            conversation.displayName(),
            this::submitSpamReport)
        .createDialog(SwingUtilities.getWindowAncestor(this))
        .setVisible(true);
  }

  private CompletableFuture<SpamReportInfo> submitSpamReport(long reportedUserId, String reason) {
    if (socketClient == null) {
      return CompletableFuture.failedFuture(
          new IllegalStateException("Socket client is not configured"));
    }
    return socketClient
        .sendAsync(
            ActionType.CREATE_SPAM_REPORT,
            new SpamReportCreateRequest(reportedUserId, null, reason))
        .thenApply(
            response -> {
              if (response == null || !response.success() || response.data() == null) {
                throw new CompletionException(
                    new IllegalStateException(
                        response != null && response.message() != null
                            ? response.message()
                            : "The server rejected the spam report."));
              }
              try {
                return socketClient.decodeData(response.data(), SpamReportInfo.class);
              } catch (JsonProcessingException exception) {
                throw new CompletionException(exception);
              }
            });
  }

  private CompletableFuture<PageResult<ChatHistorySearchPanel.SearchResult>> searchMessages(
      String query,
      ChatHistorySearchPanel.Scope scope,
      Conversation currentConversation,
      int page) {
    if (socketClient == null) {
      return CompletableFuture.failedFuture(
          new IllegalStateException("Socket client is not configured"));
    }
    Long conversationId = null;
    ActionType action = ActionType.SEARCH_ALL_MESSAGES;
    if (scope == ChatHistorySearchPanel.Scope.CURRENT) {
      try {
        conversationId = Long.parseLong(currentConversation.conversationId());
      } catch (RuntimeException exception) {
        return CompletableFuture.failedFuture(
            new IllegalStateException("The selected conversation is not available on the server"));
      }
      action = ActionType.SEARCH_CONVERSATION_MESSAGES;
    }
    MessageSearchRequest request =
        new MessageSearchRequest(query, conversationId, null, new PageRequest(page, 50));
    ActionType searchAction = action;
    return socketClient
        .sendAsync(searchAction, request)
        .thenApply(
            response -> {
              if (response == null || !response.success() || response.data() == null) {
                throw new CompletionException(
                    new IllegalStateException(
                        response != null && response.message() != null
                            ? response.message()
                            : "The server rejected the search."));
              }
              try {
                PageResult<MessageSearchHit> found =
                    socketClient.decodePage(response.data(), MessageSearchHit.class);
                List<ChatHistorySearchPanel.SearchResult> items =
                    found.items().stream()
                        .map(
                            hit -> {
                              Conversation conversation =
                                  chatWorkspace.getConversations().stream()
                                      .filter(
                                          candidate ->
                                              candidate
                                                  .conversationId()
                                                  .equals(Long.toString(hit.conversationId())))
                                      .findFirst()
                                      .orElseThrow(
                                          () ->
                                              new IllegalStateException(
                                                  "Conversation "
                                                      + hit.conversationId()
                                                      + " is not available in the chat list"));
                              ChatMessage message =
                                  new ChatMessage(
                                      Long.toString(hit.messageId()),
                                      hit.sender() == null ? "unknown" : hit.sender().username(),
                                      hit.matchedText(),
                                      hit.createdAt().toLocalDateTime(),
                                      false,
                                      false);
                              return new ChatHistorySearchPanel.SearchResult(conversation, message);
                            })
                        .toList();
                return new PageResult<>(
                    items, found.page(), found.size(), found.totalItems(), found.totalPages());
              } catch (JsonProcessingException exception) {
                throw new CompletionException(exception);
              }
            });
  }

  private CompletableFuture<String> requestWritingAssistance(WritingAssistMode mode, String draft) {
    if (socketClient == null) {
      return CompletableFuture.failedFuture(
          new IllegalStateException("Socket client is not configured"));
    }
    return socketClient
        .sendAsync(
            ActionType.REQUEST_WRITING_ASSISTANCE, new WritingAssistRequest(mode, draft, null))
        .thenApply(
            response -> {
              if (response == null || !response.success() || response.data() == null) {
                throw new CompletionException(
                    new IllegalStateException(
                        response != null && response.message() != null
                            ? response.message()
                            : "The server rejected the writing-assistance request."));
              }
              try {
                return socketClient
                    .decodeData(response.data(), WritingAssistResponse.class)
                    .suggestedText();
              } catch (JsonProcessingException exception) {
                throw new CompletionException(exception);
              }
            });
  }

  private void handleServerEvent(EventEnvelope event) {
    if (event == null || socketClient == null) {
      return;
    }
    try {
      if (event.type() == MessageType.PRESENCE_CHANGED) {
        PresenceUpdate update = socketClient.decodeData(event.data(), PresenceUpdate.class);
        if (update != null && friendsPanel != null) {
          SwingUtilities.invokeLater(
              () ->
                  friendsPanel.updatePresence(
                      update.userId(), update.presence() == PresenceStatus.ONLINE));
        }
      } else if (event.type() == MessageType.FRIEND_REQUEST_CHANGED) {
        FriendRequestEvent requestEvent =
            socketClient.decodeData(event.data(), FriendRequestEvent.class);
        if (requestEvent != null) {
          SwingUtilities.invokeLater(() -> handleFriendRequestEvent(requestEvent.friendRequest()));
        }
      } else if (event.type() == MessageType.DIRECT_MESSAGE_RECEIVED) {
        MessageEvent messageEvent = socketClient.decodeData(event.data(), MessageEvent.class);
        if (messageEvent != null && chatWorkspace != null) {
          SwingUtilities.invokeLater(() -> chatWorkspace.receiveMessage(messageEvent.message()));
        }
      } else if (event.type() == MessageType.GROUP_MESSAGE_RECEIVED) {
        MessageEvent messageEvent = socketClient.decodeData(event.data(), MessageEvent.class);
        if (messageEvent != null && activeGroupChat != null) {
          MessageEvent groupMessage = messageEvent;
          SwingUtilities.invokeLater(
              () -> activeGroupChat.receiveMessage(groupMessage.message()));
        }
      } else if (event.type() == MessageType.GROUP_MEMBERSHIP_CHANGED) {
        GroupMembershipEvent membership =
            socketClient.decodeData(event.data(), GroupMembershipEvent.class);
        SwingUtilities.invokeLater(
            () -> {
              if (groupsPanel != null) {
                groupsPanel.refreshGroups();
              }
              boolean removedCurrentUser =
                  membership.user().userId() == sessionState.getUserId()
                      && (membership.change()
                              == com.chat.common.enums.GroupMembershipChangeType.REMOVED
                          || membership.change()
                              == com.chat.common.enums.GroupMembershipChangeType.LEFT);
              if (activeGroupChat != null
                  && removedCurrentUser
                  && activeGroupChat.getGroupId()
                      .equals(Long.toString(membership.groupId()))) {
                activeGroupChat = null;
                registerView(Destination.GROUPS, groupsPanel);
                showDestination(Destination.GROUPS);
              } else if (activeGroupChat != null) {
                activeGroupChat.refreshGroup();
              }
            });
      } else if (event.type() == MessageType.GROUP_ROLE_CHANGED) {
        GroupRoleEvent role = socketClient.decodeData(event.data(), GroupRoleEvent.class);
        SwingUtilities.invokeLater(
            () -> {
              if (groupsPanel != null) {
                groupsPanel.refreshGroups();
              }
              if (activeGroupChat != null && role.groupId() > 0) {
                activeGroupChat.refreshGroup();
              }
            });
      } else if (event.type() == MessageType.GROUP_KEY_ROTATION_REQUIRED) {
        GroupKeyRotationEvent rotation =
            socketClient.decodeData(event.data(), GroupKeyRotationEvent.class);
        if (groupChatController != null) {
          groupChatController
              .handleRotationRequired(rotation)
              .whenComplete(
                  (ignored, error) ->
                      SwingUtilities.invokeLater(
                          () -> {
                            if (error != null) {
                              footerStatusLabel.setText(
                                  "● Group encryption update failed: " + failureMessage(error));
                            } else if (activeGroupChat != null) {
                              activeGroupChat.refreshMessages();
                            }
                          }));
        }
      }
    } catch (JsonProcessingException exception) {
      System.getLogger(UserMainFrame.class.getName())
          .log(System.Logger.Level.WARNING, "Could not decode a server event", exception);
      SwingUtilities.invokeLater(
          () -> footerStatusLabel.setText("● A server event could not be processed."));
    }
  }

  private static GroupChatController createGroupChatController(
      UserSessionState sessionState, SocketClient socketClient) {
      if (socketClient == null || sessionState.getUserId() <= 0) {
        return null;
      }
      char[] password = sessionState.takeEncryptionPassword();
      if (password.length == 0) {
        return new GroupChatController(socketClient, sessionState.getUserId(), null);
      }
      try {
        GroupCryptoManager crypto = new GroupCryptoManager(sessionState.getUserId(), password);
        return new GroupChatController(socketClient, sessionState.getUserId(), crypto);
      } catch (Exception exception) {
        System.getLogger(UserMainFrame.class.getName())
            .log(System.Logger.Level.ERROR, "Could not unlock local group-encryption keys", exception);
        SwingUtilities.invokeLater(
            () ->
                JOptionPane.showMessageDialog(
                    null,
                    "The local encryption-key vault could not be unlocked. Encrypted groups are unavailable for this login.",
                    "Encryption Key Vault",
                    JOptionPane.ERROR_MESSAGE));
        return new GroupChatController(socketClient, sessionState.getUserId(), null);
      }
  }

  private static String failureMessage(Throwable error) {
    Throwable cause = error;
    while ((cause instanceof java.util.concurrent.CompletionException || cause.getCause() != null)
        && cause.getCause() != null) {
      cause = cause.getCause();
    }
    return cause.getMessage() == null ? "The group request failed." : cause.getMessage();
  }

  private void handleFriendRequestEvent(FriendRequestInfo info) {
    if (friendRequestsPanel != null) {
      friendRequestsPanel.refreshRequests();
    }
    if (info.status() == FriendRequestStatus.PENDING) {
      footerStatusLabel.setText("● New friend request from @" + info.sender().username());
    } else if (info.status() == FriendRequestStatus.ACCEPTED && friendsPanel != null) {
      friendsPanel.refreshFriends();
    }
  }

  private boolean confirmFriendAction(FriendEntry friend, FriendsPanel.RelationshipAction action) {
    String prompt =
        action == FriendsPanel.RelationshipAction.BLOCK
            ? "Are you sure you want to block @"
                + friend.username()
                + "? This will remove them from your friends list and cancel pending requests."
            : "Are you sure you want to remove @" + friend.username() + " from your friends list?";
    return JOptionPane.showConfirmDialog(this, prompt, "Confirm Action", JOptionPane.YES_NO_OPTION)
        == JOptionPane.YES_OPTION;
  }

  private boolean confirmHistoryAction(ChatHistorySearchPanel.ActionConfirmation confirmation) {
    String message =
        switch (confirmation.action()) {
          case DELETE_FOR_ME ->
              "Hide " + confirmation.messageCount() + " message(s) from your account only?";
          case UNSEND -> "Mark " + confirmation.messageCount() + " message(s) as unsent?";
          case CLEAR_HISTORY -> "Clear this conversation's history for your account only?";
        };
    return JOptionPane.showConfirmDialog(
            this, message, "Confirm Chat History Action", JOptionPane.YES_NO_OPTION)
        == JOptionPane.YES_OPTION;
  }

  private boolean confirmGroupMemberAction(
      GroupConversation group, GroupMembersDialog.MemberAction action) {
    if (action != GroupMembersDialog.MemberAction.REMOVE) {
      return true;
    }
    return JOptionPane.showConfirmDialog(
            this,
            "Remove this member from the group "
                + group.name()
                + "?",
            "Confirm Member Removal",
            JOptionPane.YES_NO_OPTION)
        == JOptionPane.YES_OPTION;
  }

  private JComponent createPlaceholder(Destination destination) {
    JPanel placeholder = new JPanel(new BorderLayout());
    placeholder.setBackground(ChatTheme.SURFACE_WHITE);
    placeholder.setBorder(ChatTheme.createCardBorder());
    JLabel message = new JLabel(destination.label() + " screen", SwingConstants.CENTER);
    message.setFont(ChatTheme.FONT_SUBTITLE);
    message.setForeground(ChatTheme.TEXT_MUTED);
    placeholder.add(message, BorderLayout.CENTER);
    return placeholder;
  }
}
