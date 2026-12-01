# Feature Specification: [A3] Danh sách các nhóm chat (Group Chat Oversight)

**Feature Branch**: `feature/admin-client-v2-a3`

**Created**: 2026-12-01

**Status**: In Progress

**Input**: GitHub Issue #9 `[A3] Danh sách các nhóm chat`:
- Requirement 1.2.3:
  - a. Sắp xếp theo tên (`name`) hoặc thời gian tạo (`createdAt`).
  - b. Lọc theo tên nhóm.
  - c. Xem danh sách thành viên của một nhóm.
  - d. Xem danh sách admin của một nhóm.
- Actions / DTOs:
  - `ADMIN_LIST_GROUPS` / `AdminGroupFilter` -> `PageResult<GroupInspection>`
  - `ADMIN_GET_GROUP` / `GroupTarget` -> `GroupInspection` (member roles in `GroupMemberInfo.role`: `ADMIN` / `MEMBER`)

## User Scenarios & Testing *(mandatory)*

### User Story 1 - List, Filter, and Sort Group Chats (Priority: P1) 🎯 MVP

As a system administrator, I need to view all group chats from PostgreSQL with pagination, filter by group name, and sort by group name or creation timestamp so that I can monitor registered groups across the platform.

**Why this priority**: Core deliverable of Requirement 1.2.3 (a, b).

**Independent Test**: Open `GroupManagementPanel`, adjust the group name filter, sort selector (`createdAt` / `name`, `ASC` / `DESC`), and pagination controls. The client dispatches `ADMIN_LIST_GROUPS` with `AdminGroupFilter` and renders live `PageResult<GroupInspection>` rows showing group ID, group name, creation timestamp in Vietnam time (`Asia/Ho_Chi_Minh`), active member count, and group admin count.

**Acceptance Scenarios**:
1. **Given** an authenticated admin session, **When** `GroupManagementPanel` activates, **Then** `ADMIN_LIST_GROUPS` returns paginated `PageResult<GroupInspection>` (`pageSize = 20`) containing only `GROUP` conversations (never `DIRECT` conversations).
2. **Given** a group name query, **When** submitted, **Then** only groups whose name contains the trimmed query (case-insensitive) are returned; blank/whitespace queries return all groups.
3. **Given** a sort spec on `name` or `createdAt` (`ASC`/`DESC`), **Then** results are ordered accordingly; any other sort field is rejected with `ErrorCode.VALIDATION_FAILED`.
4. **Given** multiple pages of groups, **When** clicking `Next >` or `< Prev`, **Then** the requested page is loaded and pagination controls update accurately.

---

### User Story 2 - Inspect Group Members and Group Admins (Priority: P1) 🎯 MVP

As a system administrator, I need to select any group chat to view its full list of active members and filter to see its Group Admins specifically so that I can audit group rosters and privileges.

**Why this priority**: Core deliverable of Requirement 1.2.3 (c, d) and acceptance criteria of Issue #9.

**Independent Test**: Select a group row in the left table. The client dispatches `ADMIN_GET_GROUP` with `GroupTarget(groupId)`. The right-side Roster Inspector displays the group's metadata (ID, name, creation time, total active members, total group admins) and renders active members with admins ordered first, supporting both **View: All Group Members** and **View: Group Admins Only** plus member name/username search.

**Acceptance Scenarios**:
1. **Given** an existing group ID, **When** the admin selects the group, **Then** `ADMIN_GET_GROUP` returns `GroupInspection` with all active members (`left_at IS NULL`), Group Admins listed before regular members, and `memberCount == group.members().size()`.
2. **Given** a loaded group roster, **When** the admin switches the role filter to **View: Group Admins Only**, **Then** only members with `GroupRole.ADMIN` are shown.
3. **Given** a member who previously left the group (`left_at IS NOT NULL`), **Then** that member does not appear in the active roster or member count.
4. **Given** a non-existent `groupId` or a `DIRECT` conversation ID, **When** `ADMIN_GET_GROUP` is called, **Then** the server returns `ErrorCode.NOT_FOUND`.

---

### Edge Cases

- **Blank Name Query**: `ConversationRepository.findGroupsForAdmin` applies `LIKE` whenever `nameQuery != null`. `AdminListGroupsHandler` MUST normalize blank/whitespace queries to `null` and strip non-blank queries.
- **Direct Conversation ID**: `ADMIN_GET_GROUP` MUST reject `ConversationType.DIRECT` conversations with `ErrorCode.NOT_FOUND`.
- **Invalid Sort Field**: `ADMIN_LIST_GROUPS` accepts only `name` and `createdAt`. Any other field MUST throw `InvalidSortFieldException`, translated by `ActionDispatcher` to `ErrorCode.VALIDATION_FAILED`.
- **Authorization & Account State**: Unauthenticated sessions return `UNAUTHENTICATED`, non-admin sessions return `UNAUTHORIZED`, and locked/deleted admin accounts return `ACCOUNT_LOCKED` / `ACCOUNT_DELETED`.
- **GroupInspection Invariant**: `GroupInspection` requires `memberCount == group.members().size()`. Both handlers MUST populate active members consistently so the DTO invariant always holds.
- **No Mock Fallback & English UI**: `GroupManagementPanel` MUST NOT read `AdminMockDataStore` or `GroupManagementController`, and all UI labels/buttons/messages MUST remain in English with Vietnam timezone (`Asia/Ho_Chi_Minh`) timestamps.
