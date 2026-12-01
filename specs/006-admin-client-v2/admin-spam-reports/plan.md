# Implementation Plan: [A4] Danh sách báo cáo spam (Spam Reports Moderation)

**Branch**: `feature/admin-client-v2-a4` | **Date**: 2026-12-01 | **Spec**: [spec.md](spec.md)

## Summary

Complete Issue #13 `[A4] Danh sách báo cáo spam` (Requirement 1.2.4) across `server` and `admin-client` while preserving all existing `common` protocol contracts and PostgreSQL schema definitions:
1. Implement `AdminUpdateSpamReportHandler` (`ADMIN_UPDATE_SPAM_REPORT`) and enforce explicit sort-field allow-list validation (`createdAt`, `username`) in `AdminListSpamReportsHandler` (`ADMIN_LIST_SPAM_REPORTS`).
2. Upgrade `SpamReportPanel` in `admin-client` with live account locking (`ADMIN_SET_ACCOUNT_STATUS`), report review/details workflow (`ADMIN_UPDATE_SPAM_REPORT`), status filtering, Vietnam-timezone display, 20-row pagination, account-status visibility, and selection preservation across refreshes.
3. Verify thoroughly with server unit tests, PostgreSQL integration tests, admin-client Swing unit tests, Spotless check, and full Maven reactor build (`mvn clean verify`).

## Technical Context

- **Language/Version**: Java 25 LTS
- **Primary Dependencies**: Spring Boot 3.3.5 (non-web), Spring JDBC, Jackson 2.17.2, Swing, FlatLaf 3.5.2
- **Storage**: PostgreSQL (`spam_reports`, `users`) accessed exclusively via `server` repositories (`SpamReportRepository`, `UserRepository`)
- **Testing**: JUnit 5 (unit + PostgreSQL rollback integration tests + Swing EDT panel tests)
- **Constraints**:
  - Exactly 4 Maven modules (`common`, `admin-client`, `user-client`, `server`)
  - No edits to `common` DTOs or database schema
  - No WebSocket, no REST client protocol, no mock data in `SpamReportPanel`
  - Follow Google Java Format (`.editorconfig` / Spotless); do not run `mvn spotless:apply`

## Constitution Check

- **Scope (I)**: Strictly covers Issue #13 (`ADMIN_LIST_SPAM_REPORTS`, `ADMIN_UPDATE_SPAM_REPORT`, `ADMIN_SET_ACCOUNT_STATUS` on `SpamReportPanel`).
- **Boundaries (IV–V)**: All authorization, validation, and PostgreSQL access stay in `server`; `admin-client` communicates strictly through `SocketClient`.
- **Testing & AI Transparency (VII, IX)**: Focused unit + integration tests, verified `mvn clean verify`, and updated `AI-LOG.md`.

## Project Structure

### Documentation
```text
specs/006-admin-client-v2/admin-spam-reports/
├── spec.md
├── plan.md
├── tasks.md
└── contracts/
    └── spam-reports-contracts.md
```

### Source & Test Components
1. **Server (`server/src/main/java/com/chat/server/handler/impl/`)**:
   - `AdminUpdateSpamReportHandler.java` (new — handles `ADMIN_UPDATE_SPAM_REPORT`)
   - `AdminListSpamReportsHandler.java` (enforce explicit sort allow-list `createdAt`, `username`; share `SpamReport -> SpamReportInfo` mapping helper)
2. **Server Tests (`server/src/test/java/com/chat/server/`)**:
   - `handler/impl/AdminUpdateSpamReportHandlerTest.java` (new — unit tests for `ADMIN_UPDATE_SPAM_REPORT`)
   - `handler/impl/SpamReportActionHandlerTest.java` (extend — sort allow-list & `ActionDispatcher` `VALIDATION_FAILED` coverage)
   - `repository/SpamReportHandlersIntegrationTest.java` (extend — PostgreSQL end-to-end filtering by VN date range/username/status, sorting, review update, and account locking)
3. **Admin Client (`admin-client/src/main/java/com/chat/admin/view/`)**:
   - `AdminUIComponents.java` (extend `createStatusBadgeRenderer()` for `REVIEWING`, `RESOLVED`, `DISMISSED`, `DELETED`)
   - `SpamReportPanel.java` (complete moderation UI: status filter, account status column, VN timezone display, 20-row pagination, selection stability, review dialog, lock account flow)
4. **Admin Client Tests (`admin-client/src/test/java/com/chat/admin/view/`)**:
   - `SpamReportPanelTest.java` (extend — filter/sort/pagination/timezone/lock/review/error scenarios)
