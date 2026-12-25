package com.moamen.pos

import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import com.moamen.pos.data.AppDatabase
import com.moamen.pos.data.SyncPolicy
import com.moamen.pos.data.model.AppResult
import com.moamen.pos.data.model.AuditAction
import com.moamen.pos.data.model.CartItem
import com.moamen.pos.data.model.Category
import com.moamen.pos.data.model.Customer
import com.moamen.pos.data.model.Order
import com.moamen.pos.data.model.OrderStatus
import com.moamen.pos.data.model.PaymentMethod
import com.moamen.pos.data.model.Product
import com.moamen.pos.data.model.PurchaseInvoice
import com.moamen.pos.data.model.PurchaseItem
import com.moamen.pos.data.model.ReturnTransaction
import com.moamen.pos.data.model.StockBatch
import com.moamen.pos.data.model.StockItem
import com.moamen.pos.data.model.Supplier
import com.moamen.pos.data.model.User
import com.moamen.pos.data.repository.PosRepository
import com.moamen.pos.util.BackupHelper
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.File

/**
 * المرحلة 8 من خطة قاعدة البيانات: التحقق وإغلاق مخطط قاعدة البيانات (Schema Freeze).
 * تحتوي على الاختبارات الثمانية المعيارية للتحقق من سلامة المخطط والقيود قبل التجميد النهائي.
 */
class Phase8SchemaFreezeTest : StockTestBase() {
    private val repo by lazy { PosRepository(dao) }
    private val uuidRegex = Regex("^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$")

    /** 1. حذف مورد له فواتير شراء خام يفشل على مستوى القاعدة بفعل قيد RESTRICT */
    @Test
    fun rawDeleteSupplierWithPurchases_failsAtDbLevel() =
        runBlocking {
            val supplierId = dao.insertSupplier(Supplier(name = "مورد أقمشة"))
            val invoice =
                PurchaseInvoice(
                    invoiceNumber = "PUR-${System.nanoTime()}",
                    supplierId = supplierId,
                    supplierName = "مورد أقمشة",
                    totalAmount = m(500.0),
                    paidAmount = m(500.0),
                    paymentType = "CASH",
                )
            dao.insertPurchaseInvoice(invoice)

            try {
                db.openHelper.writableDatabase.execSQL("DELETE FROM suppliers WHERE id = $supplierId")
                fail("حذف مورد له فواتير شراء يجب أن يفشل بقيد RESTRICT في SQLite")
            } catch (_: SQLiteConstraintException) {
                // نجاح: رُفض الحذف بقيد المفتاح الأجنبي
            }
            assertNotNull(dao.getSupplierById(supplierId))
        }

    /** 2. حذف طلب له حركة مرتجع خام يفشل على مستوى القاعدة بفعل قيد RESTRICT */
    @Test
    fun rawDeleteOrderWithReturnTransaction_failsAtDbLevel() =
        runBlocking {
            val order =
                Order(
                    orderNumber = "ORD-${System.nanoTime()}",
                    totalAmount = m(100.0),
                    paymentMethod = PaymentMethod.CASH,
                )
            val orderId = dao.insertOrder(order)
            val retTx =
                ReturnTransaction(
                    returnNumber = "RET-${System.nanoTime()}",
                    orderId = orderId,
                    orderNumber = order.orderNumber,
                    totalRefundAmount = m(50.0),
                    settledAmount = m(50.0),
                )
            dao.insertReturnTransaction(retTx)

            try {
                db.openHelper.writableDatabase.execSQL("DELETE FROM orders WHERE id = $orderId")
                fail("حذف طلب له حركات مرتجعة يجب أن يفشل بقيد RESTRICT في SQLite")
            } catch (_: SQLiteConstraintException) {
                // نجاح: رُفض الحذف بقيد المفتاح الأجنبي
            }
            assertNotNull(dao.getOrderById(orderId))
        }

    /** 3. حذف صنف مخزون له بنود شراء أو منتجات مرتبطة يفشل على مستوى القاعدة بفعل قيد RESTRICT */
    @Test
    fun rawDeleteStockItemWithBatches_failsAtDbLevel() =
        runBlocking {
            val product = newSimpleProduct("سكر خام", 10.0, 20.0)
            val stockItemId = product.stockItemId!!

            try {
                db.openHelper.writableDatabase.execSQL("DELETE FROM stock_items WHERE id = $stockItemId")
                fail("حذف صنف مخزون له منتج مرتبط يجب أن يفشل بقيد RESTRICT في SQLite")
            } catch (_: SQLiteConstraintException) {
                // نجاح: رُفض الحذف بقيد المفتاح الأجنبي
            }
            assertNotNull(dao.getStockItemById(stockItemId))
        }

    /** 4. التحقق من أن كل صف متزامن يحمل uuid صالحاً ومطابقاً للشروط */
    @Test
    fun everySyncedRow_hasValidUuidMatchingLocalId() =
        runBlocking {
            val categoryId = dao.insertCategory(Category(name = "مشروبات ساخنة"))
            val product = newSimpleProduct("إسبريسو", 5.0, 20.0)
            val customerId = dao.insertCustomer(Customer(name = "عميل مميز"))
            val supplierId = dao.insertSupplier(Supplier(name = "شركة البن العالمية"))

            val cat = dao.getAllCategoriesSync().first { it.id == categoryId }
            val st = dao.getStockItemById(product.stockItemId!!)!!
            val pr = dao.getProductById(product.id)!!
            val cu = dao.getCustomerById(customerId)!!
            val su = dao.getSupplierById(supplierId)!!

            for ((table, uuid) in listOf(
                "categories" to cat.uuid,
                "stock_items" to st.uuid,
                "products" to pr.uuid,
                "customers" to cu.uuid,
                "suppliers" to su.uuid,
            )) {
                assertTrue("$table uuid فارغ", uuid.isNotBlank())
                assertTrue("$table uuid غير صالح: $uuid", uuidRegex.matches(uuid))
            }
        }

    /** 5. إلغاء الفاتورة: ينشئ سجلاً في التدقيق، وحركة كاش عكسية، ويرد المخزون */
    @Test
    fun cancellingAnOrder_createsAuditStockMovementAndCashAdjustment() =
        runBlocking {
            val userId = dao.insertUser(User(username = "admin_test", displayName = "مدير", passwordHash = "pass"))
            val product = newSimpleProduct("عصير برتقال", 5.0, 10.0)
            val stockId = product.stockItemId!!

            val orderId =
                repo.checkoutPaid(
                    cartItems = listOf(CartItem(product = product, quantity = q(2.0))),
                    paymentMethod = "CASH",
                )
            assertTrue(orderId > 0L)
            assertEquals(q(3.0), dao.getStockItemById(stockId)?.stockQuantity)

            val cancelled = repo.cancelOrder(orderId, "إلغاء تجريبي للاختبار", userId = userId)
            assertEquals(AppResult.Success(true), cancelled)

            // 1. حالة الطلب أصبحت CANCELLED
            val orderAfter = dao.getOrderById(orderId)!!
            assertEquals(OrderStatus.CANCELLED, orderAfter.status)

            // 2. رد المخزون
            assertEquals(q(5.0), dao.getStockItemById(stockId)?.stockQuantity)

            // 3. حركة كاش عكسية
            val cashTxList = dao.getAllCashTransactionsSync()
            val returnCash = cashTxList.find { it.refId == orderId && it.type == "OUT" && it.category == "SALE_CANCEL" }
            assertNotNull("يجب تسجيل حركة صرف نقدية لإلغاء الفاتورة", returnCash)

            // 4. سجل التدقيق
            val auditList = dao.getAllAuditLogSync()
            val orderAudit = auditList.find { it.entityId == orderId && it.action == AuditAction.ORDER_CANCEL }
            assertNotNull("يجب تسجيل حركة تدقيق لإلغاء الطلب", orderAudit)
        }

    /** 6. استعادة نسخة احتياطية تحتوي settledAmount خارج النطاق تُرفض فوراً */
    @Test
    fun backupWithSettledAmount_outsideRange_isRejected() {
        val badJson =
            JSONObject()
                .apply {
                    put("version", 1)
                    put("exportedAt", System.currentTimeMillis())
                    put("categories", JSONArray())
                    put("products", JSONArray())
                    put("stockItems", JSONArray())
                    put("orders", JSONArray())
                    put("orderItems", JSONArray())
                    put("customers", JSONArray())
                    put("suppliers", JSONArray())
                    put("users", JSONArray())
                    put(
                        "returnTransactions",
                        JSONArray().apply {
                            put(
                                JSONObject().apply {
                                    put("id", 1L)
                                    put("returnNumber", "RET-BAD")
                                    put("orderId", 1L)
                                    put("orderNumber", "ORD-1")
                                    put("totalRefundAmount", 1000L)
                                    put("settledAmount", 1500L) // خارج النطاق: أكبر من totalRefundAmount
                                    put("refundMethod", "نقدي")
                                },
                            )
                        },
                    )
                }.toString()

        try {
            BackupHelper.parseFullBackupJson(badJson)
            fail("النسخة التي تحتوي settledAmount أكبر من totalRefundAmount يجب أن تُرفض")
        } catch (e: IllegalArgumentException) {
            assertTrue(e.message?.contains("return_settled_out_of_range") == true)
        }
    }

    /**
     * 7. مخطط قاعدة البيانات الفعلي وقت التشغيل يطابق الملف المصدَّر 1.json: نفس الجداول، ونفس الأعمدة (الاسم والنوع و NOT NULL)،
     * ونفس الفهارس. لا نقارن identity_hash: من Room 2.7 بقى الـ hash المخزّن في room_master_table بصمة جديدة،
     * أما identityHash في ملف JSON فهو البصمة القديمة (legacy) فمش هيتطابقوا حتى لو المخطط سليم.
     */
    @Test
    fun runtimeSchema_matchesTheCommittedSchemaFile() {
        // ملف النسخة الحالية = أعلى رقم بين ملفات المخطط (1.json مجمَّد، و2.json وما بعده للنسخ اللاحقة)
        val schemaDir =
            File("schemas/com.moamen.pos.data.AppDatabase").takeIf { it.exists() }
                ?: File("app/schemas/com.moamen.pos.data.AppDatabase")
        val schemaFile =
            schemaDir
                .listFiles { file -> file.name.matches(Regex("\\d+\\.json")) }
                ?.maxByOrNull { it.nameWithoutExtension.toInt() }
                ?: File(schemaDir, "0.json")
        assertTrue("ملف مخطط النسخة الحالية غير موجود في $schemaDir", schemaFile.exists())

        val entities = JSONObject(schemaFile.readText()).getJSONObject("database").getJSONArray("entities")
        val sqlite = db.openHelper.readableDatabase
        val problems = mutableListOf<String>()
        val expectedTables = mutableSetOf<String>()

        for (i in 0 until entities.length()) {
            val entity = entities.getJSONObject(i)
            val table = entity.getString("tableName")
            expectedTables += table
            if (sqlite.actualColumns(table) != entity.expectedColumns()) problems += "أعمدة الجدول $table لا تطابق 1.json"
            if (sqlite.actualIndices(table) != entity.expectedIndices()) problems += "فهارس الجدول $table لا تطابق 1.json"
        }
        problems += sqlite.unexpectedTables(expectedTables).map { "جدول غير موجود في 1.json: $it" }

        assertTrue("مخطط القاعدة الفعلي لا يطابق ملف 1.json المعتمد: $problems", problems.isEmpty())
    }

    /** 8. التحقق من خلو معمارية بناء القاعدة من fallbackToDestructiveMigration */
    @Test
    fun databaseBuilder_hasNoFallbackToDestructiveMigration() {
        val appDbFile =
            File("src/main/java/com/moamen/pos/data/AppDatabase.kt").takeIf { it.exists() }
                ?: File("app/src/main/java/com/moamen/pos/data/AppDatabase.kt")
        assertTrue("ملف AppDatabase.kt غير موجود", appDbFile.exists())
        val content = appDbFile.readText()
        assertFalse(
            "قاعدة البيانات تحتوي على fallbackToDestructiveMigration وهذا ممنوع منعاً باتاً",
            content.contains(".fallbackToDestructiveMigration"),
        )
    }
}

/** (النوع، NOT NULL) لكل عمود في الجدول كما هو في القاعدة الفعلية. */
private fun SupportSQLiteDatabase.actualColumns(table: String): Map<String, Pair<String, Boolean>> =
    query("PRAGMA table_info(`$table`)").use { c ->
        val name = c.getColumnIndexOrThrow("name")
        val type = c.getColumnIndexOrThrow("type")
        val notNull = c.getColumnIndexOrThrow("notnull")
        buildMap { while (c.moveToNext()) put(c.getString(name), c.getString(type).uppercase() to (c.getInt(notNull) == 1)) }
    }

/** اسم كل فهرس وهل هو UNIQUE، بدون الفهارس التلقائية الخاصة بـ SQLite. */
private fun SupportSQLiteDatabase.actualIndices(table: String): Map<String, Boolean> =
    query("PRAGMA index_list(`$table`)").use { c ->
        val name = c.getColumnIndexOrThrow("name")
        val unique = c.getColumnIndexOrThrow("unique")
        buildMap {
            while (c.moveToNext()) {
                val indexName = c.getString(name)
                if (!indexName.startsWith("sqlite_autoindex")) put(indexName, c.getInt(unique) == 1)
            }
        }
    }

/** أي جدول في القاعدة غير موجود في [expected] (بدون جداول SQLite وRoom الداخلية). */
private fun SupportSQLiteDatabase.unexpectedTables(expected: Set<String>): Set<String> =
    query("SELECT name FROM sqlite_master WHERE type = 'table' AND name NOT LIKE 'sqlite_%'").use { c ->
        buildSet { while (c.moveToNext()) add(c.getString(0)) }
    } - expected - setOf("android_metadata", "room_master_table")

private fun JSONObject.expectedColumns(): Map<String, Pair<String, Boolean>> {
    val fields = getJSONArray("fields")
    return (0 until fields.length()).associate { i ->
        val field = fields.getJSONObject(i)
        field.getString("columnName") to (field.getString("affinity").uppercase() to field.optBoolean("notNull", false))
    }
}

private fun JSONObject.expectedIndices(): Map<String, Boolean> {
    val indices = optJSONArray("indices") ?: return emptyMap()
    return (0 until indices.length()).associate { i ->
        val index = indices.getJSONObject(i)
        index.getString("name") to index.optBoolean("unique", false)
    }
}
