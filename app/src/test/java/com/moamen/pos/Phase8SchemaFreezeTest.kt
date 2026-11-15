package com.moamen.pos

import android.content.Context
import android.database.sqlite.SQLiteConstraintException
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
            val returnCash = cashTxList.find { it.refId == orderId && it.type == "OUT" && it.category == "RETURN" }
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

    /** 7. بصمة مخطط Room الفعلية وقت التشغيل تطابق بصمة الملف المصدَّر 1.json */
    @Test
    fun runtimeSchemaHash_equalsTheCommittedSchemaFile() {
        val runtimeHash =
            db.openHelper.readableDatabase
                .query(
                    "SELECT identity_hash FROM room_master_table WHERE id = 42",
                ).use { cursor ->
                    if (cursor.moveToFirst()) cursor.getString(0) else ""
                }
        assertTrue("بصمة وقت التشغيل غير موجودة في room_master_table", runtimeHash.isNotBlank())

        val schemaFile =
            File("schemas/com.moamen.pos.data.AppDatabase/1.json").takeIf { it.exists() }
                ?: File("app/schemas/com.moamen.pos.data.AppDatabase/1.json")
        assertTrue("ملف المخطط 1.json غير موجود", schemaFile.exists())

        val json = JSONObject(schemaFile.readText())
        val committedHash = json.getJSONObject("database").getString("identityHash")

        assertEquals("بصمة المخطط الفعلي لا تطابق ملف 1.json المعتمد", committedHash, runtimeHash)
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
