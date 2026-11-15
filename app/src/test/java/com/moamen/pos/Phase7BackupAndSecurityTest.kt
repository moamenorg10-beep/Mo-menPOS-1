package com.moamen.pos

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.moamen.pos.data.AppDatabase
import com.moamen.pos.data.model.CashTransaction
import com.moamen.pos.data.model.Customer
import com.moamen.pos.data.model.Expense
import com.moamen.pos.data.model.Order
import com.moamen.pos.data.model.PurchaseInvoice
import com.moamen.pos.data.model.PurchaseItem
import com.moamen.pos.data.model.Shift
import com.moamen.pos.data.model.StockItem
import com.moamen.pos.data.model.Supplier
import com.moamen.pos.data.model.User
import com.moamen.pos.data.repository.PosRepository
import com.moamen.pos.util.BackupHelper
import com.moamen.pos.util.PasswordHasher
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/**
 * المرحلة 7-ب/7-ج: النسخ الاحتياطي والاستعادة مع المخطط الكامل (أعمدة المرحلة 5 وجداولها)، ولا مسار لكلمات مرور نصية.
 * معيار القبول: تصدير ثم استعادة على قاعدة نظيفة يعطي نفس أعداد السجلات والأرصدة والمعرّفات (`uuid`).
 */
class Phase7BackupAndSecurityTest : StockTestBase() {
    private val extraDatabases = mutableListOf<AppDatabase>()

    @After
    fun closeExtraDatabases() {
        extraDatabases.forEach { it.close() }
    }

    private fun newEmptyDatabase(): AppDatabase =
        Room
            .inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
            .also { extraDatabases += it }

    private fun scalar(
        d: AppDatabase,
        sql: String,
    ): Long =
        d.openHelper.readableDatabase.query(sql).use { c ->
            c.moveToFirst()
            c.getLong(0)
        }

    private fun strings(
        d: AppDatabase,
        sql: String,
    ): List<String> =
        d.openHelper.readableDatabase.query(sql).use { c ->
            val out = mutableListOf<String>()
            while (c.moveToNext()) out += c.getString(0)
            out
        }

    private fun countIn(
        d: AppDatabase,
        table: String,
    ): Int = scalar(d, "SELECT COUNT(*) FROM $table").toInt()

    private val roundTripTables =
        listOf(
            "users",
            "shifts",
            "suppliers",
            "customers",
            "stock_items",
            "stock_movements",
            "stock_batches",
            "purchase_invoices",
            "purchase_items",
            "purchase_return_transactions",
            "purchase_return_items",
            "orders",
            "expenses",
            "cash_transactions",
        )

    /** بيانات تغطي كل ما أضافته المرحلة 5: إلغاء، مرتجع مشتريات، تدقيق، ربط وردية/مستخدم/مورد، إيقاف منطقي. */
    private suspend fun seed(): Long {
        val user =
            dao.insertUser(
                User(username = "admin", displayName = "مدير", passwordHash = PasswordHasher.hash("Password123")),
            )
        val shiftId =
            dao.startShiftTransaction(
                Shift(shiftNumber = "x", cashierName = "ك", openingCash = m(100.0)),
                user,
            )
        val supplierId = dao.insertSupplier(Supplier(name = "مورد"))
        val stockItemId =
            dao.insertStockItemNew(
                StockItem(name = "سكر", unit = "كجم", costPerUnitMilli = c(10.0), stockQuantity = 0L, minStockAlert = 0L),
            )
        val invoiceId =
            dao.executePurchaseTransaction(
                PurchaseInvoice(
                    invoiceNumber = "x",
                    supplierId = supplierId,
                    supplierName = "مورد",
                    totalAmount = m(100.0),
                    paidAmount = m(100.0),
                    paymentType = "CASH",
                    paymentStatus = "PAID",
                ),
                listOf(
                    PurchaseItem(
                        purchaseInvoiceId = 0,
                        stockItemId = stockItemId,
                        itemName = "سكر",
                        unit = "كجم",
                        quantity = q(10.0),
                        unitCostMilli = c(10.0),
                        totalCost = m(100.0),
                        batchNumber = "B1",
                    ),
                ),
            )
        val purchaseItem = dao.getPurchaseItemsForInvoiceSync(invoiceId).single()
        dao.executePurchaseReturnTransaction(invoiceId, mapOf(purchaseItem.id to q(4.0)), "CASH", "تالف", user)

        val orderId =
            dao.insertOrder(
                Order(
                    orderNumber = "x",
                    totalAmount = m(50.0),
                    paymentMethod = "نقدي",
                    shiftId = shiftId,
                    userId = user,
                    status = "COMPLETED",
                ),
            )
        dao.executeCancelOrderTransaction(orderId, "خطأ في الطلب", user)

        dao.insertExpenseWithCashTransaction(
            Expense(title = "نقل", category = "نقل", amount = m(5.0), supplierId = supplierId, userId = user),
        )
        dao.insertCashTransaction(CashTransaction(type = "IN", amount = m(7.0), reason = "يدوي"))

        dao.insertSupplier(Supplier(name = "مورد موقوف", isActive = false, deletedAt = 123L))
        dao.insertCustomer(Customer(name = "عميل موقوف", isActive = false, deletedAt = 456L))
        return orderId
    }

    private suspend fun exportJson(): String = BackupHelper.createFullBackupJson(PosRepository(dao).exportFullBackupData())

    private suspend fun restoreInto(
        target: AppDatabase,
        json: String,
    ) {
        PosRepository(target.posDao())
            .restoreFullDatabase(BackupHelper.parseFullBackupJson(json, requireAllSections = true))
    }

    // ------------------------------------------------------------------ 7-ب

    @Test
    fun exportThenRestoreOnCleanDatabase_keepsCountsUuidsAndBalances() =
        runBlocking {
            seed()
            val json = exportJson()
            val target = newEmptyDatabase()

            restoreInto(target, json)

            for (table in roundTripTables) {
                assertEquals("عدد صفوف $table", count(table), countIn(target, table))
                assertEquals(
                    "uuid في $table",
                    strings(db, "SELECT uuid FROM $table ORDER BY uuid"),
                    strings(target, "SELECT uuid FROM $table ORDER BY uuid"),
                )
            }
            for (sql in listOf(
                "SELECT COALESCE(SUM(stockQuantity),0) FROM stock_items",
                "SELECT COALESCE(SUM(balance),0) FROM suppliers",
                "SELECT COALESCE(SUM(creditBalance),0) FROM customers",
                "SELECT COALESCE(SUM(totalAmount),0) FROM orders",
                "SELECT COALESCE(SUM(amount),0) FROM cash_transactions",
            )) {
                assertEquals(sql, scalar(db, sql), scalar(target, sql))
            }
        }

    @Test
    fun restore_keepsCancellationDetails_cashCategories_andLinks() =
        runBlocking {
            val orderId = seed()
            val json = exportJson()
            val target = newEmptyDatabase()
            restoreInto(target, json)

            val original = dao.getOrderById(orderId)!!
            val restored = target.posDao().getOrderById(orderId)!!
            assertEquals("CANCELLED", restored.status)
            assertNotNull(restored.cancelledAt)
            assertEquals(original.cancelledAt, restored.cancelledAt)
            assertEquals(original.cancelledBy, restored.cancelledBy)
            assertEquals("خطأ في الطلب", restored.cancelReason)
            assertEquals(original.uuid, restored.uuid)
            assertEquals(original.deviceId, restored.deviceId)
            assertEquals(original.seq, restored.seq)

            val categorySql = "SELECT category || ':' || COUNT(*) FROM cash_transactions GROUP BY category ORDER BY category"
            assertEquals(strings(db, categorySql), strings(target, categorySql))

            val linkSql = "SELECT COALESCE(shiftId,-1) || '/' || COALESCE(userId,-1) || '/' || COALESCE(supplierId,-1) FROM expenses"
            assertEquals(strings(db, linkSql), strings(target, linkSql))
            val cashLinkSql = "SELECT COALESCE(shiftId,-1) || '/' || COALESCE(userId,-1) || '/' || refId FROM cash_transactions ORDER BY uuid"
            assertEquals(strings(db, cashLinkSql), strings(target, cashLinkSql))
        }

    @Test
    fun restore_keepsSoftDeletedRows_insteadOfResurrectingThem() =
        runBlocking {
            seed()
            val json = exportJson()
            val target = newEmptyDatabase()
            restoreInto(target, json)

            val supplier = target.posDao().getAllSuppliersSync().single { it.name == "مورد موقوف" }
            assertFalse(supplier.isActive)
            assertEquals(123L, supplier.deletedAt)
            val customer = target.posDao().getAllCustomersSync().single { it.name == "عميل موقوف" }
            assertFalse(customer.isActive)
            assertEquals(456L, customer.deletedAt)
        }

    @Test
    fun restore_bringsPurchaseReturnsBack_withTheirItems() =
        runBlocking {
            seed()
            val json = exportJson()
            val target = newEmptyDatabase()
            restoreInto(target, json)

            val original = dao.getAllPurchaseReturnsSync().single()
            val restored = target.posDao().getAllPurchaseReturnsSync().single()
            assertEquals(original.returnNumber, restored.returnNumber)
            assertEquals(original.totalAmount, restored.totalAmount)
            assertEquals(original.uuid, restored.uuid)
            assertEquals(original.shiftId, restored.shiftId)
            assertEquals(
                dao.getAllPurchaseReturnItemsSync().map { it.uuid to it.quantity },
                target.posDao().getAllPurchaseReturnItemsSync().map { it.uuid to it.quantity },
            )
        }

    @Test
    fun restore_mergesAuditLog_withoutDuplicates_andLogsTheRestoreItself() =
        runBlocking {
            seed()
            val sourceAudit = count("audit_log")
            assertTrue("البيانات الأولية تنتج صفوف تدقيق", sourceAudit > 0)
            val json = exportJson()
            val target = newEmptyDatabase()

            restoreInto(target, json)
            assertEquals("صفوف المصدر + سطر الاستعادة", sourceAudit + 1, countIn(target, "audit_log"))
            val restoredUuids = strings(target, "SELECT uuid FROM audit_log").toSet()
            assertTrue(restoredUuids.containsAll(strings(db, "SELECT uuid FROM audit_log")))

            // استعادة ثانية لنفس الملف: لا تتضاعف صفوف المصدر (تُتجاهل بالـ uuid)، ويُضاف سطر استعادة جديد فقط
            restoreInto(target, json)
            assertEquals(sourceAudit + 2, countIn(target, "audit_log"))
        }

    @Test
    fun restore_keepsAuditRowsAlreadyPresentOnTheTargetDevice() =
        runBlocking {
            seed()
            val json = exportJson()
            val target = newEmptyDatabase()
            target.posDao().logAudit(action = "SOME_LOCAL_ACTION", entityType = "orders", entityId = 1L, details = "محلي")

            restoreInto(target, json)

            assertEquals(1, strings(target, "SELECT id FROM audit_log WHERE action = 'SOME_LOCAL_ACTION'").size)
        }

    @Test
    fun backupWithPurchaseReturnWhoseInvoiceIsMissing_dropsTheOrphan_insteadOfFailing() =
        runBlocking {
            seed()
            val root = JSONObject(exportJson())
            root.put("purchaseInvoices", org.json.JSONArray())
            root.put("purchaseItems", org.json.JSONArray())
            val target = newEmptyDatabase()

            restoreInto(target, root.toString())

            assertEquals(0, countIn(target, "purchase_return_transactions"))
            assertEquals(0, countIn(target, "purchase_return_items"))
        }

    // ------------------------------------------------------------------ 7-ج

    @Test
    fun passwordVerifier_hasNoPlainTextPath() {
        val hashed = PasswordHasher.hash("Password123")
        assertTrue(PasswordHasher.verify("Password123", hashed))
        assertFalse(PasswordHasher.verify("wrong", hashed))
        assertFalse("القيمة غير المجزّأة تُرفض ولو طابقت", PasswordHasher.verify("abc12345", "abc12345"))
        assertFalse(PasswordHasher.verify("", ""))
    }

    @Test
    fun restoreRejectsUsersWithUnhashedPasswords() =
        runBlocking {
            seed()
            val root = JSONObject(exportJson())
            root.getJSONArray("users").getJSONObject(0).put("password", "plain-text")
            try {
                BackupHelper.parseFullBackupJson(root.toString(), requireAllSections = true)
                fail("كلمة مرور غير مجزّأة في النسخة يجب أن تُرفض")
            } catch (e: IllegalArgumentException) {
                assertTrue(e.message!!.contains("غير مجزّأة"))
            }
        }

    @Test
    fun exportNeverContainsAPlainPassword() =
        runBlocking {
            dao.insertUser(User(username = "legacy", displayName = "قديم", passwordHash = "legacy-plain-123"))
            val json = exportJson()
            assertFalse(json.contains("legacy-plain-123"))
            val exported = JSONObject(json).getJSONArray("users").getJSONObject(0).getString("password")
            assertTrue(PasswordHasher.isHashed(exported))
            assertTrue(PasswordHasher.verify("legacy-plain-123", exported))
        }
}
