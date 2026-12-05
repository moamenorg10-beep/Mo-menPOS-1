package com.moamen.pos

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import com.moamen.pos.data.AppDatabase
import com.moamen.pos.data.model.Customer
import com.moamen.pos.sync.ClockOffsetCalculator
import com.moamen.pos.sync.InMemorySyncTransport
import com.moamen.pos.sync.JoinOutcome
import com.moamen.pos.sync.SYNC_FORMAT_VERSION
import com.moamen.pos.sync.StoreCompatibility
import com.moamen.pos.sync.StoreDescriptor
import com.moamen.pos.sync.SyncCoordinator
import com.moamen.pos.sync.SyncJoinService
import com.moamen.pos.sync.SyncMergeEngine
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
 * اختبارات الانضمام إلى متجر وإنشائه (المرحلة 7) على النقل في الذاكرة.
 * كل جهاز قاعدة Room مستقلة، والمشترك بينهما هو [InMemorySyncTransport] وحده.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SyncJoinServiceTest {
    private lateinit var dbA: AppDatabase
    private lateinit var dbB: AppDatabase
    private lateinit var sqliteA: SupportSQLiteDatabase
    private lateinit var sqliteB: SupportSQLiteDatabase
    private lateinit var transport: InMemorySyncTransport

    private val devA = "devA"
    private val devB = "devB"

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        dbA = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
        dbB = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
        sqliteA = dbA.openHelper.writableDatabase
        sqliteB = dbB.openHelper.writableDatabase
        AppDatabase.installTriggers(sqliteA)
        AppDatabase.installTriggers(sqliteB)

        // جهاز جديد: بلا متجر، ورمز الفاتورة الافتراضي A
        setFreshDevice(sqliteA, devA)
        setFreshDevice(sqliteB, devB)

        transport = InMemorySyncTransport()
    }

    @After
    fun tearDown() {
        dbA.close()
        dbB.close()
    }

    // ---------------------------------------------------------------- مساعدات

    private fun setFreshDevice(
        sqlite: SupportSQLiteDatabase,
        deviceId: String,
    ) {
        sqlite.execSQL(
            """
            INSERT OR REPLACE INTO device_info (id, deviceId, deviceCode, branchId, createdAt, storeId, lastBatchNo, applyingRemote, syncEnabled, hlcLast, clockOffsetMs)
            VALUES (1, ?, 'A', NULL, ?, '', 0, 0, 1, 0, 0)
            """.trimIndent(),
            arrayOf<Any>(deviceId, System.currentTimeMillis()),
        )
    }

    private fun joinService(db: AppDatabase): SyncJoinService = SyncJoinService(db, transport, appVersionCode = 10, claimRetryDelayMs = 0L)

    private fun coordinatorFor(
        db: AppDatabase,
        deviceId: String,
        storeId: String,
    ): SyncCoordinator =
        SyncCoordinator(
            db.openHelper.writableDatabase,
            SyncMergeEngine(db),
            transport,
            ClockOffsetCalculator(),
            storeId,
            deviceId,
        ) { System.currentTimeMillis() }

    private suspend fun addCustomer(
        db: AppDatabase,
        name: String,
    ): String {
        val uuid = UUID.randomUUID().toString()
        db.posDao().insertCustomer(Customer(name = name, phone = "01000000000", address = "العنوان", uuid = uuid))
        return uuid
    }

    private fun customerName(
        sqlite: SupportSQLiteDatabase,
        uuid: String,
    ): String? =
        sqlite.query("SELECT name FROM customers WHERE uuid = ?", arrayOf(uuid)).use {
            if (it.moveToFirst()) it.getString(0) else null
        }

    private fun storeIdOf(sqlite: SupportSQLiteDatabase): String =
        sqlite.query("SELECT storeId FROM device_info WHERE id = 1").use {
            if (it.moveToFirst()) it.getString(0) ?: "" else ""
        }

    private fun peerPointer(
        sqlite: SupportSQLiteDatabase,
        deviceId: String,
    ): Long? =
        sqlite.query("SELECT lastBatchApplied FROM sync_peers WHERE deviceId = ?", arrayOf(deviceId)).use {
            if (it.moveToFirst()) it.getLong(0) else null
        }

    private fun hlcOf(
        sqlite: SupportSQLiteDatabase,
        uuid: String,
    ): Long =
        sqlite.query("SELECT hlc FROM customers WHERE uuid = ?", arrayOf(uuid)).use {
            if (it.moveToFirst()) it.getLong(0) else -1L
        }

    private fun clockOffsetOf(sqlite: SupportSQLiteDatabase): Long =
        sqlite.query("SELECT clockOffsetMs FROM device_info WHERE id = 1").use {
            if (it.moveToFirst()) it.getLong(0) else 0L
        }

    private fun rowCount(
        sqlite: SupportSQLiteDatabase,
        sql: String,
    ): Int = sqlite.query(sql).use { if (it.moveToFirst()) it.getInt(0) else 0 }

    // ---------------------------------------------------------------- إنشاء المتجر

    @Test
    fun firstDevice_createsStore_uploadsSnapshotAndStoreFile_andTakesCodeA(): Unit =
        runBlocking {
            addCustomer(dbA, "عميل أول")

            val outcome = joinService(dbA).joinOrCreate(clockOffsetMs = 0L)

            assertTrue(outcome is JoinOutcome.Ready)
            val ready = outcome as JoinOutcome.Ready
            assertTrue(ready.createdStore)
            assertEquals('A', ready.deviceCode)
            assertEquals(ready.storeId, storeIdOf(sqliteA))
            assertEquals(1, transport.findFilesByName("store.json").size)
            assertEquals(1, transport.listFiles(prefix = SyncJoinService.snapshotPrefix(ready.storeId)).files.size)
        }

    @Test
    fun alreadyJoinedDevice_joinAgain_isIdempotent_andCreatesNoSecondStore(): Unit =
        runBlocking {
            addCustomer(dbA, "عميل")
            val first = joinService(dbA).joinOrCreate(0L) as JoinOutcome.Ready

            val again = joinService(dbA).joinOrCreate(0L) as JoinOutcome.Ready

            assertFalse(again.createdStore)
            assertEquals(first.storeId, again.storeId)
            assertEquals('A', again.deviceCode)
            assertEquals(1, transport.findFilesByName("store.json").size)
        }

    // ---------------------------------------------------------------- الانضمام

    @Test
    fun secondDevice_joins_getsSnapshotData_takesCodeB_andKeepsOtherPeerIndicators(): Unit =
        runBlocking {
            val uuid = addCustomer(dbA, "عميل أول")
            // جهاز ثالث كان عند الكاتب مؤشره 7: يجب أن يصل إلى الجهاز الجديد كما هو
            sqliteA.execSQL("INSERT INTO sync_peers (deviceId, deviceCode, lastBatchApplied, lastSeenAt) VALUES ('devC', 'C', 7, 0)")
            val created = joinService(dbA).joinOrCreate(0L) as JoinOutcome.Ready

            val outcome = joinService(dbB).joinOrCreate(0L)

            assertTrue(outcome is JoinOutcome.Ready)
            val joined = outcome as JoinOutcome.Ready
            assertFalse(joined.createdStore)
            assertEquals('B', joined.deviceCode)
            assertEquals(created.storeId, joined.storeId)
            assertEquals(created.storeId, storeIdOf(sqliteB))
            assertEquals("عميل أول", customerName(sqliteB, uuid))
            assertEquals(7L, peerPointer(sqliteB, "devC"))
        }

    @Test
    fun afterJoin_creatorNextBatch_isPulledOnce_andSnapshotIsNotReapplied(): Unit =
        runBlocking {
            val before = addCustomer(dbA, "عميل قبل الانضمام")
            val created = joinService(dbA).joinOrCreate(0L) as JoinOutcome.Ready
            val joined = joinService(dbB).joinOrCreate(0L) as JoinOutcome.Ready

            val after = addCustomer(dbA, "عميل بعد الانضمام")
            val pushed = coordinatorFor(dbA, devA, created.storeId).performSyncCycle()
            assertEquals(1, pushed.pushedBatches)
            assertNull(pushed.error)

            val pulled = coordinatorFor(dbB, devB, joined.storeId).performSyncCycle()
            assertEquals(1, pulled.pulledBatches)
            assertNull(pulled.error)

            assertEquals("عميل قبل الانضمام", customerName(sqliteB, before))
            assertEquals("عميل بعد الانضمام", customerName(sqliteB, after))
            assertEquals(1L, peerPointer(sqliteB, devA))
            // الصف الذي في اللقطة يظهر مرة واحدة فقط بعد الدفعة التالية
            assertEquals(1, rowCount(sqliteB, "SELECT COUNT(*) FROM customers WHERE uuid = '$before'"))
        }

    // ---------------------------------------------------------------- الرفض والانتظار (لا كتابة محلية)

    @Test
    fun storeWithNewerFormat_refusesJoin_andWritesNothingLocally(): Unit =
        runBlocking {
            transport.uploadFile(
                "store.json",
                StoreDescriptor("store_future", SYNC_FORMAT_VERSION + 1, 1).toJson().toByteArray(Charsets.UTF_8),
                "application/json",
            )

            val outcome = joinService(dbB).joinOrCreate(0L)

            assertTrue(outcome is JoinOutcome.Refused)
            assertTrue((outcome as JoinOutcome.Refused).compatibility is StoreCompatibility.FormatTooNew)
            assertEquals("", storeIdOf(sqliteB))
            assertTrue(transport.listFiles(prefix = "claim_").files.isEmpty())
            assertEquals(0, rowCount(sqliteB, "SELECT COUNT(*) FROM sync_state"))
        }

    @Test
    fun storeWithoutSnapshotYet_returnsNotVisible_andWritesNoStoreIdentity(): Unit =
        runBlocking {
            transport.uploadFile(
                "store.json",
                StoreDescriptor("store_y", SYNC_FORMAT_VERSION, 1).toJson().toByteArray(Charsets.UTF_8),
                "application/json",
            )

            val outcome = joinService(dbB).joinOrCreate(0L)

            assertEquals(JoinOutcome.SnapshotNotYetVisible, outcome)
            assertEquals("", storeIdOf(sqliteB))
            assertTrue(transport.listFiles(prefix = "claim_").files.isEmpty())
        }

    @Test
    fun deviceAlreadyInAnotherStore_isNotSwitched_andNothingIsWritten(): Unit =
        runBlocking {
            joinService(dbA).joinOrCreate(0L)
            sqliteB.execSQL("UPDATE device_info SET storeId = 'store_other' WHERE id = 1")

            val outcome = joinService(dbB).joinOrCreate(0L)

            assertEquals(JoinOutcome.AlreadyInAnotherStore("store_other"), outcome)
            assertEquals("store_other", storeIdOf(sqliteB))
            assertTrue(transport.listFiles(prefix = "claim_").files.none { it.name.endsWith("_$devB") })
        }

    // ---------------------------------------------------------------- إزاحة الساعة

    @Test
    fun clockOffset_shiftsLocalHlcOnce_evenWhenJoinRunsAgain(): Unit =
        runBlocking {
            val uuid = addCustomer(dbA, "عميل")
            // نضبط الختم يدوياً بوضع الدفعات البعيدة حتى لا تُكتب المشغّلات فوقه
            sqliteA.execSQL("UPDATE device_info SET applyingRemote = 1 WHERE id = 1")
            sqliteA.execSQL("UPDATE customers SET hlc = 1000 WHERE uuid = ?", arrayOf(uuid))
            sqliteA.execSQL("UPDATE device_info SET applyingRemote = 0 WHERE id = 1")

            val offsetMs = 3 * 60_000L
            joinService(dbA).joinOrCreate(offsetMs)
            val afterFirst = hlcOf(sqliteA, uuid)
            assertEquals(1000L + (offsetMs shl 16), afterFirst)
            assertEquals(offsetMs, clockOffsetOf(sqliteA))

            // إعادة الانضمام لا تزيح مرة ثانية
            joinService(dbA).joinOrCreate(offsetMs)
            assertEquals(afterFirst, hlcOf(sqliteA, uuid))
        }

    @Test
    fun smallClockOffset_isNotApplied_toExistingRows(): Unit =
        runBlocking {
            val uuid = addCustomer(dbA, "عميل")
            sqliteA.execSQL("UPDATE device_info SET applyingRemote = 1 WHERE id = 1")
            sqliteA.execSQL("UPDATE customers SET hlc = 1000 WHERE uuid = ?", arrayOf(uuid))
            sqliteA.execSQL("UPDATE device_info SET applyingRemote = 0 WHERE id = 1")

            joinService(dbA).joinOrCreate(60_000L)

            assertEquals(1000L, hlcOf(sqliteA, uuid))
            assertEquals(0L, clockOffsetOf(sqliteA))
        }
}
