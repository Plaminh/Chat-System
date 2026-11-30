package com.chat.user.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.chat.common.dto.ResponseEnvelope;
import com.chat.common.dto.common.PageResult;
import com.chat.common.dto.social.FriendInfo;
import com.chat.common.dto.social.FriendRequestInfo;
import com.chat.common.dto.social.FriendRequestTarget;
import com.chat.common.dto.social.UserTarget;
import com.chat.common.dto.user.UserSearchRequest;
import com.chat.common.dto.user.UserSummary;
import com.chat.common.enums.AccountStatus;
import com.chat.common.enums.ActionType;
import com.chat.common.enums.ErrorCode;
import com.chat.common.enums.FriendRequestStatus;
import com.chat.common.enums.PresenceStatus;
import com.chat.user.model.FriendEntry;
import com.chat.user.network.SocketClient;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import java.awt.Container;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BiFunction;
import javax.swing.JButton;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.Test;

class FriendsPanelTest {
  private final ObjectMapper mapper =
      JsonMapper.builder()
          .addModule(new JavaTimeModule())
          .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
          .build();

  @Test
  void loadsFriendsFromServerFiltersByNameAndTogglesOnlineOnly() throws Exception {
    List<FriendInfo> serverFriends =
        List.of(
            friendInfo(1L, "mai.anh", "Lê Mai Anh", PresenceStatus.ONLINE),
            friendInfo(2L, "minh.tran", "Trần Minh", PresenceStatus.OFFLINE),
            friendInfo(3L, "lan.pham", "Phạm Lan", PresenceStatus.ONLINE));
    AtomicReference<ActionType> onlineAction = new AtomicReference<>();
    FriendsPanel panel =
        newPanel(
            (action, payload) -> {
              if (action == ActionType.LIST_ONLINE_FRIENDS) {
                onlineAction.set(action);
                List<FriendInfo> online =
                    serverFriends.stream()
                        .filter(friend -> friend.user().presence() == PresenceStatus.ONLINE)
                        .toList();
                return success(new PageResult<>(online, 0, 100, online.size(), 1));
              }
              assertEquals(ActionType.LIST_FRIENDS, action);
              return success(new PageResult<>(serverFriends, 0, 100, 3, 1));
            },
            (friend, action) -> false,
            friend -> {});

    panel.refreshFriends();
    flushEdt();

    assertEquals(3, panel.getVisibleFriends().size());

    panel.getSearchField().setText("mai");
    assertEquals(1, panel.getVisibleFriends().size());
    assertEquals("mai.anh", panel.getVisibleFriends().get(0).username());

    panel.getSearchField().setText("minh.tran");
    assertEquals(1, panel.getVisibleFriends().size());
    assertEquals("minh.tran", panel.getVisibleFriends().get(0).username());

    panel.getSearchField().setText("");
    panel.getOnlineOnlyToggle().doClick();
    flushEdt();
    assertEquals(ActionType.LIST_ONLINE_FRIENDS, onlineAction.get());
    assertEquals(2, panel.getVisibleFriends().size());
    assertTrue(panel.getVisibleFriends().stream().allMatch(FriendEntry::online));
  }

  @Test
  void updatesPresenceInRealTimeWhenPresenceChangedArrives() throws Exception {
    List<FriendInfo> serverFriends =
        List.of(
            friendInfo(1L, "mai.anh", "Lê Mai Anh", PresenceStatus.ONLINE),
            friendInfo(2L, "minh.tran", "Trần Minh", PresenceStatus.OFFLINE));
    FriendsPanel panel =
        newPanel(
            (action, payload) -> {
              List<FriendInfo> result =
                  action == ActionType.LIST_ONLINE_FRIENDS
                      ? serverFriends.stream()
                          .filter(friend -> friend.user().presence() == PresenceStatus.ONLINE)
                          .toList()
                      : serverFriends;
              return success(new PageResult<>(result, 0, 100, result.size(), 1));
            },
            (friend, action) -> false,
            friend -> {});

    panel.refreshFriends();
    flushEdt();
    panel.getOnlineOnlyToggle().doClick();
    flushEdt();
    assertEquals(1, panel.getVisibleFriends().size());

    panel.updatePresence(2L, true);
    assertEquals(2, panel.getVisibleFriends().size());

    panel.updatePresence(1L, false);
    assertEquals(1, panel.getVisibleFriends().size());
    assertEquals("minh.tran", panel.getVisibleFriends().get(0).username());
  }

  @Test
  void searchesUsersAndSendsFriendRequestAndShowsBlockedError() throws Exception {
    List<UserSummary> searchResults =
        List.of(
            new UserSummary(
                20L, "alice", "Alice Nguyen", AccountStatus.ACTIVE, PresenceStatus.ONLINE),
            new UserSummary(
                21L, "blocker", "Blocked Owner", AccountStatus.ACTIVE, PresenceStatus.OFFLINE));
    AtomicReference<UserSearchRequest> sentSearch = new AtomicReference<>();
    AtomicReference<FriendRequestTarget> sentTarget = new AtomicReference<>();

    FriendsPanel panel =
        newPanel(
            (action, payload) -> {
              if (action == ActionType.SEARCH_USERS) {
                sentSearch.set((UserSearchRequest) payload);
                return success(new PageResult<>(searchResults, 0, 50, 2, 1));
              }
              assertEquals(ActionType.SEND_FRIEND_REQUEST, action);
              FriendRequestTarget target = (FriendRequestTarget) payload;
              sentTarget.set(target);
              if (target.targetUserId() == 21L) {
                return failure(
                    ErrorCode.BLOCKED_RELATIONSHIP,
                    "Cannot send friend request due to a blocked relationship");
              }
              return success(
                  new FriendRequestInfo(
                      100L,
                      new UserSummary(
                          1L, "me", "Me", AccountStatus.ACTIVE, PresenceStatus.ONLINE),
                      searchResults.get(0),
                      FriendRequestStatus.PENDING,
                      OffsetDateTime.now(),
                      null));
            },
            (friend, action) -> false,
            friend -> {});

    panel.getUserSearchField().setText("ali");
    panel.getUserSearchButton().doClick();
    flushEdt();

    assertEquals("ali", sentSearch.get().query());
    assertEquals(2, panel.getUserSearchResults().size());

    List<JButton> addButtons = findAllButtons(panel, "Add Friend");
    assertEquals(2, addButtons.size());
    addButtons.get(0).doClick();
    flushEdt();

    assertEquals(20L, sentTarget.get().targetUserId());
    assertNotNull(findButton(panel, "Request Sent"));
    assertFalse(findButton(panel, "Request Sent").isEnabled());
    assertEquals("Friend request sent to @alice.", panel.getSearchFeedbackLabel().getText());

    findButton(panel, "Add Friend").doClick();
    flushEdt();

    assertEquals(21L, sentTarget.get().targetUserId());
    assertEquals(
        "Cannot send friend request due to a blocked relationship",
        panel.getSearchFeedbackLabel().getText());
    assertNotNull(findButton(panel, "Add Friend"));
  }

  @Test
  void cancelledRelationshipActionDoesNotCallServer() throws Exception {
    List<FriendInfo> serverFriends =
        List.of(friendInfo(1L, "mai.anh", "Lê Mai Anh", PresenceStatus.ONLINE));
    List<ActionType> calledActions = new ArrayList<>();
    FriendsPanel panel =
        newPanel(
            (action, payload) -> {
              calledActions.add(action);
              return success(new PageResult<>(serverFriends, 0, 100, 1, 1));
            },
            (friend, action) -> false,
            friend -> {});

    panel.refreshFriends();
    flushEdt();
    calledActions.clear();

    findButton(panel, "Remove Friend").doClick();
    findButton(panel, "Block").doClick();
    flushEdt();

    assertTrue(calledActions.isEmpty());
    assertEquals(1, panel.getVisibleFriends().size());
  }

  @Test
  void confirmedRemoveAndBlockCallServerAndUpdateList() throws Exception {
    List<FriendInfo> serverFriends =
        List.of(
            friendInfo(1L, "mai.anh", "Lê Mai Anh", PresenceStatus.ONLINE),
            friendInfo(2L, "minh.tran", "Trần Minh", PresenceStatus.OFFLINE));
    List<ActionType> calledActions = new ArrayList<>();
    AtomicReference<UserTarget> lastTarget = new AtomicReference<>();

    FriendsPanel panel =
        newPanel(
            (action, payload) -> {
              calledActions.add(action);
              if (action == ActionType.LIST_FRIENDS) {
                return success(new PageResult<>(serverFriends, 0, 100, 2, 1));
              }
              lastTarget.set((UserTarget) payload);
              return success(mapper.createObjectNode());
            },
            (friend, action) -> true,
            friend -> {});

    panel.refreshFriends();
    flushEdt();

    panel.getSearchField().setText("mai");
    findButton(panel, "Remove Friend").doClick();
    flushEdt();

    assertTrue(calledActions.contains(ActionType.REMOVE_FRIEND));
    assertEquals(1L, lastTarget.get().targetUserId());
    assertTrue(panel.getVisibleFriends().isEmpty());

    panel.getSearchField().setText("minh");
    findButton(panel, "Block").doClick();
    flushEdt();

    assertTrue(calledActions.contains(ActionType.BLOCK_USER));
    assertEquals(2L, lastTarget.get().targetUserId());
    assertTrue(panel.getVisibleFriends().isEmpty());
    assertEquals("Blocked @minh.tran.", panel.getFriendsFeedbackLabel().getText());
  }

  @Test
  void onlineFriendCanStartGroupCreationWithThatFriendSelected() throws Exception {
    List<FriendInfo> serverFriends =
        List.of(friendInfo(1L, "mai.anh", "Lê Mai Anh", PresenceStatus.ONLINE));
    AtomicReference<FriendEntry> selectedForGroup = new AtomicReference<>();
    FriendsPanel panel =
        newPanel(
            (action, payload) -> success(new PageResult<>(serverFriends, 0, 100, 1, 1)),
            (friend, action) -> true,
            selectedForGroup::set);

    panel.refreshFriends();
    flushEdt();

    findButton(panel, "Create Group").doClick();

    assertEquals("mai.anh", selectedForGroup.get().username());
    assertEquals(1L, selectedForGroup.get().userId());
  }

  private FriendsPanel newPanel(
      BiFunction<ActionType, Object, CompletableFuture<ResponseEnvelope>> sender,
      java.util.function.BiPredicate<FriendEntry, FriendsPanel.RelationshipAction> confirmation,
      java.util.function.Consumer<FriendEntry> createGroup) {
    return new FriendsPanel(new SocketClient(), sender, confirmation, friend -> {}, createGroup);
  }

  private FriendInfo friendInfo(
      long userId, String username, String fullName, PresenceStatus presence) {
    return new FriendInfo(
        new UserSummary(userId, username, fullName, AccountStatus.ACTIVE, presence),
        OffsetDateTime.parse("2026-01-10T00:00:00Z"));
  }

  private CompletableFuture<ResponseEnvelope> success(Object data) {
    return CompletableFuture.completedFuture(
        new ResponseEnvelope("u6-ui", true, mapper.valueToTree(data), null, null));
  }

  private CompletableFuture<ResponseEnvelope> failure(ErrorCode code, String message) {
    return CompletableFuture.completedFuture(
        new ResponseEnvelope("u6-ui", false, null, code, message));
  }

  private void flushEdt() throws Exception {
    SwingUtilities.invokeAndWait(() -> {});
  }

  private JButton findButton(Container container, String text) {
    List<JButton> buttons = findAllButtons(container, text);
    assertFalse(buttons.isEmpty(), "Expected button with text: " + text);
    return buttons.get(0);
  }

  private List<JButton> findAllButtons(Container container, String text) {
    List<JButton> matches = new ArrayList<>();
    for (java.awt.Component component : container.getComponents()) {
      if (component instanceof JButton button && button.getText().equals(text)) {
        matches.add(button);
      }
      if (component instanceof Container nested) {
        matches.addAll(findAllButtons(nested, text));
      }
    }
    return matches;
  }
}
