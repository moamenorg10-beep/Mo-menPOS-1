package com.moamen.pos

import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import com.moamen.pos.data.AppDatabase
import com.moamen.pos.data.model.*
import com.moamen.pos.sync.ApplyBatchResult
import com.moamen.pos.sync.SyncMergeEngine
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SyncMergeEngineStage4Test {
    private lateinit var dbA: AppDatabase
    private lateinit var dbB: AppDatabase
    private lateinit var sqliteA: SupportSQLiteDatabase
    private lateinit var sqliteB: SupportSQLiteDatabase
    private lateinit var engineA: SyncMergeEngine
    private lateinit var engineB: SyncMergeEngine

    private val storeId = "store-test-123"
    private val deviceIdA = "devA"
    private val deviceIdB = "devB"

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        dbA = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
        dbB = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
        sqliteA = dbA.openHelper.writableDatabase
        sqliteB = dbB.openHelper.writableDatabase
        AppDatabase.installTriggers(sqliteA)
        AppDatabase.installTriggers(sqliteB)

        setDeviceState(sqliteA, deviceIdA, "A", storeId)
        setDeviceState(sqliteB, deviceIdB, "B", storeId)

        engineA = SyncMergeEngine(dbA)
        engineB = SyncMergeEngine(dbB)
    }

    private fun setDeviceState(
        sqlite: SupportSQLiteDatabase,
        deviceId: String,
        code: String,
        store: String,
    ) {
        sqlite.execSQL("DELETE FROM device_info WHERE id = 1")
        sqlite.execSQL(
            """
            INSERT INTO device_info (id, deviceId, deviceCode, createdAt, storeId, lastBatchNo, applyingRemote, syncEnabled, hlcLast, clockOffsetMs)
            VALUES (1, '$deviceId', '$code', 1000, '$store', 0, 0, 1, 0, 0)
            """.trimIndent(),
        )
    }

    @After
    fun tearDown() {
        dbA.close()
        dbB.close()
    }

    @Test
    fun outboxPackaging_createsBatchAndEmptiesQueue() =
        runBlocking {
            // ندرج فئة لتسجيل حركة في sync_queue
            dbA.posDao().insertCategory(Category(name = "عصائر", sortOrder = 1))

            // التحقق من وجود صف في sync_queue
            val countBefore = sqliteA.query("SELECT COUNT(*) FROM sync_queue").use { if (it.moveToFirst()) it.getInt(0) else 0 }
            assertTrue("Queue should have 1 entry", countBefore >= 1)

            val outbox = engineA.packageOutboxBatch(sqliteA, deviceIdA)
            assertNotNull(outbox)
            assertEquals(1L, outbox!!.batchNo)
            assertEquals("PENDING", outbox.status)
            assertTrue(outbox.sha256.isNotEmpty())

            // التحقق من إفراغ الطابور
            val countAfter = sqliteA.query("SELECT COUNT(*) FROM sync_queue").use { if (it.moveToFirst()) it.getInt(0) else 0 }
            assertEquals(0, countAfter)
        }

    @Test
    fun shiftRemoteOpen_and_managerClosesRemoteShift_cannotBeReopened() =
        runBlocking {
            val shiftUuid = UUID.randomUUID().toString()

            // الجهاز أ ينشئ وردية مفتوحة
            val shiftJson =
                JSONObject().apply {
                    put("uuid", shiftUuid)
                    put("shiftNumber", "S-A-1")
                    put("cashierName", "كاشير أ")
                    put("startTime", 1000L)
                    put("openingCash", 50000L)
                    put("status", ShiftStatus.OPEN)
                    put("deviceId", deviceIdA)
                    put("hlc", 100L)
                }

            val batchA =
                JSONObject().apply {
                    put("storeId", storeId)
                    put("deviceId", deviceIdA)
                    put("batchNo", 1L)
                    put(
                        "items",
                        JSONArray().put(
                            JSONObject().apply {
                                put("tableName", "shifts")
                                put("rowUuid", shiftUuid)
                                put("operation", "INSERT")
                                put("payload", shiftJson)
                            },
                        ),
                    )
                }

            // تطبيق على الجهاز ب
            val res = engineB.applyIncomingBatch(sqliteB, batchA)
            assertTrue(res is ApplyBatchResult.Success)

            // التحقق من أنها أُدرجت بحالة REMOTE_OPEN على الجهاز ب
            val statusB =
                sqliteB.query("SELECT status FROM shifts WHERE uuid = ?", arrayOf(shiftUuid)).use {
                    if (it.moveToFirst()) it.getString(0) else null
                }
            assertEquals(ShiftStatus.REMOTE_OPEN, statusB)

            // الجهاز ب يستطيع فتح ورديته المحلية الخاصة دون أي تعارض مع مشغّل الوردية الواحدة!
            val localShiftBId =
                dbB.posDao().insertShift(
                    Shift(
                        shiftNumber = "S-B-1",
                        cashierName = "كاشير ب",
                        startTime = 2000L,
                        openingCash = 50000L,
                        status = ShiftStatus.OPEN,
                        deviceId = deviceIdB,
                    ),
                )
            assertTrue("Local shift on device B should open alongside REMOTE_OPEN", localShiftBId > 0)

            // إجراء المدير على الجهاز ب لإغلاق وردية الجهاز أ الضائع
            val closed = engineB.closeRemoteShiftByManager(sqliteB, shiftUuid, "أُغلقت بواسطة المدير لتعطل الجهاز أ")
            assertTrue(closed)

            val statusAfterClose =
                sqliteB.query("SELECT status, closingNotes FROM shifts WHERE uuid = ?", arrayOf(shiftUuid)).use {
                    if (it.moveToFirst()) Pair(it.getString(0), it.getString(1)) else null
                }
            assertEquals(ShiftStatus.CLOSED, statusAfterClose?.first)
            assertTrue(statusAfterClose?.second?.contains("أُغلقت بواسطة المدير") == true)

            // وصول لقطة "OPEN" قديمة من الجهاز أ لا تعيد فتح الوردية المغلقة!
            val resLate =
                engineB.applyIncomingBatch(
                    sqliteB,
                    JSONObject().apply {
                        put("storeId", storeId)
                        put("deviceId", deviceIdA)
                        put("batchNo", 2L)
                        put(
                            "items",
                            JSONArray().put(
                                JSONObject().apply {
                                    put("tableName", "shifts")
                                    put("rowUuid", shiftUuid)
                                    put("operation", "UPDATE")
                                    put("payload", shiftJson)
                                },
                            ),
                        )
                    },
                )
            assertTrue(resLate is ApplyBatchResult.Success)

            val statusFinal =
                sqliteB.query("SELECT status FROM shifts WHERE uuid = ?", arrayOf(shiftUuid)).use {
                    if (it.moveToFirst()) it.getString(0) else null
                }
            assertEquals("Closed shift must remain CLOSED", ShiftStatus.CLOSED, statusFinal)
        }

    @Test
    fun convergence_twoDevicesSellingSameBatch_convergeOnIdenticalQtyRemaining() =
        runBlocking {
            // إعداد صنف مشترك ودفعة مشتركة على الجهازين
            val stockUuid = UUID.randomUUID().toString()
            val batchUuid = UUID.randomUUID().toString()

            val initialStockA =
                dbA.posDao().insertStockItemNew(
                    StockItem(name = "أرز فاخر", unit = "كجم", costPerUnitMilli = 20000L, stockQuantity = 50000L, minStockAlert = 0L, uuid = stockUuid),
                )
            val initialBatchA =
                dbA.posDao().insertStockBatch(
                    StockBatch(itemId = initialStockA, batchNumber = "BATCH-1", expiryDate = "2027-01-01", qtyRemaining = 50000L, unitCostMilli = 20000L, uuid = batchUuid),
                )
            // حركة الإدخال الأولية (50 كجم)
            dbA.posDao().insertStockMovementRow(
                StockMovement(itemId = initialStockA, type = "RESTOCK", qtyDelta = 50000L, unitCostMilli = 20000L, balanceAfter = 50000L, refType = "MANUAL", refId = 0L, batchId = initialBatchA),
            )

            val initialStockB =
                dbB.posDao().insertStockItemNew(
                    StockItem(name = "أرز فاخر", unit = "كجم", costPerUnitMilli = 20000L, stockQuantity = 50000L, minStockAlert = 0L, uuid = stockUuid),
                )
            val initialBatchB =
                dbB.posDao().insertStockBatch(
                    StockBatch(itemId = initialStockB, batchNumber = "BATCH-1", expiryDate = "2027-01-01", qtyRemaining = 50000L, unitCostMilli = 20000L, uuid = batchUuid),
                )
            dbB.posDao().insertStockMovementRow(
                StockMovement(itemId = initialStockB, type = "RESTOCK", qtyDelta = 50000L, unitCostMilli = 20000L, balanceAfter = 50000L, refType = "MANUAL", refId = 0L, batchId = initialBatchB),
            )

            // الجهاز أ يبيع 10 كجم (حركة -10000)
            val movAUuid = UUID.randomUUID().toString()
            val movAJson =
                JSONObject().apply {
                    put("uuid", movAUuid)
                    put("stockItemUuid", stockUuid)
                    put("type", "SALE")
                    put("qtyDelta", -10000L)
                    put("unitCostMilli", 20000L)
                    put("balanceAfter", 40000L)
                    put("refType", "MANUAL")
                    put("batchUuid", batchUuid)
                    put("createdAt", 2000L)
                }
            val batchA =
                JSONObject().apply {
                    put("storeId", storeId)
                    put("deviceId", deviceIdA)
                    put("batchNo", 1L)
                    put(
                        "items",
                        JSONArray().put(
                            JSONObject().apply {
                                put("tableName", "stock_movements")
                                put("rowUuid", movAUuid)
                                put("operation", "INSERT")
                                put("payload", movAJson)
                            },
                        ),
                    )
                }

            // الجهاز ب يبيع 15 كجم (حركة -15000)
            val movBUuid = UUID.randomUUID().toString()
            val movBJson =
                JSONObject().apply {
                    put("uuid", movBUuid)
                    put("stockItemUuid", stockUuid)
                    put("type", "SALE")
                    put("qtyDelta", -15000L)
                    put("unitCostMilli", 20000L)
                    put("balanceAfter", 35000L)
                    put("refType", "MANUAL")
                    put("batchUuid", batchUuid)
                    put("createdAt", 2500L)
                }
            val batchB =
                JSONObject().apply {
                    put("storeId", storeId)
                    put("deviceId", deviceIdB)
                    put("batchNo", 1L)
                    put(
                        "items",
                        JSONArray().put(
                            JSONObject().apply {
                                put("tableName", "stock_movements")
                                put("rowUuid", movBUuid)
                                put("operation", "INSERT")
                                put("payload", movBJson)
                            },
                        ),
                    )
                }

            // ندرج الحركة المحلية على كل جهاز
            dbA.posDao().insertStockMovementRow(
                StockMovement(
                    itemId = initialStockA,
                    type = "SALE",
                    qtyDelta = -10000L,
                    unitCostMilli = 20000L,
                    balanceAfter = 40000L,
                    refType = "MANUAL",
                    refId = 0L,
                    batchId = initialBatchA,
                    uuid = movAUuid,
                ),
            )
            dbB.posDao().insertStockMovementRow(
                StockMovement(
                    itemId = initialStockB,
                    type = "SALE",
                    qtyDelta = -15000L,
                    unitCostMilli = 20000L,
                    balanceAfter = 35000L,
                    refType = "MANUAL",
                    refId = 0L,
                    batchId = initialBatchB,
                    uuid = movBUuid,
                ),
            )

            // الآن ندمج: نرسل حركة ب إلى أ، ونرسل حركة أ إلى ب
            val resA = engineA.applyIncomingBatch(sqliteA, batchB)
            assertTrue(resA is ApplyBatchResult.Success)

            val resB = engineB.applyIncomingBatch(sqliteB, batchA)
            assertTrue(resB is ApplyBatchResult.Success)

            // التحقق من التقارب: 50 - 10 - 15 = 25 كجم (25000) على كلا الجهازين!
            val stockQtyA =
                sqliteA.query("SELECT stockQuantity FROM stock_items WHERE uuid = ?", arrayOf(stockUuid)).use {
                    if (it.moveToFirst()) it.getLong(0) else 0L
                }
            val batchQtyA =
                sqliteA.query("SELECT qtyRemaining FROM stock_batches WHERE uuid = ?", arrayOf(batchUuid)).use {
                    if (it.moveToFirst()) it.getLong(0) else 0L
                }

            val stockQtyB =
                sqliteB.query("SELECT stockQuantity FROM stock_items WHERE uuid = ?", arrayOf(stockUuid)).use {
                    if (it.moveToFirst()) it.getLong(0) else 0L
                }
            val batchQtyB =
                sqliteB.query("SELECT qtyRemaining FROM stock_batches WHERE uuid = ?", arrayOf(batchUuid)).use {
                    if (it.moveToFirst()) it.getLong(0) else 0L
                }

            assertEquals(25000L, stockQtyA)
            assertEquals(25000L, batchQtyA)
            assertEquals(25000L, stockQtyB)
            assertEquals(25000L, batchQtyB)
        }

    @Test
    fun hlcConflictResolution_lastWriteWins() =
        runBlocking {
            val custUuid = UUID.randomUUID().toString()

            // تعديل أقدم من جهاز خارجي C بـ HLC = 1000
            val custCJson =
                JSONObject().apply {
                    put("uuid", custUuid)
                    put("name", "اسم قديم")
                    put("phone", "01000000000")
                    put("address", "القاهرة")
                    put("hlc", 1000L)
                    put("updatedAt", 1000L)
                }
            val batchC =
                JSONObject().apply {
                    put("storeId", storeId)
                    put("deviceId", "devC")
                    put("batchNo", 1L)
                    put(
                        "items",
                        JSONArray().put(
                            JSONObject().apply {
                                put("tableName", "customers")
                                put("rowUuid", custUuid)
                                put("operation", "INSERT")
                                put("payload", custCJson)
                            },
                        ),
                    )
                }

            // تعديل أحدث من جهاز خارجي D بـ HLC = 2000
            val custDJson =
                JSONObject().apply {
                    put("uuid", custUuid)
                    put("name", "اسم أحدث")
                    put("phone", "01000000000")
                    put("address", "الإسكندرية")
                    put("hlc", 2000L)
                    put("updatedAt", 2000L)
                }
            val batchD =
                JSONObject().apply {
                    put("storeId", storeId)
                    put("deviceId", "devD")
                    put("batchNo", 1L)
                    put(
                        "items",
                        JSONArray().put(
                            JSONObject().apply {
                                put("tableName", "customers")
                                put("rowUuid", custUuid)
                                put("operation", "INSERT")
                                put("payload", custDJson)
                            },
                        ),
                    )
                }

            // على القاعدة أ: نطبق C (القديم) ثم D (الجديد)
            engineA.applyIncomingBatch(sqliteA, batchC)
            engineA.applyIncomingBatch(sqliteA, batchD)

            // على القاعدة ب: نطبق D (الجديد) ثم C (القديم)
            engineB.applyIncomingBatch(sqliteB, batchD)
            engineB.applyIncomingBatch(sqliteB, batchC)

            val nameA =
                sqliteA.query("SELECT name, hlc FROM customers WHERE uuid = ?", arrayOf(custUuid)).use {
                    if (it.moveToFirst()) Pair(it.getString(0), it.getLong(1)) else null
                }
            val nameB =
                sqliteB.query("SELECT name, hlc FROM customers WHERE uuid = ?", arrayOf(custUuid)).use {
                    if (it.moveToFirst()) Pair(it.getString(0), it.getLong(1)) else null
                }

            assertEquals("اسم أحدث", nameA?.first)
            assertEquals(2000L, nameA?.second)

            assertEquals("اسم أحدث", nameB?.first)
            assertEquals(2000L, nameB?.second)
        }

    @Test
    fun syncPending_resolvesWhenParentArrives() =
        runBlocking {
            val catUuid = UUID.randomUUID().toString()
            val prodUuid = UUID.randomUUID().toString()

            // دفعة 1: منتج يشير إلى فئة لم تصل بعد
            val prodJson =
                JSONObject().apply {
                    put("uuid", prodUuid)
                    put("name", "منتج معلّق")
                    put("categoryUuid", catUuid)
                    put("price", 1000L)
                    put("unit", "قطعة")
                    put("trackingMode", "NONE")
                    put("isActive", 1)
                }
            val batch1 =
                JSONObject().apply {
                    put("storeId", storeId)
                    put("deviceId", deviceIdA)
                    put("batchNo", 1L)
                    put(
                        "items",
                        JSONArray().put(
                            JSONObject().apply {
                                put("tableName", "products")
                                put("rowUuid", prodUuid)
                                put("operation", "INSERT")
                                put("payload", prodJson)
                            },
                        ),
                    )
                }

            val res1 = engineB.applyIncomingBatch(sqliteB, batch1)
            assertTrue(res1 is ApplyBatchResult.Success)
            assertEquals(1, (res1 as ApplyBatchResult.Success).pendingCount)

            // المنتج غير موجود في products بعد، وموجود في sync_pending
            val prodInDb = sqliteB.query("SELECT id FROM products WHERE uuid = ?", arrayOf(prodUuid)).use { it.moveToFirst() }
            assertFalse(prodInDb)

            // دفعة 2: الفئة الأب تصل
            val catJson =
                JSONObject().apply {
                    put("uuid", catUuid)
                    put("name", "فئة واصلة")
                    put("sortOrder", 1)
                    put("updatedAt", 1000L)
                    put("hlc", 1000L)
                }
            val batch2 =
                JSONObject().apply {
                    put("storeId", storeId)
                    put("deviceId", deviceIdA)
                    put("batchNo", 2L)
                    put(
                        "items",
                        JSONArray().put(
                            JSONObject().apply {
                                put("tableName", "categories")
                                put("rowUuid", catUuid)
                                put("operation", "INSERT")
                                put("payload", catJson)
                            },
                        ),
                    )
                }

            val res2 = engineB.applyIncomingBatch(sqliteB, batch2)
            assertTrue(res2 is ApplyBatchResult.Success)
            assertEquals(0, (res2 as ApplyBatchResult.Success).pendingCount)

            // الآن المنتج تم فك تعليقه وإدراجه بنجاح!
            val prodInDbAfter =
                sqliteB.query("SELECT name FROM products WHERE uuid = ?", arrayOf(prodUuid)).use {
                    if (it.moveToFirst()) it.getString(0) else null
                }
            assertEquals("منتج معلّق", prodInDbAfter)
        }
}
