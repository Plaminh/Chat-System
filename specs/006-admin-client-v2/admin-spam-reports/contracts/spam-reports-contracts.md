# Action Contracts: [A4] Spam Reports Moderation

Authoritative source: `specs/004-common-v2/contracts/action-matrix.md` and `common` module DTOs (unchanged).

## 1. `ADMIN_LIST_SPAM_REPORTS`

- **Auth**: Admin (active account)
- **Request Payload**: `com.chat.common.dto.admin.SpamReportFilter`
  - `dateRange`: optional `DateRange(from, to)` interpreted in `Asia/Ho_Chi_Minh`, inclusive of both endpoints (`>= from 00:00+07` and `< (to + 1 day) 00:00+07`)
  - `reportedUsername`: optional substring filter on `reported_user.username` (case-insensitive)
  - `status`: optional `SpamReportStatus` (`PENDING`, `REVIEWING`, `RESOLVED`, `DISMISSED`)
  - `sort`: required `SortSpec(field, direction)` where `field` MUST be `"createdAt"` or `"username"` (reported user's username). Any other field returns `ErrorCode.VALIDATION_FAILED`.
  - `page`: required `PageRequest(page, size)`
- **Success Payload**: `PageResult<SpamReportInfo>`
- **Errors**: `UNAUTHENTICATED`, `UNAUTHORIZED`, `ACCOUNT_LOCKED`, `ACCOUNT_DELETED`, `INVALID_PAYLOAD`, `VALIDATION_FAILED`

## 2. `ADMIN_UPDATE_SPAM_REPORT`

- **Auth**: Admin (active account)
- **Request Payload**: `com.chat.common.dto.admin.SpamReportUpdate`
  - `spamReportId`: positive `long`
  - `status`: required `SpamReportStatus` (`PENDING`, `REVIEWING`, `RESOLVED`, `DISMISSED`)
  - `resolutionNote`: optional `String` (blank/whitespace normalized to `null` to satisfy `chk_spam_reports_resolution_note`; non-blank trimmed)
- **Behavior**:
  - Updates review state only (`review_status`, `reviewed_by = admin userId`, `resolution_note`, sets `resolved_at` for `RESOLVED`/`DISMISSED` and clears `resolved_at` for `PENDING`/`REVIEWING`).
  - Does not implicitly lock or mutate user accounts; sanctions are applied explicitly via `ADMIN_SET_ACCOUNT_STATUS`.
- **Success Payload**: `SpamReportInfo` (freshly reloaded with reporter, reported user, and reviewer summaries)
- **Errors**: `UNAUTHENTICATED`, `UNAUTHORIZED`, `ACCOUNT_LOCKED`, `ACCOUNT_DELETED`, `INVALID_PAYLOAD`, `VALIDATION_FAILED`, `NOT_FOUND`

## 3. `ADMIN_SET_ACCOUNT_STATUS` (Reused from A1)

- **Auth**: Admin (active account)
- **Request Payload**: `com.chat.common.dto.admin.AccountStatusUpdate(userId, AccountStatus.LOCKED)`
- **Behavior**:
  - Locks the reported user account in PostgreSQL (`users.account_status = 'locked'`, `locked_at = CURRENT_TIMESTAMP`).
  - If the user is online, publishes `ACCOUNT_STATUS_CHANGED` (`AccountStatusEvent`) and disconnects active sessions.
  - Locked users are rejected on subsequent `LOGIN` attempts with `ErrorCode.ACCOUNT_LOCKED`.
- **Success Payload**: `AdminUserInfo`
- **Errors**: `UNAUTHENTICATED`, `UNAUTHORIZED`, `NOT_FOUND`, `CONFLICT` (deleted account)
