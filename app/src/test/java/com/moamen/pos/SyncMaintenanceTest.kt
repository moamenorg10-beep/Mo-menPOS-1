package com.moamen.pos

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import com.moamen.pos.data.AppDatabase
import com.moamen.pos.data.model.Customer
import com.moamen.pos.sync.CleanupReport
import com.moamen.pos.sync.ClockOffsetCalculator
import com.moamen.pos.sync.InMemorySyncTransport
import com.moamen.pos.sync.JoinOutcome
import com.moamen.pos.sync.RestorePreflight
import com.moamen.pos.sync.SyncCleanupPolicy
import com.moamen.pos.sync.SyncCoordinator
import com.moamen.pos.sync.SyncJoinService
import com.moamen.pos.sync.SyncMaintenance
import com.moamen.pos.sync.SyncMergeEngine
import com.moamen.pos.sync.listAllFiles
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.UUID

/**
 * صيانة Drive (المرحلة 7) على النقل في الذاكرة: تنظيف الدفعات المغطاة، واستحقاق اللقطة، و«ارفع أولاً».
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SyncMaintenanceTest {
    private lateinit var dbA: AppDatabase
    private lateinit var sqliteA: SupportSQLiteDatabase
    private lateinit var transport: InMemorySyncTransport

    private val devA = "devA"
    private val devB = "devB"
    private val day = 24L * 60 * 60 * 1000

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        dbA = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
        sqliteA = dbA.openHelper.writableDatabase
        AppDatabase.installTriggers(sqliteA)
        // جهاز جديد بلا متجر؛ lastBatchNo يُضبط في كل اختبار حسب حاجته
        sqliteA.execSQL(
            """
            INSERT OR REPLACE INTO device_info (id, deviceId, deviceCode, branchId, createdAt, storeId, lastBatchNo, applyingRemote, syncEnabled, hlcLast, clockOffsetMs)
            VALUES (1, ?, 'A', NULL, ?, '', 0, 0, 1, 0, 0)
            """.trimIndent(),
            arrayOf<Any>(devA, System.currentTimeMillis()),
        )
        transport = InMemorySyncTransport()
    }

    @After
    fun tearDown() {
        dbA.close()
    }

    // ---------------------------------------------------------------- مساعدات

    private fun joinService(): SyncJoinService = SyncJoinService(dbA, transport, appVersionCode = 10, claimRetryDelayMs = 0L)

    private fun maintenance(nowMs: () -> Long = { System.currentTimeMillis() }): SyncMaintenance = SyncMaintenance(dbA, transport, nowMs)

    private suspend fun uploadBatch(
        device: String,
        batchNo: Long,
    ) {
        transport.uploadFile(SyncCoordinator.batchFileName(device, batchNo), byteArrayOf(1), "application/gzip")
    }

    private suspend fun countFiles(name: String): Int = transport.findFilesByName(name).size

    private suspend fun addCustomer(name: String) {
        dbA.posDao().insertCustomer(
            Customer(name = name, phone = "01000000000", address = "العنوان", uuid = UUID.randomUUID().toString()),
        )
    }

    // ---------------------------------------------------------------- اسم الدفعة

    @Test
    fun parseBatchFileName_roundTripsNamesWithUnderscores() {
        assertEquals(
            Pair("dev_a_b", 12L),
            SyncCoordinator.parseBatchFileName(SyncCoordinator.batchFileName("dev_a_b", 12L)),
        )
        assertNull(SyncCoordinator.parseBatchFileName("snap_store_x_devA_1.json.gz"))
    }

    // ---------------------------------------------------------------- التنظيف

    @Test
    fun cleanup_deletesBatchesCoveredBySnapshotAndOlderThanRetention_keepsTheRest(): Unit =
        runBlocking {
            // اللقطة تغطي دفعات devA حتى 3
            sqliteA.execSQL("UPDATE device_info SET lastBatchNo = 3 WHERE id = 1")
            val created = joinService().joinOrCreate(0L) as JoinOutcome.Ready
            for (n in 1L..4L) uploadBatch(devA, n)
            uploadBatch(devB, 1L)

            val later = System.currentTimeMillis() + SyncCleanupPolicy.BATCH_RETENTION_MS + day
            val report = maintenance { later }.cleanup(created.storeId)

            assertEquals(CleanupReport(batchesDeleted = 3, snapshotsDeleted = 0), report)
            for (n in 1L..3L) assertEquals(0, countFiles(SyncCoordinator.batchFileName(devA, n)))
            assertEquals(1, countFiles(SyncCoordinator.batchFileName(devA, 4L)))
            assertEquals(1, countFiles(SyncCoordinator.batchFileName(devB, 1L)))
        }

    @Test
    fun cleanup_withoutSnapshot_deletesNothing(): Unit =
        runBlocking {
            uploadBatch(devA, 1L)

            val report = maintenance { System.currentTimeMillis() + 90 * day }.cleanup("store_none")

            assertEquals(CleanupReport(0, 0), report)
            assertEquals(1, countFiles(SyncCoordinator.batchFileName(devA, 1L)))
        }

    // ---------------------------------------------------------------- استحقاق اللقطة

    @Test
    fun snapshotIsDue_whenNoSnapshotExists(): Unit =
        runBlocking {
            assertTrue(maintenance().isSnapshotDue("store_none"))
        }

    @Test
    fun snapshotNotDueRightAfterCreation_andDueOnceTwoHundredBatchesFollow(): Unit =
        runBlocking {
            val created = joinService().joinOrCreate(0L) as JoinOutcome.Ready
            assertFalse(maintenance().isSnapshotDue(created.storeId))

            // الدفعات بعد اللقطة تأتي بوقت Drive أحدث منها
            delay(5)
            for (n in 1L..199L) uploadBatch(devA, n)
            assertFalse(maintenance().isSnapshotDue(created.storeId))

            uploadBatch(devA, 200L)
            assertTrue(maintenance().isSnapshotDue(created.storeId))
        }

    @Test
    fun runMaintenance_writesSnapshotWhenDue_andLeavesOneSnapshot(): Unit =
        runBlocking {
            val report = maintenance().runMaintenance("store_x", devA)

            assertTrue(report.snapshotWritten)
            assertEquals(1, transport.listAllFiles(SyncJoinService.snapshotPrefix("store_x")).size)
            assertEquals(CleanupReport(0, 0), report.cleanup)
        }

    // ---------------------------------------------------------------- ارفع أولاً

    @Test
    fun restorePreflight_countsUnsent_whenUploadFails_thenZeroAfterRetry(): Unit =
        runBlocking {
            val created = joinService().joinOrCreate(0L) as JoinOutcome.Ready
            val coordinator =
                SyncCoordinator(
                    sqliteA,
                    SyncMergeEngine(dbA),
                    transport,
                    ClockOffsetCalculator(),
                    created.storeId,
                    devA,
                ) { System.currentTimeMillis() }
            val preflight = RestorePreflight(coordinator, sqliteA)

            addCustomer("عميل غير مرفوع")
            transport.setFailUpload(true)
            assertTrue(preflight.flushAndCountUnsent() > 0)

            transport.setFailUpload(false)
            assertEquals(0, preflight.flushAndCountUnsent())
        }
}
