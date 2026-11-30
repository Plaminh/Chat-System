# Tasks: [A7] Thống kê số lượng bạn bè (Friend Network Statistics)

**Branch**: `feature/admin-client-v2-a7` | **Date**: 2026-11-30 | **Spec**: [spec.md](spec.md)

## Phase 1: Server Handler Implementation
- [x] T001 Implement `AdminGetFriendStatisticsHandler` (`ADMIN_GET_FRIEND_STATISTICS`) in `server/src/main/java/com/chat/server/handler/impl/AdminGetFriendStatisticsHandler.java`
  - Decode payload to `FriendStatisticsRequest`
  - Enforce sort field allow-list (`name`, `createdAt`)
  - Query `friendshipRepository.findStatistics(...)`
  - Map `FriendStatisticRow` to `FriendStatistic` with presence from `OnlineSessionRegistry`
  - Wrap in `ResponseEnvelope`

## Phase 2: Server Unit Tests
- [x] T002 Create `AdminGetFriendStatisticsHandlerTest` in `server/src/test/java/com/chat/server/handler/AdminGetFriendStatisticsHandlerTest.java`
  - Test valid query with name filtering and sorting
  - Test numeric comparison on direct friends count
  - Test invalid sort field rejection (`VALIDATION_FAILED`)

## Phase 3: Admin Client Integration
- [x] T003 Wire `FriendStatsPanel` to `SocketClient`
  - Send `ADMIN_GET_FRIEND_STATISTICS` on filter change and sort toggle
  - Support comparison operators (`=`, `>`, `<`) with validation
  - Render rows and update KPI cards
  - Provide fallback to mock store when disconnected
- [x] T004 Create `FriendStatsPanelTest` in `admin-client/src/test/java/com/chat/admin/view/FriendStatsPanelTest.java`

## Phase 4: Verification & Logging
- [x] T005 Verify build and tests across reactor with JDK 25
- [x] T006 Update `AI-LOG.md` recording changes for Issue A7
