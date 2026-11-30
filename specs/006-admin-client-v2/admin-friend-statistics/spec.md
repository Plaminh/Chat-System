# Feature Specification: [A7] Thống kê số lượng bạn bè (Friend Network Statistics)

**Feature Branch**: `feature/admin-client-v2-a7`

**Created**: 2026-11-30

**Status**: In Progress

**Input**: User description: "Issue A7: Thống kê số lượng bạn bè (Requirement 1.2.7) tại specs/006-admin-client-v2/admin-friend-statistics. Action: ADMIN_GET_FRIEND_STATISTICS. Xem danh sách người dùng kèm số lượng bạn bè trực tiếp (direct friends) và số lượng bạn bè của bạn bè (friends-of-friends / 2nd-degree network reach); lọc theo tên/username; lọc số lượng bạn bè trực tiếp với toán tử so sánh (=, >, <); sắp xếp theo tên hoặc ngày tạo; tính toán KPI thống kê mạng lưới bạn bè."

## User Scenarios & Testing *(mandatory)*

### User Story 1 - View Friend Network Metrics (Priority: P1) 🎯 MVP

As a system administrator, I need to inspect a table of users displaying their direct friends count and distinct second-degree connections (friends-of-friends) count so that I can evaluate relationship density across the network.

**Why this priority**: Core deliverable of Requirement 1.2.7 [A7].
**Independent Test**: Opening `FriendStatsPanel` dispatches `ADMIN_GET_FRIEND_STATISTICS` with default sorting (`name ASC`). The table renders user rows showing username, full name, email, creation date, direct friend count, 2nd-degree network reach, and account status.
**Acceptance Scenarios**:
1. **Given** an authenticated admin session, **When** `FriendStatsPanel` loads, **Then** `ADMIN_GET_FRIEND_STATISTICS` returns `PageResult<FriendStatistic>` from the server.
2. **Given** returned records, **When** rendered, **Then** KPI cards display total matched users, average direct friends, and maximum extended network reach.

---

### User Story 2 - Filter by Name / Username (Priority: P2)

As a system administrator, I need to filter the friend statistics table by full name or username so that I can quickly inspect the friend counts of specific individuals.

**Why this priority**: Essential for rapid user lookup.
**Independent Test**: Type a keyword in the filter field. The client dispatches `ADMIN_GET_FRIEND_STATISTICS` with `nameQuery = keyword`. Only matching users are returned.
**Acceptance Scenarios**:
1. **Given** a keyword, **When** typed, **Then** results contain only users whose username or full name matches the query case-insensitively.
2. **Given** an empty keyword, **When** submitted, **Then** all users are returned.

---

### User Story 3 - Numeric Comparison on Direct Friends Count (Priority: P2)

As a system administrator, I need to filter users whose direct friend count matches an operator (`=`, `>`, `<`) and integer threshold so that I can identify isolated users or central hubs.

**Why this priority**: Required for quantitative segmentation of social connectivity.
**Independent Test**: Select `> (Greater than)` and enter threshold `10`. The client dispatches `ADMIN_GET_FRIEND_STATISTICS` with `directFriends = { operator: GREATER_THAN, value: 10 }`.
**Acceptance Scenarios**:
1. **Given** operator `=` and threshold `N`, **Then** only users with exactly `N` direct friends are returned.
2. **Given** operator `>` and threshold `N`, **Then** only users with `> N` direct friends are returned.
3. **Given** operator `<` and threshold `N`, **Then** only users with `< N` direct friends are returned.

---

### User Story 4 - Sort by Name or Creation Timestamp (Priority: P3)

As a system administrator, I need to sort the table by full name (A-Z / Z-A) or creation date (newest/oldest) so that I can order user network analytics conveniently.

**Why this priority**: Provides flexible navigation across the user base.
**Independent Test**: Toggle sort combo and verify records are returned in the selected order.
**Acceptance Scenarios**:
1. **Given** sort `name ASC`, **Then** rows are ordered alphabetically by full name.
2. **Given** sort `createdAt DESC`, **Then** rows are ordered with newest accounts first.

---

### Edge Cases
- **Negative or Non-numeric Threshold**: Client prevents dispatch and displays validation alert.
- **Zero Matching Users**: Table displays "No matching records found" state and KPI cards report 0.
- **Invalid Sort Field**: Server validates allow-list (`name`, `createdAt`) and returns `VALIDATION_FAILED` if unrecognized.
