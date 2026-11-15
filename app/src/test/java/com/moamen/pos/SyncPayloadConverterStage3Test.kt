package com.moamen.pos

import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import com.moamen.pos.data.AppDatabase
import com.moamen.pos.data.model.*
import com.moamen.pos.sync.DeserializedRowResult
import com.moamen.pos.sync.SyncPayloadConverter
import kotlinx.coroutines.runBlocking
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
class SyncPayloadConverterStage3Test {
    private lateinit var db1: AppDatabase
    private lateinit var db2: AppDatabase
    private lateinit var sqlite1: SupportSQLiteDatabase
    private lateinit var sqlite2: SupportSQLiteDatabase

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        db1 =
            Room
                .inMemoryDatabaseBuilder(context, AppDatabase::class.java)
                .allowMainThreadQueries()
                .build()
        db2 =
            Room
                .inMemoryDatabaseBuilder(context, AppDatabase::class.java)
                .allowMainThreadQueries()
                .build()
        sqlite1 = db1.openHelper.writableDatabase
        sqlite2 = db2.openHelper.writableDatabase
        AppDatabase.installTriggers(sqlite1)
        AppDatabase.installTriggers(sqlite2)
    }

    @After
    fun tearDown() {
        db1.close()
        db2.close()
    }

    @Test
    fun roundTrip_productWithCategoryAndStockItem_acrossDatabasesWithDifferentIds() =
        runBlocking {
            val catUuid = UUID.randomUUID().toString()
            val catId1 =
                db1.posDao().insertCategory(
                    Category(name = "مشروبات", sortOrder = 1, uuid = catUuid),
                )

            val stockUuid = UUID.randomUUID().toString()
            val stockId1 =
                db1.posDao().insertStockItemNew(
                    StockItem(
                        name = "قهوة حبوب",
                        unit = "كجم",
                        costPerUnitMilli = 50000L,
                        stockQuantity = 10000L,
                        minStockAlert = 1000L,
                        itemType = "RAW_MATERIAL",
                        trackingMode = "FIFO",
                        uuid = stockUuid,
                    ),
                )

            val productUuid = UUID.randomUUID().toString()
            db1.posDao().insertProductNew(
                Product(
                    name = "إسبريسو",
                    categoryId = catId1,
                    stockItemId = stockId1,
                    price = 3500L,
                    wholesalePrice = 3000L,
                    barcode = "123456789",
                    unit = "كوب",
                    trackingMode = "RECIPE",
                    isActive = true,
                    uuid = productUuid,
                    hlc = 1000L,
                ),
            )

            // تحويل المنتج في قاعدة 1 إلى JSON
            val json = SyncPayloadConverter.rowToJson(sqlite1, "products", productUuid)
            assertNotNull(json)
            assertEquals(catUuid, json!!.getString("categoryUuid"))
            assertEquals(stockUuid, json.getString("stockItemUuid"))
            assertFalse("id must be omitted", json.has("id"))

            // في قاعدة 2: ندرج صفوفاً وهمية أولاً حتى تختلف أرقام الـ ID المحلية تماماً
            for (i in 1..5) {
                db2.posDao().insertCategory(
                    Category(name = "وهمي $i", sortOrder = i, uuid = UUID.randomUUID().toString()),
                )
            }
            for (i in 1..10) {
                db2.posDao().insertStockItemNew(
                    StockItem(
                        name = "مخزون وهمي $i",
                        unit = "قطعة",
                        costPerUnitMilli = 1000L,
                        stockQuantity = 0L,
                        minStockAlert = 0L,
                        itemType = "RETAIL",
                        trackingMode = "NONE",
                        uuid = UUID.randomUUID().toString(),
                    ),
                )
            }

            // الآن ندرج نفس الفئة وصنف المخزون في قاعدة 2 (ستحصل على IDs مختلفة)
            val catId2 =
                db2.posDao().insertCategory(
                    Category(name = "مشروبات", sortOrder = 1, uuid = catUuid),
                )
            assertNotEquals(catId1, catId2)

            val stockId2 =
                db2.posDao().insertStockItemNew(
                    StockItem(
                        name = "قهوة حبوب",
                        unit = "كجم",
                        costPerUnitMilli = 50000L,
                        stockQuantity = 10000L,
                        minStockAlert = 1000L,
                        itemType = "RAW_MATERIAL",
                        trackingMode = "FIFO",
                        uuid = stockUuid,
                    ),
                )
            assertNotEquals(stockId1, stockId2)

            // استيراد JSON إلى قاعدة 2
            val result = SyncPayloadConverter.jsonToRowValues(sqlite2, "products", json)
            assertTrue("Expected Success but got $result", result is DeserializedRowResult.Success)
            val success = result as DeserializedRowResult.Success

            assertEquals(catId2, success.values.getAsLong("categoryId"))
            assertEquals(stockId2, success.values.getAsLong("stockItemId"))
            assertEquals("إسبريسو", success.values.getAsString("name"))
            assertEquals(3500L, success.values.getAsLong("price"))
            assertEquals(1000L, success.hlc)

            // إدراج الصف في قاعدة 2 والتحقق من حفظه بنجاح
            val insertedId2 = sqlite2.insert("products", 0, success.values)
            assertTrue(insertedId2 > 0)
        }

    @Test
    fun roundTrip_stockMovementWithBatchAndRefUuid() =
        runBlocking {
            val stockUuid = UUID.randomUUID().toString()
            val stockId1 =
                db1.posDao().insertStockItemNew(
                    StockItem(
                        name = "أرز",
                        unit = "كجم",
                        costPerUnitMilli = 20000L,
                        stockQuantity = 50000L,
                        minStockAlert = 5000L,
                        itemType = "RETAIL",
                        trackingMode = "BATCH",
                        uuid = stockUuid,
                    ),
                )

            val batchUuid = UUID.randomUUID().toString()
            val batchId1 =
                db1.posDao().insertStockBatch(
                    StockBatch(
                        itemId = stockId1,
                        batchNumber = "B-2026-001",
                        expiryDate = "2027-12-31",
                        qtyRemaining = 50000L,
                        unitCostMilli = 20000L,
                        receivedAt = 1000L,
                        uuid = batchUuid,
                    ),
                )

            val userUuid = UUID.randomUUID().toString()
            val userId1 =
                db1.posDao().insertUser(
                    User(
                        username = "admin1",
                        displayName = "مدير 1",
                        passwordHash = "hash",
                        role = UserRole.ADMIN,
                        uuid = userUuid,
                    ),
                )

            val orderUuid = UUID.randomUUID().toString()
            val shiftUuid = UUID.randomUUID().toString()
            val shiftId1 =
                db1.posDao().insertShift(
                    Shift(
                        shiftNumber = "S-1",
                        cashierName = "أحمد",
                        startTime = 1000L,
                        openingCash = 50000L,
                        uuid = shiftUuid,
                        status = ShiftStatus.OPEN,
                    ),
                )

            val orderId1 =
                db1.posDao().insertOrder(
                    Order(
                        orderNumber = "ORD-1",
                        shiftId = shiftId1,
                        totalAmount = 10000L,
                        status = OrderStatus.COMPLETED,
                        paymentMethod = PaymentMethod.CASH,
                        orderType = OrderType.TAKEAWAY,
                        createdAt = 2000L,
                        userId = userId1,
                        uuid = orderUuid,
                    ),
                )

            val movementUuid = UUID.randomUUID().toString()
            db1.posDao().insertStockMovementRow(
                StockMovement(
                    itemId = stockId1,
                    type = "SALE",
                    qtyDelta = -2000L,
                    unitCostMilli = 20000L,
                    balanceAfter = 48000L,
                    refType = "SALE",
                    refId = orderId1,
                    refUuid = orderUuid,
                    batchId = batchId1,
                    createdAt = 2000L,
                    uuid = movementUuid,
                ),
            )

            val json = SyncPayloadConverter.rowToJson(sqlite1, "stock_movements", movementUuid)
            assertNotNull(json)
            assertEquals(stockUuid, json!!.getString("stockItemUuid"))
            assertEquals(batchUuid, json.getString("batchUuid"))
            assertEquals(orderUuid, json.getString("refUuid"))
            assertFalse("refId should not be in JSON", json.has("refId"))

            // في قاعدة 2: ندرج الأباء بأرقام معرفات مختلفة
            val stockId2 =
                db2.posDao().insertStockItemNew(
                    StockItem(
                        name = "أرز",
                        unit = "كجم",
                        costPerUnitMilli = 20000L,
                        stockQuantity = 0L,
                        minStockAlert = 5000L,
                        itemType = "RETAIL",
                        trackingMode = "BATCH",
                        uuid = stockUuid,
                    ),
                )

            val batchId2 =
                db2.posDao().insertStockBatch(
                    StockBatch(
                        itemId = stockId2,
                        batchNumber = "B-2026-001",
                        expiryDate = "2027-12-31",
                        qtyRemaining = 0L,
                        unitCostMilli = 20000L,
                        receivedAt = 1000L,
                        uuid = batchUuid,
                    ),
                )

            val shiftId2 =
                db2.posDao().insertShift(
                    Shift(
                        shiftNumber = "S-1",
                        cashierName = "أحمد",
                        startTime = 1000L,
                        openingCash = 50000L,
                        uuid = shiftUuid,
                        status = ShiftStatus.OPEN,
                    ),
                )

            val userId2 =
                db2.posDao().insertUser(
                    User(
                        username = "admin1",
                        displayName = "مدير 1",
                        passwordHash = "hash",
                        role = UserRole.ADMIN,
                        uuid = userUuid,
                    ),
                )

            val orderId2 =
                db2.posDao().insertOrder(
                    Order(
                        orderNumber = "ORD-1",
                        shiftId = shiftId2,
                        totalAmount = 10000L,
                        status = OrderStatus.COMPLETED,
                        paymentMethod = PaymentMethod.CASH,
                        orderType = OrderType.TAKEAWAY,
                        createdAt = 2000L,
                        userId = userId2,
                        uuid = orderUuid,
                    ),
                )

            // استيراد إلى قاعدة 2
            val result = SyncPayloadConverter.jsonToRowValues(sqlite2, "stock_movements", json)
            assertTrue(result is DeserializedRowResult.Success)
            val success = result as DeserializedRowResult.Success
            assertEquals(stockId2, success.values.getAsLong("itemId"))
            assertEquals(batchId2, success.values.getAsLong("batchId"))
            assertEquals(orderId2, success.values.getAsLong("refId"))
            assertEquals(orderUuid, success.values.getAsString("refUuid"))
        }

    @Test
    fun missingParent_returnsMissingParentResult() {
        val catUuid = UUID.randomUUID().toString()
        val productUuid = UUID.randomUUID().toString()

        val json =
            org.json.JSONObject().apply {
                put("uuid", productUuid)
                put("name", "شاي أخضر")
                put("categoryUuid", catUuid) // غير موجود في قاعدة 2
                put("price", 2000L)
                put("unit", "كوب")
                put("trackingMode", "NONE")
                put("isActive", 1)
            }

        val result = SyncPayloadConverter.jsonToRowValues(sqlite2, "products", json)
        assertTrue("Expected MissingParent but got $result", result is DeserializedRowResult.MissingParent)
        val missing = result as DeserializedRowResult.MissingParent
        assertEquals("products", missing.tableName)
        assertEquals(productUuid, missing.rowUuid)
        assertEquals("categories", missing.parentTable)
        assertEquals(catUuid, missing.parentUuid)
    }

    @Test
    fun derivedColumns_areNotSerializedIntoPayload() =
        runBlocking {
            val custUuid = UUID.randomUUID().toString()
            db1.posDao().insertCustomer(
                Customer(
                    name = "محمد علي",
                    phone = "01012345678",
                    address = "القاهرة",
                    creditBalance = 50000L, // مشتق
                    points = 150, // مشتق
                    totalOrders = 12, // مشتق
                    uuid = custUuid,
                ),
            )

            val json = SyncPayloadConverter.rowToJson(sqlite1, "customers", custUuid)
            assertNotNull(json)
            assertFalse("creditBalance must be excluded", json!!.has("creditBalance"))
            assertFalse("points must be excluded", json.has("points"))
            assertFalse("totalOrders must be excluded", json.has("totalOrders"))
            assertEquals("محمد علي", json.getString("name"))
        }
}
