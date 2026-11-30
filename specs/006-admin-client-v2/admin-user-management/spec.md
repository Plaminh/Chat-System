# Feature Specification: [A1] Quản lý danh sách người dùng (User Directory & Management)

**Feature Branch**: `feature/admin-client-v2-a1`

**Created**: 2026-11-30

**Status**: In Progress

**Input**: User description: "Issue A1: Quản lý danh sách người dùng (Requirement 1.2.1) tại specs/006-admin-client-v2/admin-user-management. Actions: ADMIN_LIST_USERS, ADMIN_GET_USER, ADMIN_CREATE_USER, ADMIN_UPDATE_USER, ADMIN_DELETE_USER, ADMIN_SET_ACCOUNT_STATUS, ADMIN_RESET_PASSWORD. Hỗ trợ xem danh sách, tìm kiếm, lọc theo trạng thái, sắp xếp theo tên hoặc ngày tạo, phân trang; thêm mới người dùng, cập nhật thông tin, khóa/mở khóa tài khoản, reset mật khẩu, xóa mềm tài khoản; ngắt kết nối session người dùng khi bị khóa hoặc xóa."

## User Scenarios & Testing *(mandatory)*

### User Story 1 - View, Search, Filter & Sort Users (Priority: P1) 🎯 MVP

As a system administrator, I need to view the paginated directory of platform users, search by username, full name, or email, filter by account status (ACTIVE/LOCKED), and sort by name or creation date so that I can monitor and navigate the user base.

**Why this priority**: Fundamental requirement of user administration.
**Independent Test**: Opening `UserManagementPanel` sends `ADMIN_LIST_USERS` and renders user details with real backend records.
**Acceptance Scenarios**:
1. **Given** an authenticated admin session, **When** `UserManagementPanel` is opened, **Then** `ADMIN_LIST_USERS` retrieves the first page of users (role `USER`).
2. **Given** a keyword in the search bar, **When** typed, **Then** the list filters to matching username, full name, or email.
3. **Given** status filter `LOCKED`, **When** selected, **Then** only accounts with status `LOCKED` are returned.
4. **Given** sort selection, **When** changed, **Then** users are sorted by `createdAt` or `name` (`ASC`/`DESC`).

---

### User Story 2 - Add New User Account (Priority: P1)

As a system administrator, I need to create a new user account with initial credentials and profile details directly from the admin console so that I can onboard accounts administratively.

**Why this priority**: Required for administrative account provisioning.
**Independent Test**: Click "Add User", complete the form, submit `ADMIN_CREATE_USER`. Verify the user is stored in the database with a BCrypt hashed password and appears in the directory.
**Acceptance Scenarios**:
1. **Given** valid profile details and password (>= 6 characters), **When** submitted, **Then** `ADMIN_CREATE_USER` succeeds, persists the user in PostgreSQL, and refreshes the user directory.
2. **Given** an already existing username or invalid email, **When** submitted, **Then** the server rejects with `ALREADY_EXISTS` or `VALIDATION_FAILED` and an error dialog is presented.

---

### User Story 3 - Update User Profile (Priority: P2)

As a system administrator, I need to edit an existing user's profile (full name, email, address, date of birth, gender) so that I can maintain accurate user records.

**Why this priority**: Essential for data correction and administrative oversight.
**Independent Test**: Select a user, click "Edit User", update fields, submit `ADMIN_UPDATE_USER`. Verify database record reflects changes.
**Acceptance Scenarios**:
1. **Given** valid updated fields, **When** submitted, **Then** `ADMIN_UPDATE_USER` updates `users` table and table reloads.
2. **Given** an email already taken by another account, **When** submitted, **Then** the server rejects with `ALREADY_EXISTS`.

---

### User Story 4 - Lock & Unlock User Account (Priority: P2)

As a system administrator, I need to toggle the status of a user account between `ACTIVE` and `LOCKED` so that I can immediately suspend abusive users or restore access.

**Why this priority**: Critical for security response and moderation.
**Independent Test**: Select an active user, click "Lock Account", submit `ADMIN_SET_ACCOUNT_STATUS`. Verify status becomes `LOCKED` and any active socket sessions for that user are terminated immediately.
**Acceptance Scenarios**:
1. **Given** an active user, **When** locking, **Then** status in DB becomes `LOCKED` and session is revoked.
2. **Given** a locked user, **When** unlocking, **Then** status becomes `ACTIVE`.

---

### User Story 5 - Reset User Password (Priority: P2)

As a system administrator, I need to set a new password for a user account so that accounts can be recovered when needed.

**Why this priority**: Administrative account recovery support.
**Independent Test**: Select a user, click "Reset Password", supply new password, submit `ADMIN_RESET_PASSWORD`. Verify BCrypt hash in DB is updated and user can sign in with new credentials.
**Acceptance Scenarios**:
1. **Given** a new password of >= 6 characters, **When** confirmed, **Then** `ADMIN_RESET_PASSWORD` updates password hash in database.
2. **Given** a password shorter than 6 characters, **When** submitted, **Then** the client blocks submission with a validation error.

---

### User Story 6 - Soft Delete / Deactivate User Account (Priority: P3)

As a system administrator, I need to soft-delete a user account so that it is deactivated and hidden from regular operations while preserving historical integrity.

**Why this priority**: Compliance with account deletion requirements without breaking relational foreign keys.
**Independent Test**: Select a user, confirm deactivation, submit `ADMIN_DELETE_USER`. Verify `deleted_at` timestamp is set in PostgreSQL and active sessions are terminated.
**Acceptance Scenarios**:
1. **Given** a confirmed deletion, **When** dispatched, **Then** `ADMIN_DELETE_USER` executes `softDelete`, terminates active sessions, and refreshes the directory.

---

### Edge Cases
- **Duplicate Username / Email**: Server returns `ALREADY_EXISTS` with clear human-readable error.
- **Modifying Deleted or Non-Existent User**: Server returns `NOT_FOUND` (`ErrorCode.NOT_FOUND`).
- **Concurrent Session Termination**: Locking or deleting a user that is currently logged in removes their socket session from `OnlineSessionRegistry`.
- **Validation Constraints**: Empty username, invalid email format, reversed date of birth, password < 6 chars are rejected with `VALIDATION_FAILED`.
