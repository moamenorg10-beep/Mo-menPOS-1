package com.moamen.pos

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import com.moamen.pos.data.AppDatabase
import com.moamen.pos.data.model.Customer
import com.moamen.pos.sync.ClockOffsetCalculator
import com.moamen.pos.sync.InMemorySyncTransport
import com.moamen.pos.sync.SyncAlertType
import com.moamen.pos.sync.SyncCoordinator
import com.moamen.pos.sync.SyncMergeEngine
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.security.MessageDigest
import java.util.UUID

/**
 * اختبارات المرحلة 6 بعد إزالة القفل الموزَّع وإعادة بناء الإرسال والاستقبال كما في الخطة:
 * بايتات ثابتة من sync_outbox، وطلب الدفعة التالية بالاسم، وتنبيه الدفعة الناقصة بعد 10 دقائق.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SyncCoordinatorStage6Test {
    private lateinit var dbA: AppDatabase
    private lateinit var dbB: AppDatabase
    private lateinit var sqliteA: SupportSQLiteDatabase
    private lateinit var sqliteB: SupportSQLiteDatabase
    private lateinit var transport: InMemorySyncTransport

    private val storeId = "store_main"
    private val devA = "devA"
    private val devB = "devB"

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        dbA =
            Room
                .inMemoryDatabaseBuilder(context, AppDatabase::class.java)
                .allowMainThreadQueries()
                .build()
        dbB =
            Room
                .inMemoryDatabaseBuilder(context, AppDatabase::class.java)
                .allowMainThreadQueries()
                .build()

        sqliteA = dbA.openHelper.writableDatabase
        sqliteB = dbB.openHelper.writableDatabase
        AppDatabase.installTriggers(sqliteA)
        AppDatabase.installTriggers(sqliteB)

        val now = System.currentTimeMillis()
        sqliteA.execSQL(
            """
            INSERT OR REPLACE INTO device_info (id, deviceId, deviceCode, branchId, createdAt, storeId, lastBatchNo, applyingRemote, syncEnabled, hlcLast, clockOffsetMs)
            VALUES (1, ?, ?, NULL, ?, ?, 0, 0, 1, 0, 0)
            """.trimIndent(),
            arrayOf<Any>(devA, "A", now, storeId),
        )
        sqliteB.execSQL(
            """
            INSERT OR REPLACE INTO device_info (id, deviceId, deviceCode, branchId, createdAt, storeId, lastBatchNo, applyingRemote, syncEnabled, hlcLast, clockOffsetMs)
            VALUES (1, ?, ?, NULL, ?, ?, 0, 0, 1, 0, 0)
            """.trimIndent(),
            arrayOf<Any>(devB, "B", now, storeId),
        )

        transport = InMemorySyncTransport()
    }

    @After
    fun tearDown() {
        dbA.close()
        dbB.close()
    }

    // ---------------------------------------------------------------- مساعدات

    private fun coordinator(
        db: AppDatabase,
        deviceId: String,
        now: () -> Long = { System.currentTimeMillis() },
    ) = SyncCoordinator(
        db.openHelper.writableDatabase,
        SyncMergeEngine(db),
        transport,
        ClockOffsetCalculator(),
        storeId,
        deviceId,
        now,
    )

    private suspend fun addCustomer(
        db: AppDatabase,
        name: String,
        phone: String,
    ): String {
        val uuid = UUID.randomUUID().toString()
        db.posDao().insertCustomer(Customer(name = name, phone = phone, address = "العنوان", uuid = uuid))
        return uuid
    }

    private fun customerName(
        db: SupportSQLiteDatabase,
        uuid: String,
    ): String? =
        db.query("SELECT name FROM customers WHERE uuid = ?", arrayOf(uuid)).use {
            if (it.moveToFirst()) it.getString(0) else null
        }

    private fun scalarInt(
        db: SupportSQLiteDatabase,
        sql: String,
    ): Int = db.query(sql).use { if (it.moveToFirst()) it.getInt(0) else 0 }

    private fun sha256(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    // ---------------------------------------------------------------- الاختبارات

    @Test
    fun fullSyncCycle_twoDevicesConverge_viaPushAndPull(): Unit =
        runBlocking {
            val coordA = coordinator(dbA, devA)
            val coordB = coordinator(dbB, devB)

            val custAUuid = addCustomer(dbA, "عميل الجهاز أ", "01111111111")
            val custBUuid = addCustomer(dbB, "عميل الجهاز ب", "02222222222")

            assertTrue("Queue A should have items", scalarInt(sqliteA, "SELECT COUNT(*) FROM sync_queue") > 0)
            assertTrue("Queue B should have items", scalarInt(sqliteB, "SELECT COUNT(*) FROM sync_queue") > 0)

            // أ يدفع دفعته ولا يجد شيئاً من ب بعد
            val resA1 = coordA.performSyncCycle()
            assertEquals(1, resA1.pushedBatches)
            assertEquals(0, resA1.pulledBatches)
            assertNull(resA1.error)

            // ب يدفع دفعته ويكتشف الجهاز أ ويسحب دفعته
            val resB1 = coordB.performSyncCycle()
            assertEquals(1, resB1.pushedBatches)
            assertEquals(1, resB1.pulledBatches)
            assertNull(resB1.error)
            assertTrue(resB1.alerts.isEmpty())

            // أ يسحب دفعة ب
            val resA2 = coordA.performSyncCycle()
            assertEquals(0, resA2.pushedBatches)
            assertEquals(1, resA2.pulledBatches)
            assertNull(resA2.error)

            assertEquals("عميل الجهاز أ", customerName(sqliteA, custAUuid))
            assertEquals("عميل الجهاز ب", customerName(sqliteA, custBUuid))
            assertEquals("عميل الجهاز أ", customerName(sqliteB, custAUuid))
            assertEquals("عميل الجهاز ب", customerName(sqliteB, custBUuid))

            val peerAonB =
                sqliteB.query("SELECT lastBatchApplied FROM sync_peers WHERE deviceId = ?", arrayOf(devA)).use {
                    if (it.moveToFirst()) it.getLong(0) else 0L
                }
            val peerBonA =
                sqliteA.query("SELECT lastBatchApplied FROM sync_peers WHERE deviceId = ?", arrayOf(devB)).use {
                    if (it.moveToFirst()) it.getLong(0) else 0L
                }
            assertEquals(1L, peerAonB)
            assertEquals(1L, peerBonA)

            // دورة ثالثة بلا تغييرات: لا شيء يُرسل ولا يُسحب
            val resB2 = coordB.performSyncCycle()
            assertEquals(0, resB2.pushedBatches)
            assertEquals(0, resB2.pulledBatches)
            assertNull(resB2.error)
        }

    @Test
    fun noLockFile_isEverCreated(): Unit =
        runBlocking {
            val coordA = coordinator(dbA, devA)
            addCustomer(dbA, "عميل", "01000000001")
            coordA.performSyncCycle()

            assertTrue(transport.listFiles(prefix = "lock_").files.isEmpty())
            // الملف الوحيد على Drive هو دفعة الجهاز نفسه
            assertEquals(listOf(SyncCoordinator.batchFileName(devA, 1)), transport.listFiles().files.map { it.name })
        }

    @Test
    fun failedUpload_isRetriedWithIdenticalBytes_andLaterBatchNeverOvertakesIt(): Unit =
        runBlocking {
            val coordA = coordinator(dbA, devA)
            val coordB = coordinator(dbB, devB)

            val uuid1 = addCustomer(dbA, "عميل 1", "01000000001")
            transport.setFailUpload(true)

            val r1 = coordA.performSyncCycle()
            assertNotNull(r1.error)
            assertEquals(0, r1.pushedBatches)
            assertEquals(1, scalarInt(sqliteA, "SELECT COUNT(*) FROM sync_outbox WHERE status = 'PENDING'"))
            assertEquals(0, scalarInt(sqliteA, "SELECT COUNT(*) FROM sync_queue"))

            val shaBefore =
                sqliteA.query("SELECT sha256 FROM sync_outbox WHERE batchNo = 1").use {
                    it.moveToFirst()
                    it.getString(0)
                }

            // تغيير جديد أثناء فشل الرفع يدخل دفعة لاحقة، لا الدفعة المثبَّتة
            val uuid2 = addCustomer(dbA, "عميل 2", "01000000002")
            transport.setFailUpload(false)

            val r2 = coordA.performSyncCycle()
            assertNull(r2.error)
            assertEquals(2, r2.pushedBatches)
            assertEquals(0, scalarInt(sqliteA, "SELECT COUNT(*) FROM sync_outbox"))

            // الدفعة 1 رُفعت بالبايتات نفسها التي ثُبّتت قبل الفشل
            val file1 = transport.findFilesByName(SyncCoordinator.batchFileName(devA, 1)).single()
            assertEquals(shaBefore, sha256(transport.downloadFile(file1.id)!!.first))
            assertEquals(1, transport.findFilesByName(SyncCoordinator.batchFileName(devA, 2)).size)

            val rB = coordB.performSyncCycle()
            assertEquals(2, rB.pulledBatches)
            assertEquals("عميل 1", customerName(sqliteB, uuid1))
            assertEquals("عميل 2", customerName(sqliteB, uuid2))
        }

    @Test
    fun uploadSucceededButOutboxNotCleared_noDuplicateFileIsUploaded(): Unit =
        runBlocking {
            val coordA = coordinator(dbA, devA)
            addCustomer(dbA, "عميل", "01000000001")

            // محاكاة: الرفع نجح ثم انقطع التطبيق قبل حذف الصف من sync_outbox
            val pkg = SyncMergeEngine(dbA).packageOutboxBatch(sqliteA, devA, storeId)!!
            transport.uploadFile(pkg.fileName, pkg.payload)

            val r = coordA.performSyncCycle()
            assertNull(r.error)
            assertEquals(1, r.pushedBatches)
            assertEquals(1, transport.findFilesByName(pkg.fileName).size)
            assertEquals(0, scalarInt(sqliteA, "SELECT COUNT(*) FROM sync_outbox"))
        }

    @Test
    fun sameNameDifferentBytesOnDrive_stopsPushWithConflictAlert(): Unit =
        runBlocking {
            val coordA = coordinator(dbA, devA)
            addCustomer(dbA, "عميل", "01000000001")

            val pkg = SyncMergeEngine(dbA).packageOutboxBatch(sqliteA, devA, storeId)!!
            transport.uploadFile(pkg.fileName, ByteArray(8) { 7 })

            val r = coordA.performSyncCycle()
            assertEquals(0, r.pushedBatches)
            assertEquals("UPLOAD_CONFLICT", r.error)
            assertTrue(r.alerts.any { it.type == SyncAlertType.UPLOAD_CONFLICT && it.batchNo == pkg.batchNo })
            // الدفعة تبقى معلّقة ولا تُحذف ولا يُختار أحد الملفين
            assertEquals(1, scalarInt(sqliteA, "SELECT COUNT(*) FROM sync_outbox WHERE status = 'PENDING'"))
            assertEquals(1, transport.findFilesByName(pkg.fileName).size)
        }

    @Test
    fun missingBatch_waitsForIt_alertsAfterTenMinutes_andNeverSkipsIt(): Unit =
        runBlocking {
            var clock = System.currentTimeMillis()
            val coordA = coordinator(dbA, devA)
            val coordB = coordinator(dbB, devB) { clock }

            val uuids = mutableListOf<String>()
            for (i in 1..3) {
                uuids.add(addCustomer(dbA, "عميل $i", "0100000000$i"))
                assertNull(coordA.performSyncCycle().error)
            }

            // الدفعة 2 تغيب عن Drive (تأخر ظهورها مثلاً) بينما الدفعة 3 ظاهرة
            val file2 = transport.findFilesByName(SyncCoordinator.batchFileName(devA, 2)).single()
            val bytes2 = transport.downloadFile(file2.id)!!.first
            transport.deleteFile(file2.id)

            val r1 = coordB.performSyncCycle()
            assertEquals(1, r1.pulledBatches)
            assertTrue(r1.alerts.none { it.type == SyncAlertType.MISSING_BATCH })

            clock += 9 * 60 * 1000L
            val r2 = coordB.performSyncCycle()
            assertEquals(0, r2.pulledBatches)
            assertTrue(r2.alerts.none { it.type == SyncAlertType.MISSING_BATCH })

            clock += 2 * 60 * 1000L
            val r3 = coordB.performSyncCycle()
            assertEquals(0, r3.pulledBatches)
            val alert = r3.alerts.single { it.type == SyncAlertType.MISSING_BATCH }
            assertEquals(devA, alert.deviceId)
            assertEquals(2L, alert.batchNo)

            // الدفعة 3 لم تُطبَّق قبل 2 (لا تخطٍّ)
            assertEquals("عميل 1", customerName(sqliteB, uuids[0]))
            assertNull(customerName(sqliteB, uuids[1]))
            assertNull(customerName(sqliteB, uuids[2]))

            // ظهور الدفعة الناقصة: تُطبَّق 2 ثم 3، ويزول التنبيه ويُمحى سجل الرصد
            transport.uploadFile(SyncCoordinator.batchFileName(devA, 2), bytes2)
            val r4 = coordB.performSyncCycle()
            assertEquals(2, r4.pulledBatches)
            assertTrue(r4.alerts.isEmpty())
            assertEquals("عميل 2", customerName(sqliteB, uuids[1]))
            assertEquals("عميل 3", customerName(sqliteB, uuids[2]))
            assertEquals(0, scalarInt(sqliteB, "SELECT COUNT(*) FROM sync_state WHERE tableName LIKE 'gap:%'"))
        }

    @Test
    fun duplicateFilesWithIdenticalBytes_areAppliedOnce(): Unit =
        runBlocking {
            val coordA = coordinator(dbA, devA)
            val coordB = coordinator(dbB, devB)
            val uuid = addCustomer(dbA, "عميل", "01000000001")
            coordA.performSyncCycle()

            val name = SyncCoordinator.batchFileName(devA, 1)
            val original = transport.findFilesByName(name).single()
            transport.uploadFile(name, transport.downloadFile(original.id)!!.first)
            assertEquals(2, transport.findFilesByName(name).size)

            val r = coordB.performSyncCycle()
            assertEquals(1, r.pulledBatches)
            assertTrue(r.alerts.isEmpty())
            assertEquals("عميل", customerName(sqliteB, uuid))
        }

    @Test
    fun duplicateFilesWithDifferentBytes_stopThatPeerWithAlert(): Unit =
        runBlocking {
            val coordA = coordinator(dbA, devA)
            val coordB = coordinator(dbB, devB)
            val uuid = addCustomer(dbA, "عميل", "01000000001")
            coordA.performSyncCycle()

            transport.uploadFile(SyncCoordinator.batchFileName(devA, 1), ByteArray(8) { 9 })

            val r = coordB.performSyncCycle()
            assertEquals(0, r.pulledBatches)
            assertTrue(r.alerts.any { it.type == SyncAlertType.DUPLICATE_MISMATCH && it.deviceId == devA })
            assertNull(customerName(sqliteB, uuid))
        }

    @Test
    fun corruptBatchFile_stopsThatPeerWithAlert_andIsNotSkipped(): Unit =
        runBlocking {
            val coordA = coordinator(dbA, devA)
            val coordB = coordinator(dbB, devB)
            val uuid = addCustomer(dbA, "عميل", "01000000001")
            coordA.performSyncCycle()

            val name = SyncCoordinator.batchFileName(devA, 1)
            transport.deleteFile(transport.findFilesByName(name).single().id)
            transport.uploadFile(name, ByteArray(16) { 3 })

            val r = coordB.performSyncCycle()
            assertEquals(0, r.pulledBatches)
            assertTrue(r.alerts.any { it.type == SyncAlertType.PEER_STOPPED && it.deviceId == devA && it.batchNo == 1L })
            assertNull(customerName(sqliteB, uuid))
            // المؤشر لم يتقدم
            assertEquals(0, scalarInt(sqliteB, "SELECT COUNT(*) FROM sync_peers WHERE lastBatchApplied > 0"))
        }
}
