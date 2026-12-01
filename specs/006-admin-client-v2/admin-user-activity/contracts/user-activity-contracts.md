# Action Contracts: [A8] User Activity Statistics

Authoritative source: `specs/004-common-v2/contracts/action-matrix.md` and `common` module DTOs (unchanged).

## `ADMIN_GET_USER_ACTIVITY`

- **Auth**: Admin (active account)
- **Request Payload**: `com.chat.common.dto.statistics.UserActivityStatisticsRequest`
  - `range`: required `DateRange(from, to)` interpreted in `Asia/Ho_Chi_Minh`, inclusive on both endpoints (`occurred_at >= from 00:00+07 AND occurred_at < (to + 1 day) 00:00+07`)
  - `nameQuery`: optional substring filter matching `username` or `full_name` (case-insensitive)
  - `appOpens`: optional `NumericFilter(operator, value)` comparing `app_opens` (`EQ`, `GT`, `LT`)
  - `chattedUsers`: optional `NumericFilter(operator, value)` comparing distinct `counterpart_user_id_snapshot` for `direct_chat`
  - `chattedGroups`: optional `NumericFilter(operator, value)` comparing distinct `conversation_id_snapshot` for `group_chat`
  - `sort`: required `SortSpec(field, direction)` where `field` MUST be `"name"` or `"createdAt"`. Any other field returns `ErrorCode.VALIDATION_FAILED`.
  - `page`: required `PageRequest(page, size)`
- **Success Payload**: `PageResult<UserActivityStatistic>`
  - Only `UserRole.USER` accounts with at least one activity log in `range` are included (never `UserRole.ADMIN`).
  - Locked and soft-deleted `USER` accounts with events in `range` are included.
  - Each item returns `user` (`UserSummary` with live `PresenceStatus`), `accountCreatedAt`, `range`, `appOpenCount`, `chattedUserCount`, and `chattedGroupCount`.
- **Errors**: `UNAUTHENTICATED`, `UNAUTHORIZED`, `ACCOUNT_LOCKED`, `ACCOUNT_DELETED`, `INVALID_PAYLOAD`, `VALIDATION_FAILED`
