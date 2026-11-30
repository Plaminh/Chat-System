package com.chat.user.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.chat.common.dto.ResponseEnvelope;
import com.chat.common.dto.common.PageRequest;
import com.chat.common.dto.common.PageResult;
import com.chat.common.dto.social.FriendRequestDecisionRequest;
import com.chat.common.dto.social.FriendRequestIdTarget;
import com.chat.common.dto.social.FriendRequestInfo;
import com.chat.common.dto.social.FriendRequestListRequest;
import com.chat.common.dto.user.UserSummary;
import com.chat.common.enums.AccountStatus;
import com.chat.common.enums.ActionType;
import com.chat.common.enums.FriendRequestDecision;
import com.chat.common.enums.FriendRequestDirection;
import com.chat.common.enums.FriendRequestStatus;
import com.chat.common.enums.PresenceStatus;
import com.chat.user.model.UserProfile;
import com.chat.user.network.SocketClient;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;

class FriendRequestsSearchPanelTest {
  private static final OffsetDateTime CREATED_AT =
      OffsetDateTime.parse("2026-01-02T03:04:05Z");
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
    FriendRequestDecisionRequest payload =
        (FriendRequestDecisionRequest) sentPayload.get();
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
                  new ResponseEnvelope(
                      "request",
                      true,
                      mapper.valueToTree(data),
                      null,
                      null));
            },
            List.<UserProfile>of(),
            new HashSet<>(),
            new HashSet<>(),
            new HashSet<>(),
            new HashSet<>(),
            profile -> {},
            profile -> {},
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
