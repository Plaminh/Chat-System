package com.chat.server.repository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.chat.common.dto.RequestEnvelope;
import com.chat.common.dto.ResponseEnvelope;
import com.chat.common.dto.admin.FriendNetworkInfo;
import com.chat.common.dto.social.FriendInfo;
import com.chat.common.dto.social.UserTarget;
import com.chat.common.enums.AccountStatus;
import com.chat.common.enums.ActionType;
import com.chat.common.enums.ErrorCode;
import com.chat.common.enums.UserRole;
import com.chat.server.config.ProtocolConfig;
import com.chat.server.handler.impl.AdminGetFriendNetworkHandler;
import com.chat.server.session.OnlineSessionRegistry;
import com.chat.server.session.SessionContext;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;

@Import({ProtocolConfig.class, OnlineSessionRegistry.class, AdminGetFriendNetworkHandler.class})
class AdminFriendNetworkHandlerIntegrationTest extends RepositoryTestSupport {
  private static final OffsetDateTime FRIENDS_SINCE =
      OffsetDateTime.of(2024, 3, 4, 5, 6, 7, 0, ZoneOffset.UTC);

  @Autowired ObjectMapper mapper;
  @Autowired FriendshipRepository friendships;
  @Autowired AdminGetFriendNetworkHandler handler;

  @Test
  void returnsDirectFriendsIncludingDeletedAndCountsFriendsOfFriends() {
    inRollback(
        () -> {
          long me = newUser("a1NetMe");
          long bob = newUser("a1NetBob");
          long gone = newUser("a1NetGone");
          long carol = newUser("a1NetCarol");
          long dan = newUser("a1NetDan");
          friendships.insert(me, bob, null);
          friendships.insert(me, gone, null);
          friendships.insert(bob, carol, null);
          friendships.insert(bob, dan, null);
          friendships.insert(gone, carol, null);
          users.softDelete(gone);
          jdbc.update(
              "UPDATE friendships SET created_at = ?"
                  + " WHERE user_low_id = least(?, ?) AND user_high_id = greatest(?, ?)",
              FRIENDS_SINCE,
              me,
              bob,
              me,
              bob);

          ResponseEnvelope response = handle(new UserTarget(me));

          assertTrue(response.success());
          FriendNetworkInfo network = read(response);
          assertEquals(me, network.userId());
          assertEquals(2, network.directCount());
          List<Long> friendIds =
              network.directFriends().stream().map(friend -> friend.user().userId()).toList();
          assertTrue(friendIds.containsAll(List.of(bob, gone)));
          FriendInfo deletedFriend =
              network.directFriends().stream()
                  .filter(friend -> friend.user().userId() == gone)
                  .findFirst()
                  .orElseThrow();
          assertEquals(AccountStatus.DELETED, deletedFriend.user().accountStatus());
          FriendInfo bobInfo =
              network.directFriends().stream()
                  .filter(friend -> friend.user().userId() == bob)
                  .findFirst()
                  .orElseThrow();
          assertTrue(FRIENDS_SINCE.isEqual(bobInfo.friendshipCreatedAt()));
          assertEquals(2, network.friendsOfFriendsCount());
        });
  }

  @Test
  void userWithoutFriendsHasAnEmptyNetwork() {
    inRollback(
        () -> {
          long loner = newUser("a1NetLoner");

          FriendNetworkInfo network = read(handle(new UserTarget(loner)));

          assertEquals(0, network.directCount());
          assertTrue(network.directFriends().isEmpty());
          assertEquals(0, network.friendsOfFriendsCount());
        });
  }

  @Test
  void unknownUserReturnsNotFound() {
    inRollback(
        () -> {
          ResponseEnvelope response = handle(new UserTarget(Long.MAX_VALUE));

          assertFalse(response.success());
          assertEquals(ErrorCode.NOT_FOUND, response.errorCode());
        });
  }

  private ResponseEnvelope handle(UserTarget target) {
    SessionContext admin = new SessionContext("conn-admin");
    admin.authenticate(1L, "admin", UserRole.ADMIN);
    try {
      return handler.handle(
          new RequestEnvelope(
              "a1-network", ActionType.ADMIN_GET_FRIEND_NETWORK, mapper.valueToTree(target)),
          admin);
    } catch (Exception exception) {
      throw new AssertionError(exception);
    }
  }

  private FriendNetworkInfo read(ResponseEnvelope response) {
    try {
      return mapper.treeToValue(response.data(), FriendNetworkInfo.class);
    } catch (Exception exception) {
      throw new AssertionError(exception);
    }
  }
}
