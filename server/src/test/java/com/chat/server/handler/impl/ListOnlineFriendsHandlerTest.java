package com.chat.server.handler.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.chat.common.dto.RequestEnvelope;
import com.chat.common.dto.ResponseEnvelope;
import com.chat.common.dto.common.PageRequest;
import com.chat.common.dto.common.PageResult;
import com.chat.common.dto.social.FriendInfo;
import com.chat.common.dto.social.FriendListRequest;
import com.chat.common.enums.AccountStatus;
import com.chat.common.enums.ActionType;
import com.chat.common.enums.Gender;
import com.chat.common.enums.PresenceStatus;
import com.chat.common.enums.UserRole;
import com.chat.server.config.ProtocolConfig;
import com.chat.server.model.User;
import com.chat.server.model.UserBrief;
import com.chat.server.repository.FriendshipRepository;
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
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

class ListOnlineFriendsHandlerTest {
  private static final long OWNER_ID = 1L;
  private static final OffsetDateTime CREATED_AT = OffsetDateTime.parse("2026-01-02T03:04:05Z");

  private final ObjectMapper mapper = new ProtocolConfig().objectMapper();
  private final FakeFriendshipRepository friendships =
      new FakeFriendshipRepository(List.of(2L, 3L, 4L));
  private final FakeUserRepository users = new FakeUserRepository();
  private final OnlineSessionRegistry sessions = new OnlineSessionRegistry(mapper);

  @Test
  void returnsOnlyOnlineFriendsAndAppliesNameQueryAndPagination() throws Exception {
    users.add(user(OWNER_ID, "owner", "Current User"));
    users.add(brief(2L, "alice", "Alice Nguyen"));
    users.add(brief(3L, "carol", "Carol Le"));
    users.add(brief(4L, "dave", "Dave Tran"));
    bindOnlineUser(2L, "alice");
    bindOnlineUser(3L, "carol");
    ListOnlineFriendsHandler handler =
        new ListOnlineFriendsHandler(mapper, friendships, users, sessions);

    ResponseEnvelope response =
        handler.handle(
            request(
                new FriendListRequest("a", new PageRequest(0, 1))),
            authenticated(OWNER_ID, "owner"));

    assertTrue(response.success());
    JavaType pageType =
        mapper.getTypeFactory().constructParametricType(PageResult.class, FriendInfo.class);
    PageResult<FriendInfo> page = mapper.treeToValue(response.data(), pageType);
    assertEquals(2, page.totalItems());
    assertEquals(2, page.totalPages());
    assertEquals("alice", page.items().get(0).user().username());
    assertEquals(PresenceStatus.ONLINE, page.items().get(0).user().presence());

    ResponseEnvelope secondPage =
        handler.handle(
            request(new FriendListRequest("a", new PageRequest(1, 1))),
            authenticated(OWNER_ID, "owner"));
    PageResult<FriendInfo> next = mapper.treeToValue(secondPage.data(), pageType);
    assertEquals(1, next.page());
    assertEquals("carol", next.items().get(0).user().username());
  }

  private void bindOnlineUser(long userId, String username) {
    SessionContext session = authenticated(userId, username);
    ClientConnection connection =
        new ClientConnection(new Socket(), new BufferedWriter(new StringWriter()), session);
    sessions.registerConnection(connection);
    sessions.bindSession(session);
  }

  private User user(long id, String username, String fullName) {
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

  private UserBrief brief(long id, String username, String fullName) {
    return new UserBrief(id, username, fullName, AccountStatus.ACTIVE, CREATED_AT);
  }

  private SessionContext authenticated(long userId, String username) {
    SessionContext session = new SessionContext(username);
    session.authenticate(userId, username, UserRole.USER);
    return session;
  }

  private RequestEnvelope request(FriendListRequest payload) {
    return new RequestEnvelope(
        "online-friends-request", ActionType.LIST_ONLINE_FRIENDS, mapper.valueToTree(payload));
  }

  private static final class FakeFriendshipRepository extends FriendshipRepository {
    private final List<Long> friendIds;

    private FakeFriendshipRepository(List<Long> friendIds) {
      super(new JdbcTemplate());
      this.friendIds = friendIds;
    }

    @Override
    public List<Long> findFriendIds(long userId) {
      return friendIds;
    }
  }

  private final class FakeUserRepository extends UserRepository {
    private final Map<Long, User> accounts = new java.util.HashMap<>();
    private final Map<Long, UserBrief> briefs = new java.util.HashMap<>();

    private FakeUserRepository() {
      super(new JdbcTemplate());
    }

    private void add(User user) {
      accounts.put(user.userId(), user);
      briefs.put(user.userId(), brief(user.userId(), user.username(), user.fullName()));
    }

    private void add(UserBrief brief) {
      briefs.put(brief.userId(), brief);
    }

    @Override
    public Optional<User> findById(long userId) {
      return Optional.ofNullable(accounts.get(userId));
    }

    @Override
    public List<UserBrief> findBriefsByIds(List<Long> userIds) {
      return userIds.stream().map(briefs::get).filter(java.util.Objects::nonNull).toList();
    }
  }
}
