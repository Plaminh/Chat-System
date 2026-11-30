# Implementation Plan: [A7] Thống kê số lượng bạn bè (Friend Network Statistics)

**Branch**: `feature/admin-client-v2-a7` | **Date**: 2026-11-30 | **Spec**: [spec.md](spec.md)

## Summary

Implement Issue A7: Thống kê số lượng bạn bè (Requirement 1.2.7).
Provide `AdminGetFriendStatisticsHandler` handling `ActionType.ADMIN_GET_FRIEND_STATISTICS` by querying `FriendshipRepository.findStatistics(...)` which calculates direct friend counts and distinct second-degree connections (friends-of-friends) in PostgreSQL. Connect `FriendStatsPanel` in `admin-client` to `SocketClient` to display live statistics with name filtering, numeric comparison, sorting, and KPI metrics.

## Technical Context

**Language/Version**: Java 25 LTS (OpenJDK 25.0.4.1)
**Primary Dependencies**: Spring Boot 3.3.5 (non-web), Spring JDBC, FlatLaf 3.5.2, Swing, Jackson 2.17.2
**Storage**: PostgreSQL 16+ via Spring JDBC (`friendships` and `users` tables)
**Testing**: JUnit 5, AssertJ, Mockito
**Target Platform**: Windows Desktop (Swing) & Java Backend (TCP socket server)
**Constraints**: Exactly 4 Maven modules; preserve existing `common` DTOs and database schema; no WebSocket; no `mvn spotless:apply` unless explicitly requested.

## Project Structure

### Documentation
```text
specs/006-admin-client-v2/admin-friend-statistics/
├── spec.md
├── plan.md
└── tasks.md
```

### Components
1. **Server Handler (`server/src/main/java/com/chat/server/handler/impl/`)**:
   - `AdminGetFriendStatisticsHandler.java`
2. **Server Test (`server/src/test/java/com/chat/server/handler/`)**:
   - `AdminGetFriendStatisticsHandlerTest.java`
3. **Admin Client (`admin-client/src/main/java/com/chat/admin/view/`)**:
   - `FriendStatsPanel.java` (wired to `SocketClient`, responsive UI, error handling)
4. **Admin Client Test (`admin-client/src/test/java/com/chat/admin/view/`)**:
   - `FriendStatsPanelTest.java`
