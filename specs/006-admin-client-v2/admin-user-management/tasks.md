# Tasks: [A1] Quản lý danh sách người dùng (User Directory & Management)

**Branch**: `feature/admin-client-v2-a1` | **Date**: 2026-11-30 | **Spec**: [spec.md](spec.md)

## Phase 1: Server Handlers Implementation
- [x] T001 Implement `AdminCreateUserHandler` (`ADMIN_CREATE_USER`) in `server/src/main/java/com/chat/server/handler/impl/AdminCreateUserHandler.java`
- [x] T002 Implement `AdminUpdateUserHandler` (`ADMIN_UPDATE_USER`) in `server/src/main/java/com/chat/server/handler/impl/AdminUpdateUserHandler.java`
- [x] T003 Implement `AdminDeleteUserHandler` (`ADMIN_DELETE_USER`) in `server/src/main/java/com/chat/server/handler/impl/AdminDeleteUserHandler.java`
- [x] T004 Implement `AdminSetAccountStatusHandler` (`ADMIN_SET_ACCOUNT_STATUS`) in `server/src/main/java/com/chat/server/handler/impl/AdminSetAccountStatusHandler.java`
- [x] T005 Implement `AdminResetPasswordHandler` (`ADMIN_RESET_PASSWORD`) in `server/src/main/java/com/chat/server/handler/impl/AdminResetPasswordHandler.java`

## Phase 2: Server Unit Tests
- [x] T006 Write unit tests for all 5 handlers in `server/src/test/java/com/chat/server/handler/`
  - `AdminCreateUserHandlerTest.java`
  - `AdminUpdateUserHandlerTest.java`
  - `AdminDeleteUserHandlerTest.java`
  - `AdminSetAccountStatusHandlerTest.java`
  - `AdminResetPasswordHandlerTest.java`

## Phase 3: Admin Client UI Integration
- [x] T007 Wire `UserManagementPanel` to `SocketClient`
  - Send `ADMIN_LIST_USERS` on load, search, filter, and pagination
  - Send `ADMIN_CREATE_USER` on Add User submit
  - Send `ADMIN_UPDATE_USER` on Edit User submit
  - Send `ADMIN_SET_ACCOUNT_STATUS` on Lock/Unlock button
  - Send `ADMIN_RESET_PASSWORD` on Reset Password
  - Send `ADMIN_DELETE_USER` on Delete User
  - Add proper error handling, 5-second timeouts, and UI feedback

## Phase 4: Integration Verification & Database Mutation Check
- [x] T008 Execute automated and end-to-end checks against live PostgreSQL
- [x] T009 Verify SQL query output directly from database to confirm real mutations
- [x] T010 Clean up temporary test files as instructed
- [x] T011 Audit spotless formatting, update `AI-LOG.md`, and report findings
