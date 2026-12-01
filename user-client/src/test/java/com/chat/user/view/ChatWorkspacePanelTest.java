package com.chat.user.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.chat.common.dto.ResponseEnvelope;
import com.chat.common.dto.chat.ConversationSummary;
import com.chat.common.dto.chat.MessageHistoryRequest;
import com.chat.common.dto.chat.MessageInfo;
import com.chat.common.dto.chat.SendMessageRequest;
import com.chat.common.dto.common.PageResult;
import com.chat.common.dto.user.UserSummary;
import com.chat.common.enums.AccountStatus;
import com.chat.common.enums.ActionType;
import com.chat.common.enums.ConversationType;
import com.chat.common.enums.PresenceStatus;
import com.chat.user.model.ChatMessage;
import com.chat.user.model.Conversation;
import com.chat.user.network.SocketClient;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.awt.Component;
import java.awt.Container;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;

class ChatWorkspacePanelTest {
  @Test
  void displaysSelectedConversationAndSampleMessages() {
    ChatWorkspacePanel panel =
        new ChatWorkspacePanel(ChatWorkspacePanel.createSampleConversations(), "alex.morgan");

    assertEquals("Lê Mai Anh", panel.getSelectedConversation().displayName());
    assertEquals(2, panel.getSelectedConversation().messages().size());
    assertEquals(2, panel.getMessageList().getComponentCount() - 1);
  }

  @Test
  void sampleSendAddsMessageToSelectedConversationAndClearsComposer() {
    ChatWorkspacePanel panel =
        new ChatWorkspacePanel(ChatWorkspacePanel.createSampleConversations(), "alex.morgan");
    Conversation selected = panel.getSelectedConversation();
    panel.getComposer().setText("A sample reply");

    panel.sendSampleMessage();

    assertEquals(3, selected.messages().size());
    assertEquals("A sample reply", selected.messages().get(2).content());
    assertEquals("", panel.getComposer().getText());
    assertTrue(panel.getFeedbackLabel().getText().contains("not sent"));
  }

  @Test
  void emptyComposerDoesNotChangeConversation() {
    List<Conversation> conversations = ChatWorkspacePanel.createSampleConversations();
    ChatWorkspacePanel panel = new ChatWorkspacePanel(conversations, "alex.morgan");
    int initialCount = panel.getSelectedConversation().messages().size();

    panel.sendSampleMessage();

    assertEquals(initialCount, panel.getSelectedConversation().messages().size());
    assertTrue(panel.getFeedbackLabel().getText().contains("Enter a message"));
  }

  @Test
  void contextualActionsUseConfiguredHandlers() {
    ChatWorkspacePanel panel =
        new ChatWorkspacePanel(ChatWorkspacePanel.createSampleConversations(), "alex.morgan");
    AtomicInteger historyCalls = new AtomicInteger();
    List<String> assistedDrafts = new ArrayList<>();
    panel.setActionHandlers(historyCalls::incrementAndGet, assistedDrafts::add);
    panel.getComposer().setText("draft to assist");

    findButton(panel, "Search History").doClick();
    findButton(panel, "Writing Assistant").doClick();

    assertEquals(1, historyCalls.get());
    assertEquals("draft to assist", assistedDrafts.get(0));
  }

  @Test
  void openingUnknownFriendCreatesLocalConversation() {
    ChatWorkspacePanel panel =
        new ChatWorkspacePanel(ChatWorkspacePanel.createSampleConversations(), "alex.morgan");

    panel.openConversationFor("new.friend", "New Friend");

    assertEquals("new.friend", panel.getSelectedConversation().username());
    assertTrue(panel.getSelectedConversation().messages().isEmpty());
  }

  @Test
  void directChatOpensAndSendsThroughSocketActions() throws Exception {
    ObjectMapper mapper = new ObjectMapper().findAndRegisterModules();
    UserSummary peer =
        new UserSummary(9, "peer", "Chat Peer", AccountStatus.ACTIVE, PresenceStatus.OFFLINE);
    UserSummary sender =
        new UserSummary(7, "me", "Current User", AccountStatus.ACTIVE, PresenceStatus.ONLINE);
    ConversationSummary conversation =
        new ConversationSummary(
            42, ConversationType.DIRECT, null, peer, false, null, OffsetDateTime.now());
    AtomicReference<ActionType> lastAction = new AtomicReference<>();
    AtomicReference<SendMessageRequest> sentRequest = new AtomicReference<>();
    AtomicReference<Conversation> reportedConversation = new AtomicReference<>();
    ChatWorkspacePanel panel =
        new ChatWorkspacePanel(
            "me",
            new SocketClient(),
            (action, payload) -> {
              lastAction.set(action);
              Object data;
              if (action == ActionType.OPEN_DIRECT_CONVERSATION) {
                data = conversation;
              } else if (action == ActionType.LIST_MESSAGES) {
                data = new PageResult<>(List.of(), 0, 100, 0, 0);
              } else if (action == ActionType.SEND_MESSAGE) {
                sentRequest.set((SendMessageRequest) payload);
                data =
                    new MessageInfo(
                        99,
                        42,
                        sender,
                        ((SendMessageRequest) payload).body(),
                        null,
                        OffsetDateTime.now(),
                        null,
                        null);
              } else {
                throw new AssertionError("Unexpected action " + action);
              }
              return CompletableFuture.completedFuture(
                  new ResponseEnvelope("request", true, mapper.valueToTree(data), null, null));
            });

    panel.setSpamReportHandler(reportedConversation::set);
    panel.openConversationFor(peer.userId(), peer.username(), peer.fullName());
    flushUi();
    flushUi();
    findButton(panel, "Report Spam").doClick();
    panel.getComposer().setText("sent over socket");
    panel.sendSampleMessage();
    flushUi();

    assertEquals(ActionType.SEND_MESSAGE, lastAction.get());
    assertEquals(42, sentRequest.get().conversationId());
    assertEquals("sent over socket", sentRequest.get().body());
    assertEquals("sent over socket", panel.getSelectedConversation().messages().get(0).content());
    assertEquals(9, reportedConversation.get().peerUserId());
  }

  @Test
  void searchNavigationKeepsOlderHitAndCanLoadEarlierHistoryPages() throws Exception {
    ObjectMapper mapper = new ObjectMapper().findAndRegisterModules();
    UserSummary peer =
        new UserSummary(9, "peer", "Chat Peer", AccountStatus.ACTIVE, PresenceStatus.OFFLINE);
    Conversation conversation =
        new Conversation("42", peer.userId(), peer.username(), peer.fullName(), List.of());
    ChatMessage searchHit =
        new ChatMessage(
            "1",
            peer.username(),
            "older search result",
            OffsetDateTime.now().minusDays(2).toLocalDateTime(),
            false,
            false);
    MessageInfo newest =
        new MessageInfo(
            101, 42, peer, "newest history message", null, OffsetDateTime.now(), null, null);
    MessageInfo olderPage =
        new MessageInfo(
            51,
            42,
            peer,
            "older page message",
            null,
            OffsetDateTime.now().minusDays(1),
            null,
            null);
    List<Integer> requestedPages = new ArrayList<>();
    ChatWorkspacePanel panel =
        new ChatWorkspacePanel(
            "me",
            new SocketClient(),
            (action, payload) -> {
              assertEquals(ActionType.LIST_MESSAGES, action);
              int page = ((MessageHistoryRequest) payload).page().page();
              requestedPages.add(page);
              List<MessageInfo> messages = page == 0 ? List.of(newest) : List.of(olderPage);
              Object data = new PageResult<>(messages, page, 100, 101, 2);
              return CompletableFuture.completedFuture(
                  new ResponseEnvelope("request", true, mapper.valueToTree(data), null, null));
            });

    javax.swing.SwingUtilities.invokeAndWait(
        () ->
            panel.openSearchResult(
                new ChatHistorySearchPanel.SearchResult(conversation, searchHit)));
    flushUi();

    assertTrue(
        panel.getSelectedConversation().messages().stream()
            .anyMatch(message -> message.messageId().equals("1")));
    assertTrue(findButton(panel, "Load Older").isEnabled());
    javax.swing.SwingUtilities.invokeAndWait(() -> findButton(panel, "Load Older").doClick());
    flushUi();

    assertEquals(List.of(0, 1), requestedPages);
    assertTrue(
        panel.getSelectedConversation().messages().stream()
            .anyMatch(message -> message.messageId().equals("51")));
    assertFalse(findButton(panel, "Load Older").isEnabled());
  }

  @Test
  void openingSearchResultScrollsToTheHitAfterHistoryLoads() throws Exception {
    ObjectMapper mapper = new ObjectMapper().findAndRegisterModules();
    UserSummary peer =
        new UserSummary(9, "peer", "Chat Peer", AccountStatus.ACTIVE, PresenceStatus.OFFLINE);
    OffsetDateTime now = OffsetDateTime.now();
    List<MessageInfo> newestFirst = new ArrayList<>();
    for (int i = 0; i < 60; i++) {
      newestFirst.add(
          new MessageInfo(
              1000 - i,
              42,
              peer,
              "history line " + (1000 - i),
              null,
              now.minusMinutes(i),
              null,
              null));
    }
    ChatMessage hit =
        new ChatMessage(
            "970",
            peer.username(),
            "history line 970",
            now.minusMinutes(30).toLocalDateTime(),
            false,
            false);
    Conversation conversation =
        new Conversation("42", peer.userId(), peer.username(), peer.fullName(), List.of());
    ChatWorkspacePanel panel =
        new ChatWorkspacePanel(
            "me",
            new SocketClient(),
            (action, payload) ->
                CompletableFuture.supplyAsync(
                    () -> {
                      try {
                        Thread.sleep(100);
                      } catch (InterruptedException exception) {
                        Thread.currentThread().interrupt();
                      }
                      Object data = new PageResult<>(newestFirst, 0, 100, newestFirst.size(), 1);
                      return new ResponseEnvelope(
                          "request", true, mapper.valueToTree(data), null, null);
                    }));
    javax.swing.SwingUtilities.invokeAndWait(
        () -> {
          panel.setSize(1000, 600);
          layOut(panel);
          panel.openSearchResult(new ChatHistorySearchPanel.SearchResult(conversation, hit));
        });
    Thread.sleep(600);
    flushUi();
    flushUi();

    javax.swing.SwingUtilities.invokeAndWait(
        () -> {
          com.chat.user.component.MessageBubble bubble = findBubble(panel, "970");
          assertNotNull(bubble);
          javax.swing.JViewport viewport =
              (javax.swing.JViewport)
                  javax.swing.SwingUtilities.getAncestorOfClass(
                      javax.swing.JViewport.class, bubble);
          java.awt.Rectangle view = viewport.getViewRect();
          assertTrue(view.height > 0);
          assertTrue(
              view.intersects(bubble.getBounds()),
              "hit at y=" + bubble.getY() + " not in view " + view);
          assertTrue(view.y + view.height < viewport.getView().getHeight());
        });
  }

  /** Headless tests have no peers, so {@code validate()} is a no-op; lay out directly. */
  private void layOut(Container container) {
    container.doLayout();
    for (Component child : container.getComponents()) {
      if (child instanceof Container nested) {
        layOut(nested);
      }
    }
  }

  private com.chat.user.component.MessageBubble findBubble(Container container, String id) {
    for (Component component : container.getComponents()) {
      if (component instanceof com.chat.user.component.MessageBubble bubble
          && id.equals(bubble.getClientProperty("messageId"))) {
        return bubble;
      }
      if (component instanceof Container child) {
        com.chat.user.component.MessageBubble found = findBubble(child, id);
        if (found != null) {
          return found;
        }
      }
    }
    return null;
  }

  private javax.swing.JButton findButton(Container container, String text) {
    javax.swing.JButton button = findButtonRecursively(container, text);
    assertNotNull(button);
    return button;
  }

  private javax.swing.JButton findButtonRecursively(Container container, String text) {
    for (Component component : container.getComponents()) {
      if (component instanceof javax.swing.JButton button && button.getText().equals(text)) {
        return button;
      }
      if (component instanceof Container nested) {
        javax.swing.JButton found = findButtonRecursively(nested, text);
        if (found != null) {
          return found;
        }
      }
    }
    return null;
  }

  private void flushUi() throws Exception {
    javax.swing.SwingUtilities.invokeAndWait(() -> {});
  }
}
