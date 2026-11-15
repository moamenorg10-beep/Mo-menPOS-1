package com.moamen.pos

import com.moamen.pos.data.CustomerLedgerRaw
import com.moamen.pos.data.CustomerOrderRow
import com.moamen.pos.data.CustomerReturnRow
import com.moamen.pos.data.CustomerStatementEngine
import com.moamen.pos.data.StatementEntryType
import com.moamen.pos.data.model.Customer
import com.moamen.pos.data.model.CustomerPayment
import com.moamen.pos.data.model.Order
import com.moamen.pos.data.model.OrderItem
import com.moamen.pos.data.model.ReturnTransaction
import com.moamen.pos.ui.screens.reports.CustomerReports
import com.moamen.pos.ui.screens.reports.ReportCatalog
import com.moamen.pos.ui.screens.reports.ReportFormats
import com.moamen.pos.ui.screens.reports.ReportParam
import com.moamen.pos.ui.screens.reports.ReportParamValue
import com.moamen.pos.ui.screens.reports.ReportRequest
import com.moamen.pos.ui.screens.reports.ReportTable
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.GregorianCalendar
import java.util.TimeZone

/**
 * خطة صفحة الاستعلامات — المرحلة 3 (العملاء): اختبار كل تقرير على بيانات مزروعة، ومطابقة الرصيد الأخير في كشف الحساب
 * لـ `customers.creditBalance` لكل عميل، واختبار عميل بلا حركات وعميل بحركات قبل الفترة.
 * المنطقة الزمنية ثابتة (GMT+3) كما في Phase2ReportsTest.
 *
 * العميل «أحمد» (c1):
 *   قبل الفترة: فاتورة o1 (إجمالي 100، آجل 40) يوم 5 · مرتجع R1 (50، على حسابه، الدين الملغي 20 والراجع 30) يوم 6 · سداد 10 يوم 7
 *   في الفترة (10 و11): فاتورة آجل o2 (50) · فاتورة نقدية o3 (30) · سداد بطاقة 15 · مرتجع R2 (25، كله دين ملغي) · مرتجع نقدي R3 (10)
 *   بعد الفترة: فاتورة o4 (آجل 10) يوم 12.
 *   الرصيد: قبل الفترة −20، نهاية الفترة −10، وبعد o4 يصير 0 = المخزَّن.
 */
class Phase3ReportsTest : StockTestBase() {
    private val zone = TimeZone.getTimeZone("GMT+03:00")
    private val formats = ReportFormats(zone)

    private fun at(
        day: Int,
        hour: Int,
        minute: Int = 0,
        second: Int = 0,
    ): Long {
        val cal = GregorianCalendar(zone)
        cal.clear()
        cal.set(2026, java.util.Calendar.OCTOBER, day, hour, minute, second)
        return cal.timeInMillis
    }

    private val from get() = at(10, 0)
    private val to get() = at(11, 23, 59, 59) + 999

    private var orderSeq = 0
    private var returnSeq = 0

    private fun order(
        at: Long,
        total: Long,
        method: String,
        customerId: Long,
        name: String,
        cash: Long = 0L,
        card: Long = 0L,
        credit: Long = 0L,
        status: String = "COMPLETED",
        tax: Long = 0L,
        discount: Long = 0L,
    ) = Order(
        orderNumber = "T-${++orderSeq}",
        customerId = customerId,
        totalAmount = total,
        taxAmount = tax,
        paymentMethod = method,
        customerName = name,
        status = status,
        discountAmount = discount,
        cashPaid = cash,
        cardPaid = card,
        creditAmount = credit,
        createdAt = at,
    )

    private fun ret(
        orderId: Long,
        orderNumber: String,
        refund: Long,
        settled: Long,
        method: String,
        at: Long,
    ) = ReturnTransaction(
        returnNumber = "R-${++returnSeq}",
        orderId = orderId,
        orderNumber = orderNumber,
        totalRefundAmount = refund,
        settledAmount = settled,
        refundMethod = method,
        createdAt = at,
    )

    private fun pay(
        customerId: Long,
        amount: Long,
        method: String,
        note: String,
        at: Long,
    ) = CustomerPayment(
        customerId = customerId,
        amount = amount,
        method = method,
        note = note,
        createdAt = at,
        shiftId = null,
        userId = null,
    )

    private var c1 = 0L
    private var c2 = 0L
    private var c3 = 0L
    private var o2Number = ""
    private var o3Number = ""

    private suspend fun seed() {
        val tea = newSimpleProduct("شاي", 100.0)
        // أرصدة العملاء المخزَّنة مطابقة للحركات كلها (بما فيها o4 بعد الفترة)
        c1 = dao.insertCustomer(Customer(name = "أحمد", phone = "0100", points = 5, creditBalance = 0L))
        c2 = dao.insertCustomer(Customer(name = "سارة", phone = "0111", points = 7, creditBalance = 1_500L))
        c3 = dao.insertCustomer(Customer(name = "بلا حركات", creditBalance = 0L))

        val o1 = dao.insertOrder(order(at(5, 12), 10_000, "مختلط", c1, "أحمد", cash = 6_000, credit = 4_000))
        val o2Order = order(at(10, 10), 5_000, "آجل", c1, "أحمد", credit = 5_000)
        val o2 = dao.insertOrder(o2Order)
        o2Number = o2Order.orderNumber
        val o3Order = order(at(10, 11), 3_000, "نقدي", c1, "أحمد", cash = 3_000)
        val o3 = dao.insertOrder(o3Order)
        o3Number = o3Order.orderNumber
        dao.insertOrder(order(at(10, 13), 9_000, "آجل", c1, "أحمد", credit = 9_000, status = "CANCELLED")) // ملغاة: مستبعدة
        dao.insertOrder(order(at(12, 9), 1_000, "آجل", c1, "أحمد", credit = 1_000)) // o4 بعد الفترة
        dao.insertOrder(order(at(10, 15), 2_000, "آجل", c2, "سارة", credit = 2_000))

        dao.insertOrderItems(
            listOf(
                OrderItem(
                    orderId = o2,
                    productId = tea.id,
                    productName = "شاي",
                    quantity = q(1.0),
                    unitPrice = 5_000,
                    discountAmount = 100,
                ),
                OrderItem(orderId = o3, productId = tea.id, productName = "شاي", quantity = q(2.0), unitPrice = 1_500),
            ),
        )

        // مرتجع R1 على o1 (آجله 40 من 100): الدين الملغي = 50×40/100 = 20، والراجع على حسابه 30
        dao.insertReturnTransaction(ret(o1, "T-1", 5_000, 3_000, "رصيد عميل", at(6, 10)))
        // R2 على o2 (آجل كامل): الدين الملغي = 25 كله، فلا راجع (مردود «نقدي» لكن بلا مبلغ فعلي)
        dao.insertReturnTransaction(ret(o2, o2Number, 2_500, 0, "نقدي", at(11, 9)))
        // R3 على o3 (نقدية بلا آجل): ردّ نقدي 10 لا يمس الحساب
        dao.insertReturnTransaction(ret(o3, o3Number, 1_000, 1_000, "نقدي", at(11, 10)))

        dao.insertCustomerPayment(pay(c1, 1_000, "نقدي", "", at(7, 12)))
        dao.insertCustomerPayment(pay(c1, 1_500, "بطاقة", "دفعة", at(10, 12)))
        dao.insertCustomerPayment(pay(c2, 500, "نقدي", "", at(10, 16)))
    }

    private suspend fun table(
        id: String,
        customerId: Long? = null,
        options: Map<String, Boolean> = emptyMap(),
        f: Long = from,
        t: Long = to,
    ): ReportTable {
        val params = if (customerId == null) emptyMap() else mapOf(ReportParam.CUSTOMER to ReportParamValue(customerId.toString(), "عميل"))
        return CustomerReports.build(ReportRequest(ReportCatalog.byId(id)!!, f, t, params, options), reportRepository, formats)
    }

    // ------------------------------------------------------------------ كشف الحساب

    @Test
    fun statementShowsOpeningBalanceMovementsAndRunningBalance() =
        runBlocking {
            seed()
            val t = table("customer_statement", c1)
            assertTrue(t.isWellFormed)
            assertEquals(listOf("التاريخ", "المرجع", "البيان", "مدين", "دائن", "الرصيد"), t.columns.map { it.title })
            // رصيد قبل الفترة + o2 + سداد البطاقة + R2 (الفاتورة النقدية o3 وR3 مخفيان افتراضيًا)
            assertEquals(4, t.rows.size)
            assertEquals("رصيد ما قبل الفترة", t.rows[0].cells[2])
            assertEquals("-20.00", t.rows[0].cells[5])
            assertEquals(o2Number, t.rows[1].cells[1])
            assertEquals("50.00", t.rows[1].cells[3])
            assertEquals("30.00", t.rows[1].cells[5])
            assertEquals("15.00", t.rows[2].cells[4])
            assertEquals("15.00", t.rows[2].cells[5])
            assertEquals("25.00", t.rows[3].cells[4])
            assertEquals("-10.00", t.rows[3].cells[5])
            val totals = t.totals!!.cells
            assertEquals("50.00", totals[3])
            assertEquals("40.00", totals[4])
            assertEquals("-10.00", totals[5])
            assertEquals("-20.00", t.summary.first { it.label == "الرصيد قبل الفترة" }.value)
            assertEquals("-10.00", t.summary.first { it.label == "الرصيد في نهاية الفترة" }.value)
        }

    @Test
    fun statementToggles() =
        runBlocking {
            seed()
            val detailed = table("customer_statement", c1, mapOf("detailed" to true))
            assertTrue(detailed.rows.any { it.cells[2].startsWith("• شاي") })
            assertTrue(detailed.isWellFormed)

            val noBalance = table("customer_statement", c1, mapOf("hide_balance_column" to true))
            assertEquals(5, noBalance.columns.size)
            assertTrue(noBalance.rows.all { it.cells.size == 5 })
            assertTrue(noBalance.isWellFormed)

            val noOpening = table("customer_statement", c1, mapOf("hide_opening_balance" to true))
            assertEquals(3, noOpening.rows.size)
            assertTrue(noOpening.summary.none { it.label == "الرصيد قبل الفترة" })
            // إخفاء رصيد ما قبل الفترة لا يغيّر الرصيد الجاري
            assertEquals("-10.00", noOpening.rows.last().cells[5])

            val withCash = table("customer_statement", c1, mapOf("show_cash_invoices" to true))
            assertEquals(6, withCash.rows.size)
            assertTrue(withCash.rows.any { it.cells[1] == o3Number && it.cells[2] == "فاتورة نقدية" })
            // الأسطر الإعلامية لا تدخل الإجماليات ولا تغيّر الرصيد
            assertEquals("50.00", withCash.totals!!.cells[3])
            assertEquals("40.00", withCash.totals!!.cells[4])
            assertEquals("-10.00", withCash.rows.last().cells[5])
        }

    @Test
    fun lastBalanceEqualsStoredCreditBalanceForEveryCustomer() =
        runBlocking {
            seed()
            dao.getAllCustomersSync().forEach { customer ->
                val raw = dao.loadCustomerLedger(customer.id, from, Long.MAX_VALUE)
                val statement = CustomerStatementEngine.build(raw, from)
                assertEquals("رصيد ${customer.name}", customer.creditBalance, statement.closingBalance)
                assertEquals(statement.closingBalance, statement.components.expected)
            }
            // فترة تنتهي قبل فاتورة o4: رصيد نهاية الفترة −10 ويختلف عن المخزَّن (0) لأن الفترة لا تنتهي الآن
            val untilDay11 = CustomerStatementEngine.build(dao.loadCustomerLedger(c1, from, to), from)
            assertEquals(-1_000L, untilDay11.closingBalance)
        }

    @Test
    fun customerWithoutMovementsAndCustomerWithMovementsBeforeThePeriod() =
        runBlocking {
            seed()
            val none = table("customer_statement", c3)
            assertTrue(none.isWellFormed)
            assertEquals(1, none.rows.size)
            assertEquals("0.00", none.rows[0].cells[5])
            assertNull(none.totals)
            assertEquals("0.00", none.summary.first { it.label == "الرصيد في نهاية الفترة" }.value)

            // فترة بعد كل حركات أحمد: كل رصيده «قبل الفترة» ولا أسطر
            val later = table("customer_statement", c1, f = at(20, 0), t = at(21, 0))
            assertEquals(1, later.rows.size)
            assertEquals("0.00", later.rows[0].cells[5])
            assertEquals("0.00", later.summary.first { it.label == "الرصيد قبل الفترة" }.value)
            assertNull(later.totals)
        }

    @Test
    fun cumulativeCreditReversalHasNoRoundingDrift() {
        // آجل 33.33 من 100.00، وثلاثة مرتجعات: مجموع الدين الملغي = الآجل كله بالضبط
        val raw =
            CustomerLedgerRaw(
                customer = null,
                orders = listOf(CustomerOrderRow(1, "A-1", 1_000, 10_000, 0, 0, 0, 6_667, 0, 0, 3_333, "مختلط")),
                returns =
                    listOf(
                        CustomerReturnRow(1, "R-1", 1, "A-1", 2_000, 3_333, 0, "نقدي", "", 3_333, 10_000, false),
                        CustomerReturnRow(2, "R-2", 1, "A-1", 3_000, 3_333, 0, "نقدي", "", 3_333, 10_000, false),
                        CustomerReturnRow(3, "R-3", 1, "A-1", 4_000, 3_334, 0, "نقدي", "", 3_333, 10_000, false),
                    ),
                payments = emptyList(),
                items = emptyList(),
            )
        val statement = CustomerStatementEngine.build(raw, 0L)
        assertEquals(3_333L, statement.components.reversedCredit)
        assertEquals(0L, statement.closingBalance)
        assertEquals(3, statement.entries.count { it.type == StatementEntryType.RETURN })
    }

    // ------------------------------------------------------------------ المطابقة

    @Test
    fun reconciliationReportMatchesReconciliationDao() =
        runBlocking {
            seed()
            val ok = table("customer_reconciliation", c1)
            assertTrue(ok.isWellFormed)
            val byLabel = ok.rows.associate { it.cells[0] to it.cells[1] }
            assertEquals("100.00", byLabel["آجل الفواتير غير الملغاة"])
            assertEquals("-45.00", byLabel["ناقص: الدين الملغي بالمرتجعات"])
            assertEquals("-25.00", byLabel["ناقص: دفعات السداد"])
            assertEquals("-30.00", byLabel["ناقص: مرتجعات رُدّت على حساب العميل"])
            assertEquals("0.00", byLabel["المتوقَّع من الحركات"])
            assertEquals("0.00", byLabel["المخزَّن في حساب العميل"])
            assertEquals("مطابق", byLabel["الحالة"])
            assertTrue(ok.notes.none { it.startsWith("تنبيه") })

            // تعديل يدوي للرصيد المخزَّن يظهر فرقًا
            dao.updateCustomerCreditBalance(c1, 500L)
            val bad = table("customer_reconciliation", c1)
            val badByLabel = bad.rows.associate { it.cells[0] to it.cells[1] }
            assertEquals("5.00", badByLabel["الفرق (المخزَّن − المتوقَّع)"])
            assertEquals("غير مطابق", badByLabel["الحالة"])
        }

    @Test
    fun reconciliationOfDeactivatedCustomerExplainsWhy() =
        runBlocking {
            seed()
            dao.setCustomerState(c3, active = false, deletedAt = System.currentTimeMillis())
            val t = table("customer_reconciliation", c3)
            assertTrue(t.rows.isEmpty())
            assertTrue(t.notes.any { it.contains("موقوف") })
        }

    // ------------------------------------------------------------------ بقية تقارير العميل

    @Test
    fun openingBalanceAndCashMovement() =
        runBlocking {
            seed()
            val t = table("customer_opening_cash", c1)
            assertTrue(t.isWellFormed)
            assertEquals(2, t.rows.size)
            assertEquals("سداد", t.rows[0].cells[1])
            assertEquals("15.00", t.rows[0].cells[3])
            assertEquals("رد مرتجع", t.rows[1].cells[1])
            assertEquals("10.00", t.rows[1].cells[4])
            assertEquals("15.00", t.totals!!.cells[3])
            assertEquals("10.00", t.totals!!.cells[4])
            assertEquals("-20.00", t.summary.first { it.label.startsWith("الرصيد قبل الفترة") }.value)
            assertEquals("50.00", t.summary.first { it.label == "مبيعات آجلة في الفترة" }.value)
            assertEquals("25.00", t.summary.first { it.label == "مرتجعات أثّرت على الحساب" }.value)
            assertEquals("-10.00", t.summary.first { it.label == "الرصيد في نهاية الفترة" }.value)
            assertTrue(t.notes.any { it.contains(ReportCatalog.byId("customer_opening_cash")!!.limitationAr!!) })
        }

    @Test
    fun customerInvoicesAndTotal() =
        runBlocking {
            seed()
            val list = table("customer_invoices", c1)
            assertTrue(list.isWellFormed)
            // الملغاة مستبعدة وفاتورة بعد الفترة وقبلها خارج الفترة؛ الأحدث أولًا
            assertEquals(listOf(o3Number, o2Number), list.rows.map { it.cells[0] })
            assertEquals("80.00", list.totals!!.cells[2])
            assertEquals("30.00", list.totals!!.cells[3])
            assertEquals("50.00", list.totals!!.cells[4])

            val total = table("customer_invoices_total", c1)
            assertTrue(total.isWellFormed)
            assertEquals("2", total.summary.first { it.label == "عدد الفواتير" }.value)
            assertEquals("80.00", total.summary.first { it.label.startsWith("إجمالي الفواتير") }.value)
            val byLabel = total.rows.associate { it.cells[0] to it.cells[1] }
            assertEquals("30.00", byLabel["نقدي"])
            assertEquals("50.00", byLabel["آجل"])
            assertEquals("80.00", total.totals!!.cells[1])
        }

    @Test
    fun customerReturnsReceiptsVouchersAndSettlement() =
        runBlocking {
            seed()
            val returns = table("customer_returns", c1)
            assertTrue(returns.isWellFormed)
            assertEquals(2, returns.rows.size) // R2 وR3 (R1 قبل الفترة)
            assertEquals("35.00", returns.totals!!.cells[3])

            val receipts = table("customer_receipts", c1)
            assertTrue(receipts.isWellFormed)
            assertEquals(1, receipts.rows.size)
            assertEquals("بطاقة", receipts.rows[0].cells[1])
            assertEquals("15.00", receipts.rows[0].cells[2])
            assertTrue(receipts.notes.any { it.contains(ReportCatalog.byId("customer_receipts")!!.limitationAr!!) })

            val vouchers = table("customer_payment_vouchers", c1)
            assertTrue(vouchers.isWellFormed)
            // R3 فقط: R2 لا راجع فعليًا، وR1 على حسابه وقبل الفترة
            assertEquals(1, vouchers.rows.size)
            assertEquals("10.00", vouchers.rows[0].cells[4])
            assertTrue(vouchers.notes.any { it.contains(ReportCatalog.byId("customer_payment_vouchers")!!.limitationAr!!) })

            val settlement = table("customer_settlement_movement", c1)
            assertTrue(settlement.isWellFormed)
            assertEquals(1, settlement.rows.size)
            val cells = settlement.rows[0].cells
            assertEquals("15.00", cells[2])
            assertEquals("30.00", cells[3]) // الرصيد قبل السداد: −20 + 50
            assertEquals("15.00", cells[4])
        }

    @Test
    fun customerItemsTotalGroupsByProduct() =
        runBlocking {
            seed()
            val t = table("customer_items_total", c1)
            assertTrue(t.isWellFormed)
            assertEquals(1, t.rows.size)
            assertEquals(listOf("شاي", "3", "80.00", "1.00", "79.00"), t.rows[0].cells)
            assertEquals("79.00", t.totals!!.cells[4])
        }

    // ------------------------------------------------------------------ كل العملاء

    @Test
    fun receivablesKeepsLegacyCustomerStatsAndListsBalances() =
        runBlocking {
            seed()
            val t = table("customers_receivables")
            assertTrue(t.isWellFormed)
            assertEquals("3 عميل", t.summary.first { it.label == "إجمالي العملاء المسجلين بالنظام" }.value)
            assertEquals("12 نقطة", t.summary.first { it.label == "إجمالي رصيد نقاط الولاء للعملاء" }.value)
            // فواتير الفترة المرتبطة بعملاء (كالتبويب القديم، تشمل الملغاة): o2 وo3 والملغاة لأحمد + فاتورة سارة
            assertEquals("4 فاتورة", t.summary.first { it.label == "فواتير مرتبطة بعملاء مسجلين بالفترة" }.value)
            // الأرصدة غير الصفرية فقط: سارة (15.00)
            assertEquals(1, t.rows.size)
            assertEquals("سارة", t.rows[0].cells[0])
            assertEquals("15.00", t.rows[0].cells[2])
            assertEquals("15.00", t.totals!!.cells[2])
            assertEquals("15.00", t.summary.first { it.label == "إجمالي الذمم على العملاء" }.value)
        }

    @Test
    fun paymentsMovementAndByMethod() =
        runBlocking {
            seed()
            val movement = table("customers_payments_movement")
            assertTrue(movement.isWellFormed)
            // دفعة أحمد (يوم 10 12:00) ثم دفعة سارة (يوم 10 16:00)؛ دفعة يوم 7 خارج الفترة
            assertEquals(2, movement.rows.size)
            assertEquals("أحمد", movement.rows[0].cells[1])
            assertEquals("سارة", movement.rows[1].cells[1])
            assertEquals("20.00", movement.totals!!.cells[3])

            val byMethod = table("customers_payments_by_method")
            assertTrue(byMethod.isWellFormed)
            assertEquals(listOf("أحمد", "سارة"), byMethod.rows.map { it.cells[0] })
            assertEquals(listOf("أحمد", "0.00", "15.00", "0.00", "15.00"), byMethod.rows[0].cells)
            assertEquals(listOf("سارة", "5.00", "0.00", "0.00", "5.00"), byMethod.rows[1].cells)
            assertEquals("20.00", byMethod.totals!!.cells[4])
        }

    // ------------------------------------------------------------------ عام

    @Test
    fun customerReportsNeedACustomerAndHandleUnknownOne() =
        runBlocking {
            seed()
            val missing = table("customer_statement")
            assertTrue(missing.rows.isEmpty() && missing.columns.isEmpty())
            assertTrue(missing.notes.any { it.contains("اختر عميلًا") })
            val unknown = table("customer_statement", 987_654L)
            assertTrue(unknown.notes.any { it.contains("غير موجود") })
        }

    @Test
    fun everyBuiltReportIsWellFormedWithDataAndWhenEmpty() =
        runBlocking {
            seed()
            CustomerReports.BUILT_IDS.forEach { id ->
                val needsCustomer = ReportCatalog.byId(id)!!.params.isNotEmpty()
                val customer = if (needsCustomer) c1 else null
                val withData = table(id, customer)
                assertTrue("$id with data", withData.isWellFormed)
                assertFalse("$id should have content", withData.hasNoContent)
                val empty = table(id, customer, f = at(20, 0), t = at(21, 0))
                assertTrue("$id when empty", empty.isWellFormed)
            }
            // الصفوف التي تقوم على حركات الفترة تخلو من الصفوف والإجماليات في فترة فارغة
            listOf(
                "customer_invoices",
                "customer_invoices_total",
                "customer_returns",
                "customer_receipts",
                "customer_payment_vouchers",
                "customer_settlement_movement",
                "customer_items_total",
                "customers_payments_movement",
                "customers_payments_by_method",
            ).forEach { id ->
                val customer = if (ReportCatalog.byId(id)!!.params.isNotEmpty()) c1 else null
                val empty = table(id, customer, f = at(20, 0), t = at(21, 0))
                assertTrue("$id empty rows", empty.rows.isEmpty())
                assertNull("$id empty totals", empty.totals)
            }
        }

    @Test
    fun builtIdsAreThePhase3CatalogRows() {
        assertEquals(13, CustomerReports.BUILT_IDS.size)
        val phase3 = ReportCatalog.all.filter { it.phase == 3 }
        assertEquals(13, phase3.size)
        assertEquals(phase3.map { it.id }.toSet(), CustomerReports.BUILT_IDS)
        phase3.forEach { def ->
            assertNotNull(def.titleAr, def)
            assertNull("${def.id} must no longer be a legacy view", def.legacyView)
            assertTrue(CustomerReports.isBuilt(def))
        }
    }
}
