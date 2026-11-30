package com.chat.server.handler.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.chat.common.dto.RequestEnvelope;
import com.chat.common.dto.ResponseEnvelope;
import com.chat.common.dto.common.PageRequest;
import com.chat.common.dto.common.PageResult;
import com.chat.common.dto.social.FriendRequestDecisionRequest;
import com.chat.common.dto.social.FriendRequestIdTarget;
import com.chat.common.dto.social.FriendRequestInfo;
import com.chat.common.dto.social.FriendRequestListRequest;
import com.chat.common.enums.AccountStatus;
import com.chat.common.enums.ActionType;
import com.chat.common.enums.ErrorCode;
import com.chat.common.enums.FriendRequestDecision;
import com.chat.common.enums.FriendRequestDirection;
import com.chat.common.enums.FriendRequestStatus;
import com.chat.common.enums.Gender;
import com.chat.common.enums.UserRole;
import com.chat.server.config.ProtocolConfig;
import com.chat.server.handler.ActionDispatcher;
import com.chat.server.model.FriendRequest;
import com.chat.server.model.FriendRequestView;
import com.chat.server.model.User;
import com.chat.server.model.UserBrief;
import com.chat.server.repository.FriendRequestRepository;
import com.chat.server.repository.FriendshipRepository;
import com.chat.server.repository.UserRepository;
import com.chat.server.session.OnlineSessionRegistry;
import com.chat.server.session.SessionContext;
import com.chat.server.socket.ClientConnection;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.BufferedWriter;
import java.io.StringWriter;
import java.net.Socket;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

class FriendRequestActionHandlerTest {
  private static final long SENDER_ID = 10L;
  private static final long RECEIVER_ID = 20L;
  private static final long REQUEST_ID = 31L;
  private static final OffsetDateTime CREATED_AT = OffsetDateTime.parse("2026-01-02T03:04:05Z");

  private final ObjectMapper mapper = new ProtocolConfig().objectMapper();
  private final FakeUserRepository users = new FakeUserRepository();
  private final FakeFriendRequestRepository requests = new FakeFriendRequestRepository();
  private final FakeFriendshipRepository friendships = new FakeFriendshipRepository();
  private final OnlineSessionRegistry sessions = new OnlineSessionRegistry(mapper);
  private final User sender = user(SENDER_ID, "sender", "Sender");
  private final User receiver = user(RECEIVER_ID, "receiver", "Receiver");
  private ListFriendRequestsHandler listHandler;
  private RespondFriendRequestHandler respondHandler;
  private CancelFriendRequestHandler cancelHandler;

  @BeforeEach
  void setUp() {
    users.put(sender);
    users.put(receiver);
    listHandler = new ListFriendRequestsHandler(mapper, requests, users, sessions);
    respondHandler =
        new RespondFriendRequestHandler(mapper, users, requests, friendships, sessions);
    cancelHandler = new CancelFriendRequestHandler(mapper, users, requests, sessions);
  }

  @Test
  void listsFilteredRequestsAsUserSummaries() throws Exception {
    UserBrief senderBrief =
        new UserBrief(SENDER_ID, "sender", "Sender", AccountStatus.ACTIVE, CREATED_AT);
    UserBrief receiverBrief =
        new UserBrief(RECEIVER_ID, "receiver", "Receiver", AccountStatus.ACTIVE, CREATED_AT);
    FriendRequestView view =
        new FriendRequestView(
            REQUEST_ID,
            senderBrief,
            receiverBrief,
            FriendRequestStatus.PENDING,
            CREATED_AT,
            null);
    requests.add(view);

    ResponseEnvelope response =
        listHandler.handle(
            request(
                ActionType.LIST_FRIEND_REQUESTS,
                new FriendRequestListRequest(
                    " send ",
                    FriendRequestStatus.PENDING,
                    FriendRequestDirection.INCOMING,
                    new PageRequest(0, 20))),
            authenticated(RECEIVER_ID, "receiver"));

    assertTrue(response.success());
    FriendRequestInfo info =
        mapper.treeToValue(response.data().get("items").get(0), FriendRequestInfo.class);
    assertEquals(REQUEST_ID, info.friendRequestId());
    assertEquals("sender", info.sender().username());
    assertEquals(FriendRequestStatus.PENDING, info.status());
    assertEquals("send", requests.lastQuery);
    assertEquals(FriendRequestDirection.INCOMING, requests.lastDirection);
    assertEquals(FriendRequestStatus.PENDING, requests.lastStatus);
  }

  @Test
  void acceptingCreatesFriendshipAndNotifiesTheOriginalSender() throws Exception {
    requests.add(request(FriendRequestStatus.PENDING, null));
    StringWriter output = bindOnlineUser(SENDER_ID, "sender");

    ResponseEnvelope response =
        respondHandler.handle(
            request(
                ActionType.RESPOND_FRIEND_REQUEST,
                new FriendRequestDecisionRequest(REQUEST_ID, FriendRequestDecision.ACCEPT)),
            authenticated(RECEIVER_ID, "receiver"));

    assertTrue(response.success());
    FriendRequestInfo info = mapper.treeToValue(response.data(), FriendRequestInfo.class);
    assertEquals(FriendRequestStatus.ACCEPTED, info.status());
    assertEquals(REQUEST_ID, friendships.insertedRequestId);
    assertTrue(friendships.contains(SENDER_ID, RECEIVER_ID));
    assertTrue(output.toString().contains("\"FRIEND_REQUEST_CHANGED\""));
    assertTrue(output.toString().contains("\"ACCEPTED\""));
  }

  @Test
  void cannotRespondToARequestThatIsNoLongerPending() {
    requests.add(request(FriendRequestStatus.ACCEPTED, CREATED_AT));

    ResponseEnvelope response =
        new ActionDispatcher(mapper, List.of(respondHandler))
            .dispatch(
                request(
                    ActionType.RESPOND_FRIEND_REQUEST,
                    new FriendRequestDecisionRequest(REQUEST_ID, FriendRequestDecision.ACCEPT)),
                authenticated(RECEIVER_ID, "receiver"));

    assertFalse(response.success());
    assertEquals(ErrorCode.CONFLICT, response.errorCode());
  }

  @Test
  void cancelingOutgoingRequestNotifiesTheReceiver() throws Exception {
    requests.add(request(FriendRequestStatus.PENDING, null));
    StringWriter output = bindOnlineUser(RECEIVER_ID, "receiver");

    ResponseEnvelope response =
        cancelHandler.handle(
            request(ActionType.CANCEL_FRIEND_REQUEST, new FriendRequestIdTarget(REQUEST_ID)),
            authenticated(SENDER_ID, "sender"));

    assertTrue(response.success());
    FriendRequestInfo info = mapper.treeToValue(response.data(), FriendRequestInfo.class);
    assertEquals(FriendRequestStatus.CANCELED, info.status());
    assertTrue(output.toString().contains("\"FRIEND_REQUEST_CHANGED\""));
  }

  @Test
  void requestActionsRejectAnAdminSession() {
    SessionContext admin = new SessionContext("admin");
    admin.authenticate(RECEIVER_ID, "receiver", UserRole.ADMIN);

    ResponseEnvelope response =
        new ActionDispatcher(mapper, List.of(listHandler, respondHandler, cancelHandler))
            .dispatch(
                request(
                    ActionType.RESPOND_FRIEND_REQUEST,
                    new FriendRequestDecisionRequest(REQUEST_ID, FriendRequestDecision.ACCEPT)),
                admin);

    assertFalse(response.success());
    assertEquals(ErrorCode.UNAUTHORIZED, response.errorCode());
  }

  private StringWriter bindOnlineUser(long userId, String username) {
    SessionContext session = authenticated(userId, username);
    StringWriter output = new StringWriter();
    ClientConnection connection =
        new ClientConnection(new Socket(), new BufferedWriter(output), session);
    sessions.registerConnection(connection);
    sessions.bindSession(session);
    return output;
  }

  private FriendRequest request(FriendRequestStatus status, OffsetDateTime respondedAt) {
    return new FriendRequest(REQUEST_ID, SENDER_ID, RECEIVER_ID, status, CREATED_AT, respondedAt);
  }

  private static User user(long id, String username, String fullName) {
    return new User(
        id,
        username,
        "unused-hash",
        username + "@example.test",
        fullName,
        "",
        LocalDate.of(2000, 1, 1),
        Gender.OTHER,
        UserRole.USER,
        AccountStatus.ACTIVE,
        null,
        null,
        null,
        CREATED_AT,
        CREATED_AT);
  }

  private SessionContext authenticated(long userId, String username) {
    SessionContext session = new SessionContext(username);
    session.authenticate(userId, username, UserRole.USER);
    return session;
  }

  private RequestEnvelope request(ActionType action, Object payload) {
    return new RequestEnvelope("request-id", action, mapper.valueToTree(payload));
  }

  private static final class FakeUserRepository extends UserRepository {
    private final Map<Long, User> accounts = new HashMap<>();

    private FakeUserRepository() {
      super(new JdbcTemplate());
    }

    private void put(User user) {
      accounts.put(user.userId(), user);
    }

    @Override
    public Optional<User> findById(long userId) {
      return Optional.ofNullable(accounts.get(userId));
    }
  }

  private static final class FakeFriendRequestRepository extends FriendRequestRepository {
    private final Map<Long, FriendRequest> byId = new HashMap<>();
    private final Map<Long, FriendRequestView> views = new HashMap<>();
    private String lastQuery;
    private FriendRequestDirection lastDirection;
    private FriendRequestStatus lastStatus;

    private FakeFriendRequestRepository() {
      super(new JdbcTemplate());
    }

    private void add(FriendRequest request) {
      byId.put(request.friendRequestId(), request);
    }

    private void add(FriendRequestView view) {
      views.put(view.friendRequestId(), view);
      add(
          new FriendRequest(
              view.friendRequestId(),
              view.sender().userId(),
              view.receiver().userId(),
              view.status(),
              view.createdAt(),
              view.respondedAt()));
    }

    @Override
    public Optional<FriendRequest> findById(long friendRequestId) {
      return Optional.ofNullable(byId.get(friendRequestId));
    }

    @Override
    public PageResult<FriendRequestView> findForUser(
        long userId,
        FriendRequestDirection direction,
        FriendRequestStatus status,
        String query,
        PageRequest page) {
      lastQuery = query;
      lastDirection = direction;
      lastStatus = status;
      List<FriendRequestView> items =
          views.values().stream()
              .filter(
                  view ->
                      direction == FriendRequestDirection.INCOMING
                          ? view.receiver().userId() == userId
                          : view.sender().userId() == userId)
              .filter(view -> status == null || view.status() == status)
              .toList();
      return new PageResult<>(
          items, page.page(), page.size(), items.size(), items.isEmpty() ? 0 : 1);
    }

    @Override
    public boolean resolve(long friendRequestId, FriendRequestStatus newStatus) {
      FriendRequest current = byId.get(friendRequestId);
      if (current == null || current.status() != FriendRequestStatus.PENDING) {
        return false;
      }
      byId.put(
          friendRequestId,
          new FriendRequest(
              current.friendRequestId(),
              current.senderUserId(),
              current.receiverUserId(),
              newStatus,
              current.createdAt(),
              CREATED_AT.plusMinutes(1)));
      return true;
    }
  }

  private static final class FakeFriendshipRepository extends FriendshipRepository {
    private final Map<String, Long> pairs = new HashMap<>();
    private Long insertedRequestId;

    private FakeFriendshipRepository() {
      super(new JdbcTemplate());
    }

    @Override
    public boolean insert(long userA, long userB, Long requestId) {
      insertedRequestId = requestId;
      return pairs.putIfAbsent(key(userA, userB), requestId) == null;
    }

    private boolean contains(long userA, long userB) {
      return pairs.containsKey(key(userA, userB));
    }

    private String key(long userA, long userB) {
      return Math.min(userA, userB) + ":" + Math.max(userA, userB);
    }
  }
}
