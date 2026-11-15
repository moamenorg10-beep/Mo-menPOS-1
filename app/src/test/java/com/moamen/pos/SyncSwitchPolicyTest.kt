package com.moamen.pos

import com.moamen.pos.sync.EnableStep
import com.moamen.pos.sync.PauseSeverity
import com.moamen.pos.sync.RestoreGate
import com.moamen.pos.sync.SyncMode
import com.moamen.pos.sync.SyncSwitchPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * قواعد مفتاح المزامنة والجدولة (المرحلة 8) كدوال نقية: لا شبكة ولا قاعدة بيانات.
 */
class SyncSwitchPolicyTest {
    private val hour = SyncSwitchPolicy.HOUR_MS
    private val day = SyncSwitchPolicy.DAY_MS

    // ---------------------------------------------------------------- الحالة

    @Test
    fun modeOf_followsStoreIdAndFlag() {
        assertEquals(SyncMode.UNLINKED, SyncSwitchPolicy.modeOf("", false))
        assertEquals(SyncMode.UNLINKED, SyncSwitchPolicy.modeOf("  ", true))
        assertEquals(SyncMode.ENABLED, SyncSwitchPolicy.modeOf("store_1", true))
        assertEquals(SyncMode.PAUSED, SyncSwitchPolicy.modeOf("store_1", false))
    }

    @Test
    fun onlyEnabledMode_allowsNetwork() {
        assertTrue(SyncSwitchPolicy.allowsNetwork(SyncMode.ENABLED))
        assertFalse(SyncSwitchPolicy.allowsNetwork(SyncMode.PAUSED))
        assertFalse(SyncSwitchPolicy.allowsNetwork(SyncMode.UNLINKED))
    }

    @Test
    fun capture_dependsOnStoreNotOnSwitch() {
        // التعطيل لا يوقف الالتقاط: شرطه وجود متجر فقط
        assertTrue(SyncSwitchPolicy.capturesChanges("store_1"))
        assertFalse(SyncSwitchPolicy.capturesChanges(""))
    }

    @Test
    fun switch_isForAdminWithSettingsOnly() {
        assertTrue(SyncSwitchPolicy.canChangeSwitch(isAdmin = true, hasSettingsPermission = true))
        assertFalse(SyncSwitchPolicy.canChangeSwitch(isAdmin = true, hasSettingsPermission = false))
        assertFalse(SyncSwitchPolicy.canChangeSwitch(isAdmin = false, hasSettingsPermission = true))
        assertFalse(SyncSwitchPolicy.canChangeSwitch(isAdmin = false, hasSettingsPermission = false))
    }

    // ---------------------------------------------------------------- التفعيل

    @Test
    fun enableStep_coversEveryState() {
        assertEquals(EnableStep.ALREADY_ENABLED, SyncSwitchPolicy.enableStep(SyncMode.ENABLED, "a@b.c", false))
        assertEquals(EnableStep.NEEDS_JOIN, SyncSwitchPolicy.enableStep(SyncMode.UNLINKED, null, false))
        assertEquals(EnableStep.NEEDS_JOIN, SyncSwitchPolicy.enableStep(SyncMode.UNLINKED, "a@b.c", false))
        assertEquals(EnableStep.NEEDS_LINK, SyncSwitchPolicy.enableStep(SyncMode.PAUSED, null, false))
        assertEquals(EnableStep.NEEDS_LINK, SyncSwitchPolicy.enableStep(SyncMode.PAUSED, "  ", false))
        assertEquals(EnableStep.NEEDS_RELINK, SyncSwitchPolicy.enableStep(SyncMode.PAUSED, "a@b.c", true))
        assertEquals(EnableStep.PROCEED, SyncSwitchPolicy.enableStep(SyncMode.PAUSED, "a@b.c", false))
    }

    // ---------------------------------------------------------------- تحذيرات الإيقاف

    @Test
    fun pauseSeverity_escalatesAt24HoursAnd7Days() {
        val now = 10 * day
        assertEquals(PauseSeverity.NONE, SyncSwitchPolicy.pauseSeverity(SyncMode.ENABLED, now - 9 * day, now))
        assertEquals(PauseSeverity.NONE, SyncSwitchPolicy.pauseSeverity(SyncMode.UNLINKED, null, now))
        assertEquals(PauseSeverity.BANNER, SyncSwitchPolicy.pauseSeverity(SyncMode.PAUSED, now - hour, now))
        assertEquals(PauseSeverity.BANNER, SyncSwitchPolicy.pauseSeverity(SyncMode.PAUSED, now - 24 * hour + 1, now))
        assertEquals(PauseSeverity.ALERT_24H, SyncSwitchPolicy.pauseSeverity(SyncMode.PAUSED, now - 24 * hour, now))
        assertEquals(PauseSeverity.ALERT_24H, SyncSwitchPolicy.pauseSeverity(SyncMode.PAUSED, now - 7 * day + 1, now))
        assertEquals(PauseSeverity.ALERT_7D, SyncSwitchPolicy.pauseSeverity(SyncMode.PAUSED, now - 7 * day, now))
    }

    @Test
    fun pauseSeverity_unknownStartCountsAsBannerOnly() {
        assertEquals(PauseSeverity.BANNER, SyncSwitchPolicy.pauseSeverity(SyncMode.PAUSED, null, 5 * day))
    }

    @Test
    fun pauseSeverity_futureStartDoesNotGoNegative() {
        assertEquals(PauseSeverity.BANNER, SyncSwitchPolicy.pauseSeverity(SyncMode.PAUSED, 20 * day, 10 * day))
    }

    @Test
    fun bannerText_onlyWhilePausedAndMentionsCount() {
        assertEquals(
            "المزامنة متوقفة، 12 عملية لم تُرسل",
            SyncSwitchPolicy.pausedBannerText(SyncMode.PAUSED, 12),
        )
        assertNull(SyncSwitchPolicy.pausedBannerText(SyncMode.ENABLED, 12))
        assertNull(SyncSwitchPolicy.pausedBannerText(SyncMode.UNLINKED, 0))
    }

    @Test
    fun alertText_existsOnlyAfterThresholds_andMentionsQueueSize() {
        assertNull(SyncSwitchPolicy.pauseAlertText(PauseSeverity.NONE, 3))
        assertNull(SyncSwitchPolicy.pauseAlertText(PauseSeverity.BANNER, 3))
        assertTrue(SyncSwitchPolicy.pauseAlertText(PauseSeverity.ALERT_24H, 41)!!.contains("41"))
        assertTrue(SyncSwitchPolicy.pauseAlertText(PauseSeverity.ALERT_7D, 41)!!.contains("41"))
    }

    // ---------------------------------------------------------------- العدّ والجدولة

    @Test
    fun unsentOperations_sumsQueueAndOutbox_andIgnoresNegatives() {
        assertEquals(7, SyncSwitchPolicy.unsentOperations(3, 4))
        assertEquals(3, SyncSwitchPolicy.unsentOperations(3, -5))
        assertEquals(0, SyncSwitchPolicy.unsentOperations(-1, -1))
    }

    @Test
    fun maintenance_isThrottled() {
        assertTrue(SyncSwitchPolicy.isMaintenanceDue(null, 1_000L))
        val interval = SyncSwitchPolicy.MAINTENANCE_INTERVAL_MS
        assertFalse(SyncSwitchPolicy.isMaintenanceDue(1_000L, 1_000L + interval - 1))
        assertTrue(SyncSwitchPolicy.isMaintenanceDue(1_000L, 1_000L + interval))
    }

    @Test
    fun clockSkew_warnsBeyondTwoMinutesInEitherDirection() {
        assertFalse(SyncSwitchPolicy.isClockSkewed(null))
        assertFalse(SyncSwitchPolicy.isClockSkewed(0L))
        assertFalse(SyncSwitchPolicy.isClockSkewed(120_000L))
        assertTrue(SyncSwitchPolicy.isClockSkewed(120_001L))
        assertTrue(SyncSwitchPolicy.isClockSkewed(-3_600_000L))
    }

    @Test
    fun scheduleConstants_matchThePlan() {
        assertTrue(SyncSwitchPolicy.FOREGROUND_POLL_INTERVAL_MS in 30_000L..60_000L)
        assertEquals(15L, SyncSwitchPolicy.PERIODIC_INTERVAL_MINUTES)
        assertTrue(SyncSwitchPolicy.CHANGE_DEBOUNCE_MS in 1_000L..10_000L)
    }

    // ---------------------------------------------------------------- «ارفع أولاً»

    @Test
    fun flushBeforeDestructiveChange_onlyWhileEnabled() {
        assertTrue(SyncSwitchPolicy.mayFlushBeforeDestructiveChange(SyncMode.ENABLED))
        assertFalse(SyncSwitchPolicy.mayFlushBeforeDestructiveChange(SyncMode.PAUSED))
        assertFalse(SyncSwitchPolicy.mayFlushBeforeDestructiveChange(SyncMode.UNLINKED))
    }

    @Test
    fun destructiveGate_unlinkedDeviceIsAlwaysAllowed() {
        assertEquals(RestoreGate.Allowed, SyncSwitchPolicy.destructiveGate(SyncMode.UNLINKED, 9, false))
    }

    @Test
    fun destructiveGate_pausedWithUnsentIsBlockedUntilDoubleConfirmed() {
        val blocked = SyncSwitchPolicy.destructiveGate(SyncMode.PAUSED, 5, false)
        assertEquals(RestoreGate.Blocked(5), blocked)

        val forced = SyncSwitchPolicy.destructiveGate(SyncMode.PAUSED, 5, true)
        assertEquals(RestoreGate.ProceedWithLoss(5), forced)
    }

    @Test
    fun destructiveGate_nothingUnsentIsAllowedInAnyJoinedMode() {
        assertEquals(RestoreGate.Allowed, SyncSwitchPolicy.destructiveGate(SyncMode.PAUSED, 0, false))
        assertEquals(RestoreGate.Allowed, SyncSwitchPolicy.destructiveGate(SyncMode.ENABLED, 0, false))
    }

    @Test
    fun destructiveGate_enabledWithLeftoverAfterFailedFlushIsBlocked() {
        assertEquals(RestoreGate.Blocked(2), SyncSwitchPolicy.destructiveGate(SyncMode.ENABLED, 2, false))
    }
}
