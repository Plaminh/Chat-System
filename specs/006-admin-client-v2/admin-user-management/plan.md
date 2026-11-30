# Implementation Plan: [A1] Quản lý danh sách người dùng (User Directory & Management)

**Branch**: `feature/admin-client-v2-a1` | **Date**: 2026-11-30 | **Spec**: [spec.md](spec.md)

## Summary

Implement Issue A1: Quản lý danh sách người dùng (Requirement 1.2.1).
Provide server-side handlers for `ADMIN_CREATE_USER`, `ADMIN_UPDATE_USER`, `ADMIN_DELETE_USER`, `ADMIN_SET_ACCOUNT_STATUS`, `ADMIN_RESET_PASSWORD` using Spring JDBC `UserRepository`, `BCrypt`, and `OnlineSessionRegistry`. Wire `UserManagementPanel` and `UserManagementController` in `admin-client` to `SocketClient` to perform all user management workflows against the backend TCP socket server and live PostgreSQL database.

## Technical Context

**Language/Version**: Java 25 LTS (OpenJDK 25.0.4.1)
**Primary Dependencies**: Spring Boot 3.3.5 (non-web), Spring JDBC (`JdbcTemplate`, `NamedParameterJdbcTemplate`), Jackson 2.17.2, FlatLaf 3.5.2, Swing, jBCrypt 0.4
**Storage**: PostgreSQL 16+ via Spring JDBC (`users` table)
**Testing**: JUnit 5, AssertJ, Mockito
**Target Platform**: Windows Desktop (Swing) & Java Backend (TCP socket server)
**Project Type**: Multi-module Maven (`common`, `admin-client`, `user-client`, `server`)
**Constraints**: Exactly 4 Maven modules; preserve existing `common` DTOs and database schema; no WebSocket; no `mvn spotless:apply` unless explicitly requested.

## Project Structure

### Documentation
```text
specs/006-admin-client-v2/admin-user-management/
├── spec.md
├── plan.md
└── tasks.md
```

### Components
1. **Server Handlers (`server/src/main/java/com/chat/server/handler/impl/`)**:
   - `AdminCreateUserHandler.java`
   - `AdminUpdateUserHandler.java`
   - `AdminDeleteUserHandler.java`
   - `AdminSetAccountStatusHandler.java`
   - `AdminResetPasswordHandler.java`
2. **Server Tests (`server/src/test/java/com/chat/server/handler/`)**:
   - `AdminCreateUserHandlerTest.java`
   - `AdminUpdateUserHandlerTest.java`
   - `AdminDeleteUserHandlerTest.java`
   - `AdminSetAccountStatusHandlerTest.java`
   - `AdminResetPasswordHandlerTest.java`
3. **Admin Client (`admin-client/src/main/java/com/chat/admin/view/` & `controller/`)**:
   - `UserManagementPanel.java` (wired to `SocketClient`, responsive UI, error handling)
   - `UserManagementController.java` (updated or refactored to support async socket operations)
