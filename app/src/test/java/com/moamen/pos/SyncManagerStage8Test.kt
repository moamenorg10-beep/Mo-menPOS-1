package com.moamen.pos

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import com.moamen.pos.data.AppDatabase
import com.moamen.pos.data.model.AuditAction
import com.moamen.pos.data.model.Customer
import com.moamen.pos.sync.CycleOutcome
import com.moamen.pos.sync.EnableStep
import com.moamen.pos.sync.GuardedResult
import com.moamen.pos.sync.IdentityReset
import com.moamen.pos.sync.InMemorySyncTransport
import com.moamen.pos.sync.JoinResult
import com.moamen.pos.sync.SkipReason
import com.moamen.pos.sync.SyncManager
import com.moamen.pos.sync.SyncMode
import com.moamen.pos.sync.SyncScheduling
import com.moamen.pos.sync.SyncTrigger
import com.moamen.pos.sync.ToggleResult
import com.moamen.pos.sync.WorkerVerdict
import com.moamen.pos.sync.runWorkerCycles
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.UUID

/**
 * المرحلة 8 على النقل في الذاكرة: مفتاح التفعيل والتعطيل، استمرار الالتقاط أثناء الإيقاف، الاستئناف،
 * حارس «ارفع أولاً» على الاستعادة، وتصفير الهوية، وقياس الساعة.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SyncManagerStage8Test {
    private class RecordingScheduling : SyncScheduling {
        var soonRequests = 0
        var periodicStarts = 0
        var cancellations = 0

        override fun requestSyncSoon() {
            soonRequests++
        }

        override fun startPeriodic() {
            periodicStarts++
        }

        override fun cancelAll() {
            cancellations++
        }
    }

    private lateinit var db: AppDatabase
    private lateinit var sqlite: SupportSQLiteDatabase
    private lateinit var transport: InMemorySyncTransport
    private lateinit var scheduling: RecordingScheduling
    private lateinit var scope: CoroutineScope
    private lateinit var manager: SyncManager

    private val deviceId = "devA"

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
        sqlite = db.openHelper.writableDatabase
        // قاعدة الذاكرة بلا callback التطبيق، فمشغّلات الالتقاط (sync_queue وhlc) تُثبَّت صراحةً كما في SyncCaptureStage2Test
        AppDatabase.installTriggers(sqlite)
        // جهاز جديد غير مرتبط بمتجر
        sqlite.execSQL(
            """
            INSERT OR REPLACE INTO device_info (id, deviceId, deviceCode, branchId, createdAt, storeId, lastBatchNo, applyingRemote, syncEnabled, hlcLast, clockOffsetMs)
            VALUES (1, ?, 'A', NULL, ?, '', 0, 0, 0, 0, 0)
            """.trimIndent(),
            arrayOf<Any>(deviceId, System.currentTimeMillis()),
        )
        transport = InMemorySyncTransport()
        scheduling = RecordingScheduling()
        scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        manager = newManager(transport)
    }

    @After
    fun tearDown() {
        scope.cancel()
        db.close()
    }

    private fun newManager(t: InMemorySyncTransport) =
        SyncManager(
            db = db,
            auth = null,
            appVersionCode = 1,
            transportFactory = { t },
            scheduling = scheduling,
            scope = scope,
        )

    // ---------------------------------------------------------------- مساعدات

    private suspend fun addCustomer(name: String): String {
        val uuid = UUID.randomUUID().toString()
        db.posDao().insertCustomer(
            Customer(name = name, phone = "0100${name.hashCode().toString().takeLast(7)}", address = "عنوان", uuid = uuid),
        )
        return uuid
    }

    private fun scalarInt(sql: String): Int = sqlite.query(sql).use { if (it.moveToFirst()) it.getInt(0) else 0 }

    private fun scalarString(sql: String): String = sqlite.query(sql).use { if (it.moveToFirst()) it.getString(0) ?: "" else "" }

    private suspend fun joinAsFirstDevice() {
        val result = manager.joinOrCreate(null)
        assertTrue("الانضمام الأول: $result", result is JoinResult.Joined)
    }

    // ---------------------------------------------------------------- الحالة والتفعيل

    @Test
    fun enable_onUnlinkedDevice_asksForJoin(): Unit =
        runBlocking {
            assertEquals(SyncMode.UNLINKED, manager.currentMode())
            val result = manager.setEnabled(true, null)
            assertEquals(ToggleResult.NeedsStep(EnableStep.NEEDS_JOIN), result)
            assertEquals(SyncMode.UNLINKED, manager.currentMode())
        }

    @Test
    fun disable_onUnlinkedDevice_changesNothing(): Unit =
        runBlocking {
            assertEquals(ToggleResult.AlreadyInState, manager.setEnabled(false, null))
        }

    @Test
    fun joinFirstDevice_enablesSyncAndSchedulesWork(): Unit =
        runBlocking {
            joinAsFirstDevice()
            assertEquals(SyncMode.ENABLED, manager.currentMode())
            assertTrue(scheduling.periodicStarts >= 1)
            assertTrue(scheduling.soonRequests >= 1)
            assertEquals(1, scalarInt("SELECT COUNT(*) FROM audit_log WHERE action = '${AuditAction.SYNC_JOIN}'"))
        }

    // ---------------------------------------------------------------- التعطيل: لا شبكة، والالتقاط مستمر

    @Test
    fun disable_stopsNetwork_butKeepsCapturingChanges(): Unit =
        runBlocking {
            joinAsFirstDevice()
            val filesAfterJoin = transport.listFiles(null, 100, null).files.size

            assertEquals(ToggleResult.Disabled, manager.setEnabled(false, null))
            assertEquals(SyncMode.PAUSED, manager.currentMode())
            assertTrue("يُلغى العمل المجدول عند التعطيل", scheduling.cancellations >= 1)
            assertEquals(1, scalarInt("SELECT COUNT(*) FROM audit_log WHERE action = '${AuditAction.SYNC_DISABLE}'"))

            val queueBefore = scalarInt("SELECT COUNT(*) FROM sync_queue")
            addCustomer("عميل أثناء الإيقاف")
            assertTrue("الالتقاط يستمر أثناء الإيقاف", scalarInt("SELECT COUNT(*) FROM sync_queue") > queueBefore)

            val outcome = manager.runCycle(SyncTrigger.MANUAL)
            assertEquals(CycleOutcome.Skipped(SkipReason.NOT_ENABLED), outcome)
            assertEquals("لا يخرج أي ملف أثناء الإيقاف", filesAfterJoin, transport.listFiles(null, 100, null).files.size)
            assertTrue(manager.unsentNow() > 0)
        }

    @Test
    fun planExcludingSync_skipsCycles_butKeepsQueuedChanges(): Unit =
        runBlocking {
            joinAsFirstDevice()
            addCustomer("c1")
            val queued = manager.unsentNow()
            assertTrue(queued > 0)

            manager.planAllowsSync = { false }
            assertEquals(CycleOutcome.Skipped(SkipReason.PLAN_EXCLUDED), manager.runCycle(SyncTrigger.MANUAL))
            assertEquals("no data is dropped when the plan excludes sync", queued, manager.unsentNow())

            manager.planAllowsSync = { true }
            assertTrue(manager.runCycle(SyncTrigger.MANUAL) is CycleOutcome.Done)
        }

    @Test
    fun resume_afterPause_uploadsEverythingQueued(): Unit =
        runBlocking {
            joinAsFirstDevice()
            manager.setEnabled(false, null)
            addCustomer("عميل 1")
            addCustomer("عميل 2")
            assertTrue(manager.unsentNow() > 0)

            assertEquals(ToggleResult.Enabled, manager.setEnabled(true, null))
            assertEquals(SyncMode.ENABLED, manager.currentMode())
            assertEquals(1, scalarInt("SELECT COUNT(*) FROM audit_log WHERE action = '${AuditAction.SYNC_ENABLE}'"))

            val outcome = manager.runCycle(SyncTrigger.RESUMED)
            assertTrue(outcome is CycleOutcome.Done)
            outcome as CycleOutcome.Done
            assertEquals(null, outcome.result.error)
            assertTrue(outcome.result.pushedBatches >= 1)
            assertEquals(0, manager.unsentNow())

            val logFiles = transport.listFiles("log_${deviceId}_", 100, null).files
            assertTrue("دفعة الجهاز على Drive", logFiles.isNotEmpty())
        }

    @Test
    fun workerCycles_whilePaused_doNothingAndDoNotRetry(): Unit =
        runBlocking {
            joinAsFirstDevice()
            manager.setEnabled(false, null)
            assertEquals(WorkerVerdict.DONE, manager.runWorkerCycles())
        }

    @Test
    fun workerCycles_afterSuccessfulCycle_isDone(): Unit =
        runBlocking {
            joinAsFirstDevice()
            addCustomer("عميل")
            assertEquals(WorkerVerdict.DONE, manager.runWorkerCycles())
            assertEquals(0, manager.unsentNow())
        }

    // ---------------------------------------------------------------- «ارفع أولاً»

    @Test
    fun destructive_pausedWithUnsent_isBlockedUntilDoubleConfirmed(): Unit =
        runBlocking {
            joinAsFirstDevice()
            manager.setEnabled(false, null)
            addCustomer("لم يُرفع")
            val unsent = manager.unsentNow()
            assertTrue(unsent > 0)
            val storeBefore = scalarString("SELECT storeId FROM device_info WHERE id = 1")

            var ran = false
            val blocked = manager.guardedDestructive(false, null, "استعادة", IdentityReset.NEW_DEVICE) { ran = true }
            assertEquals(GuardedResult.Blocked(unsent), blocked)
            assertFalse("لا تُنفَّذ العملية عند المنع", ran)
            assertEquals("الهوية لا تتغير عند المنع", storeBefore, scalarString("SELECT storeId FROM device_info WHERE id = 1"))

            val forced =
                manager.guardedDestructive(true, null, "استعادة", IdentityReset.NEW_DEVICE) {
                    ran = true
                    7
                }
            assertEquals(GuardedResult.Done(7), forced)
            assertTrue(ran)
            assertEquals(1, scalarInt("SELECT COUNT(*) FROM audit_log WHERE action = '${AuditAction.SYNC_UNSENT_LOSS_CONFIRMED}'"))
        }

    @Test
    fun destructive_newDeviceReset_clearsStoreQueueAndChangesDeviceId(): Unit =
        runBlocking {
            joinAsFirstDevice()
            manager.setEnabled(false, null)
            addCustomer("سيُفقد")

            manager.guardedDestructive(true, null, "استعادة", IdentityReset.NEW_DEVICE) { }

            assertEquals("", scalarString("SELECT storeId FROM device_info WHERE id = 1"))
            assertEquals(0, scalarInt("SELECT syncEnabled FROM device_info WHERE id = 1"))
            assertNotEquals(deviceId, scalarString("SELECT deviceId FROM device_info WHERE id = 1"))
            assertEquals(0, scalarInt("SELECT lastBatchNo FROM device_info WHERE id = 1"))
            assertEquals(0, scalarInt("SELECT COUNT(*) FROM sync_queue"))
            assertEquals(0, scalarInt("SELECT COUNT(*) FROM sync_outbox"))
            assertEquals(0, scalarInt("SELECT COUNT(*) FROM sync_peers"))
            assertEquals(SyncMode.UNLINKED, manager.currentMode())
        }

    @Test
    fun destructive_withNothingUnsent_runsAndStopsCaptureDuringBlock(): Unit =
        runBlocking {
            joinAsFirstDevice()
            manager.runCycle(SyncTrigger.MANUAL)
            assertEquals(0, manager.unsentNow())

            var queueInsideBlock = -1
            val result =
                manager.guardedDestructive(false, null, "استعادة", IdentityReset.NEW_DEVICE) {
                    // ما يفعله مسح الاستعادة وإدراجها لا يُلتقط كتغيير ينتشر على بقية المتجر
                    addCustomer("مستعاد")
                    queueInsideBlock = scalarInt("SELECT COUNT(*) FROM sync_queue")
                    1
                }
            assertEquals(GuardedResult.Done(1), result)
            assertEquals(0, queueInsideBlock)
        }

    @Test
    fun destructive_onUnlinkedDevice_justRuns(): Unit =
        runBlocking {
            val result = manager.guardedDestructive(false, null, "استعادة", IdentityReset.NEW_DEVICE) { "ok" }
            assertEquals(GuardedResult.Done("ok"), result)
        }

    @Test
    fun destructive_failingBlock_leavesIdentityAndCaptureFlagIntact(): Unit =
        runBlocking {
            joinAsFirstDevice()
            manager.runCycle(SyncTrigger.MANUAL)
            val storeBefore = scalarString("SELECT storeId FROM device_info WHERE id = 1")

            val thrown =
                try {
                    manager.guardedDestructive(false, null, "استعادة", IdentityReset.NEW_DEVICE) {
                        throw IllegalStateException("فشل الاستعادة")
                    }
                    false
                } catch (_: IllegalStateException) {
                    true
                }
            assertTrue(thrown)
            assertEquals(storeBefore, scalarString("SELECT storeId FROM device_info WHERE id = 1"))
            assertEquals("يعود الالتقاط بعد الفشل", 0, scalarInt("SELECT applyingRemote FROM device_info WHERE id = 1"))
            assertEquals(SyncMode.ENABLED, manager.currentMode())
        }

    @Test
    fun leaveStore_keepsDeviceIdAndLocalData(): Unit =
        runBlocking {
            joinAsFirstDevice()
            addCustomer("يبقى")
            manager.runCycle(SyncTrigger.MANUAL)

            assertEquals(GuardedResult.Done(Unit), manager.leaveStore(null, false))

            assertEquals(SyncMode.UNLINKED, manager.currentMode())
            assertEquals(deviceId, scalarString("SELECT deviceId FROM device_info WHERE id = 1"))
            assertEquals(1, scalarInt("SELECT COUNT(*) FROM customers WHERE name = 'يبقى'"))
            assertEquals(1, scalarInt("SELECT COUNT(*) FROM audit_log WHERE action = '${AuditAction.SYNC_LEAVE}'"))
        }

    // ---------------------------------------------------------------- الساعة

    @Test
    fun cycle_persistsMeasuredClockOffsetForHlcTriggers(): Unit =
        runBlocking {
            val drifting = InMemorySyncTransport(timeDriftMs = 60_000L)
            val driftManager = newManager(drifting)

            val joined = driftManager.joinOrCreate(null)
            assertTrue(joined is JoinResult.Joined)

            val stored =
                sqlite.query("SELECT clockOffsetMs FROM device_info WHERE id = 1").use {
                    it.moveToFirst()
                    it.getLong(0)
                }
            // الفرق المقيس نحو +60 ثانية (هامش للقياس)، دون عتبة الإزاحة الأولى (دقيقتان)
            assertTrue("الإزاحة المحفوظة: $stored", stored in 55_000L..65_000L)
        }
}
