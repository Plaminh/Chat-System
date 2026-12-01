# Implementation Plan: [A8] Danh sách người dùng hoạt động (User Activity Statistics)

**Branch**: `feature/admin-client-v2-a8` | **Date**: 2026-12-01 | **Spec**: [spec.md](spec.md)

## Summary

Complete Issue #24 `[A8] Danh sách người dùng hoạt động` (Requirement 1.2.8) across `server` and `admin-client` without modifying `common` DTOs or PostgreSQL schema:
1. Restrict `UserActivityLogRepository.findStatistics(...)` to `USER` accounts (`WHERE u.role = 'user'`) while retaining locked and soft-deleted `USER` accounts.
2. Implement `AdminGetUserActivityHandler` (`ActionType.ADMIN_GET_USER_ACTIVITY`) with active-admin authorization, explicit `name`/`createdAt` sort validation, and `PageResult<UserActivityStatistic>` mapping.
3. Upgrade `UserActivityPanel` in `admin-client` to use live `SocketClient` calls (`ADMIN_GET_USER_ACTIVITY`) with date-range filtering, name filtering, metric + operator (`=`, `>`, `<`) numeric filtering across `App Opens` / `Chatted Users` / `Chatted Groups`, 4-way sorting, 20-row pagination, Vietnam-timezone formatting, and English UI. Wire `setActive(...)` in `AdminMainFrame`.

## Technical Context

- **Language/Version**: Java 25 LTS
- **Primary Dependencies**: Spring Boot 3.3.5 (non-web), Spring JDBC, Jackson 2.17.2, Swing, FlatLaf 3.5.2
- **Storage**: PostgreSQL (`user_activity_logs`, `users`) accessed exclusively through `UserActivityLogRepository` and `UserRepository`
- **Testing**: JUnit 5 (unit + PostgreSQL rollback integration tests + Swing EDT panel tests)
- **Constraints**:
  - Exactly 4 Maven modules (`common`, `admin-client`, `user-client`, `server`)
  - No edits to `common` DTOs or database schema
  - No WebSocket, no REST client protocol, no mock data in `UserActivityPanel`
  - Follow Google Java Format (`.editorconfig` / Spotless); do not run `mvn spotless:apply`

## Constitution Check

- **Scope (I)**: Strictly covers Issue #24 (`ADMIN_GET_USER_ACTIVITY`, USER-only repository filter, `UserActivityPanel`).
- **Boundaries (IV–V)**: Authorization, validation, and PostgreSQL queries stay in `server`; `admin-client` communicates strictly through `SocketClient`.
- **Testing & AI Transparency (VII, IX)**: Focused unit + integration tests, Spotless check, verified builds, and updated `AI-LOG.md`.

## Project Structure

### Documentation
```text
specs/006-admin-client-v2/admin-user-activity/
├── spec.md
├── plan.md
├── tasks.md
└── contracts/
    └── user-activity-contracts.md
```

### Source & Test Components
1. **Server (`server/src/main/java/com/chat/server/`)**:
   - `repository/UserActivityLogRepository.java` (enforce `WHERE u.role = 'user'` in `STATISTICS` CTE for `findStatistics`)
   - `handler/impl/AdminGetUserActivityHandler.java` (new — handles `ADMIN_GET_USER_ACTIVITY`)
2. **Server Tests (`server/src/test/java/com/chat/server/`)**:
   - `handler/impl/AdminGetUserActivityHandlerTest.java` (new — unit tests + `ActionDispatcher` `VALIDATION_FAILED`)
   - `repository/ModerationActivityRepositoryTest.java` (extend — assert `ADMIN` activity rows are excluded while locked/deleted `USER` rows remain)
   - `repository/AdminUserActivityHandlerIntegrationTest.java` (new — PostgreSQL rollback integration test covering handler + repository end-to-end)
3. **Admin Client (`admin-client/src/main/java/com/chat/admin/view/`)**:
   - `UserActivityPanel.java` (replace mock store with live `SocketClient` requests, metric selector + numeric comparison validation, 20-row pagination, Vietnam timezone, English UI)
   - `AdminMainFrame.java` (wire `userActivityPanel.setActive(...)` on tab switch)
4. **Admin Client Tests (`admin-client/src/test/java/com/chat/admin/view/`)**:
   - `UserActivityPanelTest.java` (new — comprehensive Swing unit tests)
