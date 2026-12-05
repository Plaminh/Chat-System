package com.chat.user.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.chat.common.dto.ResponseEnvelope;
import com.chat.common.dto.chat.ConversationSummary;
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
import com.chat.common.enums.AccountStatus;
import com.chat.common.enums.ActionType;
import com.chat.common.enums.ConversationType;
import com.chat.common.enums.ErrorCode;
import com.chat.common.enums.FriendRequestDecision;
import com.chat.common.enums.FriendRequestDirection;
import com.chat.common.enums.FriendRequestStatus;
import com.chat.common.enums.PresenceStatus;
import com.chat.user.network.SocketClient;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;

class FriendRequestsSearchPanelTest {
  private static final OffsetDateTime CREATED_AT = OffsetDateTime.parse("2026-01-02T03:04:05Z");
  private final ObjectMapper mapper = JsonMapper.builder().addModule(new JavaTimeModule()).build();

  @Test
  void incomingRequestAcceptCallsServerAndRefreshesFriendList() throws Exception {
    FriendRequestInfo pending = request(41L, "sender", "receiver", FriendRequestStatus.PENDING);
    AtomicReference<ActionType> sentAction = new AtomicReference<>();
    AtomicReference<Object> sentPayload = new AtomicReference<>();
    AtomicInteger acceptedCallback = new AtomicInteger();
    FriendRequestsSearchPanel panel =
        createPanel(
            List.of(pending),
            sentAction,
            sentPayload,
            acceptedCallback,
            FriendRequestDirection.INCOMING);
    flushEdt();

    clickButton(panel, "Accept");
    flushEdt();

    assertEquals(ActionType.RESPOND_FRIEND_REQUEST, sentAction.get());
    FriendRequestDecisionRequest payload = (FriendRequestDecisionRequest) sentPayload.get();
    assertEquals(41L, payload.friendRequestId());
    assertEquals(FriendRequestDecision.ACCEPT, payload.decision());
    assertEquals(1, acceptedCallback.get());
    assertTrue(panel.getVisibleRequests().isEmpty());
  }

  @Test
  void outgoingRequestCanBeCanceledThroughItsId() throws Exception {
    FriendRequestInfo pending = request(42L, "sender", "receiver", FriendRequestStatus.PENDING);
    AtomicReference<ActionType> sentAction = new AtomicReference<>();
    AtomicReference<Object> sentPayload = new AtomicReference<>();
    FriendRequestsSearchPanel panel =
        createPanel(
            List.of(pending),
            sentAction,
            sentPayload,
            new AtomicInteger(),
            FriendRequestDirection.OUTGOING);
    flushEdt();

    clickButton(panel, "Cancel");
    flushEdt();

    assertEquals(ActionType.CANCEL_FRIEND_REQUEST, sentAction.get());
    assertEquals(42L, ((FriendRequestIdTarget) sentPayload.get()).friendRequestId());
  }

  @Test
  void requestSearchSendsNameFilterAndDirectionToServer() throws Exception {
    AtomicReference<Object> sentPayload = new AtomicReference<>();
    FriendRequestsSearchPanel panel =
        createPanel(
            List.of(),
            new AtomicReference<>(),
            sentPayload,
            new AtomicInteger(),
            FriendRequestDirection.INCOMING);
    flushEdt();

    panel.getRequestFilterField().setText("Alice");
    flushEdt();

    FriendRequestListRequest payload = (FriendRequestListRequest) sentPayload.get();
    assertEquals("Alice", payload.query());
    assertEquals(FriendRequestDirection.INCOMING, payload.direction());
    assertEquals(FriendRequestStatus.PENDING, payload.status());
    assertEquals(new PageRequest(0, 100), payload.page());
  }

  @Test
  void findPeopleSearchesTheServerByUsernameOrFullName() throws Exception {
    Map<ActionType, Object> sent = new ConcurrentHashMap<>();
    FriendRequestsSearchPanel panel =
        createSearchPanel(sent, List.of(summary(7, "minh")), null, new AtomicReference<>());

    panel.getSearchField().setText("  @Minh ");
    panel.searchUsers();
    flushEdt();

    UserSearchRequest payload = (UserSearchRequest) sent.get(ActionType.SEARCH_USERS);
    assertEquals("Minh", payload.query());
    assertEquals(new PageRequest(0, 50), payload.page());
    assertEquals(
        List.of(7L), panel.getVisibleSearchResults().stream().map(UserSummary::userId).toList());
    assertNotNull(findButton(panel, "Message"));
    assertNotNull(findButton(panel, "Add to Group"));
  }

  @Test
  void emptySearchLoadsAllUsersFromTheServer() throws Exception {
    Map<ActionType, Object> sent = new ConcurrentHashMap<>();
    FriendRequestsSearchPanel panel =
        createSearchPanel(sent, List.of(), null, new AtomicReference<>());

    panel.getSearchField().setText("  @ ");
    panel.searchUsers();
    flushEdt();

    assertTrue(sent.containsKey(ActionType.SEARCH_USERS));
    UserSearchRequest payload = (UserSearchRequest) sent.get(ActionType.SEARCH_USERS);
    assertNull(payload.query());
    assertEquals(new PageRequest(0, 50), payload.page());
    assertEquals("0 user(s) found.", panel.getSearchFeedback().getText());
  }

  @Test
  void messageOpensTheDirectConversationOnTheServerBeforeOpeningChat() throws Exception {
    Map<ActionType, Object> sent = new ConcurrentHashMap<>();
    AtomicReference<UserSummary> opened = new AtomicReference<>();
    FriendRequestsSearchPanel panel =
        createSearchPanel(sent, List.of(summary(7, "minh")), null, opened);
    panel.getSearchField().setText("minh");
    panel.searchUsers();
    flushEdt();

    clickButton(panel, "Message");
    flushEdt();

    assertEquals(7L, ((UserTarget) sent.get(ActionType.OPEN_DIRECT_CONVERSATION)).targetUserId());
    assertEquals(7L, opened.get().userId());
  }

  @Test
  void blockedConversationIsNotOpened() throws Exception {
    Map<ActionType, Object> sent = new ConcurrentHashMap<>();
    AtomicReference<UserSummary> opened = new AtomicReference<>();
    FriendRequestsSearchPanel panel =
        createSearchPanel(
            sent, List.of(summary(7, "minh")), ErrorCode.BLOCKED_RELATIONSHIP, opened);
    panel.getSearchField().setText("minh");
    panel.searchUsers();
    flushEdt();

    clickButton(panel, "Message");
    flushEdt();

    assertNull(opened.get());
    assertEquals("blocked", panel.getSearchFeedback().getText());
  }

  @Test
  void addFriendSendsARealFriendRequest() throws Exception {
    Map<ActionType, Object> sent = new ConcurrentHashMap<>();
    FriendRequestsSearchPanel panel =
        createSearchPanel(sent, List.of(summary(7, "minh")), null, new AtomicReference<>());
    panel.getSearchField().setText("minh");
    panel.searchUsers();
    flushEdt();

    clickButton(panel, "Add Friend");
    flushEdt();

    assertEquals(
        7L, ((FriendRequestTarget) sent.get(ActionType.SEND_FRIEND_REQUEST)).targetUserId());
    assertNotNull(findButton(panel, "Request Sent"));
  }

  private FriendRequestsSearchPanel createSearchPanel(
      Map<ActionType, Object> sent,
      List<UserSummary> results,
      ErrorCode openError,
      AtomicReference<UserSummary> opened) {
    return new FriendRequestsSearchPanel(
        new SocketClient(),
        (action, payload) -> {
          sent.put(action, payload);
          if (action == ActionType.OPEN_DIRECT_CONVERSATION && openError != null) {
            return CompletableFuture.completedFuture(
                new ResponseEnvelope("request", false, null, openError, "blocked"));
          }
          Object data =
              switch (action) {
                case LIST_FRIEND_REQUESTS -> new PageResult<>(List.of(), 0, 100, 0, 0);
                case SEARCH_USERS -> new PageResult<>(results, 0, 50, results.size(), 1);
                case OPEN_DIRECT_CONVERSATION ->
                    new ConversationSummary(
                        42,
                        ConversationType.DIRECT,
                        null,
                        summary(7, "minh"),
                        false,
                        null,
                        CREATED_AT);
                case SEND_FRIEND_REQUEST ->
                    new FriendRequestInfo(
                        5,
                        summary(1, "me"),
                        results.get(0),
                        FriendRequestStatus.PENDING,
                        CREATED_AT,
                        null);
                default -> java.util.Map.of();
              };
          return CompletableFuture.completedFuture(
              new ResponseEnvelope("request", true, mapper.valueToTree(data), null, null));
        },
        new HashSet<>(),
        new HashSet<>(),
        opened::set,
        user -> {},
        () -> {});
  }

  private FriendRequestsSearchPanel createPanel(
      List<FriendRequestInfo> requests,
      AtomicReference<ActionType> sentAction,
      AtomicReference<Object> sentPayload,
      AtomicInteger acceptedCallback,
      FriendRequestDirection direction) {
    List<FriendRequestInfo> responseRequests = new ArrayList<>(requests);
    FriendRequestsSearchPanel panel =
        new FriendRequestsSearchPanel(
            new SocketClient(),
            (action, payload) -> {
              sentAction.set(action);
              sentPayload.set(payload);
              Object data;
              if (action == ActionType.LIST_FRIEND_REQUESTS) {
                data = new PageResult<>(responseRequests, 0, 100, responseRequests.size(), 1);
              } else {
                FriendRequestInfo original = responseRequests.get(0);
                FriendRequestStatus status =
                    action == ActionType.RESPOND_FRIEND_REQUEST
                        ? FriendRequestStatus.ACCEPTED
                        : FriendRequestStatus.CANCELED;
                data =
                    request(
                        original.friendRequestId(),
                        original.sender().username(),
                        original.receiver().username(),
                        status);
              }
              return CompletableFuture.completedFuture(
                  new ResponseEnvelope("request", true, mapper.valueToTree(data), null, null));
            },
            new HashSet<>(),
            new HashSet<>(),
            user -> {},
            user -> {},
            acceptedCallback::incrementAndGet);
    panel.getDirectionSelector().setSelectedItem(direction);
    panel.refreshRequests();
    return panel;
  }

  private FriendRequestInfo request(
      long id, String senderUsername, String receiverUsername, FriendRequestStatus status) {
    return new FriendRequestInfo(
        id,
        summary(id, senderUsername),
        summary(id + 1, receiverUsername),
        status,
        CREATED_AT,
        status == FriendRequestStatus.PENDING ? null : CREATED_AT.plusMinutes(1));
  }

  private UserSummary summary(long id, String username) {
    return new UserSummary(
        id,
        username,
        username.substring(0, 1).toUpperCase() + username.substring(1),
        AccountStatus.ACTIVE,
        PresenceStatus.OFFLINE);
  }

  private void clickButton(java.awt.Container container, String text) {
    javax.swing.JButton button = findButton(container, text);
    if (button == null) {
      throw new AssertionError("Button not found: " + text);
    }
    button.doClick();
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

  private void flushEdt() throws Exception {
    javax.swing.SwingUtilities.invokeAndWait(() -> {});
  }
}
