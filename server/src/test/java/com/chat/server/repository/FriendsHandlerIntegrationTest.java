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
import com.chat.common.dto.social.FriendRequestDecisionRequest;
import com.chat.common.dto.social.FriendRequestInfo;
import com.chat.common.dto.social.FriendRequestListRequest;
import com.chat.common.dto.social.UserTarget;
import com.chat.common.dto.user.UserSearchRequest;
import com.chat.common.dto.user.UserSummary;
import com.chat.common.enums.ActionType;
import com.chat.common.enums.ErrorCode;
import com.chat.common.enums.FriendRequestDecision;
import com.chat.common.enums.FriendRequestDirection;
import com.chat.common.enums.FriendRequestStatus;
import com.chat.common.enums.PresenceStatus;
import com.chat.common.enums.UserRole;
import com.chat.server.config.ProtocolConfig;
import com.chat.server.handler.ActionHandler;
import com.chat.server.handler.impl.BlockUserHandler;
import com.chat.server.handler.impl.ListFriendsHandler;
import com.chat.server.handler.impl.ListFriendRequestsHandler;
import com.chat.server.handler.impl.ListOnlineFriendsHandler;
import com.chat.server.handler.impl.RespondFriendRequestHandler;
import com.chat.server.handler.impl.CancelFriendRequestHandler;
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
  ListOnlineFriendsHandler.class,
  ListFriendRequestsHandler.class,
  RespondFriendRequestHandler.class,
  CancelFriendRequestHandler.class,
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
  @Autowired ListFriendRequestsHandler listFriendRequestsHandler;
  @Autowired ListOnlineFriendsHandler listOnlineFriendsHandler;
  @Autowired RespondFriendRequestHandler respondFriendRequestHandler;
  @Autowired CancelFriendRequestHandler cancelFriendRequestHandler;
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

  @Test
  void friendRequestActionsPersistDecisionsAndPublishChanges() throws Exception {
    long alice = newUser("u7RequestSender");
    long bob = newUser("u7RequestReceiver");
    long carol = newUser("u7RequestThird");
    long incomingId = friendRequests.insertPending(alice, bob);
    long outgoingId = friendRequests.insertPending(bob, carol);

    SessionContext aliceSession = authenticatedSession(alice, "sender");
    SessionContext carolSession = authenticatedSession(carol, "third");
    StringWriter aliceOutput = new StringWriter();
    StringWriter carolOutput = new StringWriter();
    ClientConnection aliceConnection =
        new ClientConnection(new Socket(), new BufferedWriter(aliceOutput), aliceSession);
    ClientConnection carolConnection =
        new ClientConnection(new Socket(), new BufferedWriter(carolOutput), carolSession);
    sessions.registerConnection(aliceConnection);
    sessions.bindSession(aliceSession);
    sessions.registerConnection(carolConnection);
    sessions.bindSession(carolSession);

    try {
      ResponseEnvelope listed =
          listFriendRequestsHandler.handle(
              request(
                  ActionType.LIST_FRIEND_REQUESTS,
                  new FriendRequestListRequest(
                      "u7RequestSender",
                      FriendRequestStatus.PENDING,
                      FriendRequestDirection.INCOMING,
                      new PageRequest(0, 20))),
              authenticatedSession(bob, "receiver"));
      assertTrue(listed.success());
      JavaType requestPageType =
          mapper
              .getTypeFactory()
              .constructParametricType(PageResult.class, FriendRequestInfo.class);
      PageResult<FriendRequestInfo> incomingPage =
          mapper.treeToValue(listed.data(), requestPageType);
      assertEquals(1, incomingPage.items().size());
      assertEquals(incomingId, incomingPage.items().get(0).friendRequestId());

      ResponseEnvelope accepted =
          respondFriendRequestHandler.handle(
              request(
                  ActionType.RESPOND_FRIEND_REQUEST,
                  new FriendRequestDecisionRequest(incomingId, FriendRequestDecision.ACCEPT)),
              authenticatedSession(bob, "receiver"));
      assertTrue(accepted.success());
      assertEquals(
          FriendRequestStatus.ACCEPTED, friendRequests.findById(incomingId).orElseThrow().status());
      assertTrue(friendships.areFriends(alice, bob));
      assertTrue(aliceOutput.toString().contains("\"FRIEND_REQUEST_CHANGED\""));
      assertTrue(aliceOutput.toString().contains("\"ACCEPTED\""));

      ResponseEnvelope repeatedDecision =
          respondFriendRequestHandler.handle(
              request(
                  ActionType.RESPOND_FRIEND_REQUEST,
                  new FriendRequestDecisionRequest(incomingId, FriendRequestDecision.ACCEPT)),
              authenticatedSession(bob, "receiver"));
      assertFalse(repeatedDecision.success());
      assertEquals(ErrorCode.CONFLICT, repeatedDecision.errorCode());

      ResponseEnvelope canceled =
          cancelFriendRequestHandler.handle(
              request(
                  ActionType.CANCEL_FRIEND_REQUEST,
                  new com.chat.common.dto.social.FriendRequestIdTarget(outgoingId)),
              authenticatedSession(bob, "receiver"));
      assertTrue(canceled.success());
      assertEquals(
          FriendRequestStatus.CANCELED, friendRequests.findById(outgoingId).orElseThrow().status());
      assertTrue(carolOutput.toString().contains("\"FRIEND_REQUEST_CHANGED\""));
      assertTrue(carolOutput.toString().contains("\"CANCELED\""));
    } finally {
      sessions.unregisterConnection(aliceConnection);
      sessions.unregisterConnection(carolConnection);
      jdbc.update("DELETE FROM users WHERE user_id IN (?, ?, ?)", alice, bob, carol);
    }

    @Test
    void listsOnlyOnlineFriendsFromPostgresFriendships() throws Exception {
      long owner = newUser("u8OnlineOwner");
      long onlineFriend = newUser("u8OnlineFriend");
      long offlineFriend = newUser("u8OfflineFriend");
      friendships.insert(owner, onlineFriend, null);
      friendships.insert(owner, offlineFriend, null);

      SessionContext onlineSession = authenticatedSession(onlineFriend, "online");
      ClientConnection onlineConnection =
          new ClientConnection(new Socket(), new BufferedWriter(new StringWriter()), onlineSession);
      sessions.registerConnection(onlineConnection);
      sessions.bindSession(onlineSession);

      try {
        ResponseEnvelope response =
            listOnlineFriendsHandler.handle(
                request(
                    ActionType.LIST_ONLINE_FRIENDS,
                    new FriendListRequest("u8Online", new PageRequest(0, 20))),
                authenticatedSession(owner, "owner"));
        assertTrue(response.success());
        JavaType pageType =
            mapper.getTypeFactory().constructParametricType(PageResult.class, FriendInfo.class);
        PageResult<FriendInfo> page = mapper.treeToValue(response.data(), pageType);
        assertEquals(1, page.items().size());
        assertEquals(onlineFriend, page.items().get(0).user().userId());
        assertEquals(PresenceStatus.ONLINE, page.items().get(0).user().presence());
      } finally {
        sessions.unregisterConnection(onlineConnection);
        jdbc.update("DELETE FROM users WHERE user_id IN (?, ?, ?)", owner, onlineFriend, offlineFriend);
      }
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
