package com.chat.admin.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.chat.common.dto.ResponseEnvelope;
import com.chat.common.dto.admin.AdminGroupFilter;
import com.chat.common.dto.admin.GroupInspection;
import com.chat.common.dto.common.PageResult;
import com.chat.common.dto.common.SortSpec;
import com.chat.common.dto.group.GroupInfo;
import com.chat.common.dto.group.GroupMemberInfo;
import com.chat.common.dto.group.GroupTarget;
import com.chat.common.dto.user.UserSummary;
import com.chat.common.enums.AccountStatus;
import com.chat.common.enums.ActionType;
import com.chat.common.enums.ErrorCode;
import com.chat.common.enums.GroupRole;
import com.chat.common.enums.PresenceStatus;
import com.chat.common.enums.SortDirection;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.Test;

class GroupManagementPanelTest {
  private static final OffsetDateTime UTC_SAMPLE = OffsetDateTime.parse("2026-02-20T18:30:00Z");

  private final ObjectMapper mapper = JsonMapper.builder().addModule(new JavaTimeModule()).build();

  @Test
  void loadsGroupsFormatsVietnamTimeAndFetchesSelectedGroupDetail() throws Exception {
    AtomicInteger listCalls = new AtomicInteger();
    AtomicInteger detailCalls = new AtomicInteger();
    AtomicReference<GroupTarget> lastTarget = new AtomicReference<>();
    GroupInspection studyGroup = sampleGroup(503, "Sample Study Group", twoMembers());

    GroupManagementPanel panel =
        new GroupManagementPanel(
            (action, payload) -> {
              if (action == ActionType.ADMIN_LIST_GROUPS) {
                listCalls.incrementAndGet();
                return ok(
                    "list",
                    new PageResult<>(List.of(studyGroup), 0, GroupManagementPanel.PAGE_SIZE, 1, 1));
              }
              if (action == ActionType.ADMIN_GET_GROUP) {
                detailCalls.incrementAndGet();
                lastTarget.set((GroupTarget) payload);
                return ok("detail", studyGroup);
              }
              throw new AssertionError("Unexpected action: " + action);
            });

    panel.refreshGroups();
    flushEdt();

    assertEquals(1, listCalls.get());
    assertEquals(1, detailCalls.get());
    assertEquals(new GroupTarget(503), lastTarget.get());
    assertEquals(1, panel.getGroupTable().getRowCount());
    assertEquals("#503", panel.getGroupTable().getValueAt(0, 0));
    assertEquals("Sample Study Group", panel.getGroupTable().getValueAt(0, 1));
    assertEquals("2026-02-21 01:30", panel.getGroupTable().getValueAt(0, 2));
    assertEquals("2 members", panel.getGroupTable().getValueAt(0, 3));
    assertEquals("1 admin", panel.getGroupTable().getValueAt(0, 4));
    assertEquals("Page 1 / 1", panel.getPageLabel().getText());
    assertEquals(2, panel.getMemberTable().getRowCount());
    assertEquals("@alice", panel.getMemberTable().getValueAt(0, 0));
    assertEquals("Group Admin", panel.getMemberTable().getValueAt(0, 2));
    assertEquals("2026-02-21 01:30", panel.getMemberTable().getValueAt(0, 3));
    assertEquals("@bob", panel.getMemberTable().getValueAt(1, 0));
    assertEquals("Member", panel.getMemberTable().getValueAt(1, 2));
  }

  @Test
  void dispatchesNameQueryAndSortSpecsOnFilterChange() throws Exception {
    AtomicReference<AdminGroupFilter> lastFilter = new AtomicReference<>();
    GroupManagementPanel panel =
        new GroupManagementPanel(
            (action, payload) -> {
              if (action == ActionType.ADMIN_LIST_GROUPS) {
                lastFilter.set((AdminGroupFilter) payload);
                return ok(
                    "list", new PageResult<>(List.of(), 0, GroupManagementPanel.PAGE_SIZE, 0, 0));
              }
              throw new AssertionError("Unexpected action: " + action);
            });

    SwingUtilities.invokeAndWait(
        () -> {
          panel.getSearchGroupField().setText("  study  ");
          panel.getSortCombo().setSelectedIndex(2); // Group Name (A-Z)
          panel.refreshGroups();
        });
    flushEdt();

    assertEquals("study", lastFilter.get().query());
    assertEquals(new SortSpec("name", SortDirection.ASC), lastFilter.get().sort());
    assertEquals(0, lastFilter.get().page().page());
    assertEquals(GroupManagementPanel.PAGE_SIZE, lastFilter.get().page().size());

    SwingUtilities.invokeAndWait(() -> panel.getSortCombo().setSelectedIndex(3)); // Group Name Z-A
    flushEdt();
    assertEquals(new SortSpec("name", SortDirection.DESC), lastFilter.get().sort());

    SwingUtilities.invokeAndWait(
        () -> panel.getSortCombo().setSelectedIndex(1)); // Created Date Oldest
    flushEdt();
    assertEquals(new SortSpec("createdAt", SortDirection.ASC), lastFilter.get().sort());
  }

  @Test
  void paginatesBetweenPages() throws Exception {
    List<Integer> requestedPages = Collections.synchronizedList(new ArrayList<>());
    GroupInspection page0Group = sampleGroup(503, "Page Zero Group", twoMembers());
    GroupInspection page1Group = sampleGroup(504, "Page One Group", twoMembers());

    GroupManagementPanel panel =
        new GroupManagementPanel(
            (action, payload) -> {
              if (action == ActionType.ADMIN_LIST_GROUPS) {
                AdminGroupFilter filter = (AdminGroupFilter) payload;
                requestedPages.add(filter.page().page());
                GroupInspection row = filter.page().page() == 0 ? page0Group : page1Group;
                return ok(
                    "list",
                    new PageResult<>(
                        List.of(row), filter.page().page(), GroupManagementPanel.PAGE_SIZE, 25, 2));
              }
              GroupTarget target = (GroupTarget) payload;
              return ok("detail", target.groupId() == 503 ? page0Group : page1Group);
            });

    panel.refreshGroups();
    flushEdt();

    assertEquals("Page 1 / 2", panel.getPageLabel().getText());
    assertFalse(panel.getPrevPageButton().isEnabled());
    assertTrue(panel.getNextPageButton().isEnabled());
    assertEquals("#503", panel.getGroupTable().getValueAt(0, 0));

    SwingUtilities.invokeAndWait(() -> panel.getNextPageButton().doClick());
    flushEdt();

    assertEquals("Page 2 / 2", panel.getPageLabel().getText());
    assertTrue(panel.getPrevPageButton().isEnabled());
    assertFalse(panel.getNextPageButton().isEnabled());
    assertEquals("#504", panel.getGroupTable().getValueAt(0, 0));

    SwingUtilities.invokeAndWait(() -> panel.getPrevPageButton().doClick());
    flushEdt();

    assertEquals(List.of(0, 1, 0), requestedPages);
  }

  @Test
  void filtersGroupAdminsOnlyAndSearchesMembers() throws Exception {
    List<GroupMemberInfo> roster =
        List.of(
            member(10, "alice", "Alice Nguyen", GroupRole.ADMIN),
            member(11, "bob", "Bob Tran", GroupRole.MEMBER),
            member(12, "charlie", "Charlie Le", GroupRole.MEMBER));
    GroupInspection group = sampleGroup(503, "Engineering Team", roster);

    GroupManagementPanel panel =
        new GroupManagementPanel(
            (action, payload) -> {
              if (action == ActionType.ADMIN_LIST_GROUPS) {
                return ok(
                    "list",
                    new PageResult<>(List.of(group), 0, GroupManagementPanel.PAGE_SIZE, 1, 1));
              }
              return ok("detail", group);
            });

    panel.refreshGroups();
    flushEdt();

    assertEquals(3, panel.getMemberTable().getRowCount());

    SwingUtilities.invokeAndWait(
        () -> panel.getRoleFilterCombo().setSelectedIndex(1)); // Group Admins Only
    assertEquals(1, panel.getMemberTable().getRowCount());
    assertEquals("@alice", panel.getMemberTable().getValueAt(0, 0));
    assertEquals("Group Admin", panel.getMemberTable().getValueAt(0, 2));

    SwingUtilities.invokeAndWait(
        () -> {
          panel.getRoleFilterCombo().setSelectedIndex(0);
          panel.getMemberSearchField().setText("charlie");
        });
    assertEquals(1, panel.getMemberTable().getRowCount());
    assertEquals("@charlie", panel.getMemberTable().getValueAt(0, 0));
    assertEquals("Member", panel.getMemberTable().getValueAt(0, 2));
  }

  @Test
  void selectingAnotherGroupFetchesFreshDetailAndPreservesSelectionOnRefresh() throws Exception {
    List<Long> detailIds = Collections.synchronizedList(new ArrayList<>());
    GroupInspection first = sampleGroup(503, "Study Group", twoMembers());
    GroupInspection second =
        sampleGroup(
            504,
            "Admin Review Group",
            List.of(member(1, "admin", "System Admin", GroupRole.ADMIN)));

    GroupManagementPanel panel =
        new GroupManagementPanel(
            (action, payload) -> {
              if (action == ActionType.ADMIN_LIST_GROUPS) {
                return ok(
                    "list",
                    new PageResult<>(
                        List.of(first, second), 0, GroupManagementPanel.PAGE_SIZE, 2, 1));
              }
              GroupTarget target = (GroupTarget) payload;
              detailIds.add(target.groupId());
              return ok("detail", target.groupId() == 503 ? first : second);
            });

    panel.refreshGroups();
    flushEdt();

    SwingUtilities.invokeAndWait(() -> panel.getGroupTable().setRowSelectionInterval(1, 1));
    flushEdt();

    assertEquals(1, panel.getGroupTable().getSelectedRow());
    assertTrue(panel.getInspectorTitleLabel().getText().contains("#504"));
    assertEquals(1, panel.getMemberTable().getRowCount());
    assertEquals("@admin", panel.getMemberTable().getValueAt(0, 0));

    panel.refreshGroups();
    flushEdt();

    assertEquals(1, panel.getGroupTable().getSelectedRow());
    assertEquals(List.of(503L, 504L, 504L), detailIds);
  }

  @Test
  void displaysServerRejectionCleanly() throws Exception {
    GroupManagementPanel panel =
        new GroupManagementPanel(
            (action, payload) ->
                CompletableFuture.completedFuture(
                    new ResponseEnvelope(
                        "err", false, null, ErrorCode.UNAUTHORIZED, "Admin privileges required")));

    panel.refreshGroups();
    flushEdt();

    assertEquals(0, panel.getGroupTable().getRowCount());
    assertEquals(0, panel.getMemberTable().getRowCount());
    assertEquals("Page 0 / 0", panel.getPageLabel().getText());
    assertEquals("Admin privileges required", panel.getStatusLabel().getText());
    assertTrue(panel.getInspectorTitleLabel().getText().contains("No Group Selected"));
  }

  private CompletableFuture<ResponseEnvelope> ok(String requestId, Object data) {
    return CompletableFuture.completedFuture(
        new ResponseEnvelope(requestId, true, mapper.valueToTree(data), null, null));
  }

  private static void flushEdt() throws Exception {
    for (int i = 0; i < 4; i++) {
      SwingUtilities.invokeAndWait(() -> {});
    }
  }

  private static List<GroupMemberInfo> twoMembers() {
    return List.of(
        member(10, "alice", "Alice Nguyen", GroupRole.ADMIN),
        member(11, "bob", "Bob Tran", GroupRole.MEMBER));
  }

  private static GroupMemberInfo member(
      long userId, String username, String fullName, GroupRole role) {
    UserSummary summary =
        new UserSummary(userId, username, fullName, AccountStatus.ACTIVE, PresenceStatus.ONLINE);
    return new GroupMemberInfo(summary, role, UTC_SAMPLE);
  }

  private static GroupInspection sampleGroup(
      long groupId, String name, List<GroupMemberInfo> members) {
    GroupInfo info =
        new GroupInfo(
            groupId, name, members.get(0).user().userId(), false, members, UTC_SAMPLE, UTC_SAMPLE);
    return new GroupInspection(info, members.size());
  }
}
