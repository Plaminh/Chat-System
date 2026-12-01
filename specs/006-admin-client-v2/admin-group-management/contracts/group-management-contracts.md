# Action Contracts: [A3] Group Chat Oversight

Authoritative source: `specs/004-common-v2/contracts/action-matrix.md` and `common` module DTOs (unchanged).

## 1. `ADMIN_LIST_GROUPS`

- **Auth**: Admin (active account)
- **Request Payload**: `com.chat.common.dto.admin.AdminGroupFilter`
  - `query`: optional group name substring filter (case-insensitive; blank/whitespace normalized to `null`)
  - `sort`: required `SortSpec(field, direction)` where `field` MUST be `"name"` or `"createdAt"`. Any other field returns `ErrorCode.VALIDATION_FAILED`.
  - `page`: required `PageRequest(page, size)`
- **Success Payload**: `PageResult<GroupInspection>`
  - Only `ConversationType.GROUP` conversations are included.
  - Each `GroupInspection` includes `GroupInfo` with active members (`left_at IS NULL`, admins first then by full name) and `memberCount == group.members().size()`.
- **Errors**: `UNAUTHENTICATED`, `UNAUTHORIZED`, `ACCOUNT_LOCKED`, `ACCOUNT_DELETED`, `INVALID_PAYLOAD`, `VALIDATION_FAILED`

## 2. `ADMIN_GET_GROUP`

- **Auth**: Admin (active account)
- **Request Payload**: `com.chat.common.dto.group.GroupTarget`
  - `groupId`: positive `long`
- **Success Payload**: `GroupInspection`
  - Active members ordered with `GroupRole.ADMIN` first, then by full name.
  - Member roles are conveyed via `GroupMemberInfo.role` (`ADMIN`, `MEMBER`).
  - `memberCount == group.members().size()`.
- **Errors**: `UNAUTHENTICATED`, `UNAUTHORIZED`, `ACCOUNT_LOCKED`, `ACCOUNT_DELETED`, `INVALID_PAYLOAD`, `VALIDATION_FAILED`, `NOT_FOUND` (when conversation does not exist or is a `DIRECT` conversation)
