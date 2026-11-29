package com.chat.server.repository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.chat.common.dto.RequestEnvelope;
import com.chat.common.dto.ResponseEnvelope;
import com.chat.common.dto.common.PageRequest;
import com.chat.common.dto.common.PageResult;
import com.chat.common.dto.social.FriendInfo;
import com.chat.common.dto.social.FriendListRequest;
import com.chat.common.dto.social.FriendRequestTarget;
import com.chat.common.dto.social.UserTarget;
import com.chat.common.dto.user.UserSearchRequest;
import com.chat.common.dto.user.UserSummary;
import com.chat.common.enums.ActionType;
import com.chat.common.enums.ErrorCode;
import com.chat.common.enums.FriendRequestStatus;
import com.chat.common.enums.PresenceStatus;
import com.chat.common.enums.UserRole;
import com.chat.server.config.ProtocolConfig;
import com.chat.server.handler.ActionHandler;
import com.chat.server.handler.impl.BlockUserHandler;
import com.chat.server.handler.impl.ListFriendsHandler;
import com.chat.server.handler.impl.RemoveFriendHandler;
import com.chat.server.handler.impl.SearchUsersHandler;
import com.chat.server.handler.impl.SendFriendRequestHandler;
import com.chat.server.session.OnlineSessionRegistry;
import com.chat.server.session.SessionContext;
import com.chat.server.socket.ClientConnection;
import com.fasterxml.jackson.databind.JavaType;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.BufferedWriter;
import java.io.StringWriter;
import java.net.Socket;
import org.junit.jupiter.api.Test;
import org.springframework.aop.support.AopUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Import;

@Import({
  ProtocolConfig.class,
  OnlineSessionRegistry.class,
  ListFriendsHandler.class,
  SearchUsersHandler.class,
  SendFriendRequestHandler.class,
  RemoveFriendHandler.class,
  BlockUserHandler.class
})
class FriendsHandlerIntegrationTest extends RepositoryTestSupport {
  @Autowired ObjectMapper mapper;
  @Autowired OnlineSessionRegistry sessions;
  @Autowired FriendshipRepository friendships;
  @Autowired FriendRequestRepository friendRequests;
  @Autowired UserBlockRepository userBlocks;
  @Autowired ListFriendsHandler listFriendsHandler;
  @Autowired SearchUsersHandler searchUsersHandler;
  @Autowired SendFriendRequestHandler sendFriendRequestHandler;
  @Autowired RemoveFriendHandler removeFriendHandler;
  @Autowired @Qualifier("com.chat.server.handler.impl.BlockUserHandler") ActionHandler blockUserHandler;

  @Test
  void blockUserHandlerIsProxiedWithTransactionalBoundary() {
    assertTrue(AopUtils.isAopProxy(blockUserHandler));
    assertEquals(ActionType.BLOCK_USER, blockUserHandler.action());
  }

  @Test
  void listsFriendsWithLivePresenceAndDeletesOnRemove() throws Exception {
    inRollback(
        () -> {
          long alice = newUser("u6ListA");
          long bob = newUser("u6ListB");
          long deleted = newUser("u6ListDel");
          friendships.insert(alice, bob, null);
          friendships.insert(alice, deleted, null);
          users.softDelete(deleted);

          SessionContext bobSession = authenticatedSession(bob, "u6ListB");
          ClientConnection bobConn =
              new ClientConnection(
                  new Socket(), new BufferedWriter(new StringWriter()), bobSession);
          sessions.registerConnection(bobConn);
          sessions.bindSession(bobSession);

          try {
            ResponseEnvelope listed =
                listFriendsHandler.handle(
                    request(
                        ActionType.LIST_FRIENDS,
                        new FriendListRequest("u6ListB", new PageRequest(0, 20))),
                    authenticatedSession(alice, "u6ListA"));
            assertTrue(listed.success());
            JavaType pageType =
                mapper.getTypeFactory().constructParametricType(PageResult.class, FriendInfo.class);
            PageResult<FriendInfo> page = mapper.treeToValue(listed.data(), pageType);
            assertEquals(1, page.items().size());
            assertEquals(bob, page.items().get(0).user().userId());
            assertEquals(PresenceStatus.ONLINE, page.items().get(0).user().presence());

            ResponseEnvelope removed =
                removeFriendHandler.handle(
                    request(ActionType.REMOVE_FRIEND, new UserTarget(bob)),
                    authenticatedSession(alice, "u6ListA"));
            assertTrue(removed.success());
            assertFalse(friendships.areFriends(alice, bob));
          } catch (Exception exception) {
            throw new AssertionError(exception);
          } finally {
            sessions.unregisterConnection(bobConn);
          }
        });
  }

  @Test
  void blockingCancelsPendingAndFriendshipAndBlocksFutureRequests() {
    long alice = newUser("u6BlockA");
    long bob = newUser("u6BlockB");
    try {
      friendships.insert(alice, bob, null);
      long pendingId = friendRequests.insertPending(bob, alice);

      ResponseEnvelope blockResponse =
          blockUserHandler.handle(
              request(ActionType.BLOCK_USER, new UserTarget(bob)),
              authenticatedSession(alice, "u6BlockA"));
      assertTrue(blockResponse.success());
      assertTrue(userBlocks.isBlocked(alice, bob));
      assertFalse(friendships.areFriends(alice, bob));
      assertEquals(
          FriendRequestStatus.CANCELED,
          friendRequests.findById(pendingId).orElseThrow().status());

      ResponseEnvelope retrySend =
          sendFriendRequestHandler.handle(
              request(ActionType.SEND_FRIEND_REQUEST, new FriendRequestTarget(alice)),
              authenticatedSession(bob, "u6BlockB"));
      assertFalse(retrySend.success());
      assertEquals(ErrorCode.BLOCKED_RELATIONSHIP, retrySend.errorCode());

      ResponseEnvelope searchResponse =
          searchUsersHandler.handle(
              request(ActionType.SEARCH_USERS, new UserSearchRequest("u6BlockA", new PageRequest(0, 20))),
              authenticatedSession(bob, "u6BlockB"));
      assertTrue(searchResponse.success());
      JavaType userPageType =
          mapper.getTypeFactory().constructParametricType(PageResult.class, UserSummary.class);
      PageResult<UserSummary> searchPage = mapper.treeToValue(searchResponse.data(), userPageType);
      assertTrue(searchPage.items().isEmpty());
    } catch (Exception exception) {
      throw new AssertionError(exception);
    } finally {
      jdbc.update("DELETE FROM users WHERE user_id IN (?, ?)", alice, bob);
    }
  }

  private RequestEnvelope request(ActionType action, Object payload) {
    return new RequestEnvelope("u6-integration", action, mapper.valueToTree(payload));
  }

  private SessionContext authenticatedSession(long userId, String username) {
    SessionContext session = new SessionContext("integration-" + userId);
    session.authenticate(userId, username, UserRole.USER);
    return session;
  }
}
