package com.chat.admin.view;

import com.chat.admin.model.AdminUser;
import com.chat.common.dto.user.UserSummary;
import com.chat.common.enums.AccountStatus;
import com.chat.common.enums.PresenceStatus;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.awt.GraphicsEnvironment;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;

import static org.junit.jupiter.api.Assertions.*;

class UserDetailHistoryDialogTest {
    private AdminUser testUser;

    @BeforeEach
    void setUp() {
        testUser = new AdminUser("7", "alice", "Alice Sample", "alice@example.test", "Street",
                LocalDate.of(2000, 1, 2), "FEMALE", LocalDateTime.of(2026, 1, 1, 0, 0),
                false, 0, 0, 0, 0, 0);
    }

    @Test
    void instantiatesWithoutServerConnection() {
        Assumptions.assumeFalse(GraphicsEnvironment.isHeadless(), "Skip GUI test in headless mode");

        UserDetailHistoryDialog dialog = new UserDetailHistoryDialog(null, testUser, null);
        assertNotNull(dialog);
        assertTrue(dialog.getTitle().contains(testUser.getUsername()));
        dialog.dispose();
    }

    @Test
    void friendStatusShowsDeletedAndLockedBeforePresence() {
        assertEquals("Deleted", UserDetailHistoryDialog.friendStatusText(
                new UserSummary(1L, "gone", "Gone", AccountStatus.DELETED, PresenceStatus.OFFLINE)));
        assertEquals("Locked", UserDetailHistoryDialog.friendStatusText(
                new UserSummary(2L, "lock", "Lock", AccountStatus.LOCKED, PresenceStatus.OFFLINE)));
        assertEquals("Online", UserDetailHistoryDialog.friendStatusText(
                new UserSummary(3L, "on", "On", AccountStatus.ACTIVE, PresenceStatus.ONLINE)));
        assertEquals("Offline", UserDetailHistoryDialog.friendStatusText(
                new UserSummary(4L, "off", "Off", AccountStatus.ACTIVE, PresenceStatus.OFFLINE)));
    }

    @Test
    void formatsLoginTimeInVietnamTimeWithSeconds() {
        assertEquals("2026-11-27 16:41:30",
                UserDetailHistoryDialog.formatLoginTime(OffsetDateTime.parse("2026-11-27T09:41:30.494Z")));
        assertEquals("2026-11-28 06:59:59",
                UserDetailHistoryDialog.formatLoginTime(OffsetDateTime.parse("2026-11-27T23:59:59Z")));
        assertEquals("2026-11-27 16:41:30",
                UserDetailHistoryDialog.formatLoginTime(OffsetDateTime.parse("2026-11-27T16:41:30+07:00")));
        assertEquals("", UserDetailHistoryDialog.formatLoginTime(null));
    }
}
