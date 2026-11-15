package com.moamen.pos

import com.moamen.pos.sync.CLOCK_SHIFT_THRESHOLD_MS
import com.moamen.pos.sync.ClaimDecision
import com.moamen.pos.sync.DeviceCodeClaim
import com.moamen.pos.sync.DeviceCodeClaims
import com.moamen.pos.sync.JoinClockPolicy
import com.moamen.pos.sync.RemoteFileInfo
import com.moamen.pos.sync.RestoreGate
import com.moamen.pos.sync.RestoreSafetyPolicy
import com.moamen.pos.sync.SNAPSHOT_EVERY_BATCHES
import com.moamen.pos.sync.SNAPSHOT_MAX_AGE_MS
import com.moamen.pos.sync.SYNC_FORMAT_VERSION
import com.moamen.pos.sync.SnapshotPolicy
import com.moamen.pos.sync.StoreCompatibility
import com.moamen.pos.sync.StoreDescriptor
import com.moamen.pos.sync.checkStoreCompatibility
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * اختبارات قواعد الانضمام واللقطات والاستعادة (المرحلة 7). Robolectric لأن store.json يستعمل org.json الخاص بأندرويد.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SyncJoinPolicyTest {
    // ---------------------------------------------------------------- store.json

    @Test
    fun storeDescriptor_roundTripsThroughJson() {
        val store = StoreDescriptor("store_main", SYNC_FORMAT_VERSION, 3)
        assertEquals(store, StoreDescriptor.fromJson(store.toJson()))
    }

    @Test
    fun storeDescriptor_rejectsCorruptOrIncompleteJson() {
        assertNull(StoreDescriptor.fromJson("{not json"))
        assertNull(StoreDescriptor.fromJson("""{"formatVersion":1}"""))
        assertNull(StoreDescriptor.fromJson("""{"storeId":"s"}"""))
    }

    @Test
    fun storeCompatibility_formatNewerThanApp_stopsWithUpdateMessage() {
        val newer = StoreDescriptor("s", SYNC_FORMAT_VERSION + 1, 1)
        assertTrue(checkStoreCompatibility(newer, appVersionCode = 99) is StoreCompatibility.FormatTooNew)
    }

    @Test
    fun storeCompatibility_appTooOld_isReported() {
        val store = StoreDescriptor("s", SYNC_FORMAT_VERSION, 5)
        assertTrue(checkStoreCompatibility(store, appVersionCode = 4) is StoreCompatibility.AppTooOld)
        assertTrue(checkStoreCompatibility(store, appVersionCode = 5) is StoreCompatibility.Compatible)
    }

    @Test
    fun pickOldestStoreFile_usesEarliestCreatedTime_thenSmallestId() {
        val files =
            listOf(
                RemoteFileInfo("b", "store.json", 10, createdTime = 200),
                RemoteFileInfo("c", "store.json", 10, createdTime = 100),
                RemoteFileInfo("a", "store.json", 10, createdTime = 100),
            )
        assertEquals("a", StoreDescriptor.pickOldest(files)?.id)
        assertNull(StoreDescriptor.pickOldest(emptyList()))
    }

    // ---------------------------------------------------------------- مطالبة الرمز

    @Test
    fun claimFileName_parsesBackToSameClaim() {
        val name = DeviceCodeClaims.fileName('B', "dev_1")
        assertEquals(DeviceCodeClaim('B', "dev_1", 42L), DeviceCodeClaims.parse(name, 42L))
        assertNull(DeviceCodeClaims.parse("claim_bb_dev", 1L))
        assertNull(DeviceCodeClaims.parse("log_dev_00000001.json.gz", 1L))
    }

    @Test
    fun claimWinner_isEarliestServerTime_tieGoesToSmallestDeviceId() {
        val claims =
            listOf(
                DeviceCodeClaim('A', "dev_z", 100),
                DeviceCodeClaim('A', "dev_b", 200),
                DeviceCodeClaim('A', "dev_a", 100),
            )
        assertEquals("dev_a", DeviceCodeClaims.winner(claims)?.deviceId)
    }

    @Test
    fun claimDecision_winnerLoserAndNotVisibleYet() {
        val claims =
            listOf(
                DeviceCodeClaim('A', "dev_1", 100),
                DeviceCodeClaim('A', "dev_2", 300),
            )
        assertTrue(DeviceCodeClaims.decide('A', "dev_1", claims) is ClaimDecision.Won)

        val loser = DeviceCodeClaims.decide('A', "dev_2", claims)
        assertEquals(ClaimDecision.Lost('A', "dev_1"), loser)

        // مطالبتي لم تظهر بعد في القائمة: لا أحكم، أعيد القراءة
        assertEquals(ClaimDecision.NotVisibleYet, DeviceCodeClaims.decide('A', "dev_3", claims))
    }

    @Test
    fun claimDecision_ignoresClaimsForOtherCodes() {
        val claims =
            listOf(
                DeviceCodeClaim('A', "dev_1", 100),
                DeviceCodeClaim('B', "dev_2", 50),
            )
        assertEquals(ClaimDecision.Won('B'), DeviceCodeClaims.decide('B', "dev_2", claims))
    }

    @Test
    fun nextCode_walksAlphabetAndStopsAtZ() {
        assertEquals('B', DeviceCodeClaims.nextCode('A'))
        assertEquals('Z', DeviceCodeClaims.nextCode('Y'))
        assertNull(DeviceCodeClaims.nextCode('Z'))
    }

    // ---------------------------------------------------------------- اللقطات

    @Test
    fun snapshotDue_byBatchCountOrAge_whicheverFirst() {
        assertTrue(!SnapshotPolicy.isDue(SNAPSHOT_EVERY_BATCHES - 1, lastSnapshotAgeMs = 0L))
        assertTrue(SnapshotPolicy.isDue(SNAPSHOT_EVERY_BATCHES, lastSnapshotAgeMs = 0L))
        assertTrue(SnapshotPolicy.isDue(0, lastSnapshotAgeMs = SNAPSHOT_MAX_AGE_MS))
    }

    @Test
    fun deviceWithGapInBatches_mustRebuildFromSnapshot() {
        // آخر دفعة طبّقها: 5، وأقدم دفعة باقية على Drive: 7، فالدفعة 6 حُذفت
        assertTrue(SnapshotPolicy.mustRebuildFromSnapshot(lastBatchApplied = 5, oldestRemainingBatch = 7))
        // لا فجوة: الدفعة 6 موجودة في الباقي فيكمل من الدفعات
        assertTrue(!SnapshotPolicy.mustRebuildFromSnapshot(lastBatchApplied = 6, oldestRemainingBatch = 7))
        // لا دفعات باقية: لا حكم
        assertTrue(!SnapshotPolicy.mustRebuildFromSnapshot(lastBatchApplied = 5, oldestRemainingBatch = null))
    }

    // ---------------------------------------------------------------- ساعة الانضمام

    @Test
    fun clockOffset_shiftsOnlyWhenBeyondThreshold() {
        assertEquals(0L, JoinClockPolicy.hlcShiftFor(CLOCK_SHIFT_THRESHOLD_MS))
        assertEquals(0L, JoinClockPolicy.hlcShiftFor(60_000L))
        assertEquals(3 * 60_000L, JoinClockPolicy.hlcShiftFor(3 * 60_000L))
        assertEquals(-3 * 60_000L, JoinClockPolicy.hlcShiftFor(-3 * 60_000L))
    }

    // ---------------------------------------------------------------- الاستعادة

    @Test
    fun restore_allowedWhenNothingUnsent() {
        assertEquals(RestoreGate.Allowed, RestoreSafetyPolicy.evaluate(unsentOperations = 0, managerConfirmedTwice = false))
    }

    @Test
    fun restore_blockedWithCountUntilDoubleConfirmed() {
        assertEquals(RestoreGate.Blocked(3), RestoreSafetyPolicy.evaluate(3, managerConfirmedTwice = false))
        assertEquals(RestoreGate.ProceedWithLoss(3), RestoreSafetyPolicy.evaluate(3, managerConfirmedTwice = true))
    }
}
