package com.chat.user.view;

import com.chat.common.dto.common.PageResult;
import com.chat.common.ui.ChatTheme;
import com.chat.user.model.ChatHistoryActions;
import com.chat.user.model.ChatMessage;
import com.chat.user.model.Conversation;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

public final class ChatHistorySearchPanel extends JPanel {
  @FunctionalInterface
  public interface SearchHandler {
    CompletableFuture<PageResult<SearchResult>> search(
        String query, Scope scope, Conversation currentConversation, int page);
  }

  @FunctionalInterface
  public interface MessageActionHandler {
    CompletableFuture<Void> deleteForMe(Conversation conversation, List<String> messageIds);
  }

  @FunctionalInterface
  public interface ClearHistoryHandler {
    CompletableFuture<Void> clear(Conversation conversation);
  }

  public enum Scope {
    ALL("All conversations"),
    CURRENT("Current conversation");

    private final String label;

    Scope(String label) {
      this.label = label;
    }

    @Override
    public String toString() {
      return label;
    }
  }

  public record SearchResult(Conversation conversation, ChatMessage message) {}

  public record ActionConfirmation(
      ChatHistoryActions.Action action, int messageCount, List<String> conversationNames) {
    public ActionConfirmation {
      conversationNames = List.copyOf(conversationNames);
    }
  }

  private final List<Conversation> conversations;
  private final Conversation currentConversation;
  private final String currentUsername;
  private final Consumer<SearchResult> navigationHandler;
  private final Predicate<ActionConfirmation> confirmationHandler;
  private final SearchHandler searchHandler;
  private final MessageActionHandler messageActionHandler;
  private final ClearHistoryHandler clearHistoryHandler;
  private final ChatHistoryActions actions = new ChatHistoryActions();
  private final JTextField searchField = ChatTheme.createTextField(28);
  private final JComboBox<Scope> scope = new JComboBox<>(Scope.values());
  private final JButton searchButton = ChatTheme.createPrimaryButton("Search");
  private final JPanel resultsPanel = new JPanel();
  private final Map<SearchResult, JCheckBox> selectionByResult = new LinkedHashMap<>();
  private final JLabel feedbackLabel = new JLabel(" ", SwingConstants.LEFT);
  private final JButton previousPageButton = ChatTheme.createSecondaryButton("Previous");
  private final JButton nextPageButton = ChatTheme.createSecondaryButton("Next");
  private List<SearchResult> visibleResults = List.of();
  private List<SearchResult> localResults = List.of();
  private int currentPage;
  private int totalPages;
  private long searchSequence;
  private Runnable backHandler =
      () -> showFeedback("Return to the conversation from navigation.", ChatTheme.TEXT_MUTED);

  public ChatHistorySearchPanel(
      List<Conversation> conversations,
      Conversation currentConversation,
      String currentUsername,
      Consumer<SearchResult> navigationHandler,
      Predicate<ActionConfirmation> confirmationHandler) {
    this(
        conversations,
        currentConversation,
        currentUsername,
        navigationHandler,
        confirmationHandler,
        null,
        null,
        null);
  }

  public ChatHistorySearchPanel(
      List<Conversation> conversations,
      Conversation currentConversation,
      String currentUsername,
      Consumer<SearchResult> navigationHandler,
      Predicate<ActionConfirmation> confirmationHandler,
      SearchHandler searchHandler,
      MessageActionHandler messageActionHandler,
      ClearHistoryHandler clearHistoryHandler) {
    super(new BorderLayout(ChatTheme.SPACE_MD, ChatTheme.SPACE_MD));
    this.conversations = new ArrayList<>(Objects.requireNonNull(conversations, "conversations"));
    this.currentConversation = currentConversation;
    this.currentUsername = Objects.requireNonNull(currentUsername, "currentUsername");
    this.navigationHandler = Objects.requireNonNull(navigationHandler, "navigationHandler");
    this.confirmationHandler = Objects.requireNonNull(confirmationHandler, "confirmationHandler");
    this.searchHandler = searchHandler;
    this.messageActionHandler = messageActionHandler;
    this.clearHistoryHandler = clearHistoryHandler;
    buildContent();
    if (searchHandler == null) {
      renderResults();
    } else {
      renderVisibleResults(true);
    }
  }

  JTextField getSearchField() {
    return searchField;
  }

  JComboBox<Scope> getScopeSelector() {
    return scope;
  }

  List<SearchResult> getVisibleResults() {
    return visibleResults;
  }

  JLabel getFeedbackLabel() {
    return feedbackLabel;
  }

  javax.swing.JButton getSearchButton() {
    return searchButton;
  }

  public void setBackHandler(Runnable backHandler) {
    this.backHandler = Objects.requireNonNull(backHandler, "backHandler");
  }

  void selectResult(SearchResult result) {
    JCheckBox selected = selectionByResult.get(result);
    if (selected == null) {
      throw new IllegalArgumentException("Search result is not visible");
    }
    selected.setSelected(true);
  }

  void applySelectedMessageAction(ChatHistoryActions.Action action) {
    if (action == ChatHistoryActions.Action.CLEAR_HISTORY) {
      throw new IllegalArgumentException("Use clearCurrentHistory for history removal");
    }
    Map<Conversation, Set<String>> selectedByConversation =
        selectionByResult.entrySet().stream()
            .filter(entry -> entry.getValue().isSelected())
            .collect(
                Collectors.groupingBy(
                    entry -> entry.getKey().conversation(),
                    LinkedHashMap::new,
                    Collectors.mapping(
                        entry -> entry.getKey().message().messageId(), Collectors.toSet())));
    if (selectedByConversation.isEmpty()) {
      showFeedback("Select at least one message first.", ChatTheme.DANGER);
      return;
    }
    int messageCount = selectedByConversation.values().stream().mapToInt(Set::size).sum();
    ActionConfirmation confirmation =
        new ActionConfirmation(
            action,
            messageCount,
            selectedByConversation.keySet().stream().map(Conversation::displayName).toList());
    if (!confirmationHandler.test(confirmation)) {
      return;
    }

    if (messageActionHandler != null) {
      List<CompletableFuture<Void>> requests =
          selectedByConversation.entrySet().stream()
              .map(
                  entry ->
                      messageActionHandler.deleteForMe(
                          entry.getKey(), List.copyOf(entry.getValue())))
              .toList();
      CompletableFuture.allOf(requests.toArray(CompletableFuture[]::new))
          .whenComplete(
              (ignored, error) ->
                  javax.swing.SwingUtilities.invokeLater(
                      () -> {
                        if (error != null) {
                          showFeedback(
                              "Could not delete the selected message(s): " + rootMessage(error),
                              ChatTheme.DANGER);
                        } else {
                          showFeedback(
                              "Selected messages were deleted for you.", ChatTheme.SUCCESS);
                          search();
                        }
                      }));
      return;
    }

    selectedByConversation.forEach(
        (conversation, messageIds) ->
            actions.applyMessageAction(action, conversation, messageIds, currentUsername));
    showFeedback("Selected messages were deleted for you.", ChatTheme.TEXT_MUTED);
    renderResults();
  }

  void clearCurrentHistory() {
    if (currentConversation == null) {
      showFeedback("No conversation is selected.", ChatTheme.DANGER);
      return;
    }
    ActionConfirmation confirmation =
        new ActionConfirmation(
            ChatHistoryActions.Action.CLEAR_HISTORY,
            currentConversation.messages().size(),
            List.of(currentConversation.displayName()));
    if (!confirmationHandler.test(confirmation)) {
      return;
    }
    if (clearHistoryHandler != null) {
      clearHistoryHandler
          .clear(currentConversation)
          .whenComplete(
              (ignored, error) ->
                  javax.swing.SwingUtilities.invokeLater(
                      () -> {
                        if (error != null) {
                          showFeedback(
                              "Could not clear this conversation: " + rootMessage(error),
                              ChatTheme.DANGER);
                        } else {
                          showFeedback(
                              "Conversation history was cleared for you.", ChatTheme.SUCCESS);
                          search();
                        }
                      }));
      return;
    }
    actions.clearHistory(currentConversation);
    showFeedback("Conversation history was cleared for you.", ChatTheme.TEXT_MUTED);
    renderResults();
  }

  private void buildContent() {
    setBackground(ChatTheme.CANVAS_BG);
    setBorder(
        BorderFactory.createEmptyBorder(
            ChatTheme.SPACE_MD, ChatTheme.SPACE_MD, ChatTheme.SPACE_MD, ChatTheme.SPACE_MD));

    JLabel title = new JLabel("Search Message History");
    title.setFont(ChatTheme.FONT_TITLE);
    title.setForeground(ChatTheme.TEXT_PRIMARY);
    JLabel subtitle = new JLabel("Search messages in your conversations.");
    subtitle.setFont(ChatTheme.FONT_BODY);
    subtitle.setForeground(ChatTheme.TEXT_MUTED);
    JPanel titleBlock = new JPanel(new GridLayout(0, 1, 0, ChatTheme.SPACE_XS));
    titleBlock.setOpaque(false);
    titleBlock.add(title);
    titleBlock.add(subtitle);

    searchField.putClientProperty("JTextField.placeholderText", "Enter a message keyword");
    scope.setFont(ChatTheme.FONT_BODY);
    scope.setEnabled(currentConversation != null);
    scope.addActionListener(event -> search());
    searchButton.addActionListener(event -> search());
    searchField.addActionListener(event -> search());
    JPanel filters = new JPanel(new FlowLayout(FlowLayout.LEFT, ChatTheme.SPACE_SM, 0));
    filters.setOpaque(false);
    filters.add(scope);
    filters.add(searchField);
    filters.add(searchButton);
    JButton deleteForMe = ChatTheme.createDangerButton("Delete for Me");
    deleteForMe.addActionListener(
        event -> applySelectedMessageAction(ChatHistoryActions.Action.DELETE_FOR_ME));
    JButton clearHistory = ChatTheme.createDangerButton("Clear Conversation History");
    clearHistory.addActionListener(event -> clearCurrentHistory());
    JButton back = ChatTheme.createSecondaryButton("Back to Chat");
    back.addActionListener(event -> backHandler.run());
    JPanel actionsRow = new JPanel(new FlowLayout(FlowLayout.LEFT, ChatTheme.SPACE_XS, 0));
    actionsRow.setOpaque(false);
    actionsRow.add(back);
    actionsRow.add(deleteForMe);
    actionsRow.add(clearHistory);

    JPanel heading = new JPanel(new BorderLayout(ChatTheme.SPACE_MD, ChatTheme.SPACE_MD));
    heading.setOpaque(false);
    heading.add(titleBlock, BorderLayout.NORTH);
    JPanel controls = new JPanel(new BorderLayout(ChatTheme.SPACE_SM, ChatTheme.SPACE_SM));
    controls.setOpaque(false);
    controls.add(filters, BorderLayout.NORTH);
    controls.add(actionsRow, BorderLayout.SOUTH);
    heading.add(controls, BorderLayout.SOUTH);
    resultsPanel.setLayout(new javax.swing.BoxLayout(resultsPanel, javax.swing.BoxLayout.Y_AXIS));
    resultsPanel.setBackground(ChatTheme.CANVAS_BG);
    JScrollPane scroll = new JScrollPane(resultsPanel);
    scroll.setBorder(BorderFactory.createEmptyBorder());
    scroll.getViewport().setBackground(ChatTheme.CANVAS_BG);

    feedbackLabel.setFont(ChatTheme.FONT_SMALL);
    feedbackLabel.setForeground(ChatTheme.TEXT_MUTED);
    JPanel footer = new JPanel(new BorderLayout());
    footer.setOpaque(false);
    JPanel pageControls = new JPanel(new FlowLayout(FlowLayout.RIGHT, ChatTheme.SPACE_XS, 0));
    pageControls.setOpaque(false);
    previousPageButton.addActionListener(event -> changePage(currentPage - 1));
    nextPageButton.addActionListener(event -> changePage(currentPage + 1));
    pageControls.add(previousPageButton);
    pageControls.add(nextPageButton);
    footer.add(feedbackLabel, BorderLayout.CENTER);
    footer.add(pageControls, BorderLayout.EAST);
    add(heading, BorderLayout.NORTH);
    add(scroll, BorderLayout.CENTER);
    add(footer, BorderLayout.SOUTH);
    searchField
        .getDocument()
        .addDocumentListener(
            new DocumentListener() {
              @Override
              public void insertUpdate(DocumentEvent event) {
                if (searchHandler == null) {
                  renderResults();
                }
              }

              @Override
              public void removeUpdate(DocumentEvent event) {
                if (searchHandler == null) {
                  renderResults();
                }
              }

              @Override
              public void changedUpdate(DocumentEvent event) {
                if (searchHandler == null) {
                  renderResults();
                }
              }
            });
  }

  private void renderResults() {
    String query = searchField.getText().trim().toLowerCase(Locale.ROOT);
    List<Conversation> searchConversations = conversations;
    if (scope.getSelectedItem() == Scope.CURRENT && currentConversation != null) {
      searchConversations = List.of(currentConversation);
    }
    localResults =
        query.isEmpty()
            ? List.of()
            : searchConversations.stream()
                .flatMap(
                    conversation ->
                        conversation.messages().stream()
                            .filter(message -> !message.removedForCurrentUser())
                            .filter(
                                message ->
                                    message
                                        .displayContent()
                                        .toLowerCase(Locale.ROOT)
                                        .contains(query))
                            .map(message -> new SearchResult(conversation, message)))
                .toList();

    totalPages = localResults.isEmpty() ? 0 : (localResults.size() + 49) / 50;
    currentPage = 0;
    visibleResults = localPage(0);
    renderVisibleResults(query.isEmpty());
  }

  private void search() {
    String query = searchField.getText().trim();
    if (query.isEmpty()) {
      visibleResults = List.of();
      currentPage = 0;
      totalPages = 0;
      renderVisibleResults(true);
      return;
    }
    if (searchHandler == null) {
      renderResults();
      return;
    }

    long sequence = ++searchSequence;
    currentPage = 0;
    showFeedback("Searching the server...", ChatTheme.TEXT_MUTED);
    requestPage(sequence, query, 0);
  }

  private void changePage(int nextPage) {
    if (nextPage < 0 || nextPage >= totalPages) {
      return;
    }
    currentPage = nextPage;
    if (searchHandler == null) {
      renderLocalPage();
    } else {
      long sequence = ++searchSequence;
      requestPage(sequence, searchField.getText().trim(), nextPage);
    }
  }

  private void requestPage(long sequence, String query, int page) {
    Scope selectedScope = (Scope) scope.getSelectedItem();
    searchHandler
        .search(query, selectedScope, currentConversation, page)
        .whenComplete(
            (result, error) ->
                javax.swing.SwingUtilities.invokeLater(
                    () -> {
                      if (sequence != searchSequence) {
                        return;
                      }
                      if (error != null || result == null) {
                        visibleResults = List.of();
                        totalPages = 0;
                        showFeedback("Search failed: " + rootMessage(error), ChatTheme.DANGER);
                        renderVisibleResults(false);
                        return;
                      }
                      visibleResults = result.items();
                      currentPage = result.page();
                      totalPages = result.totalPages();
                      renderVisibleResults(false);
                      showFeedback(
                          result.totalItems() + " matching message(s).", ChatTheme.TEXT_MUTED);
                    }));
  }

  private void renderLocalPage() {
    visibleResults = localPage(currentPage);
    renderVisibleResults(false);
  }

  private List<SearchResult> localPage(int page) {
    int from = Math.min(page * 50, localResults.size());
    int to = Math.min(from + 50, localResults.size());
    return List.copyOf(localResults.subList(from, to));
  }

  private void renderVisibleResults(boolean emptyQuery) {
    selectionByResult.clear();
    resultsPanel.removeAll();
    if (emptyQuery) {
      resultsPanel.add(emptyState("Enter a keyword to search message history."));
    } else if (visibleResults.isEmpty()) {
      resultsPanel.add(emptyState("No matching messages found."));
    } else {
      for (SearchResult result : visibleResults) {
        JCheckBox selected = new JCheckBox(result.message().displayContent());
        selected.setFont(ChatTheme.FONT_BODY);
        selected.setOpaque(false);
        selectionByResult.put(result, selected);
        resultsPanel.add(createResultRow(result, selected));
        resultsPanel.add(javax.swing.Box.createVerticalStrut(ChatTheme.SPACE_SM));
      }
    }
    resultsPanel.revalidate();
    resultsPanel.repaint();
    previousPageButton.setEnabled(currentPage > 0);
    nextPageButton.setEnabled(currentPage + 1 < totalPages);
  }

  private JPanel createResultRow(SearchResult result, JCheckBox selected) {
    JPanel card = ChatTheme.createCardPanel();
    card.setLayout(new BorderLayout(ChatTheme.SPACE_SM, ChatTheme.SPACE_SM));
    JLabel context =
        new JLabel(
            result.conversation().displayName()
                + "  •  "
                + ChatTheme.DATETIME_FMT.format(result.message().sentAt()));
    context.setFont(ChatTheme.FONT_SMALL);
    context.setForeground(ChatTheme.TEXT_MUTED);
    JButton navigate = ChatTheme.createPrimaryButton("Go to Message");
    navigate.addActionListener(event -> navigationHandler.accept(result));
    JPanel bottom = new JPanel(new BorderLayout(ChatTheme.SPACE_SM, ChatTheme.SPACE_SM));
    bottom.setOpaque(false);
    bottom.add(context, BorderLayout.CENTER);
    bottom.add(navigate, BorderLayout.EAST);
    card.add(selected, BorderLayout.CENTER);
    card.add(bottom, BorderLayout.SOUTH);
    return card;
  }

  private JLabel emptyState(String text) {
    JLabel label = new JLabel(text);
    label.setFont(ChatTheme.FONT_BODY);
    label.setForeground(ChatTheme.TEXT_MUTED);
    label.setBorder(
        BorderFactory.createEmptyBorder(
            ChatTheme.SPACE_LG, ChatTheme.SPACE_MD, ChatTheme.SPACE_LG, ChatTheme.SPACE_MD));
    return label;
  }

  private void showFeedback(String message, java.awt.Color color) {
    feedbackLabel.setText(message);
    feedbackLabel.setForeground(color);
  }

  private static String rootMessage(Throwable error) {
    if (error == null) {
      return "no results were returned";
    }
    Throwable root = error;
    while (root.getCause() != null) {
      root = root.getCause();
    }
    return root.getMessage() == null ? root.getClass().getSimpleName() : root.getMessage();
  }
}
