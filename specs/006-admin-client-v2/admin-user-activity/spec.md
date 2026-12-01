# Feature Specification: [A8] Danh sách người dùng hoạt động (User Activity Statistics)

**Feature Branch**: `feature/admin-client-v2-a8`

**Created**: 2026-12-01

**Status**: Implemented

**Input**: GitHub Issue #24 `[A8] Danh sách người dùng hoạt động`:
- Requirement 1.2.8: Chọn khoảng thời gian, hiện danh sách người dùng có hoạt động và các số liệu: số lần mở ứng dụng (`appOpenCount`), số người chat trực tiếp khác nhau (`chattedUserCount`), số nhóm chat khác nhau (`chattedGroupCount`).
  - a. Sắp xếp theo tên (`name`) hoặc thời gian tạo (`createdAt`).
  - b. Lọc theo tên (`nameQuery`).
  - c. Lọc theo số lượng hoạt động (`=`, `<`, `>` một số được nhập).
- Action / DTO:
  - `ADMIN_GET_USER_ACTIVITY` / `UserActivityStatisticsRequest` -> `PageResult<UserActivityStatistic>`
- Scope rules:
  - `chattedUserCount` and `chattedGroupCount` count **distinct** users and **distinct** groups, not message counts.
  - Count ONLY accounts with role `USER` (`u.role = 'user'` in `UserActivityLogRepository.findStatistics`), excluding `ADMIN` accounts even if an admin has `direct_chat` or `group_chat` rows.
  - Include `ACTIVE`, `LOCKED`, and soft-`DELETED` `USER` accounts that had at least one activity event in the date range.
  - Date range is interpreted in Vietnam time (`Asia/Ho_Chi_Minh`), inclusive on both endpoints.

## User Scenarios & Testing *(mandatory)*

### User Story 1 - View Active Users and Engagement Metrics by Date Range (Priority: P1) 🎯 MVP

As a system administrator, I need to select a date range and view a paginated list of active `USER` accounts along with their app-open counts, distinct chatted individuals count, and distinct chatted groups count so that I can assess user engagement over any period.

**Why this priority**: Core deliverable of Requirement 1.2.8 [A8].

**Independent Test**: Open `UserActivityPanel`, select a date range (`from`..`to`), and verify `ADMIN_GET_USER_ACTIVITY` returns live `PageResult<UserActivityStatistic>` (`pageSize = 20`) with accurate counts, Vietnam-timezone account creation timestamps, and zero `ADMIN` accounts.

**Acceptance Scenarios**:
1. **Given** an authenticated admin session and a valid `DateRange(from, to)`, **When** `ADMIN_GET_USER_ACTIVITY` is called, **Then** only `USER` accounts with at least one activity log in `[from 00:00+07, (to + 1 day) 00:00+07)` are returned, including locked and soft-deleted `USER` accounts.
2. **Given** an `ADMIN` account with `group_chat` or `direct_chat` activity logs in the range, **When** `ADMIN_GET_USER_ACTIVITY` is called, **Then** the `ADMIN` account is excluded from results and totals.
3. **Given** multiple messages sent to the same user or same group, **Then** `chattedUserCount` and `chattedGroupCount` count each counterpart user and each group only once (distinct).

---

### User Story 2 - Filter by Name and Activity Count Comparisons (Priority: P1) 🎯 MVP

As a system administrator, I need to filter the active user list by full name/username and compare activity counts using `=`, `>`, or `<` against a non-negative integer threshold so that I can identify high-engagement or low-engagement users.

**Why this priority**: Core deliverable of Requirement 1.2.8 (b, c).

**Independent Test**: Enter a name filter and select an activity metric (`App Opens`, `Chatted Users`, or `Chatted Groups`) with operator `=`, `>`, or `<` and threshold `N`. The client dispatches `UserActivityStatisticsRequest` with the corresponding `NumericFilter` populated and renders only matching users.

**Acceptance Scenarios**:
1. **Given** a `nameQuery`, **When** queried, **Then** only active `USER` accounts whose username or full name matches case-insensitively are returned.
2. **Given** a `NumericFilter` (`EQ`, `GT`, or `LT`) on `appOpens`, `chattedUsers`, or `chattedGroups`, **Then** only users satisfying the comparison are returned.
3. **Given** a negative or non-numeric threshold entered in the UI, **Then** the client prevents dispatch and displays a clear inline validation error.

---

### User Story 3 - Sort by Full Name or Account Creation Timestamp (Priority: P2)

As a system administrator, I need to sort active users by full name (`name` ASC/DESC) or account creation timestamp (`createdAt` ASC/DESC) and navigate across pages so that I can review large activity datasets systematically.

**Why this priority**: Core deliverable of Requirement 1.2.8 (a).

**Independent Test**: Change the sort dropdown and click pagination buttons (`< Prev`, `Next >`). The client dispatches `ADMIN_GET_USER_ACTIVITY` with the corresponding `SortSpec` and `PageRequest`. Any sort field outside `name` / `createdAt` is rejected by the server with `ErrorCode.VALIDATION_FAILED`.

---

### Edge Cases

- **Admin Account Activity Logs**: `u.role = 'user'` MUST be enforced in `UserActivityLogRepository.findStatistics` so admin accounts (e.g., seed log `1009`) never appear in rows or `totalItems`.
- **Locked and Soft-Deleted Users**: Locked and soft-deleted `USER` accounts with activity in the selected window MUST still appear with their true `AccountStatus` badge (`Locked`, `Deleted`).
- **Invalid Sort Field**: `ADMIN_GET_USER_ACTIVITY` allows only `name` and `createdAt`; any other field MUST throw `InvalidSortFieldException` -> `ErrorCode.VALIDATION_FAILED`.
- **Vietnam Timezone Boundaries**: Activity timestamps on `2026-03-15T17:00:00Z` (`2026-03-16 00:00:00+07`) fall on `2026-03-16`; UI displays `accountCreatedAt` in `Asia/Ho_Chi_Minh`.
- **Authorization & Account State**: Unauthenticated sessions return `UNAUTHENTICATED`, non-admin sessions return `UNAUTHORIZED`, and locked/deleted admin accounts return `ACCOUNT_LOCKED` / `ACCOUNT_DELETED`.
- **No Mock Fallback & English UI**: `UserActivityPanel` MUST NOT access `AdminMockDataStore`, and all controls/messages MUST be in English.
