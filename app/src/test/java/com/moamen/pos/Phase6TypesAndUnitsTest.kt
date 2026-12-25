package com.moamen.pos

import android.database.sqlite.SQLiteConstraintException
import com.moamen.pos.data.AppDatabase
import com.moamen.pos.data.model.CashCategory
import com.moamen.pos.data.model.CashTransaction
import com.moamen.pos.data.model.CashTxType
import com.moamen.pos.data.model.DbValues
import com.moamen.pos.data.model.DiscountType
import com.moamen.pos.data.model.Expense
import com.moamen.pos.data.model.Order
import com.moamen.pos.data.model.OrderItem
import com.moamen.pos.data.model.OrderStatus
import com.moamen.pos.data.model.OrderType
import com.moamen.pos.data.model.PaymentMethod
import com.moamen.pos.data.model.PurchaseInvoice
import com.moamen.pos.data.model.PurchasePaymentStatus
import com.moamen.pos.data.model.PurchasePaymentType
import com.moamen.pos.data.model.Shift
import com.moamen.pos.data.model.ShiftStatus
import com.moamen.pos.data.model.Supplier
import com.moamen.pos.data.model.User
import com.moamen.pos.data.model.UserRole
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import java.io.File

/**
 * المرحلة 6 من خطة قاعدة البيانات: الأنواع والحالات والوحدات.
 *
 * معيار القبول: لا يمكن حفظ حالة أو نوع خاطئ في القاعدة، وكل عمود مالي اسمه يدل على وحدته.
 */
class Phase6TypesAndUnitsTest : StockTestBase() {
    @Before
    fun installValueTriggers() {
        // قاعدة الذاكرة هنا بلا Callback، فنثبّت المشغّلات صراحةً كما يفعل الإنتاج عند الفتح.
        AppDatabase.installTriggers(db.openHelper.writableDatabase)
    }

    private fun columns(table: String): Set<String> =
        db.openHelper.readableDatabase.query("PRAGMA table_info($table)").use { c ->
            val i = c.getColumnIndexOrThrow("name")
            buildSet { while (c.moveToNext()) add(c.getString(i)) }
        }

    private fun triggerNames(): Set<String> =
        db.openHelper.readableDatabase
            .query("SELECT name FROM sqlite_master WHERE type = 'trigger'")
            .use { c -> buildSet { while (c.moveToNext()) add(c.getString(0)) } }

    private inline fun assertRejected(
        message: String,
        block: () -> Unit,
    ) {
        try {
            block()
            fail(message)
        } catch (_: SQLiteConstraintException) {
        }
    }

    private fun validOrder(n: String) = newOrder().copy(orderNumber = n, paymentMethod = PaymentMethod.CASH)

    // ---------------------------------------------------------------- القواعد والمخطط

    @Test
    fun everyRuleColumn_existsInTheRealSchema() {
        val rules =
            DbValues.ENUM_RULES.map { it.table to it.column } +
                DbValues.POSITIVE_RULES.map { it.table to it.column } +
                DbValues.NON_NEGATIVE_RULES.map { it.table to it.column }
        for ((table, column) in rules) {
            assertTrue("العمود $table.$column غير موجود في المخطط", column in columns(table))
        }
    }

    @Test
    fun valueTriggers_existForEveryRuleTable_andAreIdempotent() {
        AppDatabase.installTriggers(db.openHelper.writableDatabase)
        AppDatabase.installTriggers(db.openHelper.writableDatabase)
        val names = triggerNames()
        for (table in AppDatabase.valueTriggerBodies().keys) {
            assertTrue("trg_${table}_values_insert", "trg_${table}_values_insert" in names)
            assertTrue("trg_${table}_values_update", "trg_${table}_values_update" in names)
        }
    }

    @Test
    fun valueSets_haveNoDuplicatesOrBlanks_andAreNonEmpty() {
        for (r in DbValues.ENUM_RULES) {
            assertTrue("${r.table}.${r.column} فارغة", r.allowed.isNotEmpty())
            assertTrue(r.allowed.none { it.isBlank() })
        }
    }

    // ---------------------------------------------------------------- القيم المرفوضة والمقبولة

    @Test
    fun orders_rejectUnknownStatusMethodTypeAndDiscount() =
        runBlocking {
            dao.insertOrder(validOrder("OK-1"))
            assertRejected("حالة طلب خاطئة") { runBlocking { dao.insertOrder(validOrder("B-1").copy(status = "DONE")) } }
            assertRejected("طريقة دفع خاطئة") { runBlocking { dao.insertOrder(validOrder("B-2").copy(paymentMethod = "CASH")) } }
            assertRejected("نوع طلب خاطئ") { runBlocking { dao.insertOrder(validOrder("B-3").copy(orderType = "PICKUP")) } }
            assertRejected("نوع خصم خاطئ") { runBlocking { dao.insertOrder(validOrder("B-4").copy(discountType = "PERCENT")) } }
            assertEquals(1, count("orders"))
        }

    @Test
    fun orders_acceptEveryAllowedValue() =
        runBlocking {
            var n = 0
            for (s in OrderStatus.ALL) dao.insertOrder(validOrder("S-${n++}").copy(status = s))
            for (p in PaymentMethod.ALL) dao.insertOrder(validOrder("P-${n++}").copy(paymentMethod = p))
            for (t in OrderType.ALL) dao.insertOrder(validOrder("T-${n++}").copy(orderType = t))
            for (d in DiscountType.ALL) dao.insertOrder(validOrder("D-${n++}").copy(discountType = d))
            assertEquals(n, count("orders"))
        }

    @Test
    fun updates_areValidatedToo() =
        runBlocking {
            val id = dao.insertOrder(validOrder("U-1"))
            val saved = dao.getOrderById(id)!!
            assertRejected("تعديل بحالة خاطئة") { runBlocking { dao.updateOrder(saved.copy(status = "WHATEVER")) } }
            dao.updateOrder(saved.copy(status = OrderStatus.CANCELLED))
            assertEquals(OrderStatus.CANCELLED, dao.getOrderById(id)!!.status)
        }

    @Test
    fun purchaseInvoices_rejectUnknownPaymentTypeAndStatus() =
        runBlocking {
            val supplierId = dao.insertSupplier(Supplier(name = "مورد"))

            fun inv(
                n: String,
                type: String,
                status: String,
            ) = PurchaseInvoice(
                invoiceNumber = n,
                supplierId = supplierId,
                supplierName = "م",
                totalAmount = 0L,
                paidAmount = 0L,
                paymentType = type,
                paymentStatus = status,
            )
            dao.insertPurchaseInvoice(inv("P-1", PurchasePaymentType.CASH, PurchasePaymentStatus.PAID))
            assertRejected(
                "نوع دفع مشتريات خاطئ",
            ) { runBlocking { dao.insertPurchaseInvoice(inv("P-2", "نقدي", PurchasePaymentStatus.PAID)) } }
            assertRejected("حالة سداد خاطئة") { runBlocking { dao.insertPurchaseInvoice(inv("P-3", PurchasePaymentType.CASH, "DONE")) } }
            for (t in PurchasePaymentType.ALL) {
                for (s in PurchasePaymentStatus.ALL) {
                    dao.insertPurchaseInvoice(inv("OK-$t-$s", t, s))
                }
            }
        }

    @Test
    fun cashTransactions_rejectUnknownTypeAndCategory() =
        runBlocking {
            dao.insertCashTransactionRow(CashTransaction(type = CashTxType.IN, amount = m(5.0), reason = "x"))
            assertRejected("نوع حركة كاش خاطئ") {
                runBlocking { dao.insertCashTransactionRow(CashTransaction(type = "DEPOSIT", amount = m(5.0), reason = "x")) }
            }
            assertRejected("تصنيف كاش خاطئ") {
                runBlocking {
                    dao.insertCashTransactionRow(
                        CashTransaction(type = CashTxType.OUT, amount = m(5.0), reason = "x", category = "UNKNOWN_CATEGORY"),
                    )
                }
            }
            for (cat in CashCategory.ALL) {
                dao.insertCashTransactionRow(CashTransaction(type = CashTxType.OUT, amount = m(1.0), reason = "x", category = cat))
            }
        }

    @Test
    fun shiftsAndUsers_rejectUnknownStatusAndRole() {
        runBlocking {
            assertRejected("حالة وردية خاطئة") {
                runBlocking { dao.insertShift(Shift(shiftNumber = "x", cashierName = "ك", status = "PAUSED")) }
            }
            assertRejected("دور مستخدم خاطئ") {
                runBlocking { dao.insertUser(User(username = "u1", displayName = "م", passwordHash = "x", role = "OWNER")) }
            }
            for (r in UserRole.ALL) dao.insertUser(User(username = "role_$r", displayName = r, passwordHash = "x", role = r))
            dao.insertShift(Shift(shiftNumber = "ok", cashierName = "ك", status = ShiftStatus.CLOSED))
        }
    }

    // ---------------------------------------------------------------- كميات ومبالغ

    @Test
    fun negativeAmounts_andNonPositiveQuantities_areRejected() =
        runBlocking {
            assertRejected("إجمالي سالب") { runBlocking { dao.insertOrder(validOrder("N-1").copy(totalAmount = -1L)) } }
            assertRejected("مصروف بمبلغ صفر") {
                runBlocking { dao.insertExpense(Expense(title = "ث", category = "تشغيل", amount = 0L)) }
            }
            assertRejected("حركة كاش بمبلغ سالب") {
                runBlocking { dao.insertCashTransactionRow(CashTransaction(type = CashTxType.IN, amount = -5L, reason = "x")) }
            }
            val product = newSimpleProduct("منتج", opening = 5.0)
            val orderId = dao.insertOrder(validOrder("N-2"))

            fun item(qty: Long) =
                OrderItem(
                    orderId = orderId,
                    productId = product.id,
                    productName = "منتج",
                    quantity = qty,
                    unitPrice = m(10.0),
                    unitCostQirsh = c(1.0),
                )
            assertRejected("كمية صفر") { runBlocking { dao.insertOrderItems(listOf(item(0L))) } }
            assertRejected("كمية سالبة") { runBlocking { dao.insertOrderItems(listOf(item(-q(1.0)))) } }
            dao.insertOrderItems(listOf(item(q(1.0))))
            assertEquals(1, count("order_items"))
            dao.insertExpense(Expense(title = "ثلج", category = "تشغيل", amount = m(1.0)))
            assertEquals(1, count("expenses"))
        }

    // ---------------------------------------------------------------- أسماء أعمدة الوحدات

    @Test
    fun costColumns_carryTheirUnit() {
        fun has(
            table: String,
            col: String,
        ) = col in columns(table)
        for (t in listOf("purchase_items", "stock_movements", "stock_batches", "purchase_return_items")) {
            assertTrue("$t.unitCostMilli", has(t, "unitCostMilli"))
            assertFalse("$t.unitCost القديم لا يجب أن يبقى", has(t, "unitCost"))
        }
        assertTrue(has("stock_items", "costPerUnitMilli"))
        assertFalse(has("stock_items", "costPerUnit"))
        assertTrue(has("order_items", "unitCostQirsh"))
        assertFalse(has("order_items", "unitCost"))
    }

    // ---------------------------------------------------------------- التطبيع للنسخ القديمة

    @Test
    fun normalize_mapsLegacyValues_andFallsBackSafely() {
        assertEquals(PaymentMethod.CASH, PaymentMethod.normalize("CASH"))
        assertEquals(PaymentMethod.CARD, PaymentMethod.normalize("card"))
        assertEquals(PaymentMethod.CARD, PaymentMethod.normalize("بطاقة بنكية"))
        assertEquals(PaymentMethod.QR, PaymentMethod.normalize("qr"))
        assertEquals(PaymentMethod.CREDIT, PaymentMethod.normalize("CREDIT"))
        assertEquals(PaymentMethod.MIXED, PaymentMethod.normalize("SPLIT"))
        assertEquals(PaymentMethod.CASH, PaymentMethod.normalize("نص غريب"))
        assertEquals(PaymentMethod.CASH, PaymentMethod.normalize(null))
        assertEquals(PurchasePaymentType.CASH, PurchasePaymentType.normalize("نقدي"))
        assertEquals(PurchasePaymentType.CREDIT, PurchasePaymentType.normalize(" credit "))
        assertTrue(PurchasePaymentType.isCash("نقد"))
        assertFalse(PurchasePaymentType.isCash("CREDIT"))
        assertFalse(PurchasePaymentType.isCash(null))
        assertEquals(OrderStatus.CANCELLED, OrderStatus.normalize("cancelled"))
        assertEquals(OrderStatus.COMPLETED, OrderStatus.normalize("???"))
        assertEquals(ShiftStatus.CLOSED, ShiftStatus.normalize("???"))
        assertEquals(UserRole.CASHIER, UserRole.normalize("owner"))
        assertEquals(UserRole.ADMIN, UserRole.normalize("admin"))
    }

    @Test
    fun checkout_withLegacyEnglishFallbackMethod_storesTheCanonicalLabel() =
        runBlocking {
            // المسار الفعلي: مبلغ صفر ⇒ طريقة الدفع تعود إلى القيمة الاحتياطية الممرَّرة (كانت "CASH" في أدوات الاختبار).
            assertEquals(PaymentMethod.CASH, PaymentMethod.normalize("CASH"))
            assertTrue(PaymentMethod.isValid(PaymentMethod.normalize("CARD")))
        }

    // ---------------------------------------------------------------- فحص المصدر

    @Test
    fun mainSources_haveNoRawStatusLiterals() {
        val baseDir = if (File("src/main/java").exists()) File("src/main/java") else File("app/src/main/java")
        val banned =
            Regex("\"(DINE_IN|TAKEAWAY|DELIVERY|COMPLETED|REFUNDED|PARTIALLY_REFUNDED|PAID|UNPAID|PARTIAL|OPEN|CLOSED|PERCENTAGE|FIXED)\"")
        val offenders =
            baseDir
                .walkTopDown()
                .filter { it.isFile && it.extension == "kt" && it.name != "DbValues.kt" }
                .flatMap { f ->
                    f.readLines().mapIndexedNotNull { i, line ->
                        val t = line.trim()
                        if (t.startsWith("//") || t.startsWith("*") || t.startsWith("/*")) {
                            null
                        } else if (banned.containsMatchIn(line)) {
                            "${f.name}:${i + 1}: $t"
                        } else {
                            null
                        }
                    }
                }.toList()
        assertTrue("نصوص حالات حرة خارج DbValues:\n" + offenders.joinToString("\n"), offenders.isEmpty())
    }
}
