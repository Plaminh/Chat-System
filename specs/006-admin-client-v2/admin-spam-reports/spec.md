# Feature Specification: [A4] Danh sách báo cáo spam (Spam Reports Moderation)

**Feature Branch**: `feature/admin-client-v2-a4`

**Created**: 2026-12-01

**Status**: In Progress

**Input**: GitHub Issue #13 `[A4] Danh sách báo cáo spam`:
- Requirement 1.2.4:
  - a. Sắp xếp theo thời gian hoặc tên đăng nhập (`createdAt` / `username` của người bị báo cáo; field khác trả `VALIDATION_FAILED`).
  - b. Lọc theo thời gian (tính theo giờ Việt Nam `Asia/Ho_Chi_Minh`, bao gồm cả hai đầu mút).
  - c. Lọc theo tên đăng nhập (người bị báo cáo).
  - d. Khóa tài khoản người dùng (dùng lại `ADMIN_SET_ACCOUNT_STATUS` từ A1; khi khóa xong user bị đăng xuất nếu đang online hoặc không đăng nhập lại được).
- Actions / DTOs:
  - `ADMIN_LIST_SPAM_REPORTS` / `SpamReportFilter` -> `PageResult<SpamReportInfo>`
  - `ADMIN_UPDATE_SPAM_REPORT` / `SpamReportUpdate` -> `SpamReportInfo`
  - `ADMIN_SET_ACCOUNT_STATUS` / `AccountStatusUpdate` -> `AdminUserInfo`

## User Scenarios & Testing *(mandatory)*

### User Story 1 - View, Filter, and Sort Spam Reports (Priority: P1) 🎯 MVP

As a system administrator, I need to view spam reports from PostgreSQL with filtering by date range (Vietnam timezone, inclusive on both ends), reported username, and review status, plus sorting by report creation timestamp or reported username, so that I can quickly triage abuse reports.

**Why this priority**: Core deliverable for Requirement 1.2.4 (a, b, c).

**Independent Test**: Open `SpamReportPanel`, adjust date range, reported username, status filter, and sort selector. The client dispatches `ADMIN_LIST_SPAM_REPORTS` with `SpamReportFilter` and renders live paginated `PageResult<SpamReportInfo>` with timestamps formatted in `Asia/Ho_Chi_Minh`.

**Acceptance Scenarios**:
1. **Given** an authenticated admin session, **When** `SpamReportPanel` activates, **Then** `ADMIN_LIST_SPAM_REPORTS` returns live paginated `PageResult<SpamReportInfo>` records (`pageSize = 20`) and updates KPI cards.
2. **Given** a `DateRange(from, to)`, **When** queried, **Then** only reports created between `from 00:00:00+07:00` (inclusive) and `(to + 1 day) 00:00:00+07:00` (exclusive) are returned.
3. **Given** a reported username filter, **When** queried, **Then** only reports whose reported user's username contains the query (case-insensitive) are returned.
4. **Given** a review status filter (`PENDING`, `REVIEWING`, `RESOLVED`, `DISMISSED`), **When** queried, **Then** only reports matching that review status are returned.
5. **Given** a sort spec on `createdAt` or `username` (`ASC`/`DESC`), **Then** results are ordered accordingly. Any other sort field is rejected with `ErrorCode.VALIDATION_FAILED`.

---

### User Story 2 - Lock Reported User Account from Spam Screen (Priority: P1) 🎯 MVP

As a system administrator, I need to lock the reported user's account directly from `SpamReportPanel` so that confirmed spammers are immediately disconnected and blocked from signing in again.

**Why this priority**: Core deliverable for Requirement 1.2.4 (d) and acceptance criteria of Issue #13.

**Independent Test**: Select a report whose reported user is `ACTIVE`, click **Lock Reported Account**, confirm the dialog. The client dispatches `ADMIN_SET_ACCOUNT_STATUS` with `AccountStatusUpdate(reportedUserId, AccountStatus.LOCKED)`. On the server, the user is locked in PostgreSQL, receives `ACCOUNT_STATUS_CHANGED` and is disconnected if online, and subsequent logins fail with `ACCOUNT_LOCKED`.

**Acceptance Scenarios**:
1. **Given** a selected report whose reported user is `ACTIVE`, **When** the admin confirms locking the account, **Then** `ADMIN_SET_ACCOUNT_STATUS(LOCKED)` succeeds, the reported user is disconnected if online, cannot sign in again, and `SpamReportPanel` refreshes to show the account as `LOCKED`.
2. **Given** a selected report whose reported user is already `LOCKED`, `DELETED`, or `null` (removed reference), **Then** the lock button is disabled so the admin cannot submit an invalid lock request.
3. **Given** the optional confirmation checkbox to also mark the report `RESOLVED` is checked, **When** the lock succeeds, **Then** the client explicitly dispatches `ADMIN_UPDATE_SPAM_REPORT` with `SpamReportStatus.RESOLVED`; when unchecked, only `ADMIN_SET_ACCOUNT_STATUS` is sent.

---

### User Story 3 - Review and Update Spam Report Status (Priority: P2)

As a system administrator, I need to inspect full report details (reporter, reported user, optional message reference, reason, reviewer, resolution timestamp, resolution note) and update the report's review status (`PENDING`, `REVIEWING`, `RESOLVED`, `DISMISSED`) with an optional resolution note so that moderation outcomes are audited in PostgreSQL.

**Why this priority**: Completes the `ADMIN_UPDATE_SPAM_REPORT` contract specified in Issue #13 and `action-matrix.md`.

**Independent Test**: Select a report, open the Review / Details dialog, choose `RESOLVED` or `DISMISSED` with a resolution note, and save. The client dispatches `ADMIN_UPDATE_SPAM_REPORT` with `SpamReportUpdate` and renders the updated `SpamReportInfo`.

**Acceptance Scenarios**:
1. **Given** an existing report and an authenticated active admin, **When** `ADMIN_UPDATE_SPAM_REPORT` is sent with `RESOLVED` or `DISMISSED`, **Then** the server updates `review_status`, sets `reviewed_by` to the admin's user ID, sets `resolved_at`, stores the trimmed `resolution_note` (or `NULL` if blank), and returns the updated `SpamReportInfo`.
2. **Given** an existing report, **When** updated to `PENDING` or `REVIEWING`, **Then** `resolved_at` is cleared (`NULL`) while `reviewed_by` and `resolution_note` are recorded.
3. **Given** a non-existent `spamReportId`, **When** `ADMIN_UPDATE_SPAM_REPORT` is sent, **Then** the server returns `ErrorCode.NOT_FOUND`.
4. **Given** an unauthenticated or non-admin session, **When** calling `ADMIN_LIST_SPAM_REPORTS` or `ADMIN_UPDATE_SPAM_REPORT`, **Then** the server returns `UNAUTHENTICATED` or `UNAUTHORIZED`.

---

### Edge Cases

- **Blank Resolution Note**: PostgreSQL enforces `chk_spam_reports_resolution_note` (`resolution_note IS NULL OR length(btrim(resolution_note)) > 0`). The server MUST normalize empty/whitespace-only `resolutionNote` values to `null` before updating.
- **Invalid Sort Field**: `ADMIN_LIST_SPAM_REPORTS` accepts only `createdAt` and `username`. Any other field MUST fail with `InvalidSortFieldException`, translated by `ActionDispatcher` to `ErrorCode.VALIDATION_FAILED`.
- **Vietnam Timezone Boundaries**: A report created at `2026-03-15T18:30:00Z` is `2026-03-16 01:30:00+07:00` in Vietnam time; date filtering and UI display MUST both interpret timestamps in `Asia/Ho_Chi_Minh`.
- **Auto-Refresh Selection Stability**: Periodic background refresh in `SpamReportPanel` MUST preserve the currently selected `spamReportId` (when still present on the page) and avoid clobbering user interactions while modal dialogs are open.
- **Deleted or Missing User References**: Because `reporter_user_id`, `reported_user_id`, and `reviewed_by` are `ON DELETE SET NULL`, both server mapping and client UI MUST handle `null` user summaries gracefully.
- **No Mock Fallback**: `SpamReportPanel` MUST NOT read or write `AdminMockDataStore` or `SpamModerationController`.
