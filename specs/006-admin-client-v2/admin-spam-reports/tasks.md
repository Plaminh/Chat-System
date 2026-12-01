# Tasks: [A4] Danh sách báo cáo spam (Spam Reports Moderation)

**Branch**: `feature/admin-client-v2-a4` | **Date**: 2026-12-01 | **Spec**: [spec.md](spec.md)

## Phase 1: Spec Kit Documentation
- [x] T001 Author `spec.md`, `plan.md`, `tasks.md`, and `contracts/spam-reports-contracts.md` under `specs/006-admin-client-v2/admin-spam-reports/`.

## Phase 2: Server Handlers & Validation
- [x] T002 Implement `AdminUpdateSpamReportHandler` (`ActionType.ADMIN_UPDATE_SPAM_REPORT`) in `server/src/main/java/com/chat/server/handler/impl/AdminUpdateSpamReportHandler.java` with admin/active-account checks, `resolutionNote` blank-to-null normalization, `NOT_FOUND` handling, and `SpamReportInfo` response mapping.
- [x] T003 Enforce explicit sort allow-list (`createdAt`, `username`) via `InvalidSortFieldException` in `AdminListSpamReportsHandler.java` and share `SpamReport -> SpamReportInfo` mapping helper with `AdminUpdateSpamReportHandler`.

## Phase 3: Server Unit & Integration Tests
- [x] T004 Add `AdminUpdateSpamReportHandlerTest` in `server/src/test/java/com/chat/server/handler/impl/AdminUpdateSpamReportHandlerTest.java` covering review status updates, blank/trimmed resolution notes, `NOT_FOUND`, and authorization/account-status guards.
- [x] T005 Extend `SpamReportActionHandlerTest` and `SpamReportHandlersIntegrationTest` to verify invalid sort field -> `VALIDATION_FAILED` via `ActionDispatcher`, Vietnam-timezone date range filtering (inclusive endpoints), username/status filtering, `createdAt`/`username` sorting, review updates, and locking reported accounts (`ADMIN_SET_ACCOUNT_STATUS`).

## Phase 4: Admin Client Moderation UI
- [x] T006 Enhance `AdminUIComponents.createStatusBadgeRenderer()` to style `REVIEWING`, `RESOLVED`, `DISMISSED`, and `DELETED` status pills cleanly.
- [x] T007 Upgrade `SpamReportPanel.java` with status filter dropdown, reported user `ACCOUNT STATUS` column, Vietnam timezone (`Asia/Ho_Chi_Minh`) formatting, 20-row pagination (`Prev` / `Next`), selection preservation across refreshes, Review/Details modal (`ADMIN_UPDATE_SPAM_REPORT`), and Lock Reported Account workflow (`ADMIN_SET_ACCOUNT_STATUS`).

## Phase 5: Admin Client Unit Tests
- [x] T008 Expand `SpamReportPanelTest.java` to cover filter/sort/status dispatch, Vietnam timezone rendering, pagination, selection preservation, account lock button state and action dispatch, review status update dispatch, and server error handling.

## Phase 6: Verification & AI Transparency
- [x] T009 Run `mvn spotless:check` and `mvn clean verify` across all modules, mark Spec Kit tasks complete, and update `AI-LOG.md`.
