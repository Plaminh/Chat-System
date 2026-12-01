# Tasks: [A3] Danh sách các nhóm chat (Group Chat Oversight)

**Branch**: `feature/admin-client-v2-a3` | **Date**: 2026-12-01 | **Spec**: [spec.md](spec.md)

## Phase 1: Spec Kit Documentation
- [x] T001 Author `spec.md`, `plan.md`, `tasks.md`, and `contracts/group-management-contracts.md` under `specs/006-admin-client-v2/admin-group-management/`.

## Phase 2: Server Handlers
- [x] T002 Implement `AdminListGroupsHandler` (`ActionType.ADMIN_LIST_GROUPS`) in `server/src/main/java/com/chat/server/handler/impl/AdminListGroupsHandler.java` with admin/active-account checks, query normalization, sort allow-list (`name`, `createdAt`), and `PageResult<GroupInspection>` mapping.
- [x] T003 Implement `AdminGetGroupHandler` (`ActionType.ADMIN_GET_GROUP`) in `server/src/main/java/com/chat/server/handler/impl/AdminGetGroupHandler.java` with admin/active-account checks, `ConversationType.GROUP` verification (`NOT_FOUND` for missing or direct conversations), active member/admin loading, and `GroupInspection` mapping.

## Phase 3: Server Unit & Integration Tests
- [x] T004 Create `AdminGroupHandlersTest` in `server/src/test/java/com/chat/server/handler/impl/AdminGroupHandlersTest.java` covering list filtering, blank-query normalization, sort allow-list + `ActionDispatcher` `VALIDATION_FAILED`, group detail inspection, `NOT_FOUND` for missing/direct conversations, and auth/role/account-status guards.
- [x] T005 Create `AdminGroupHandlersIntegrationTest` in `server/src/test/java/com/chat/server/repository/AdminGroupHandlersIntegrationTest.java` covering PostgreSQL name filtering, `name`/`createdAt` sorting, active-only members (excluding `left_at IS NOT NULL`), admins-first ordering, and `NOT_FOUND` for direct conversations.

## Phase 4: Admin Client Integration
- [x] T006 Upgrade `GroupManagementPanel.java` to use live `SocketClient` calls (`ADMIN_LIST_GROUPS` and `ADMIN_GET_GROUP`), removing all mock store references, adding 20-row pagination, Vietnam-timezone timestamps, selection preservation, live roster loading, and role/search filtering in English.
- [x] T007 Wire `groupManagementPanel.setActive(...)` in `AdminMainFrame.java` when switching to/from `CARD_GROUPS`.

## Phase 5: Admin Client Unit Tests
- [x] T008 Create `GroupManagementPanelTest` in `admin-client/src/test/java/com/chat/admin/view/GroupManagementPanelTest.java` covering `ADMIN_LIST_GROUPS` filter/sort/pagination, Vietnam timezone display, `ADMIN_GET_GROUP` roster loading, `Group Admins Only` & member search filtering, selection preservation, and server error handling.

## Phase 6: Verification & AI Transparency
- [x] T009 Run `mvn spotless:check` on all A3 Java files and full `mvn clean verify` across all 4 modules, mark Spec Kit tasks complete, and update `AI-LOG.md`.
