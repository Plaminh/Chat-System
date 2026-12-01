# Implementation Plan: [A3] Danh sách các nhóm chat (Group Chat Oversight)

**Branch**: `feature/admin-client-v2-a3` | **Date**: 2026-12-01 | **Spec**: [spec.md](spec.md)

## Summary

Complete Issue #9 `[A3] Danh sách các nhóm chat` (Requirement 1.2.3) across `server` and `admin-client` without modifying `common` DTOs or PostgreSQL schema:
1. Implement `AdminListGroupsHandler` (`ADMIN_LIST_GROUPS`) and `AdminGetGroupHandler` (`ADMIN_GET_GROUP`) backed by `ConversationRepository` and `ConversationMemberRepository`.
2. Connect `GroupManagementPanel` in `admin-client` to live socket calls (`ADMIN_LIST_GROUPS` and `ADMIN_GET_GROUP`), replacing all mock data with paginated live group listing, name filtering, 4-way sorting, Vietnam-timezone formatting, live roster inspection, and Group Admins filtering. Wire activation refresh in `AdminMainFrame`.
3. Verify thoroughly with server unit tests, PostgreSQL rollback integration tests, admin-client Swing unit tests, Spotless formatting checks, and full root `mvn clean verify`.

## Technical Context

- **Language/Version**: Java 25 LTS
- **Primary Dependencies**: Spring Boot 3.3.5 (non-web), Spring JDBC, Jackson 2.17.2, Swing, FlatLaf 3.5.2
- **Storage**: PostgreSQL (`conversations`, `conversation_members`, `users`) accessed exclusively through `server` repositories (`ConversationRepository`, `ConversationMemberRepository`, `UserRepository`)
- **Testing**: JUnit 5 (unit + PostgreSQL rollback integration tests + Swing EDT panel tests)
- **Constraints**:
  - Exactly 4 Maven modules (`common`, `admin-client`, `user-client`, `server`)
  - No edits to `common` DTOs or database schema
  - No WebSocket, no REST client protocol, no mock data in `GroupManagementPanel`
  - Follow Google Java Format (`.editorconfig` / Spotless); do not run `mvn spotless:apply`

## Constitution Check

- **Scope (I)**: Strictly covers Issue #9 (`ADMIN_LIST_GROUPS`, `ADMIN_GET_GROUP`, `GroupManagementPanel`).
- **Boundaries (IV–V)**: Authorization, validation, and PostgreSQL queries stay in `server`; `admin-client` communicates strictly via `SocketClient`.
- **Testing & AI Transparency (VII, IX)**: Focused unit + integration tests, verified `mvn clean verify`, and updated `AI-LOG.md`.

## Project Structure

### Documentation
```text
specs/006-admin-client-v2/admin-group-management/
├── spec.md
├── plan.md
├── tasks.md
└── contracts/
    └── group-management-contracts.md
```

### Source & Test Components
1. **Server (`server/src/main/java/com/chat/server/handler/impl/`)**:
   - `AdminListGroupsHandler.java` (new — handles `ADMIN_LIST_GROUPS`)
   - `AdminGetGroupHandler.java` (new — handles `ADMIN_GET_GROUP`)
2. **Server Tests (`server/src/test/java/com/chat/server/`)**:
   - `handler/impl/AdminGroupHandlersTest.java` (new — unit tests for both handlers + `ActionDispatcher` `VALIDATION_FAILED`)
   - `repository/AdminGroupHandlersIntegrationTest.java` (new — PostgreSQL rollback integration tests for filtering, sorting, active members/admins, left members, direct-chat rejection)
3. **Admin Client (`admin-client/src/main/java/com/chat/admin/view/`)**:
   - `GroupManagementPanel.java` (replace mock store with live `SocketClient` calls, 20-row pagination, Vietnam timezone display, live roster inspector, English UI)
   - `AdminMainFrame.java` (wire `groupManagementPanel.setActive(...)` on tab switch)
4. **Admin Client Tests (`admin-client/src/test/java/com/chat/admin/view/`)**:
   - `GroupManagementPanelTest.java` (new — comprehensive Swing unit tests for list/filter/sort/pagination/roster/admins-only/error handling)
