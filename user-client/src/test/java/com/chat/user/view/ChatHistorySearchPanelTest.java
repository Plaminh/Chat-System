package com.chat.user.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.chat.common.dto.common.PageResult;
import com.chat.user.model.ChatHistoryActions;
import com.chat.user.model.Conversation;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;

class ChatHistorySearchPanelTest {
  @Test
  void searchesAcrossConversationsAndCanNavigateToResult() {
    List<Conversation> conversations =
        new ArrayList<>(ChatWorkspacePanel.createSampleConversations());
    List<ChatHistorySearchPanel.SearchResult> navigated = new ArrayList<>();
    ChatHistorySearchPanel panel =
        new ChatHistorySearchPanel(
            conversations, conversations.get(0), "alex.morgan", navigated::add, request -> true);
    panel.getSearchField().setText("sample document");

    assertTrue(panel.getVisibleResults().size() >= 1);
    ChatHistorySearchPanel.SearchResult result = panel.getVisibleResults().get(0);
    panel.selectResult(result);
    clickButton(panel, "Go to Message");
    assertEquals(result, navigated.get(0));
  }

  @Test
  void deleteForMeAndUnsendAreDifferentLocalStates() {
    List<Conversation> conversations =
        new ArrayList<>(ChatWorkspacePanel.createSampleConversations());
    Conversation conversation = conversations.get(0);
    ChatHistorySearchPanel panel =
        new ChatHistorySearchPanel(
            conversations, conversation, "alex.morgan", result -> {}, request -> true);
    panel.getSearchField().setText("sample document");
    ChatHistorySearchPanel.SearchResult first = panel.getVisibleResults().get(0);
    panel.selectResult(first);
    panel.applySelectedMessageAction(ChatHistoryActions.Action.DELETE_FOR_ME);
    assertTrue(
        conversation.messages().stream()
            .filter(message -> message.messageId().equals(first.message().messageId()))
            .findFirst()
            .orElseThrow()
            .removedForCurrentUser());

    panel.getSearchField().setText("Thanks");
    ChatHistorySearchPanel.SearchResult second = panel.getVisibleResults().get(0);
    panel.selectResult(second);
    panel.applySelectedMessageAction(ChatHistoryActions.Action.UNSEND);
    assertTrue(
        conversation.messages().stream()
            .filter(message -> message.messageId().equals(second.message().messageId()))
            .findFirst()
            .orElseThrow()
            .unsent());
    assertFalse(second.message().unsent());
  }

  @Test
  void cancelledClearHistoryLeavesMessagesUnchanged() {
    List<Conversation> conversations =
        new ArrayList<>(ChatWorkspacePanel.createSampleConversations());
    Conversation conversation = conversations.get(0);
    int initialCount = conversation.messages().size();
    ChatHistorySearchPanel panel =
        new ChatHistorySearchPanel(
            conversations, conversation, "alex.morgan", result -> {}, request -> false);

    panel.clearCurrentHistory();

    assertEquals(initialCount, conversation.messages().size());
  }

  @Test
  void doesNotExposeTheUnrequestedUnsendAction() {
    List<Conversation> conversations =
        new ArrayList<>(ChatWorkspacePanel.createSampleConversations());
    ChatHistorySearchPanel panel =
        new ChatHistorySearchPanel(
            conversations, conversations.get(0), "alex.morgan", result -> {}, request -> true);

    assertFalse(buttonExists(panel, "Unsend Message"));
  }

  @Test
  void remoteSearchUsesServerResultsInsteadOfFilteringTheLoadedPage() throws Exception {
    List<Conversation> conversations =
        new ArrayList<>(ChatWorkspacePanel.createSampleConversations());
    Conversation conversation = conversations.get(0);
    ChatHistorySearchPanel.SearchResult serverResult =
        new ChatHistorySearchPanel.SearchResult(conversation, conversation.messages().get(0));
    AtomicReference<String> requestedQuery = new AtomicReference<>();
    ChatHistorySearchPanel panel =
        new ChatHistorySearchPanel(
            conversations,
            conversation,
            "alex.morgan",
            result -> {},
            request -> true,
            (query, scope, current, page) -> {
              requestedQuery.set(query);
              return CompletableFuture.completedFuture(
                  new PageResult<>(List.of(serverResult), page, 50, 1, 1));
            },
            (target, messageIds) -> CompletableFuture.completedFuture(null),
            target -> CompletableFuture.completedFuture(null));
    panel.getSearchField().setText("not present in loaded page");

    clickButton(panel, "Search");
    javax.swing.SwingUtilities.invokeAndWait(() -> {});

    assertEquals("not present in loaded page", requestedQuery.get());
    assertEquals(List.of(serverResult), panel.getVisibleResults());
  }

  private javax.swing.JButton findButton(java.awt.Container container, String text) {
    for (java.awt.Component component : container.getComponents()) {
      if (component instanceof javax.swing.JButton button && button.getText().equals(text)) {
        return button;
      }
      if (component instanceof java.awt.Container nested) {
        javax.swing.JButton found = findButton(nested, text);
        if (found != null) {
          return found;
        }
      }
    }
    return null;
  }

  private void clickButton(java.awt.Container container, String text) {
    javax.swing.JButton button = findButton(container, text);
    if (button == null) {
      throw new AssertionError("Button not found: " + text);
    }
    button.doClick();
  }

  private boolean buttonExists(java.awt.Container container, String text) {
    return findButton(container, text) != null;
  }
}
