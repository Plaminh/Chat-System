# Tasks: [A8] Danh sách người dùng hoạt động (User Activity Statistics)

**Branch**: `feature/admin-client-v2-a8` | **Date**: 2026-12-01 | **Spec**: [spec.md](spec.md)

## Phase 1: Spec Kit Documentation
- [x] T001 Author `spec.md`, `plan.md`, `tasks.md`, and `contracts/user-activity-contracts.md` under `specs/006-admin-client-v2/admin-user-activity/`.

## Phase 2: Server Repository & Handler
- [x] T002 Restrict `UserActivityLogRepository.findStatistics(...)` (`STATISTICS` CTE) to `u.role = 'user'` while keeping locked and soft-deleted `USER` accounts.
- [x] T003 Implement `AdminGetUserActivityHandler` (`ActionType.ADMIN_GET_USER_ACTIVITY`) in `server/src/main/java/com/chat/server/handler/impl/AdminGetUserActivityHandler.java` with active-admin checks, explicit `name`/`createdAt` sort allow-list (`InvalidSortFieldException`), and `PageResult<UserActivityStatistic>` mapping.

## Phase 3: Server Unit & Integration Tests
- [x] T004 Create `AdminGetUserActivityHandlerTest` in `server/src/test/java/com/chat/server/handler/impl/AdminGetUserActivityHandlerTest.java` covering date range, name query, numeric filters (`appOpens`, `chattedUsers`, `chattedGroups`), sort allow-list + `ActionDispatcher` `VALIDATION_FAILED`, and auth/role/account-status guards.
- [x] T005 Extend `ModerationActivityRepositoryTest` and add `AdminUserActivityHandlerIntegrationTest` to verify `ADMIN` exclusion, locked/deleted `USER` retention, Vietnam-timezone range boundaries, distinct user/group counting, and numeric/name/sort queries against PostgreSQL.

## Phase 4: Admin Client Integration
- [x] T006 Upgrade `UserActivityPanel.java` to use live `SocketClient` calls (`ADMIN_GET_USER_ACTIVITY`), removing all mock store usage, adding metric selector (`App Opens` / `Chatted Users` / `Chatted Groups`) + operator (`=`, `>`, `<`) with non-negative integer validation, 20-row pagination, Vietnam-timezone formatting, and English UI.
- [x] T007 Wire `userActivityPanel.setActive(...)` in `AdminMainFrame.java` when switching to/from `CARD_ACTIVITY`.

## Phase 5: Admin Client Unit Tests
- [x] T008 Create `UserActivityPanelTest` in `admin-client/src/test/java/com/chat/admin/view/UserActivityPanelTest.java` covering `ADMIN_GET_USER_ACTIVITY` request dispatch, Vietnam-timezone rendering, name/date/metric numeric filtering, invalid threshold validation, 4-way sorting, pagination, and server error handling.

## Phase 6: Verification & AI Transparency
- [x] T009 Run `mvn spotless:check` on all A8 Java files and execute module/reactor verification, mark Spec Kit tasks complete, and update `AI-LOG.md`.
