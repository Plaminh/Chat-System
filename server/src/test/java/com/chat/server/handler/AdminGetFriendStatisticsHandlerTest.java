package com.chat.server.handler;

import static org.junit.jupiter.api.Assertions.*;

import com.chat.common.dto.RequestEnvelope;
import com.chat.common.dto.ResponseEnvelope;
import com.chat.common.dto.common.NumericFilter;
import com.chat.common.dto.common.PageRequest;
import com.chat.common.dto.common.PageResult;
import com.chat.common.dto.common.SortSpec;
import com.chat.common.dto.statistics.FriendStatistic;
import com.chat.common.dto.statistics.FriendStatisticsRequest;
import com.chat.common.enums.AccountStatus;
import com.chat.common.enums.ActionType;
import com.chat.common.enums.ComparisonOperator;
import com.chat.common.enums.SortDirection;
import com.chat.common.enums.UserRole;
import com.chat.server.exception.InvalidSortFieldException;
import com.chat.server.handler.impl.AdminGetFriendStatisticsHandler;
import com.chat.server.model.FriendStatisticRow;
import com.chat.server.model.UserBrief;
import com.chat.server.repository.FriendshipRepository;
import com.chat.server.session.OnlineSessionRegistry;
import com.chat.server.session.SessionContext;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

class AdminGetFriendStatisticsHandlerTest {
  private final ObjectMapper mapper = AuthHandlerTestSupport.MAPPER;
  private StubFriendshipRepository friendshipRepository;
  private OnlineSessionRegistry sessionRegistry;
  private AdminGetFriendStatisticsHandler handler;

  @BeforeEach
  void setUp() {
    friendshipRepository = new StubFriendshipRepository();
    sessionRegistry = new OnlineSessionRegistry(mapper);
    handler = new AdminGetFriendStatisticsHandler(mapper, friendshipRepository, sessionRegistry);
  }

  @Test
  void actionIsAdminGetFriendStatistics() {
    assertEquals(ActionType.ADMIN_GET_FRIEND_STATISTICS, handler.action());
  }

  @Test
  void returnsFriendStatisticsSuccessfully() throws Exception {
    UserBrief user1 =
        new UserBrief(1L, "alice", "Alice Wonder", AccountStatus.ACTIVE, OffsetDateTime.now());
    UserBrief user2 =
        new UserBrief(2L, "bob", "Bob Builder", AccountStatus.ACTIVE, OffsetDateTime.now());

    friendshipRepository.rows.add(new FriendStatisticRow(user1, 5, 12));
    friendshipRepository.rows.add(new FriendStatisticRow(user2, 15, 30));

    FriendStatisticsRequest payload =
        new FriendStatisticsRequest(
            null,
            null,
            null,
            new SortSpec("name", SortDirection.ASC),
            new PageRequest(0, 10));

    RequestEnvelope request =
        new RequestEnvelope("req-fstats-1", ActionType.ADMIN_GET_FRIEND_STATISTICS, mapper.valueToTree(payload));
    SessionContext session = new SessionContext("conn-1");
    session.authenticate(99L, "admin", UserRole.ADMIN);

    ResponseEnvelope response = handler.handle(request, session);

    assertTrue(response.success());
    assertEquals("req-fstats-1", response.requestId());

    PageResult<FriendStatistic> page =
        mapper.convertValue(response.data(), new TypeReference<PageResult<FriendStatistic>>() {});
    assertEquals(2, page.items().size());
    assertEquals(5, page.items().get(0).directFriendCount());
    assertEquals(12, page.items().get(0).friendsOfFriendsCount());
    assertEquals(15, page.items().get(1).directFriendCount());
    assertEquals(30, page.items().get(1).friendsOfFriendsCount());
  }

  @Test
  void filtersByNumericComparison() throws Exception {
    UserBrief user1 =
        new UserBrief(1L, "alice", "Alice Wonder", AccountStatus.ACTIVE, OffsetDateTime.now());
    UserBrief user2 =
        new UserBrief(2L, "bob", "Bob Builder", AccountStatus.ACTIVE, OffsetDateTime.now());

    friendshipRepository.rows.add(new FriendStatisticRow(user1, 5, 12));
    friendshipRepository.rows.add(new FriendStatisticRow(user2, 15, 30));

    NumericFilter directFilter = new NumericFilter(ComparisonOperator.GT, 10);
    FriendStatisticsRequest payload =
        new FriendStatisticsRequest(
            null,
            directFilter,
            null,
            new SortSpec("name", SortDirection.ASC),
            new PageRequest(0, 10));

    RequestEnvelope request =
        new RequestEnvelope("req-fstats-2", ActionType.ADMIN_GET_FRIEND_STATISTICS, mapper.valueToTree(payload));
    SessionContext session = new SessionContext("conn-1");

    ResponseEnvelope response = handler.handle(request, session);

    assertTrue(response.success());
    PageResult<FriendStatistic> page =
        mapper.convertValue(response.data(), new TypeReference<PageResult<FriendStatistic>>() {});
    assertEquals(1, page.items().size());
    assertEquals("bob", page.items().get(0).user().username());
  }

  @Test
  void rejectsInvalidSortField() {
    FriendStatisticsRequest payload =
        new FriendStatisticsRequest(
            null,
            null,
            null,
            new SortSpec("invalidField", SortDirection.ASC),
            new PageRequest(0, 10));

    RequestEnvelope request =
        new RequestEnvelope("req-fstats-3", ActionType.ADMIN_GET_FRIEND_STATISTICS, mapper.valueToTree(payload));
    SessionContext session = new SessionContext("conn-1");

    assertThrows(InvalidSortFieldException.class, () -> handler.handle(request, session));
  }

  private static class StubFriendshipRepository extends FriendshipRepository {
    final List<FriendStatisticRow> rows = new ArrayList<>();

    StubFriendshipRepository() {
      super(new JdbcTemplate());
    }

    @Override
    public PageResult<FriendStatisticRow> findStatistics(
        String nameQuery,
        NumericFilter directFriends,
        NumericFilter friendsOfFriends,
        SortSpec sort,
        PageRequest page) {
      if (sort != null && !"name".equals(sort.field()) && !"createdAt".equals(sort.field())) {
        throw new InvalidSortFieldException(sort.field(), List.of("name", "createdAt"));
      }

      List<FriendStatisticRow> filtered =
          rows.stream()
              .filter(
                  r -> {
                    if (nameQuery != null && !nameQuery.isBlank()) {
                      String q = nameQuery.toLowerCase();
                      boolean matchUser = r.user().username().toLowerCase().contains(q);
                      boolean matchName = r.user().fullName().toLowerCase().contains(q);
                      if (!matchUser && !matchName) return false;
                    }
                    if (directFriends != null) {
                      long val = directFriends.value();
                      boolean matches =
                          switch (directFriends.operator()) {
                            case EQ -> r.directFriends() == val;
                            case GT -> r.directFriends() > val;
                            case LT -> r.directFriends() < val;
                          };
                      if (!matches) return false;
                    }
                    return true;
                  })
              .toList();

      return new PageResult<>(filtered, page.page(), page.size(), filtered.size(), 1);
    }
  }
}
