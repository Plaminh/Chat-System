package com.chat.user.view;

import com.chat.common.dto.ResponseEnvelope;
import com.chat.common.dto.common.PageRequest;
import com.chat.common.dto.common.PageResult;
import com.chat.common.dto.social.FriendRequestDecisionRequest;
import com.chat.common.dto.social.FriendRequestIdTarget;
import com.chat.common.dto.social.FriendRequestInfo;
import com.chat.common.dto.social.FriendRequestListRequest;
import com.chat.common.dto.social.FriendRequestTarget;
import com.chat.common.dto.social.UserTarget;
import com.chat.common.dto.user.UserSearchRequest;
import com.chat.common.dto.user.UserSummary;
import com.chat.common.enums.ActionType;
import com.chat.common.enums.FriendRequestDecision;
import com.chat.common.enums.FriendRequestDirection;
import com.chat.common.enums.FriendRequestStatus;
import com.chat.common.enums.PresenceStatus;
import com.chat.common.ui.ChatTheme;
import com.chat.user.model.UserProfile;
import com.chat.user.network.SocketClient;
import com.fasterxml.jackson.core.JsonProcessingException;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

public final class FriendRequestsSearchPanel extends JPanel {
  private static final int REQUESTS_PAGE_SIZE = 100;
  private static final int SEARCH_PAGE_SIZE = 50;

  private final SocketClient decoder;
  private final BiFunction<ActionType, Object, CompletableFuture<ResponseEnvelope>> requestSender;
  private final List<FriendRequestInfo> requests = new ArrayList<>();
  private final List<UserSummary> searchResultUsers = new ArrayList<>();
  private final Set<String> friendUsernames;
  private final Set<String> outgoingRequestUsernames;
  private final Consumer<UserSummary> openChatHandler;
  private final Consumer<UserSummary> selectForGroupHandler;
  private final Runnable friendAcceptedHandler;
  private final JTextField requestFilterField = ChatTheme.createTextField(24);
  private final JComboBox<FriendRequestDirection> directionSelector =
      new JComboBox<>(FriendRequestDirection.values());
  private final JTextField searchField = ChatTheme.createTextField(24);
  private final JButton searchButton = ChatTheme.createPrimaryButton("Search");
  private final JLabel requestFeedback = new JLabel(" ", SwingConstants.LEFT);
  private final JLabel searchFeedback = new JLabel(" ", SwingConstants.LEFT);
  private final JPanel requestList = new JPanel();
  private final JPanel searchResults = new JPanel();
  private final JTabbedPane tabs = new JTabbedPane();
  private List<FriendRequestInfo> visibleRequests = List.of();
  private List<UserSummary> visibleSearchResults = List.of();
  private long requestSequence;
  private long searchSequence;
  private boolean hasSearched;

  public FriendRequestsSearchPanel(
      SocketClient socketClient,
      Set<String> friendUsernames,
      Set<String> outgoingRequestUsernames,
      Consumer<UserSummary> openChatHandler,
      Consumer<UserSummary> selectForGroupHandler,
      Runnable friendAcceptedHandler) {
    this(
        socketClient,
        socketClient == null
            ? (action, payload) ->
                CompletableFuture.failedFuture(
                    new IllegalStateException("Socket client is not configured"))
            : socketClient::sendAsync,
        friendUsernames,
        outgoingRequestUsernames,
        openChatHandler,
        selectForGroupHandler,
        friendAcceptedHandler);
  }

  FriendRequestsSearchPanel(
      SocketClient socketClient,
      BiFunction<ActionType, Object, CompletableFuture<ResponseEnvelope>> requestSender,
      Set<String> friendUsernames,
      Set<String> outgoingRequestUsernames,
      Consumer<UserSummary> openChatHandler,
      Consumer<UserSummary> selectForGroupHandler,
      Runnable friendAcceptedHandler) {
    super(new BorderLayout());
    this.decoder = socketClient != null ? socketClient : new SocketClient();
    this.requestSender = Objects.requireNonNull(requestSender, "requestSender");
    this.friendUsernames = Objects.requireNonNull(friendUsernames, "friendUsernames");
    this.outgoingRequestUsernames =
        Objects.requireNonNull(outgoingRequestUsernames, "outgoingRequestUsernames");
    this.openChatHandler = Objects.requireNonNull(openChatHandler, "openChatHandler");
    this.selectForGroupHandler =
        Objects.requireNonNull(selectForGroupHandler, "selectForGroupHandler");
    this.friendAcceptedHandler =
        Objects.requireNonNull(friendAcceptedHandler, "friendAcceptedHandler");
    buildContent();
    renderRequests();
    renderSearchResults();
    refreshRequests();
  }

  /** Sample profiles still used by the group screens until U12 connects them to the server. */
  public static List<UserProfile> createSampleDirectory() {
    return List.of(
        sampleProfile("quang.vo", "Võ Quang", "quang@example.test"),
        sampleProfile("thu.nguyen", "Nguyễn Thu", "thu@example.test"),
        sampleProfile("minh.tran", "Trần Minh", "minh@example.test"),
        sampleProfile("blocked.user", "Blocked User", "blocked@example.test"));
  }

  JTextField getRequestFilterField() {
    return requestFilterField;
  }

  JComboBox<FriendRequestDirection> getDirectionSelector() {
    return directionSelector;
  }

  JTextField getSearchField() {
    return searchField;
  }

  List<FriendRequestInfo> getVisibleRequests() {
    return visibleRequests;
  }

  List<FriendRequestInfo> getRequests() {
    return List.copyOf(requests);
  }

  List<UserSummary> getVisibleSearchResults() {
    return visibleSearchResults;
  }

  JLabel getSearchFeedback() {
    return searchFeedback;
  }

  /** Searches users on the server by username or full name ({@code SEARCH_USERS}). */
  public void searchUsers() {
    String query = searchField.getText().trim();
    if (query.startsWith("@")) {
      query = query.substring(1).trim();
    }
    long sequence = ++searchSequence;
    searchFeedback.setText(query.isEmpty() ? "Loading users..." : "Searching users...");
    requestSender
        .apply(
            ActionType.SEARCH_USERS,
            new UserSearchRequest(
                query.isEmpty() ? null : query, new PageRequest(0, SEARCH_PAGE_SIZE)))
        .whenComplete(
            (response, error) ->
                SwingUtilities.invokeLater(
                    () -> handleSearchResponse(sequence, response, error)));
  }

  public void refreshRequests() {
    FriendRequestDirection direction =
        (FriendRequestDirection) directionSelector.getSelectedItem();
    String rawQuery = requestFilterField.getText().trim();
    long sequence = ++requestSequence;
    requestFeedback.setText("Loading friend requests...");
    requestSender
        .apply(
            ActionType.LIST_FRIEND_REQUESTS,
            new FriendRequestListRequest(
                rawQuery.isEmpty() ? null : rawQuery,
                FriendRequestStatus.PENDING,
                direction,
                new PageRequest(0, REQUESTS_PAGE_SIZE)))
        .whenComplete(
            (response, error) ->
                SwingUtilities.invokeLater(
                    () -> handleListResponse(sequence, response, error)));
  }

  private void buildContent() {
    setBackground(ChatTheme.CANVAS_BG);
    setBorder(
        BorderFactory.createEmptyBorder(
            ChatTheme.SPACE_MD, ChatTheme.SPACE_MD, ChatTheme.SPACE_MD, ChatTheme.SPACE_MD));

    tabs.setFont(ChatTheme.FONT_BODY_BOLD);
    tabs.addTab("Friend Requests", buildRequestsTab());
    tabs.addTab("Find People", buildSearchTab());
    tabs.addChangeListener(
        event -> {
          if (tabs.getSelectedIndex() == 1 && !hasSearched) {
            searchUsers();
          }
        });
    add(tabs, BorderLayout.CENTER);

    requestFilterField.putClientProperty("JTextField.placeholderText", "Filter by username or name");
    searchField.putClientProperty("JTextField.placeholderText", "Username or full name");
    requestFilterField.getDocument().addDocumentListener(documentListener(this::refreshRequests));
    directionSelector.addActionListener(event -> refreshRequests());
    searchField.addActionListener(event -> searchUsers());
    searchButton.addActionListener(event -> searchUsers());
  }

  private JPanel buildRequestsTab() {
    JPanel panel = new JPanel(new BorderLayout(ChatTheme.SPACE_MD, ChatTheme.SPACE_MD));
    panel.setBackground(ChatTheme.CANVAS_BG);
    panel.setBorder(BorderFactory.createEmptyBorder(ChatTheme.SPACE_MD, 0, 0, 0));
    JLabel title = new JLabel("Friend Requests");
    title.setFont(ChatTheme.FONT_TITLE);
    title.setForeground(ChatTheme.TEXT_PRIMARY);
    JButton refresh = ChatTheme.createSecondaryButton("Refresh");
    refresh.addActionListener(event -> refreshRequests());
    JPanel heading = new JPanel(new BorderLayout(ChatTheme.SPACE_SM, ChatTheme.SPACE_SM));
    heading.setOpaque(false);
    JPanel controls = new JPanel(new GridLayout(0, 1, 0, ChatTheme.SPACE_XS));
    controls.setOpaque(false);
    JPanel filters = new JPanel(new BorderLayout(ChatTheme.SPACE_SM, 0));
    filters.setOpaque(false);
    filters.add(directionSelector, BorderLayout.WEST);
    filters.add(requestFilterField, BorderLayout.CENTER);
    filters.add(refresh, BorderLayout.EAST);
    controls.add(title);
    controls.add(filters);
    controls.add(requestFeedback);
    heading.add(controls, BorderLayout.NORTH);
    requestList.setLayout(new javax.swing.BoxLayout(requestList, javax.swing.BoxLayout.Y_AXIS));
    requestList.setBackground(ChatTheme.CANVAS_BG);
    JScrollPane scroll = new JScrollPane(requestList);
    scroll.setBorder(BorderFactory.createEmptyBorder());
    scroll.getViewport().setBackground(ChatTheme.CANVAS_BG);
    panel.add(heading, BorderLayout.NORTH);
    panel.add(scroll, BorderLayout.CENTER);
    return panel;
  }

  private JPanel buildSearchTab() {
    JPanel panel = new JPanel(new BorderLayout(ChatTheme.SPACE_MD, ChatTheme.SPACE_MD));
    panel.setBackground(ChatTheme.CANVAS_BG);
    panel.setBorder(BorderFactory.createEmptyBorder(ChatTheme.SPACE_MD, 0, 0, 0));
    JLabel title = new JLabel("Find People");
    title.setFont(ChatTheme.FONT_TITLE);
    title.setForeground(ChatTheme.TEXT_PRIMARY);
    JLabel description = new JLabel("Search by username or full name.");
    description.setFont(ChatTheme.FONT_BODY);
    description.setForeground(ChatTheme.TEXT_MUTED);
    JPanel heading = new JPanel(new BorderLayout(ChatTheme.SPACE_SM, ChatTheme.SPACE_SM));
    heading.setOpaque(false);
    JPanel titleBlock = new JPanel(new GridLayout(0, 1, 0, ChatTheme.SPACE_XS));
    titleBlock.setOpaque(false);
    titleBlock.add(title);
    titleBlock.add(description);
    JPanel searchBar = new JPanel(new BorderLayout(ChatTheme.SPACE_SM, 0));
    searchBar.setOpaque(false);
    searchBar.add(searchField, BorderLayout.CENTER);
    searchBar.add(searchButton, BorderLayout.EAST);
    JPanel searchControls = new JPanel(new GridLayout(0, 1, 0, ChatTheme.SPACE_XS));
    searchControls.setOpaque(false);
    searchControls.add(searchBar);
    searchControls.add(searchFeedback);
    heading.add(titleBlock, BorderLayout.NORTH);
    heading.add(searchControls, BorderLayout.SOUTH);
    searchResults.setLayout(new javax.swing.BoxLayout(searchResults, javax.swing.BoxLayout.Y_AXIS));
    searchResults.setBackground(ChatTheme.CANVAS_BG);
    JScrollPane scroll = new JScrollPane(searchResults);
    scroll.setBorder(BorderFactory.createEmptyBorder());
    scroll.getViewport().setBackground(ChatTheme.CANVAS_BG);
    panel.add(heading, BorderLayout.NORTH);
    panel.add(scroll, BorderLayout.CENTER);
    return panel;
  }

  private void handleListResponse(
      long sequence, ResponseEnvelope response, Throwable error) {
    if (sequence != requestSequence) {
      return;
    }
    if (error != null) {
      requestFeedback.setText("Could not load friend requests: " + error.getMessage());
      return;
    }
    if (response == null || !response.success()) {
      requestFeedback.setText(
          response == null
              ? "Could not load friend requests: empty server response."
              : response.errorCode() + ": " + response.message());
      return;
    }
    try {
      PageResult<FriendRequestInfo> page =
          decoder.decodePage(response.data(), FriendRequestInfo.class);
      requests.clear();
      requests.addAll(page.items());
      requestFeedback.setText(
          requests.isEmpty() ? "No pending friend requests." : requests.size() + " request(s)");
      renderRequests();
      renderSearchResults();
    } catch (JsonProcessingException exception) {
      requestFeedback.setText("Could not read friend requests: " + exception.getMessage());
    }
  }

  private void renderRequests() {
    String filter = requestFilterField.getText().trim().toLowerCase(Locale.ROOT);
    FriendRequestDirection direction =
        (FriendRequestDirection) directionSelector.getSelectedItem();
    visibleRequests =
        requests.stream()
            .filter(request -> request.status() == FriendRequestStatus.PENDING)
            .filter(
                request -> {
                  UserSummary person = otherUser(request, direction);
                  return filter.isEmpty()
                      || person.username().toLowerCase(Locale.ROOT).contains(filter)
                      || person.fullName().toLowerCase(Locale.ROOT).contains(filter);
                })
            .toList();
    requestList.removeAll();
    if (visibleRequests.isEmpty()) {
      requestList.add(emptyLabel("No matching friend requests."));
    } else {
      for (FriendRequestInfo request : visibleRequests) {
        requestList.add(createRequestRow(request, direction));
        requestList.add(javax.swing.Box.createVerticalStrut(ChatTheme.SPACE_SM));
      }
    }
    requestList.revalidate();
    requestList.repaint();
  }

  private void handleSearchResponse(long sequence, ResponseEnvelope response, Throwable error) {
    if (sequence != searchSequence) {
      return;
    }
    if (error != null) {
      searchFeedback.setText("Could not search users on the server.");
      return;
    }
    if (response == null || !response.success() || response.data() == null) {
      searchFeedback.setText(failureMessage(response, "Could not search users on the server."));
      return;
    }
    try {
      PageResult<UserSummary> page = decoder.decodePage(response.data(), UserSummary.class);
      searchResultUsers.clear();
      if (page != null) {
        searchResultUsers.addAll(page.items());
      }
      hasSearched = true;
      searchFeedback.setText(searchResultUsers.size() + " user(s) found.");
      renderSearchResults();
    } catch (JsonProcessingException exception) {
      searchFeedback.setText("The server returned an invalid search result.");
    }
  }

  private void renderSearchResults() {
    visibleSearchResults = List.copyOf(searchResultUsers);
    searchResults.removeAll();
    if (!hasSearched) {
      searchResults.add(emptyLabel("Enter a username or full name to start searching."));
    } else if (visibleSearchResults.isEmpty()) {
      searchResults.add(emptyLabel("No matching users found."));
    } else {
      for (UserSummary user : visibleSearchResults) {
        searchResults.add(createSearchResultRow(user));
        searchResults.add(javax.swing.Box.createVerticalStrut(ChatTheme.SPACE_SM));
      }
    }
    searchResults.revalidate();
    searchResults.repaint();
  }

  private JPanel createRequestRow(
      FriendRequestInfo request, FriendRequestDirection direction) {
    UserSummary person = otherUser(request, direction);
    JPanel row = ChatTheme.createCardPanel();
    row.setLayout(new BorderLayout(ChatTheme.SPACE_MD, ChatTheme.SPACE_MD));
    JLabel identity = new JLabel(person.fullName() + "  •  @" + person.username());
    identity.setFont(ChatTheme.FONT_BODY_BOLD);
    identity.setForeground(ChatTheme.TEXT_PRIMARY);
    JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, ChatTheme.SPACE_XS, 0));
    actions.setOpaque(false);
    if (direction == FriendRequestDirection.INCOMING) {
      JButton accept = ChatTheme.createPrimaryButton("Accept");
      accept.addActionListener(
          event ->
              respondToRequest(
                  request, new FriendRequestDecisionRequest(
                      request.friendRequestId(), FriendRequestDecision.ACCEPT)));
      JButton decline = ChatTheme.createSecondaryButton("Decline");
      decline.addActionListener(
          event ->
              respondToRequest(
                  request, new FriendRequestDecisionRequest(
                      request.friendRequestId(), FriendRequestDecision.DECLINE)));
      actions.add(accept);
      actions.add(decline);
    } else {
      JButton cancel = ChatTheme.createSecondaryButton("Cancel");
      cancel.addActionListener(
          event ->
              cancelRequest(request, new FriendRequestIdTarget(request.friendRequestId())));
      actions.add(cancel);
    }
    row.add(identity, BorderLayout.CENTER);
    row.add(actions, BorderLayout.EAST);
    Dimension preferred = row.getPreferredSize();
    row.setMaximumSize(new Dimension(Integer.MAX_VALUE, preferred.height));
    return row;
  }

  private void respondToRequest(
      FriendRequestInfo request, FriendRequestDecisionRequest decision) {
    requestFeedback.setText("Updating friend request...");
    requestSender
        .apply(ActionType.RESPOND_FRIEND_REQUEST, decision)
        .whenComplete(
            (response, error) ->
                SwingUtilities.invokeLater(
                    () -> handleDecisionResponse(request, response, error)));
  }

  private void cancelRequest(FriendRequestInfo request, FriendRequestIdTarget target) {
    requestFeedback.setText("Canceling friend request...");
    requestSender
        .apply(ActionType.CANCEL_FRIEND_REQUEST, target)
        .whenComplete(
            (response, error) ->
                SwingUtilities.invokeLater(
                    () -> handleDecisionResponse(request, response, error)));
  }

  private void handleDecisionResponse(
      FriendRequestInfo request, ResponseEnvelope response, Throwable error) {
    if (error != null) {
      requestFeedback.setText("Could not update friend request: " + error.getMessage());
      return;
    }
    if (response == null || !response.success()) {
      requestFeedback.setText(
          response == null
              ? "Could not update friend request: empty server response."
              : response.errorCode() + ": " + response.message());
      return;
    }
    try {
      FriendRequestInfo result = decoder.decodeData(response.data(), FriendRequestInfo.class);
      requests.removeIf(
          item -> item.friendRequestId() == request.friendRequestId());
      requestFeedback.setText(
          "Friend request "
              + (result.status() == FriendRequestStatus.ACCEPTED
                  ? "accepted."
                  : result.status().name().toLowerCase(Locale.ROOT) + "."));
      renderRequests();
      renderSearchResults();
      if (result.status() == FriendRequestStatus.ACCEPTED) {
        friendUsernames.add(result.sender().username());
        friendAcceptedHandler.run();
      }
    } catch (JsonProcessingException exception) {
      requestFeedback.setText("Could not read friend request response: " + exception.getMessage());
    }
  }

  private JPanel createSearchResultRow(UserSummary user) {
    JPanel row = ChatTheme.createCardPanel();
    row.setLayout(new BorderLayout(ChatTheme.SPACE_MD, ChatTheme.SPACE_MD));
    boolean online = user.presence() == PresenceStatus.ONLINE;
    JLabel identity =
        new JLabel(
            user.fullName()
                + "  •  @"
                + user.username()
                + "  •  "
                + (online ? "Online" : "Offline"));
    identity.setFont(ChatTheme.FONT_BODY_BOLD);
    identity.setForeground(ChatTheme.TEXT_PRIMARY);
    JButton chat = ChatTheme.createPrimaryButton("Message");
    chat.addActionListener(event -> openDirectConversation(user, chat));
    JButton addToGroup = ChatTheme.createSecondaryButton("Add to Group");
    addToGroup.addActionListener(event -> selectForGroupHandler.accept(user));
    JButton addFriend = ChatTheme.createSecondaryButton("Add Friend");
    boolean alreadyFriend = containsUsername(friendUsernames, user.username());
    boolean incomingRequest =
        requests.stream()
            .anyMatch(
                request ->
                    request.status() == FriendRequestStatus.PENDING
                        && request.sender().userId() == user.userId());
    boolean outgoingRequest = containsUsername(outgoingRequestUsernames, user.username());
    if (alreadyFriend) {
      addFriend.setText("Friends");
    } else if (incomingRequest) {
      addFriend.setText("Request Received");
    } else if (outgoingRequest) {
      addFriend.setText("Request Sent");
    } else {
      addFriend.addActionListener(event -> sendFriendRequest(user, addFriend));
    }
    addFriend.setEnabled(!alreadyFriend && !incomingRequest && !outgoingRequest);
    JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, ChatTheme.SPACE_XS, 0));
    actions.setOpaque(false);
    actions.add(addFriend);
    actions.add(chat);
    actions.add(addToGroup);
    row.add(identity, BorderLayout.CENTER);
    row.add(actions, BorderLayout.EAST);
    return row;
  }

  private void sendFriendRequest(UserSummary user, JButton button) {
    button.setEnabled(false);
    searchFeedback.setText("Sending friend request to @" + user.username() + "...");
    requestSender
        .apply(ActionType.SEND_FRIEND_REQUEST, new FriendRequestTarget(user.userId()))
        .whenComplete(
            (response, error) ->
                SwingUtilities.invokeLater(
                    () -> {
                      if (error != null || response == null || !response.success()) {
                        button.setEnabled(true);
                        searchFeedback.setText(
                            failureMessage(response, "Could not send friend request."));
                        return;
                      }
                      outgoingRequestUsernames.add(user.username());
                      searchFeedback.setText("Friend request sent to @" + user.username() + ".");
                      renderSearchResults();
                    }));
  }

  /** Opens (or creates) the direct conversation on the server, then shows the chat. */
  private void openDirectConversation(UserSummary user, JButton button) {
    button.setEnabled(false);
    searchFeedback.setText("Opening conversation with @" + user.username() + "...");
    requestSender
        .apply(ActionType.OPEN_DIRECT_CONVERSATION, new UserTarget(user.userId()))
        .whenComplete(
            (response, error) ->
                SwingUtilities.invokeLater(
                    () -> {
                      button.setEnabled(true);
                      if (error != null || response == null || !response.success()) {
                        searchFeedback.setText(
                            failureMessage(response, "Could not open the conversation."));
                        return;
                      }
                      searchFeedback.setText(" ");
                      openChatHandler.accept(user);
                    }));
  }

  private static String failureMessage(ResponseEnvelope response, String fallback) {
    return response != null && response.message() != null ? response.message() : fallback;
  }

  private UserSummary otherUser(
      FriendRequestInfo request, FriendRequestDirection direction) {
    return direction == FriendRequestDirection.OUTGOING ? request.receiver() : request.sender();
  }

  private boolean containsUsername(Set<String> usernames, String username) {
    return usernames.stream().anyMatch(candidate -> candidate.equalsIgnoreCase(username));
  }

  private JLabel emptyLabel(String text) {
    JLabel label = new JLabel(text);
    label.setFont(ChatTheme.FONT_BODY);
    label.setForeground(ChatTheme.TEXT_MUTED);
    label.setBorder(
        BorderFactory.createEmptyBorder(
            ChatTheme.SPACE_LG, ChatTheme.SPACE_MD, ChatTheme.SPACE_LG, ChatTheme.SPACE_MD));
    return label;
  }

  private DocumentListener documentListener(Runnable update) {
    return new DocumentListener() {
      @Override
      public void insertUpdate(DocumentEvent event) {
        update.run();
      }

      @Override
      public void removeUpdate(DocumentEvent event) {
        update.run();
      }

      @Override
      public void changedUpdate(DocumentEvent event) {
        update.run();
      }
    };
  }

  private static UserProfile sampleProfile(String username, String fullName, String email) {
    return new UserProfile(
        username, fullName, email, "Sample address", java.time.LocalDate.of(2000, 1, 1),
        "Not specified");
  }
}
