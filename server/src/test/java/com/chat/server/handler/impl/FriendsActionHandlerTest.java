package com.chat.server.handler.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.chat.common.dto.EventEnvelope;
import com.chat.common.dto.RequestEnvelope;
import com.chat.common.dto.ResponseEnvelope;
import com.chat.common.dto.common.PageRequest;
import com.chat.common.dto.common.PageResult;
import com.chat.common.dto.event.FriendRequestEvent;
import com.chat.common.dto.social.FriendInfo;
import com.chat.common.dto.social.FriendListRequest;
import com.chat.common.dto.social.FriendRequestInfo;
import com.chat.common.dto.social.FriendRequestTarget;
import com.chat.common.dto.social.UserTarget;
import com.chat.common.dto.user.UserSearchRequest;
import com.chat.common.dto.user.UserSummary;
import com.chat.common.enums.AccountStatus;
import com.chat.common.enums.ActionType;
import com.chat.common.enums.ErrorCode;
import com.chat.common.enums.FriendRequestStatus;
import com.chat.common.enums.Gender;
import com.chat.common.enums.MessageType;
import com.chat.common.enums.PresenceStatus;
import com.chat.common.enums.UserRole;
import com.chat.server.config.ProtocolConfig;
import com.chat.server.handler.ActionDispatcher;
import com.chat.server.model.FriendRequest;
import com.chat.server.model.User;
import com.chat.server.model.UserBrief;
import com.chat.server.repository.FriendRequestRepository;
import com.chat.server.repository.FriendshipRepository;
import com.chat.server.repository.UserBlockRepository;
import com.chat.server.repository.UserRepository;
import com.chat.server.session.OnlineSessionRegistry;
import com.chat.server.session.SessionContext;
import com.chat.server.socket.ClientConnection;
import com.fasterxml.jackson.databind.JavaType;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.BufferedWriter;
import java.io.StringWriter;
import java.net.Socket;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

class FriendsActionHandlerTest {
  private static final long ALICE_ID = 10L;
  private static final long BOB_ID = 20L;
  private static final long CAROL_ID = 30L;

  private final ObjectMapper mapper = new ProtocolConfig().objectMapper();
  private final FakeUserRepository users = new FakeUserRepository();
  private final FakeFriendshipRepository friendships = new FakeFriendshipRepository(users);
  private final FakeFriendRequestRepository friendRequests = new FakeFriendRequestRepository();
  private final FakeUserBlockRepository userBlocks = new FakeUserBlockRepository();
  private final OnlineSessionRegistry sessions = new OnlineSessionRegistry(mapper);

  private ListFriendsHandler listFriendsHandler;
  private SearchUsersHandler searchUsersHandler;
  private SendFriendRequestHandler sendFriendRequestHandler;
  private RemoveFriendHandler removeFriendHandler;
  private BlockUserHandler blockUserHandler;
  private ActionDispatcher dispatcher;

  @BeforeEach
  void setUp() {
    users.clear();
    friendships.clear();
    friendRequests.clear();
    userBlocks.clear();

    users.put(user(ALICE_ID, "alice", "Alice Nguyen", AccountStatus.ACTIVE));
    users.put(user(BOB_ID, "bob", "Bob Tran", AccountStatus.ACTIVE));
    users.put(user(CAROL_ID, "carol", "Carol Le", AccountStatus.ACTIVE));

    listFriendsHandler = new ListFriendsHandler(mapper, friendships, sessions);
    searchUsersHandler = new SearchUsersHandler(mapper, users, sessions);
    sendFriendRequestHandler =
        new SendFriendRequestHandler(
            mapper, users, friendRequests, friendships, userBlocks, sessions);
    removeFriendHandler = new RemoveFriendHandler(mapper, friendships);
    blockUserHandler =
        new BlockUserHandler(mapper, users, userBlocks, friendships, friendRequests);
    dispatcher =
        new ActionDispatcher(
            mapper,
            List.of(
                listFriendsHandler,
                searchUsersHandler,
                sendFriendRequestHandler,
                removeFriendHandler,
                blockUserHandler));
  }

  @Test
  void allU6ActionsRequireAuthenticatedUserAndRejectAdmin() {
    SessionContext anonymous = new SessionContext("anon");
    SessionContext admin = new SessionContext("admin");
    admin.authenticate(99L, "admin", UserRole.ADMIN);

    List<RequestEnvelope> requests =
        List.of(
            request(ActionType.LIST_FRIENDS, new FriendListRequest(null, new PageRequest(0, 20))),
            request(ActionType.SEARCH_USERS, new UserSearchRequest("bob", new PageRequest(0, 20))),
            request(ActionType.SEND_FRIEND_REQUEST, new FriendRequestTarget(BOB_ID)),
            request(ActionType.REMOVE_FRIEND, new UserTarget(BOB_ID)),
            request(ActionType.BLOCK_USER, new UserTarget(BOB_ID)));

    for (RequestEnvelope req : requests) {
      ResponseEnvelope unauth = dispatcher.dispatch(req, anonymous);
      assertFalse(unauth.success());
      assertEquals(ErrorCode.UNAUTHENTICATED, unauth.errorCode());

      ResponseEnvelope forbidden = dispatcher.dispatch(req, admin);
      assertFalse(forbidden.success());
      assertEquals(ErrorCode.UNAUTHORIZED, forbidden.errorCode());
    }
  }

  @Test
  void listFriendsReturnsMatchingFriendsWithLiveOnlinePresence() throws Exception {
    friendships.insert(ALICE_ID, BOB_ID, null);
    friendships.insert(ALICE_ID, CAROL_ID, null);

    SessionContext bobSession = authenticatedSession(BOB_ID, "bob");
    StringWriter bobBuffer = new StringWriter();
    ClientConnection bobConnection =
        new ClientConnection(new Socket(), new BufferedWriter(bobBuffer), bobSession);
    sessions.registerConnection(bobConnection);
    sessions.bindSession(bobSession);

    ResponseEnvelope allResponse =
        listFriendsHandler.handle(
            request(ActionType.LIST_FRIENDS, new FriendListRequest(null, new PageRequest(0, 20))),
            authenticatedSession(ALICE_ID, "alice"));

    assertTrue(allResponse.success());
    JavaType pageType =
        mapper.getTypeFactory().constructParametricType(PageResult.class, FriendInfo.class);
    PageResult<FriendInfo> allPage = mapper.treeToValue(allResponse.data(), pageType);
    assertEquals(2, allPage.items().size());
    FriendInfo bobInfo =
        allPage.items().stream()
            .filter(item -> item.user().userId() == BOB_ID)
            .findFirst()
            .orElseThrow();
    FriendInfo carolInfo =
        allPage.items().stream()
            .filter(item -> item.user().userId() == CAROL_ID)
            .findFirst()
            .orElseThrow();
    assertEquals(PresenceStatus.ONLINE, bobInfo.user().presence());
    assertEquals(PresenceStatus.OFFLINE, carolInfo.user().presence());

    ResponseEnvelope filteredResponse =
        listFriendsHandler.handle(
            request(ActionType.LIST_FRIENDS, new FriendListRequest("carol", new PageRequest(0, 20))),
            authenticatedSession(ALICE_ID, "alice"));
    PageResult<FriendInfo> filteredPage = mapper.treeToValue(filteredResponse.data(), pageType);
    assertEquals(1, filteredPage.items().size());
    assertEquals("carol", filteredPage.items().get(0).user().username());
  }

  @Test
  void searchUsersRejectsBlankQueryWithValidationFailed() {
    var rawPayload = mapper.createObjectNode();
    rawPayload.put("query", "   ");
    rawPayload.set("page", mapper.valueToTree(new PageRequest(0, 20)));
    RequestEnvelope invalidRequest =
        new RequestEnvelope("u6-blank-search", ActionType.SEARCH_USERS, rawPayload);

    ResponseEnvelope response =
        dispatcher.dispatch(invalidRequest, authenticatedSession(ALICE_ID, "alice"));

    assertFalse(response.success());
    assertEquals(ErrorCode.VALIDATION_FAILED, response.errorCode());
  }

  @Test
  void searchUsersFiltersByNameAndExcludesBlocksBothDirections() throws Exception {
    userBlocks.block(CAROL_ID, ALICE_ID);
    SessionContext bobSession = authenticatedSession(BOB_ID, "bob");
    ClientConnection bobConnection =
        new ClientConnection(new Socket(), new BufferedWriter(new StringWriter()), bobSession);
    sessions.registerConnection(bobConnection);
    sessions.bindSession(bobSession);

    ResponseEnvelope response =
        searchUsersHandler.handle(
            request(ActionType.SEARCH_USERS, new UserSearchRequest("o", new PageRequest(0, 20))),
            authenticatedSession(ALICE_ID, "alice"));

    assertTrue(response.success());
    JavaType pageType =
        mapper.getTypeFactory().constructParametricType(PageResult.class, UserSummary.class);
    PageResult<UserSummary> result = mapper.treeToValue(response.data(), pageType);
    assertEquals(1, result.items().size());
    assertEquals(BOB_ID, result.items().get(0).userId());
    assertEquals(PresenceStatus.ONLINE, result.items().get(0).presence());
  }

  @Test
  void sendFriendRequestPersistsAndPushesFriendRequestChangedToOnlineReceiver() throws Exception {
    SessionContext bobSession = authenticatedSession(BOB_ID, "bob");
    StringWriter bobBuffer = new StringWriter();
    ClientConnection bobConnection =
        new ClientConnection(new Socket(), new BufferedWriter(bobBuffer), bobSession);
    sessions.registerConnection(bobConnection);
    sessions.bindSession(bobSession);

    ResponseEnvelope response =
        sendFriendRequestHandler.handle(
            request(ActionType.SEND_FRIEND_REQUEST, new FriendRequestTarget(BOB_ID)),
            authenticatedSession(ALICE_ID, "alice"));

    assertTrue(response.success());
    FriendRequestInfo info = mapper.treeToValue(response.data(), FriendRequestInfo.class);
    assertEquals(ALICE_ID, info.sender().userId());
    assertEquals(BOB_ID, info.receiver().userId());
    assertEquals(FriendRequestStatus.PENDING, info.status());

    String pushedLine = bobBuffer.toString().trim();
    assertFalse(pushedLine.isEmpty());
    EventEnvelope event = mapper.readValue(pushedLine, EventEnvelope.class);
    assertEquals(MessageType.FRIEND_REQUEST_CHANGED, event.type());
    FriendRequestEvent payload = mapper.treeToValue(event.data(), FriendRequestEvent.class);
    assertEquals(info.friendRequestId(), payload.friendRequest().friendRequestId());
    assertEquals(ALICE_ID, payload.friendRequest().sender().userId());
  }

  @Test
  void sendFriendRequestRejectsBlockedAlreadyFriendsAndDuplicatePending() throws Exception {
    userBlocks.block(ALICE_ID, BOB_ID);

    ResponseEnvelope blockedByReceiver =
        sendFriendRequestHandler.handle(
            request(ActionType.SEND_FRIEND_REQUEST, new FriendRequestTarget(ALICE_ID)),
            authenticatedSession(BOB_ID, "bob"));
    assertFalse(blockedByReceiver.success());
    assertEquals(ErrorCode.BLOCKED_RELATIONSHIP, blockedByReceiver.errorCode());

    ResponseEnvelope blockedBySender =
        sendFriendRequestHandler.handle(
            request(ActionType.SEND_FRIEND_REQUEST, new FriendRequestTarget(BOB_ID)),
            authenticatedSession(ALICE_ID, "alice"));
    assertFalse(blockedBySender.success());
    assertEquals(ErrorCode.BLOCKED_RELATIONSHIP, blockedBySender.errorCode());

    friendships.insert(ALICE_ID, CAROL_ID, null);
    ResponseEnvelope alreadyFriends =
        sendFriendRequestHandler.handle(
            request(ActionType.SEND_FRIEND_REQUEST, new FriendRequestTarget(CAROL_ID)),
            authenticatedSession(ALICE_ID, "alice"));
    assertFalse(alreadyFriends.success());
    assertEquals(ErrorCode.ALREADY_EXISTS, alreadyFriends.errorCode());

    userBlocks.clear();
    friendships.clear();
    friendRequests.insertPending(BOB_ID, ALICE_ID);
    ResponseEnvelope duplicatePending =
        sendFriendRequestHandler.handle(
            request(ActionType.SEND_FRIEND_REQUEST, new FriendRequestTarget(BOB_ID)),
            authenticatedSession(ALICE_ID, "alice"));
    assertFalse(duplicatePending.success());
    assertEquals(ErrorCode.ALREADY_EXISTS, duplicatePending.errorCode());
  }

  @Test
  void removeFriendDeletesFriendshipOrReturnsNotFound() throws Exception {
    friendships.insert(ALICE_ID, BOB_ID, null);

    ResponseEnvelope removed =
        removeFriendHandler.handle(
            request(ActionType.REMOVE_FRIEND, new UserTarget(BOB_ID)),
            authenticatedSession(ALICE_ID, "alice"));
    assertTrue(removed.success());
    assertFalse(friendships.areFriends(ALICE_ID, BOB_ID));

    ResponseEnvelope missing =
        removeFriendHandler.handle(
            request(ActionType.REMOVE_FRIEND, new UserTarget(BOB_ID)),
            authenticatedSession(ALICE_ID, "alice"));
    assertFalse(missing.success());
    assertEquals(ErrorCode.NOT_FOUND, missing.errorCode());
  }

  @Test
  void blockUserRemovesFriendshipCancelsPendingAndRejectsDuplicateBlock() throws Exception {
    friendships.insert(ALICE_ID, BOB_ID, null);
    long pendingId = friendRequests.insertPending(BOB_ID, ALICE_ID);

    ResponseEnvelope blocked =
        blockUserHandler.handle(
            request(ActionType.BLOCK_USER, new UserTarget(BOB_ID)),
            authenticatedSession(ALICE_ID, "alice"));

    assertTrue(blocked.success());
    assertTrue(userBlocks.isBlocked(ALICE_ID, BOB_ID));
    assertFalse(friendships.areFriends(ALICE_ID, BOB_ID));
    assertEquals(
        FriendRequestStatus.CANCELED,
        friendRequests.findById(pendingId).orElseThrow().status());

    ResponseEnvelope duplicate =
        blockUserHandler.handle(
            request(ActionType.BLOCK_USER, new UserTarget(BOB_ID)),
            authenticatedSession(ALICE_ID, "alice"));
    assertFalse(duplicate.success());
    assertEquals(ErrorCode.ALREADY_EXISTS, duplicate.errorCode());
  }

  private RequestEnvelope request(ActionType action, Object payload) {
    return new RequestEnvelope("u6-test", action, mapper.valueToTree(payload));
  }

  private SessionContext authenticatedSession(long userId, String username) {
    SessionContext session = new SessionContext("conn-" + userId);
    session.authenticate(userId, username, UserRole.USER);
    return session;
  }

  private static User user(long id, String username, String fullName, AccountStatus status) {
    OffsetDateTime now = OffsetDateTime.parse("2026-01-02T03:04:05Z");
    return new User(
        id,
        username,
        "hash",
        username + "@example.test",
        fullName,
        "Address",
        LocalDate.of(2000, 1, 1),
        Gender.OTHER,
        UserRole.USER,
        status,
        null,
        null,
        null,
        now,
        now);
  }

  private static final class FakeUserRepository extends UserRepository {
    private final Map<Long, User> accounts = new HashMap<>();
    private final Set<String> blockedPairs = new HashSet<>();

    private FakeUserRepository() {
      super(new JdbcTemplate());
    }

    void clear() {
      accounts.clear();
      blockedPairs.clear();
    }

    void put(User user) {
      accounts.put(user.userId(), user);
    }

    @Override
    public Optional<User> findById(long userId) {
      return Optional.ofNullable(accounts.get(userId));
    }

    @Override
    public PageResult<UserBrief> search(long searcherId, String query, PageRequest page) {
      String needle = query.toLowerCase(Locale.ROOT);
      List<UserBrief> matches =
          accounts.values().stream()
              .filter(u -> u.userId() != searcherId)
              .filter(u -> u.accountStatus() != AccountStatus.DELETED)
              .filter(
                  u ->
                      !blockedPairs.contains(searcherId + ":" + u.userId())
                          && !blockedPairs.contains(u.userId() + ":" + searcherId))
              .filter(
                  u ->
                      u.username().toLowerCase(Locale.ROOT).contains(needle)
                          || u.fullName().toLowerCase(Locale.ROOT).contains(needle))
              .map(
                  u ->
                      new UserBrief(
                          u.userId(),
                          u.username(),
                          u.fullName(),
                          u.accountStatus(),
                          u.createdAt()))
              .toList();
      return new PageResult<>(matches, page.page(), page.size(), matches.size(), matches.isEmpty() ? 0 : 1);
    }
  }

  private static final class FakeFriendshipRepository extends FriendshipRepository {
    private final Set<String> pairs = new HashSet<>();
    private final FakeUserRepository users;

    private FakeFriendshipRepository(FakeUserRepository users) {
      super(new JdbcTemplate());
      this.users = users;
    }

    void clear() {
      pairs.clear();
    }

    @Override
    public boolean insert(long userA, long userB, Long requestId) {
      return pairs.add(key(userA, userB));
    }

    @Override
    public boolean delete(long userA, long userB) {
      return pairs.remove(key(userA, userB));
    }

    @Override
    public boolean areFriends(long userA, long userB) {
      return pairs.contains(key(userA, userB));
    }

    @Override
    public PageResult<UserBrief> findFriends(long userId, String query, PageRequest page) {
      String needle = query == null ? null : query.toLowerCase(Locale.ROOT);
      List<UserBrief> items = new ArrayList<>();
      for (String pair : pairs) {
        String[] parts = pair.split(":");
        long a = Long.parseLong(parts[0]);
        long b = Long.parseLong(parts[1]);
        long friendId = a == userId ? b : (b == userId ? a : -1);
        if (friendId < 0) {
          continue;
        }
        User friend = users.findById(friendId).orElse(null);
        if (friend == null || friend.accountStatus() == AccountStatus.DELETED) {
          continue;
        }
        if (needle == null
            || friend.username().toLowerCase(Locale.ROOT).contains(needle)
            || friend.fullName().toLowerCase(Locale.ROOT).contains(needle)) {
          items.add(
              new UserBrief(
                  friend.userId(),
                  friend.username(),
                  friend.fullName(),
                  friend.accountStatus(),
                  friend.createdAt()));
        }
      }
      return new PageResult<>(items, page.page(), page.size(), items.size(), items.isEmpty() ? 0 : 1);
    }

    private static String key(long a, long b) {
      return Math.min(a, b) + ":" + Math.max(a, b);
    }
  }

  private static final class FakeFriendRequestRepository extends FriendRequestRepository {
    private final Map<Long, FriendRequest> requests = new HashMap<>();
    private long nextId = 1;

    private FakeFriendRequestRepository() {
      super(new JdbcTemplate());
    }

    void clear() {
      requests.clear();
      nextId = 1;
    }

    @Override
    public long insertPending(long senderId, long receiverId) {
      long id = nextId++;
      requests.put(
          id,
          new FriendRequest(
              id,
              senderId,
              receiverId,
              FriendRequestStatus.PENDING,
              OffsetDateTime.now(),
              null));
      return id;
    }

    @Override
    public Optional<FriendRequest> findById(long friendRequestId) {
      return Optional.ofNullable(requests.get(friendRequestId));
    }

    @Override
    public Optional<FriendRequest> findPendingBetween(long userA, long userB) {
      return requests.values().stream()
          .filter(req -> req.status() == FriendRequestStatus.PENDING)
          .filter(
              req ->
                  (req.senderUserId() == userA && req.receiverUserId() == userB)
                      || (req.senderUserId() == userB && req.receiverUserId() == userA))
          .findFirst();
    }

    @Override
    public int cancelPendingBetween(long userA, long userB) {
      int count = 0;
      for (Map.Entry<Long, FriendRequest> entry : requests.entrySet()) {
        FriendRequest req = entry.getValue();
        if (req.status() == FriendRequestStatus.PENDING
            && ((req.senderUserId() == userA && req.receiverUserId() == userB)
                || (req.senderUserId() == userB && req.receiverUserId() == userA))) {
          entry.setValue(
              new FriendRequest(
                  req.friendRequestId(),
                  req.senderUserId(),
                  req.receiverUserId(),
                  FriendRequestStatus.CANCELED,
                  req.createdAt(),
                  OffsetDateTime.now()));
          count++;
        }
      }
      return count;
    }
  }

  private final class FakeUserBlockRepository extends UserBlockRepository {
    private final Set<String> blocks = new HashSet<>();

    private FakeUserBlockRepository() {
      super(new JdbcTemplate());
    }

    void clear() {
      blocks.clear();
      users.blockedPairs.clear();
    }

    @Override
    public boolean block(long blockerId, long blockedId) {
      String key = blockerId + ":" + blockedId;
      users.blockedPairs.add(key);
      return blocks.add(key);
    }

    @Override
    public boolean isBlocked(long blockerId, long blockedId) {
      return blocks.contains(blockerId + ":" + blockedId);
    }

    @Override
    public boolean isBlockedEitherWay(long userA, long userB) {
      return isBlocked(userA, userB) || isBlocked(userB, userA);
    }
  }
}
