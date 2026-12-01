package com.chat.server.repository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.chat.common.dto.RequestEnvelope;
import com.chat.common.dto.ResponseEnvelope;
import com.chat.common.dto.admin.AdminGroupFilter;
import com.chat.common.dto.admin.GroupInspection;
import com.chat.common.dto.common.PageResult;
import com.chat.common.dto.common.SortSpec;
import com.chat.common.dto.group.GroupTarget;
import com.chat.common.enums.ActionType;
import com.chat.common.enums.ErrorCode;
import com.chat.common.enums.GroupRole;
import com.chat.common.enums.SortDirection;
import com.chat.common.enums.UserRole;
import com.chat.server.config.ProtocolConfig;
import com.chat.server.handler.ActionDispatcher;
import com.chat.server.handler.ActionHandler;
import com.chat.server.handler.impl.AdminGetGroupHandler;
import com.chat.server.handler.impl.AdminListGroupsHandler;
import com.chat.server.session.OnlineSessionRegistry;
import com.chat.server.session.SessionContext;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;

@Import({
  ProtocolConfig.class,
  OnlineSessionRegistry.class,
  AdminListGroupsHandler.class,
  AdminGetGroupHandler.class
})
class AdminGroupHandlersIntegrationTest extends RepositoryTestSupport {
  @Autowired ObjectMapper mapper;
  @Autowired ConversationRepository conversations;
  @Autowired ConversationMemberRepository members;
  @Autowired AdminListGroupsHandler listGroups;
  @Autowired AdminGetGroupHandler getGroup;

  @Test
  void listsFiltersByNameSortsByNameAndCreatedAtAndRejectsInvalidSort() {
    inRollback(
        () -> {
          long adminId = newUser("a3Admin", UserRole.ADMIN);
          long ownerId = newUser("a3Owner");
          long peerId = newUser("a3Peer");

          conversations.createDirect(ownerId, peerId);
          long olderGroupId = conversations.createGroup("A3 Zeta Room", ownerId, false);
          long newerGroupId = conversations.createGroup("A3 Alpha Room", ownerId, true);
          members.addOrReactivate(olderGroupId, ownerId, GroupRole.ADMIN);
          members.addOrReactivate(newerGroupId, ownerId, GroupRole.ADMIN);
          members.addOrReactivate(newerGroupId, peerId, GroupRole.MEMBER);
          shiftTime("conversations", "created_at", "conversation_id", olderGroupId, -30);

          PageResult<GroupInspection> byNewest =
              decodePage(
                  call(
                      listGroups,
                      ActionType.ADMIN_LIST_GROUPS,
                      new AdminGroupFilter(
                          "a3 ", new SortSpec("createdAt", SortDirection.DESC), FIRST_PAGE),
                      adminSession(adminId)));
          assertEquals(
              List.of(newerGroupId, olderGroupId),
              byNewest.items().stream().map(item -> item.group().groupId()).toList());
          assertEquals(2, byNewest.items().get(0).memberCount());
          assertEquals(1, byNewest.items().get(1).memberCount());

          PageResult<GroupInspection> byNameAsc =
              decodePage(
                  call(
                      listGroups,
                      ActionType.ADMIN_LIST_GROUPS,
                      new AdminGroupFilter(
                          "A3", new SortSpec("name", SortDirection.ASC), FIRST_PAGE),
                      adminSession(adminId)));
          assertEquals(
              List.of(newerGroupId, olderGroupId),
              byNameAsc.items().stream().map(item -> item.group().groupId()).toList());

          PageResult<GroupInspection> byNameFilter =
              decodePage(
                  call(
                      listGroups,
                      ActionType.ADMIN_LIST_GROUPS,
                      new AdminGroupFilter(
                          "zeta", new SortSpec("name", SortDirection.ASC), FIRST_PAGE),
                      adminSession(adminId)));
          assertEquals(
              List.of(olderGroupId),
              byNameFilter.items().stream().map(item -> item.group().groupId()).toList());

          ActionDispatcher dispatcher = new ActionDispatcher(mapper, List.of(listGroups, getGroup));
          ResponseEnvelope invalidSort =
              dispatcher.dispatch(
                  new RequestEnvelope(
                      "a3-bad-sort",
                      ActionType.ADMIN_LIST_GROUPS,
                      mapper.valueToTree(
                          new AdminGroupFilter(
                              null, new SortSpec("memberCount", SortDirection.DESC), FIRST_PAGE))),
                  adminSession(adminId));
          assertFalse(invalidSort.success());
          assertEquals(ErrorCode.VALIDATION_FAILED, invalidSort.errorCode());
        });
  }

  @Test
  void getsGroupWithAdminsFirstExcludesLeftMembersAndRejectsDirectConversation() {
    inRollback(
        () -> {
          long adminId = newUser("a3InspectAdmin", UserRole.ADMIN);
          long groupAdminId = newUser("a3GroupAdmin");
          long regularMemberId = newUser("a3RegularMember");
          long leftMemberId = newUser("a3LeftMember");

          long directId = conversations.createDirect(groupAdminId, regularMemberId);
          long groupId = conversations.createGroup("A3 Roster Check", groupAdminId, false);
          members.addOrReactivate(groupId, groupAdminId, GroupRole.ADMIN);
          members.addOrReactivate(groupId, regularMemberId, GroupRole.MEMBER);
          members.addOrReactivate(groupId, leftMemberId, GroupRole.MEMBER);
          members.markLeft(groupId, leftMemberId);

          GroupInspection inspection =
              decode(
                  call(
                      getGroup,
                      ActionType.ADMIN_GET_GROUP,
                      new GroupTarget(groupId),
                      adminSession(adminId)),
                  GroupInspection.class);
          assertEquals(groupId, inspection.group().groupId());
          assertEquals(2, inspection.memberCount());
          assertEquals(
              List.of(groupAdminId, regularMemberId),
              inspection.group().members().stream().map(m -> m.user().userId()).toList());
          assertEquals(GroupRole.ADMIN, inspection.group().members().get(0).role());
          assertEquals(GroupRole.MEMBER, inspection.group().members().get(1).role());

          ResponseEnvelope directResp =
              call(
                  getGroup,
                  ActionType.ADMIN_GET_GROUP,
                  new GroupTarget(directId),
                  adminSession(adminId));
          assertFalse(directResp.success());
          assertEquals(ErrorCode.NOT_FOUND, directResp.errorCode());
        });
  }

  private ResponseEnvelope call(
      ActionHandler handler, ActionType action, Object payload, SessionContext session) {
    try {
      return handler.handle(
          new RequestEnvelope("a3-it", action, mapper.valueToTree(payload)), session);
    } catch (Exception exception) {
      throw new IllegalStateException(exception);
    }
  }

  private <T> T decode(ResponseEnvelope response, Class<T> type) {
    assertTrue(response.success(), () -> String.valueOf(response.message()));
    try {
      return mapper.treeToValue(response.data(), type);
    } catch (Exception exception) {
      throw new IllegalStateException(exception);
    }
  }

  private PageResult<GroupInspection> decodePage(ResponseEnvelope response) {
    assertTrue(response.success(), () -> String.valueOf(response.message()));
    try {
      return mapper.treeToValue(
          response.data(),
          mapper.getTypeFactory().constructParametricType(PageResult.class, GroupInspection.class));
    } catch (Exception exception) {
      throw new IllegalStateException(exception);
    }
  }

  private SessionContext adminSession(long userId) {
    SessionContext session = new SessionContext("a3-admin-" + userId);
    session.authenticate(userId, "admin" + userId, UserRole.ADMIN);
    return session;
  }
}
