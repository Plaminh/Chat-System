package com.chat.server.handler.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.chat.common.dto.RequestEnvelope;
import com.chat.common.dto.ResponseEnvelope;
import com.chat.common.dto.admin.AdminGroupFilter;
import com.chat.common.dto.admin.GroupInspection;
import com.chat.common.dto.common.PageRequest;
import com.chat.common.dto.common.PageResult;
import com.chat.common.dto.common.SortSpec;
import com.chat.common.dto.group.GroupTarget;
import com.chat.common.enums.AccountStatus;
import com.chat.common.enums.ActionType;
import com.chat.common.enums.ConversationType;
import com.chat.common.enums.ErrorCode;
import com.chat.common.enums.Gender;
import com.chat.common.enums.GroupRole;
import com.chat.common.enums.SortDirection;
import com.chat.common.enums.UserRole;
import com.chat.server.config.ProtocolConfig;
import com.chat.server.exception.InvalidSortFieldException;
import com.chat.server.handler.ActionDispatcher;
import com.chat.server.model.Conversation;
import com.chat.server.model.GroupOverview;
import com.chat.server.model.MemberView;
import com.chat.server.model.User;
import com.chat.server.model.UserBrief;
import com.chat.server.repository.ConversationMemberRepository;
import com.chat.server.repository.ConversationRepository;
import com.chat.server.repository.UserRepository;
import com.chat.server.session.OnlineSessionRegistry;
import com.chat.server.session.SessionContext;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

class AdminGroupHandlersTest {
  private static final OffsetDateTime CREATED_AT = OffsetDateTime.parse("2026-03-01T02:00:00Z");

  private final ObjectMapper mapper = new ProtocolConfig().objectMapper();
  private FakeUserRepository users;
  private FakeConversationRepository conversations;
  private FakeConversationMemberRepository members;
  private AdminListGroupsHandler listHandler;
  private AdminGetGroupHandler getHandler;

  @BeforeEach
  void setUp() {
    users = new FakeUserRepository();
    users.put(user(1, "admin", UserRole.ADMIN, AccountStatus.ACTIVE));
    users.put(user(2, "locked_admin", UserRole.ADMIN, AccountStatus.LOCKED));
    users.put(user(3, "deleted_admin", UserRole.ADMIN, AccountStatus.DELETED));
    users.put(user(10, "alice", UserRole.USER, AccountStatus.ACTIVE));

    conversations = new FakeConversationRepository();
    conversations.put(
        new Conversation(
            503, ConversationType.GROUP, "Study Group", 10L, true, CREATED_AT, CREATED_AT));
    conversations.put(
        new Conversation(501, ConversationType.DIRECT, null, null, false, CREATED_AT, CREATED_AT));

    members = new FakeConversationMemberRepository();
    members.put(
        503L,
        List.of(
            new MemberView(
                new UserBrief(10, "alice", "Alice Nguyen", AccountStatus.ACTIVE, CREATED_AT),
                GroupRole.ADMIN,
                CREATED_AT),
            new MemberView(
                new UserBrief(11, "bob", "Bob Tran", AccountStatus.ACTIVE, CREATED_AT),
                GroupRole.MEMBER,
                CREATED_AT)));

    OnlineSessionRegistry sessions = new OnlineSessionRegistry(mapper);
    listHandler = new AdminListGroupsHandler(mapper, conversations, members, users, sessions);
    getHandler = new AdminGetGroupHandler(mapper, conversations, members, users, sessions);
  }

  @Test
  void actionsMatchContract() {
    assertEquals(ActionType.ADMIN_LIST_GROUPS, listHandler.action());
    assertEquals(ActionType.ADMIN_GET_GROUP, getHandler.action());
  }

  @Test
  void listsGroupsNormalizesQueryAndPopulatesActiveMembers() throws Exception {
    conversations.adminPage =
        new PageResult<>(
            List.of(new GroupOverview(503, "Study Group", 10L, true, CREATED_AT, CREATED_AT, 2)),
            0,
            20,
            1,
            1);

    AdminGroupFilter blankFilter =
        new AdminGroupFilter(
            "   ", new SortSpec("createdAt", SortDirection.DESC), new PageRequest(0, 20));
    ResponseEnvelope blankResp =
        listHandler.handle(
            request(ActionType.ADMIN_LIST_GROUPS, blankFilter), authenticated(1, UserRole.ADMIN));
    assertTrue(blankResp.success());
    assertNull(conversations.lastQuery);

    AdminGroupFilter trimmedFilter =
        new AdminGroupFilter(
            "  Study  ", new SortSpec("name", SortDirection.ASC), new PageRequest(0, 20));
    ResponseEnvelope response =
        listHandler.handle(
            request(ActionType.ADMIN_LIST_GROUPS, trimmedFilter), authenticated(1, UserRole.ADMIN));
    assertTrue(response.success());
    assertEquals("Study", conversations.lastQuery);
    assertEquals(new SortSpec("name", SortDirection.ASC), conversations.lastSort);

    GroupInspection item =
        mapper.treeToValue(response.data().get("items").get(0), GroupInspection.class);
    assertEquals(503, item.group().groupId());
    assertEquals("Study Group", item.group().name());
    assertEquals(2, item.memberCount());
    assertEquals(2, item.group().members().size());
    assertEquals(GroupRole.ADMIN, item.group().members().get(0).role());
    assertEquals(GroupRole.MEMBER, item.group().members().get(1).role());
  }

  @Test
  void rejectsInvalidSortFieldWithValidationFailedThroughDispatcher() {
    AdminGroupFilter invalidFilter =
        new AdminGroupFilter(
            null, new SortSpec("memberCount", SortDirection.DESC), new PageRequest(0, 20));
    RequestEnvelope req = request(ActionType.ADMIN_LIST_GROUPS, invalidFilter);
    SessionContext admin = authenticated(1, UserRole.ADMIN);

    assertThrows(InvalidSortFieldException.class, () -> listHandler.handle(req, admin));
    assertEquals(0, conversations.listCalls);

    ActionDispatcher dispatcher = new ActionDispatcher(mapper, List.of(listHandler, getHandler));
    ResponseEnvelope response = dispatcher.dispatch(req, admin);
    assertFalse(response.success());
    assertEquals(ErrorCode.VALIDATION_FAILED, response.errorCode());
  }

  @Test
  void getsGroupInspectionWithAdminsAndMembers() throws Exception {
    ResponseEnvelope response =
        getHandler.handle(
            request(ActionType.ADMIN_GET_GROUP, new GroupTarget(503)),
            authenticated(1, UserRole.ADMIN));

    assertTrue(response.success());
    GroupInspection inspection = mapper.treeToValue(response.data(), GroupInspection.class);
    assertEquals(503, inspection.group().groupId());
    assertEquals("Study Group", inspection.group().name());
    assertEquals(2, inspection.memberCount());
    assertEquals(GroupRole.ADMIN, inspection.group().members().get(0).role());
    assertEquals("alice", inspection.group().members().get(0).user().username());
    assertEquals(GroupRole.MEMBER, inspection.group().members().get(1).role());
    assertEquals("bob", inspection.group().members().get(1).user().username());
  }

  @Test
  void returnsNotFoundForMissingOrDirectConversation() throws Exception {
    ResponseEnvelope missing =
        getHandler.handle(
            request(ActionType.ADMIN_GET_GROUP, new GroupTarget(999)),
            authenticated(1, UserRole.ADMIN));
    assertFalse(missing.success());
    assertEquals(ErrorCode.NOT_FOUND, missing.errorCode());

    ResponseEnvelope direct =
        getHandler.handle(
            request(ActionType.ADMIN_GET_GROUP, new GroupTarget(501)),
            authenticated(1, UserRole.ADMIN));
    assertFalse(direct.success());
    assertEquals(ErrorCode.NOT_FOUND, direct.errorCode());
  }

  @Test
  void enforcesAuthenticationRoleAndActiveAccountOnBothHandlers() throws Exception {
    RequestEnvelope listReq =
        request(
            ActionType.ADMIN_LIST_GROUPS,
            new AdminGroupFilter(
                null, new SortSpec("createdAt", SortDirection.DESC), new PageRequest(0, 20)));
    RequestEnvelope getReq = request(ActionType.ADMIN_GET_GROUP, new GroupTarget(503));

    assertEquals(
        ErrorCode.UNAUTHENTICATED,
        listHandler.handle(listReq, new SessionContext("anon")).errorCode());
    assertEquals(
        ErrorCode.UNAUTHORIZED,
        listHandler.handle(listReq, authenticated(10, UserRole.USER)).errorCode());
    assertEquals(
        ErrorCode.ACCOUNT_LOCKED,
        listHandler.handle(listReq, authenticated(2, UserRole.ADMIN)).errorCode());
    assertEquals(
        ErrorCode.ACCOUNT_DELETED,
        listHandler.handle(listReq, authenticated(3, UserRole.ADMIN)).errorCode());

    assertEquals(
        ErrorCode.UNAUTHENTICATED,
        getHandler.handle(getReq, new SessionContext("anon")).errorCode());
    assertEquals(
        ErrorCode.UNAUTHORIZED,
        getHandler.handle(getReq, authenticated(10, UserRole.USER)).errorCode());
    assertEquals(
        ErrorCode.ACCOUNT_LOCKED,
        getHandler.handle(getReq, authenticated(2, UserRole.ADMIN)).errorCode());
    assertEquals(
        ErrorCode.ACCOUNT_DELETED,
        getHandler.handle(getReq, authenticated(3, UserRole.ADMIN)).errorCode());
  }

  private RequestEnvelope request(ActionType action, Object payload) {
    return new RequestEnvelope("a3-test", action, mapper.valueToTree(payload));
  }

  private SessionContext authenticated(long userId, UserRole role) {
    SessionContext session = new SessionContext("conn-" + userId);
    session.authenticate(userId, "user" + userId, role);
    return session;
  }

  private User user(long id, String username, UserRole role, AccountStatus status) {
    return new User(
        id,
        username,
        "unused-hash",
        username + "@example.test",
        username,
        "Address",
        LocalDate.of(2000, 1, 1),
        Gender.OTHER,
        role,
        status,
        null,
        null,
        null,
        CREATED_AT,
        CREATED_AT);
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

  private static final class FakeConversationRepository extends ConversationRepository {
    private final Map<Long, Conversation> byId = new HashMap<>();
    private PageResult<GroupOverview> adminPage = new PageResult<>(List.of(), 0, 20, 0, 0);
    private int listCalls;
    private String lastQuery;
    private SortSpec lastSort;

    private FakeConversationRepository() {
      super(new JdbcTemplate());
    }

    private void put(Conversation conversation) {
      byId.put(conversation.conversationId(), conversation);
    }

    @Override
    public Optional<Conversation> findById(long conversationId) {
      return Optional.ofNullable(byId.get(conversationId));
    }

    @Override
    public PageResult<GroupOverview> findGroupsForAdmin(
        String nameQuery, SortSpec sort, PageRequest page) {
      listCalls++;
      lastQuery = nameQuery;
      lastSort = sort;
      return adminPage;
    }
  }

  private static final class FakeConversationMemberRepository extends ConversationMemberRepository {
    private final Map<Long, List<MemberView>> activeByConversation = new HashMap<>();

    private FakeConversationMemberRepository() {
      super(new JdbcTemplate());
    }

    private void put(long conversationId, List<MemberView> views) {
      activeByConversation.put(conversationId, views);
    }

    @Override
    public List<MemberView> findActiveMembers(long conversationId) {
      return activeByConversation.getOrDefault(conversationId, List.of());
    }
  }
}
