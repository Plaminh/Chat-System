package com.chat.user.view;

import com.chat.common.dto.ResponseEnvelope;
import com.chat.common.dto.chat.ConversationSummary;
import com.chat.common.dto.chat.ConversationTarget;
import com.chat.common.dto.chat.MessageHistoryRequest;
import com.chat.common.dto.chat.MessageInfo;
import com.chat.common.dto.chat.MessageTarget;
import com.chat.common.dto.chat.SendMessageRequest;
import com.chat.common.dto.common.PageRequest;
import com.chat.common.dto.common.PageResult;
import com.chat.common.dto.social.UserTarget;
import com.chat.common.enums.ActionType;
import com.chat.common.ui.ChatTheme;
import com.chat.user.component.MessageBubble;
import com.chat.user.controller.ChatWorkspaceController;
import com.chat.user.model.ChatMessage;
import com.chat.user.model.Conversation;
import com.chat.user.network.SocketClient;
import com.fasterxml.jackson.core.JsonProcessingException;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import javax.swing.BorderFactory;
import javax.swing.DefaultListCellRenderer;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.ListSelectionModel;
import javax.swing.SwingConstants;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

public final class ChatWorkspacePanel extends JPanel {
  private static final int MESSAGE_PAGE_SIZE = 100;

  private final List<Conversation> conversations;
  private final String currentUsername;
  private final ChatWorkspaceController controller;
  private final SocketClient decoder;
  private final boolean remoteEnabled;
  private final BiFunction<ActionType, Object, CompletableFuture<ResponseEnvelope>> requestSender;
  private final DefaultListModel<Conversation> conversationListModel = new DefaultListModel<>();
  private final JList<Conversation> conversationList = new JList<>(conversationListModel);
  private final javax.swing.JTextField conversationFilter = ChatTheme.createTextField(22);
  private final JPanel messageList = new JPanel();
  private final JTextArea composer = new JTextArea(3, 32);
  private final JScrollPane messageScroll = new JScrollPane(messageList);
  private final JLabel conversationTitle = new JLabel("Conversation");
  private final JLabel feedbackLabel = new JLabel(" ", SwingConstants.LEFT);
  private final JButton loadOlderMessagesButton = ChatTheme.createSecondaryButton("Load Older");
  private final JButton reportSpamButton = ChatTheme.createSecondaryButton("Report Spam");
  private final Set<String> loadedHistories = new HashSet<>();
  private final Set<String> loadingHistories = new HashSet<>();
  private final Set<String> loadingHistoryPages = new HashSet<>();
  private final Map<String, Integer> nextHistoryPages = new HashMap<>();
  private final Map<String, Integer> totalHistoryPages = new HashMap<>();
  private long conversationRefreshSequence;
  private Conversation selectedConversation;
  private String focusConversationId;
  private String focusMessageId;
  private long focusScrollSequence;
  private Runnable historySearchHandler = this::showUnavailableAction;
  private Consumer<String> writingAssistHandler = draft -> showUnavailableAction();
  private Consumer<Conversation> spamReportHandler = conversation -> showUnavailableAction();

  public ChatWorkspacePanel(List<Conversation> conversations, String currentUsername) {
    this(conversations, currentUsername, new ChatWorkspaceController());
  }

  public ChatWorkspacePanel(
      List<Conversation> conversations,
      String currentUsername,
      ChatWorkspaceController controller) {
    this(conversations, currentUsername, controller, null, null);
  }

  public ChatWorkspacePanel(String currentUsername, SocketClient socketClient) {
    this(List.of(), currentUsername, new ChatWorkspaceController(), socketClient, null);
  }

  ChatWorkspacePanel(
      String currentUsername,
      SocketClient socketClient,
      BiFunction<ActionType, Object, CompletableFuture<ResponseEnvelope>> requestSender) {
    this(List.of(), currentUsername, new ChatWorkspaceController(), socketClient, requestSender);
  }

  private ChatWorkspacePanel(
      List<Conversation> conversations,
      String currentUsername,
      ChatWorkspaceController controller,
      SocketClient socketClient,
      BiFunction<ActionType, Object, CompletableFuture<ResponseEnvelope>> requestSender) {
    super(new BorderLayout(ChatTheme.SPACE_MD, ChatTheme.SPACE_MD));
    this.conversations = new ArrayList<>(Objects.requireNonNull(conversations, "conversations"));
    this.currentUsername = Objects.requireNonNull(currentUsername, "currentUsername");
    this.controller = Objects.requireNonNull(controller, "controller");
    this.decoder = socketClient != null ? socketClient : new SocketClient();
    this.remoteEnabled = socketClient != null || requestSender != null;
    this.requestSender =
        requestSender != null
            ? requestSender
            : socketClient == null
                ? (action, payload) ->
                    CompletableFuture.failedFuture(
                        new IllegalStateException("Socket client is not configured"))
                : socketClient::sendAsync;
    buildContent();
    renderConversationList();
    if (!conversationListModel.isEmpty()) {
      conversationList.setSelectedIndex(0);
    } else {
      renderMessages();
    }
  }

  public void refreshConversations() {
    if (socketClientUnavailable()) {
      return;
    }
    long sequence = ++conversationRefreshSequence;
    loadConversationPage(sequence, 0, new ArrayList<>());
  }

  public void openConversationFor(long peerUserId, String username, String displayName) {
    if (peerUserId <= 0) {
      feedback("Could not open the conversation: invalid user.", true);
      return;
    }
    Conversation existing =
        conversations.stream()
            .filter(conversation -> conversation.peerUserId() == peerUserId)
            .findFirst()
            .orElse(null);
    if (existing != null) {
      selectedConversation = existing;
      renderConversationList();
      conversationList.setSelectedValue(existing, true);
      loadSelectedHistory();
      return;
    }
    requestSender
        .apply(ActionType.OPEN_DIRECT_CONVERSATION, new UserTarget(peerUserId))
        .whenComplete(
            (response, error) ->
                javax.swing.SwingUtilities.invokeLater(
                    () ->
                        handleOpenConversation(
                            peerUserId, username, displayName, response, error)));
  }

  public static List<Conversation> createSampleConversations() {
    return List.of(
        new Conversation(
            "direct-mai-anh",
            "mai.anh",
            "Lê Mai Anh",
            List.of(
                new ChatMessage(
                    "message-1",
                    "mai.anh",
                    "Hi! I sent over the sample document.",
                    LocalDateTime.of(2026, 10, 27, 10, 32),
                    false,
                    false),
                new ChatMessage(
                    "message-2",
                    "alex.morgan",
                    "Thanks, I will review it and get back to you soon.",
                    LocalDateTime.of(2026, 10, 27, 10, 38),
                    false,
                    false))),
        new Conversation(
            "direct-minh-tran",
            "minh.tran",
            "Trần Minh",
            List.of(
                new ChatMessage(
                    "message-3",
                    "minh.tran",
                    "Are we still meeting this afternoon?",
                    LocalDateTime.of(2026, 10, 26, 15, 5),
                    false,
                    false))));
  }

  JTextArea getComposer() {
    return composer;
  }

  Conversation getSelectedConversation() {
    return selectedConversation;
  }

  List<Conversation> getConversations() {
    return List.copyOf(conversations);
  }

  JPanel getMessageList() {
    return messageList;
  }

  JLabel getFeedbackLabel() {
    return feedbackLabel;
  }

  public void setActionHandlers(
      Runnable historySearchHandler, Consumer<String> writingAssistHandler) {
    this.historySearchHandler =
        Objects.requireNonNull(historySearchHandler, "historySearchHandler");
    this.writingAssistHandler =
        Objects.requireNonNull(writingAssistHandler, "writingAssistHandler");
  }

  public void setSpamReportHandler(Consumer<Conversation> spamReportHandler) {
    this.spamReportHandler = Objects.requireNonNull(spamReportHandler, "spamReportHandler");
  }

  public void openConversationFor(String username, String displayName) {
    Conversation conversation =
        controller.findOrCreateConversation(conversations, username, displayName);
    renderConversationList();
    conversationList.setSelectedValue(conversation, true);
  }

  public void openSearchResult(ChatHistorySearchPanel.SearchResult result) {
    Objects.requireNonNull(result, "result");
    conversationFilter.setText("");
    Conversation conversation =
        findConversation(result.conversation().conversationId()).orElse(result.conversation());
    if (!conversations.contains(conversation)) {
      conversations.add(conversation);
      renderConversationList();
    }
    focusConversationId = conversation.conversationId();
    focusMessageId = result.message().messageId();
    selectedConversation = conversation;
    conversationList.setSelectedValue(conversation, true);
    if (conversation.messages().stream()
        .noneMatch(message -> message.messageId().equals(result.message().messageId()))) {
      conversation.addMessage(result.message());
      sortMessages(conversation);
    }
    // Start the history load first so the target stays pending until that page is rendered.
    loadSelectedHistory();
    renderMessages();
  }

  /**
   * Scrolls to and highlights the message chosen from search results. The list is laid out first,
   * because a bubble has no position until then; the scroll is repeated on the next EDT turn so
   * later layout work does not move the view away. The target stays pending while the
   * conversation's first history page is loading, so the re-render after that load scrolls again.
   *
   * @return true when the view was moved to the search hit
   */
  private boolean scrollToFocusedMessage() {
    if (focusMessageId == null) {
      return false;
    }
    if (selectedConversation == null) {
      // Transient: renderConversationList() clears the list model before reselecting.
      return false;
    }
    if (!selectedConversation.conversationId().equals(focusConversationId)) {
      focusConversationId = null;
      focusMessageId = null;
      return false;
    }
    MessageBubble target = findBubble(focusMessageId);
    if (target == null) {
      return false;
    }
    target.setBackground(ChatTheme.PRIMARY_SOFT_BG);
    layOutMessageView();
    messageList.scrollRectToVisible(target.getBounds());
    String messageId = focusMessageId;
    long sequence = ++focusScrollSequence;
    // Re-renders triggered in the same EDT turn (for example by refreshing the conversation list)
    // must keep the target, so only the latest scroll releases it, on the next turn and only once
    // history has loaded.
    javax.swing.SwingUtilities.invokeLater(
        () -> {
          if (sequence != focusScrollSequence || !messageId.equals(focusMessageId)) {
            return;
          }
          MessageBubble current = findBubble(messageId);
          if (current != null) {
            layOutMessageView();
            messageList.scrollRectToVisible(current.getBounds());
          }
          if (!loadingHistories.contains(focusConversationId)) {
            focusConversationId = null;
            focusMessageId = null;
          }
        });
    return true;
  }

  /**
   * Lays out the message view now so bubbles have positions before scrolling. {@code validate()}
   * does nothing while the panel is not displayable (for example in headless tests), so the layout
   * is then applied directly.
   */
  private void layOutMessageView() {
    messageScroll.validate();
    if (!messageScroll.isValid()) {
      layOutTree(messageScroll);
    }
  }

  private static void layOutTree(java.awt.Container container) {
    container.doLayout();
    for (java.awt.Component child : container.getComponents()) {
      if (child instanceof java.awt.Container nested) {
        layOutTree(nested);
      }
    }
  }

  private MessageBubble findBubble(String messageId) {
    for (java.awt.Component component : messageList.getComponents()) {
      if (component instanceof MessageBubble bubble
          && messageId.equals(bubble.getClientProperty("messageId"))) {
        return bubble;
      }
    }
    return null;
  }

  public void setDraftText(String draft) {
    composer.setText(Objects.requireNonNull(draft, "draft"));
  }

  public String getDraftText() {
    return composer.getText();
  }

  void sendSampleMessage() {
    String content = composer.getText().trim();
    if (content.isEmpty()) {
      feedbackLabel.setText("Enter a message before continuing.");
      feedbackLabel.setForeground(ChatTheme.DANGER);
      return;
    }
    if (selectedConversation == null) {
      feedbackLabel.setText("Select a conversation before composing a message.");
      feedbackLabel.setForeground(ChatTheme.DANGER);
      return;
    }

    if (!remoteEnabled) {
      selectedConversation.addMessage(
          new ChatMessage(
              UUID.randomUUID().toString(),
              currentUsername,
              content,
              LocalDateTime.now(),
              false,
              false));
      composer.setText("");
      feedback("Sample message added to this session; it was not sent.", false);
      renderMessages();
      renderConversationList();
    } else if (selectedConversation.peerUserId() > 0) {
      sendRemoteMessage(content);
    } else {
      feedback("This conversation is not connected to the server.", true);
    }
  }

  public void receiveMessage(MessageInfo message) {
    Objects.requireNonNull(message, "message");
    String conversationId = Long.toString(message.conversationId());
    Conversation conversation = findConversation(conversationId).orElse(null);
    if (conversation == null) {
      refreshConversations();
      return;
    }
    addMessageIfMissing(conversation, toChatMessage(message));
    if (selectedConversation == conversation) {
      renderMessages();
    }
    renderConversationList();
  }

  public CompletableFuture<Void> deleteMessagesForMe(
      Conversation conversation, List<String> messageIds) {
    List<CompletableFuture<ResponseEnvelope>> requests =
        messageIds.stream()
            .map(
                messageId ->
                    requestSender
                        .apply(
                            ActionType.DELETE_MESSAGE_FOR_ME,
                            new MessageTarget(Long.parseLong(messageId)))
                        .thenApply(
                            response -> {
                              requireSuccess(response);
                              return response;
                            }))
            .toList();
    return CompletableFuture.allOf(requests.toArray(CompletableFuture[]::new))
        .thenRun(
            () ->
                javax.swing.SwingUtilities.invokeLater(
                    () -> {
                      for (String messageId : messageIds) {
                        conversation.messages().stream()
                            .filter(message -> message.messageId().equals(messageId))
                            .findFirst()
                            .ifPresent(
                                message ->
                                    conversation.replaceMessage(
                                        messageId, message.removeForCurrentUser()));
                      }
                      loadedHistories.remove(conversation.conversationId());
                      if (selectedConversation == conversation) {
                        renderMessages();
                      }
                    }));
  }

  public CompletableFuture<Void> clearConversationHistory(Conversation conversation) {
    return requestSender
        .apply(
            ActionType.CLEAR_CONVERSATION_HISTORY,
            new ConversationTarget(Long.parseLong(conversation.conversationId())))
        .thenApply(
            response -> {
              requireSuccess(response);
              javax.swing.SwingUtilities.invokeLater(
                  () -> {
                    conversation.clearMessages();
                    loadedHistories.add(conversation.conversationId());
                    nextHistoryPages.put(conversation.conversationId(), 0);
                    totalHistoryPages.put(conversation.conversationId(), 0);
                    if (selectedConversation == conversation) {
                      renderMessages();
                    }
                    renderConversationList();
                  });
              return null;
            });
  }

  private void buildContent() {
    setBackground(ChatTheme.CANVAS_BG);
    setBorder(
        BorderFactory.createEmptyBorder(
            ChatTheme.SPACE_MD, ChatTheme.SPACE_MD, ChatTheme.SPACE_MD, ChatTheme.SPACE_MD));

    JPanel conversationPane = buildConversationPane();
    JPanel chatPane = buildChatPane();
    javax.swing.JSplitPane splitPane =
        new javax.swing.JSplitPane(
            javax.swing.JSplitPane.HORIZONTAL_SPLIT, conversationPane, chatPane);
    conversationPane.setMinimumSize(new Dimension(180, 0));
    chatPane.setMinimumSize(new Dimension(360, 0));
    splitPane.setResizeWeight(0.30);
    splitPane.setDividerLocation(300);
    splitPane.setDividerSize(8);
    splitPane.setContinuousLayout(true);
    splitPane.setOneTouchExpandable(false);
    splitPane.setBackground(ChatTheme.PRIMARY);
    splitPane.putClientProperty("JSplitPane.dividerColor", ChatTheme.PRIMARY);
    splitPane.setBorder(null);
    add(splitPane, BorderLayout.CENTER);
  }

  private JPanel buildConversationPane() {
    JPanel pane = new JPanel(new BorderLayout(ChatTheme.SPACE_SM, ChatTheme.SPACE_SM));
    pane.setBackground(ChatTheme.SURFACE_WHITE);
    pane.setBorder(
        BorderFactory.createEmptyBorder(
            ChatTheme.SPACE_MD, ChatTheme.SPACE_MD, ChatTheme.SPACE_MD, ChatTheme.SPACE_MD));
    JLabel title = new JLabel("Conversations");
    title.setFont(ChatTheme.FONT_TITLE);
    title.setForeground(ChatTheme.TEXT_PRIMARY);
    conversationFilter.putClientProperty("JTextField.placeholderText", "Search conversations");
    JPanel heading = new JPanel(new BorderLayout(ChatTheme.SPACE_SM, ChatTheme.SPACE_SM));
    heading.setOpaque(false);
    heading.add(title, BorderLayout.NORTH);
    heading.add(conversationFilter, BorderLayout.SOUTH);

    conversationList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
    conversationList.setCellRenderer(new ConversationCellRenderer());
    conversationList.setBackground(ChatTheme.SURFACE_WHITE);
    conversationList.setFixedCellHeight(64);
    conversationList.addListSelectionListener(
        event -> {
          if (!event.getValueIsAdjusting()) {
            selectedConversation = conversationList.getSelectedValue();
            renderMessages();
            loadSelectedHistory();
          }
        });
    conversationFilter
        .getDocument()
        .addDocumentListener(
            new DocumentListener() {
              @Override
              public void insertUpdate(DocumentEvent event) {
                renderConversationList();
              }

              @Override
              public void removeUpdate(DocumentEvent event) {
                renderConversationList();
              }

              @Override
              public void changedUpdate(DocumentEvent event) {
                renderConversationList();
              }
            });

    pane.add(heading, BorderLayout.NORTH);
    pane.add(new JScrollPane(conversationList), BorderLayout.CENTER);
    return pane;
  }

  private JPanel buildChatPane() {
    JPanel pane = new JPanel(new BorderLayout(ChatTheme.SPACE_MD, ChatTheme.SPACE_MD));
    pane.setBackground(ChatTheme.CANVAS_BG);
    JPanel header = new JPanel(new BorderLayout());
    header.setBackground(ChatTheme.SURFACE_WHITE);
    header.setBorder(
        BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(0, 0, 1, 0, ChatTheme.BORDER),
            BorderFactory.createEmptyBorder(
                ChatTheme.SPACE_MD, ChatTheme.SPACE_MD, ChatTheme.SPACE_MD, ChatTheme.SPACE_MD)));
    conversationTitle.setFont(ChatTheme.FONT_SUBTITLE);
    conversationTitle.setForeground(ChatTheme.TEXT_PRIMARY);
    JButton historySearch = ChatTheme.createSecondaryButton("Search History");
    historySearch.addActionListener(event -> historySearchHandler.run());
    loadOlderMessagesButton.addActionListener(event -> loadOlderMessages());
    reportSpamButton.addActionListener(
        event -> {
          if (selectedConversation != null) {
            spamReportHandler.accept(selectedConversation);
          }
        });
    JPanel headerActions = new JPanel(new FlowLayout(FlowLayout.RIGHT, ChatTheme.SPACE_XS, 0));
    headerActions.setOpaque(false);
    headerActions.add(loadOlderMessagesButton);
    headerActions.add(historySearch);
    headerActions.add(reportSpamButton);
    header.add(conversationTitle, BorderLayout.WEST);
    header.add(headerActions, BorderLayout.EAST);

    messageList.setLayout(new javax.swing.BoxLayout(messageList, javax.swing.BoxLayout.Y_AXIS));
    messageList.setBackground(ChatTheme.CANVAS_BG);
    messageList.setOpaque(true);
    messageScroll.setBorder(BorderFactory.createEmptyBorder());
    messageScroll.setBackground(ChatTheme.CANVAS_BG);
    messageScroll.setOpaque(true);
    messageScroll.getViewport().setBackground(ChatTheme.CANVAS_BG);
    messageScroll.getViewport().setOpaque(true);

    composer.setFont(ChatTheme.FONT_BODY);
    composer.setLineWrap(true);
    composer.setWrapStyleWord(true);
    composer.setBorder(
        BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(ChatTheme.BORDER),
            BorderFactory.createEmptyBorder(
                ChatTheme.SPACE_SM, ChatTheme.SPACE_SM, ChatTheme.SPACE_SM, ChatTheme.SPACE_SM)));
    composer.setText("");
    JButton sendButton = ChatTheme.createPrimaryButton("Send");
    sendButton.addActionListener(event -> sendSampleMessage());
    JButton assistButton = ChatTheme.createSecondaryButton("Writing Assistant");
    assistButton.addActionListener(event -> writingAssistHandler.accept(composer.getText()));
    JPanel composeActions = new JPanel(new FlowLayout(FlowLayout.RIGHT));
    composeActions.setOpaque(false);
    composeActions.add(feedbackLabel);
    composeActions.add(assistButton);
    composeActions.add(sendButton);

    JPanel composerPane = new JPanel(new BorderLayout(ChatTheme.SPACE_SM, ChatTheme.SPACE_SM));
    composerPane.setBackground(ChatTheme.SURFACE_WHITE);
    composerPane.setBorder(
        BorderFactory.createEmptyBorder(
            ChatTheme.SPACE_SM, ChatTheme.SPACE_MD, ChatTheme.SPACE_SM, ChatTheme.SPACE_MD));
    composerPane.add(composer, BorderLayout.CENTER);
    composerPane.add(composeActions, BorderLayout.SOUTH);

    pane.add(header, BorderLayout.NORTH);
    pane.add(messageScroll, BorderLayout.CENTER);
    pane.add(composerPane, BorderLayout.SOUTH);
    return pane;
  }

  private void renderConversationList() {
    Conversation previous = selectedConversation;
    conversationListModel.clear();
    List<Conversation> matched =
        controller.filterConversations(conversations, conversationFilter.getText());
    for (Conversation conversation : matched) {
      conversationListModel.addElement(conversation);
    }
    if (previous != null) {
      conversationList.setSelectedValue(previous, true);
    }
    if (conversationListModel.isEmpty()) {
      selectedConversation = null;
      renderMessages();
    }
  }

  private boolean socketClientUnavailable() {
    return !remoteEnabled;
  }

  private void loadConversationPage(long sequence, int page, List<ConversationSummary> summaries) {
    requestSender
        .apply(ActionType.LIST_CONVERSATIONS, new PageRequest(page, MESSAGE_PAGE_SIZE))
        .whenComplete(
            (response, error) ->
                javax.swing.SwingUtilities.invokeLater(
                    () -> {
                      if (sequence != conversationRefreshSequence) {
                        return;
                      }
                      if (error != null || response == null || !response.success()) {
                        feedback(
                            response != null && response.message() != null
                                ? response.message()
                                : "Could not load conversations from the server.",
                            true);
                        return;
                      }
                      try {
                        PageResult<ConversationSummary> result =
                            decoder.decodePage(response.data(), ConversationSummary.class);
                        summaries.addAll(result.items());
                        if (page + 1 < result.totalPages()) {
                          loadConversationPage(sequence, page + 1, summaries);
                        } else {
                          replaceConversations(summaries);
                        }
                      } catch (JsonProcessingException exception) {
                        feedback("The server returned invalid conversation data.", true);
                      }
                    }));
  }

  private void replaceConversations(List<ConversationSummary> summaries) {
    String selectedId = selectedConversation == null ? null : selectedConversation.conversationId();
    Map<String, Conversation> previous = new HashMap<>();
    for (Conversation conversation : conversations) {
      previous.put(conversation.conversationId(), conversation);
    }

    conversations.clear();
    for (ConversationSummary summary : summaries) {
      if (summary.directPeer() == null) {
        continue;
      }
      String id = Long.toString(summary.conversationId());
      Conversation existing = previous.get(id);
      Conversation conversation =
          existing != null
              ? existing
              : new Conversation(
                  id,
                  summary.directPeer().userId(),
                  summary.directPeer().username(),
                  summary.directPeer().fullName(),
                  List.of());
      if (summary.latestMessage() != null) {
        addMessageIfMissing(conversation, toChatMessage(summary.latestMessage()));
      }
      conversations.add(conversation);
    }
    selectedConversation = selectedId == null ? null : findConversation(selectedId).orElse(null);
    renderConversationList();
    if (selectedConversation != null) {
      conversationList.setSelectedValue(selectedConversation, true);
    } else if (!conversationListModel.isEmpty()) {
      conversationList.setSelectedIndex(0);
    }
  }

  private void handleOpenConversation(
      long peerUserId,
      String username,
      String displayName,
      ResponseEnvelope response,
      Throwable error) {
    if (error != null || response == null || !response.success() || response.data() == null) {
      feedback(
          response != null && response.message() != null
              ? response.message()
              : "Could not open the conversation.",
          true);
      return;
    }
    try {
      ConversationSummary summary = decoder.decodeData(response.data(), ConversationSummary.class);
      var peer = summary.directPeer();
      Conversation conversation =
          findConversation(Long.toString(summary.conversationId()))
              .orElseGet(
                  () ->
                      new Conversation(
                          Long.toString(summary.conversationId()),
                          peer == null ? peerUserId : peer.userId(),
                          peer == null ? username : peer.username(),
                          peer == null ? displayName : peer.fullName(),
                          List.of()));
      if (!conversations.contains(conversation)) {
        conversations.add(conversation);
      }
      selectedConversation = conversation;
      renderConversationList();
      conversationList.setSelectedValue(conversation, true);
      loadSelectedHistory();
    } catch (JsonProcessingException exception) {
      feedback("The server returned invalid conversation data.", true);
    }
  }

  private void loadSelectedHistory() {
    if (selectedConversation == null
        || !remoteEnabled
        || loadedHistories.contains(selectedConversation.conversationId())
        || !loadingHistories.add(selectedConversation.conversationId())) {
      return;
    }
    Conversation conversation = selectedConversation;
    try {
      long id = Long.parseLong(conversation.conversationId());
      requestSender
          .apply(
              ActionType.LIST_MESSAGES,
              new MessageHistoryRequest(id, new PageRequest(0, MESSAGE_PAGE_SIZE)))
          .whenComplete(
              (response, error) ->
                  javax.swing.SwingUtilities.invokeLater(
                      () -> {
                        loadingHistories.remove(conversation.conversationId());
                        if (error != null || response == null || !response.success()) {
                          feedback(
                              response != null && response.message() != null
                                  ? response.message()
                                  : "Could not load conversation history.",
                              true);
                          return;
                        }
                        try {
                          PageResult<MessageInfo> result =
                              decoder.decodePage(response.data(), MessageInfo.class);
                          mergeMessages(
                              conversation,
                              result.items().stream()
                                  .map(ChatWorkspacePanel::toChatMessage)
                                  .toList());
                          loadedHistories.add(conversation.conversationId());
                          nextHistoryPages.put(conversation.conversationId(), 1);
                          totalHistoryPages.put(conversation.conversationId(), result.totalPages());
                          if (selectedConversation == conversation) {
                            renderMessages();
                          }
                          renderConversationList();
                        } catch (JsonProcessingException exception) {
                          feedback("The server returned invalid message history.", true);
                        }
                      }));
    } catch (NumberFormatException exception) {
      feedback("The conversation ID is invalid.", true);
    }
  }

  private void loadOlderMessages() {
    Conversation conversation = selectedConversation;
    if (conversation == null || !loadedHistories.contains(conversation.conversationId())) {
      return;
    }
    String conversationId = conversation.conversationId();
    int page = nextHistoryPages.getOrDefault(conversationId, 0);
    if (page >= totalHistoryPages.getOrDefault(conversationId, 0)) {
      return;
    }
    String pageKey = conversationId + ":" + page;
    if (!loadingHistoryPages.add(pageKey)) {
      return;
    }
    updateLoadOlderMessagesButton();
    requestSender
        .apply(
            ActionType.LIST_MESSAGES,
            new MessageHistoryRequest(
                Long.parseLong(conversationId), new PageRequest(page, MESSAGE_PAGE_SIZE)))
        .whenComplete(
            (response, error) ->
                javax.swing.SwingUtilities.invokeLater(
                    () -> {
                      loadingHistoryPages.remove(pageKey);
                      if (error != null || response == null || !response.success()) {
                        feedback(
                            response != null && response.message() != null
                                ? response.message()
                                : "Could not load older messages.",
                            true);
                        updateLoadOlderMessagesButton();
                        return;
                      }
                      try {
                        PageResult<MessageInfo> result =
                            decoder.decodePage(response.data(), MessageInfo.class);
                        mergeMessages(
                            conversation,
                            result.items().stream()
                                .map(ChatWorkspacePanel::toChatMessage)
                                .toList());
                        nextHistoryPages.put(conversationId, page + 1);
                        totalHistoryPages.put(conversationId, result.totalPages());
                        if (selectedConversation == conversation) {
                          renderMessages();
                        }
                      } catch (JsonProcessingException exception) {
                        feedback("The server returned invalid older messages.", true);
                        updateLoadOlderMessagesButton();
                      }
                    }));
  }

  private static void mergeMessages(Conversation conversation, List<ChatMessage> incoming) {
    Map<String, ChatMessage> merged = new HashMap<>();
    for (ChatMessage message : incoming) {
      merged.put(message.messageId(), message);
    }
    for (ChatMessage message : conversation.messages()) {
      merged.putIfAbsent(message.messageId(), message);
    }
    conversation.replaceMessages(
        merged.values().stream().sorted(Comparator.comparing(ChatMessage::sentAt)).toList());
  }

  private void sendRemoteMessage(String content) {
    Conversation conversation = selectedConversation;
    long conversationId;
    try {
      conversationId = Long.parseLong(conversation.conversationId());
    } catch (NumberFormatException exception) {
      feedback("The conversation is not connected to the server.", true);
      return;
    }
    requestSender
        .apply(ActionType.SEND_MESSAGE, new SendMessageRequest(conversationId, content, null))
        .whenComplete(
            (response, error) ->
                javax.swing.SwingUtilities.invokeLater(
                    () -> {
                      if (error != null || response == null || !response.success()) {
                        feedback(
                            response != null && response.message() != null
                                ? response.message()
                                : "Message was not sent.",
                            true);
                        return;
                      }
                      try {
                        MessageInfo message =
                            decoder.decodeData(response.data(), MessageInfo.class);
                        addMessageIfMissing(conversation, toChatMessage(message));
                        composer.setText("");
                        feedback("Message sent.", false);
                        renderMessages();
                        renderConversationList();
                      } catch (JsonProcessingException exception) {
                        feedback("The server returned invalid sent-message data.", true);
                      }
                    }));
  }

  private void addMessageIfMissing(Conversation conversation, ChatMessage message) {
    if (conversation.messages().stream()
        .noneMatch(existing -> existing.messageId().equals(message.messageId()))) {
      conversation.addMessage(message);
      sortMessages(conversation);
    }
  }

  private static void sortMessages(Conversation conversation) {
    conversation.replaceMessages(
        conversation.messages().stream()
            .sorted(Comparator.comparing(ChatMessage::sentAt))
            .toList());
  }

  private static ChatMessage toChatMessage(MessageInfo message) {
    boolean unsent = message.recalledAt() != null;
    String content =
        unsent
            ? "This message was unsent."
            : message.body() != null ? message.body() : "Encrypted message";
    return new ChatMessage(
        Long.toString(message.messageId()),
        message.sender() == null ? "unknown" : message.sender().username(),
        content,
        message.createdAt().toLocalDateTime(),
        false,
        unsent);
  }

  private java.util.Optional<Conversation> findConversation(String conversationId) {
    return conversations.stream()
        .filter(conversation -> conversation.conversationId().equals(conversationId))
        .findFirst();
  }

  private void feedback(String message, boolean error) {
    feedbackLabel.setText(message);
    feedbackLabel.setForeground(error ? ChatTheme.DANGER : ChatTheme.TEXT_MUTED);
  }

  private static void requireSuccess(ResponseEnvelope response) {
    if (response == null || !response.success()) {
      throw new IllegalStateException(
          response != null && response.message() != null
              ? response.message()
              : "The server rejected the request.");
    }
  }

  private void showUnavailableAction() {
    feedbackLabel.setText("This action is not connected.");
    feedbackLabel.setForeground(ChatTheme.TEXT_MUTED);
  }

  private void renderMessages() {
    messageList.removeAll();
    updateSpamReportButton();
    if (selectedConversation == null) {
      conversationTitle.setText("Conversation");
      JLabel empty = new JLabel("Select a conversation to view messages.");
      empty.setFont(ChatTheme.FONT_BODY);
      empty.setForeground(ChatTheme.TEXT_MUTED);
      empty.setAlignmentX(CENTER_ALIGNMENT);
      messageList.add(empty);
    } else {
      conversationTitle.setText(selectedConversation.displayName());
      for (ChatMessage message : selectedConversation.messages()) {
        if (!message.removedForCurrentUser()) {
          messageList.add(
              new MessageBubble(
                  message, currentUsername.equalsIgnoreCase(message.senderUsername())));
        }
      }
      if (selectedConversation.messages().isEmpty()) {
        JLabel empty = new JLabel("No messages in this conversation yet.");
        empty.setFont(ChatTheme.FONT_BODY);
        empty.setForeground(ChatTheme.TEXT_MUTED);
        messageList.add(empty);
      }
    }
    messageList.add(javax.swing.Box.createVerticalGlue());
    messageList.revalidate();
    messageList.repaint();
    updateLoadOlderMessagesButton();
    if (!scrollToFocusedMessage()) {
      scrollToLatestMessage();
    }
  }

  private void scrollToLatestMessage() {
    layOutMessageView();
    javax.swing.JScrollBar bar = messageScroll.getVerticalScrollBar();
    bar.setValue(bar.getMaximum());
    javax.swing.SwingUtilities.invokeLater(
        () -> {
          if (focusMessageId != null) {
            return; // a search hit was opened meanwhile and owns the view position
          }
          layOutMessageView();
          bar.setValue(bar.getMaximum());
        });
  }

  private void updateSpamReportButton() {
    reportSpamButton.setEnabled(
        remoteEnabled && selectedConversation != null && selectedConversation.peerUserId() > 0);
  }

  private void updateLoadOlderMessagesButton() {
    String conversationId =
        selectedConversation == null ? null : selectedConversation.conversationId();
    int nextPage = conversationId == null ? 0 : nextHistoryPages.getOrDefault(conversationId, 0);
    int totalPages = conversationId == null ? 0 : totalHistoryPages.getOrDefault(conversationId, 0);
    boolean loading =
        conversationId != null && loadingHistoryPages.contains(conversationId + ":" + nextPage);
    loadOlderMessagesButton.setEnabled(
        remoteEnabled
            && conversationId != null
            && loadedHistories.contains(conversationId)
            && nextPage < totalPages
            && !loading);
  }

  private static final class ConversationCellRenderer extends DefaultListCellRenderer {
    @Override
    public java.awt.Component getListCellRendererComponent(
        JList<?> list, Object value, int index, boolean isSelected, boolean cellHasFocus) {
      Conversation conversation = (Conversation) value;
      String preview =
          conversation.messages().isEmpty()
              ? "No messages yet"
              : conversation.messages().get(conversation.messages().size() - 1).content();
      JLabel label =
          new JLabel(
              "<html><b>"
                  + escapeHtml(conversation.displayName())
                  + "</b><br>"
                  + escapeHtml(preview)
                  + "</html>");
      label.setPreferredSize(new Dimension(240, 56));
      label.setBorder(BorderFactory.createEmptyBorder(8, 10, 8, 10));
      label.setFont(ChatTheme.FONT_BODY);
      label.setForeground(ChatTheme.TEXT_PRIMARY);
      label.setBackground(isSelected ? ChatTheme.PRIMARY_SOFT_BG : ChatTheme.SURFACE_WHITE);
      label.setOpaque(true);
      return label;
    }
  }

  private static String escapeHtml(String text) {
    return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
  }
}
