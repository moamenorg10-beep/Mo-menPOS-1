package com.moamen.pos

import com.moamen.pos.data.model.CashCategory
import com.moamen.pos.data.model.CashTransaction
import com.moamen.pos.data.model.CashTxType
import com.moamen.pos.data.model.Customer
import com.moamen.pos.data.model.CustomerPayment
import com.moamen.pos.data.model.Expense
import com.moamen.pos.data.model.Order
import com.moamen.pos.data.model.ReturnTransaction
import com.moamen.pos.data.model.User
import com.moamen.pos.ui.screens.reports.CashExpenseReports
import com.moamen.pos.ui.screens.reports.ReportCashMethod
import com.moamen.pos.ui.screens.reports.ReportCatalog
import com.moamen.pos.ui.screens.reports.ReportFormats
import com.moamen.pos.ui.screens.reports.ReportParam
import com.moamen.pos.ui.screens.reports.ReportParamValue
import com.moamen.pos.ui.screens.reports.ReportRequest
import com.moamen.pos.ui.screens.reports.ReportTable
import com.moamen.pos.ui.screens.reports.cashCategoryLabel
import com.moamen.pos.util.Money
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.GregorianCalendar
import java.util.TimeZone

/**
 * خطة صفحة الاستعلامات — المرحلة 6 (الصندوق والمصروفات): اختبار كل تقرير على بيانات مزروعة بتواريخ مثبَّتة.
 * المنطقة الزمنية ثابتة (GMT+3). الفترة: 10 و11 أكتوبر 2026 (شاملة الطرفين).
 *
 * دفتر الدرج النقدي (`cash_transactions`):
 *   قبل الفترة: عهدة افتتاحية 100 (يوم 5) · مبيعات 50 (يوم 6) · سحب مصروف 20 (يوم 7) · سحب 10 قبل بداية الفترة بجزء من الثانية.
 *   → الرصيد قبل الفترة = 120.
 *   في الفترة: مبيعات 30 · سحب مصروف 5 (يوم 10) · سداد عميل 12 · سداد مورد 8 (يوم 11).
 *   مستبعدة: حركة محذوفة منطقيًا (99.99)، وحركة بعد نهاية الفترة بجزء من الثانية (70).
 *   → وارد 42، صادر 13، صافي 29، رصيد نهاية الفترة 149.
 *
 * حركة البطاقة المشتقة:
 *   قبل الفترة: فاتورة بطاقة 20 (يوم 5) · سداد بطاقة 5 (يوم 6) · مرتجع مردود على البطاقة 2 (يوم 6) · فاتورة بطاقة 5 قبل البداية بجزء من الثانية.
 *   → الرصيد قبل الفترة = 28.
 *   في الفترة: فاتورة مختلطة (نقد 60 + بطاقة 40) · فاتورة قديمة بطاقة بلا توزيع 30 · سداد بطاقة 15 (يوم 10) ·
 *   فاتورة بطاقة 10 ملغاة (يدخل البيع بتاريخ إنشائها ويخرج بتاريخ الإلغاء) · مرتجع على البطاقة 10 (يوم 11).
 *   مستبعدة: فاتورة نقدية فقط، سداد نقدي وسداد QR، مرتجع نقدي، مرتجع بطاقة بلا مبلغ فعلي، فاتورة بطاقة محذوفة، فاتورة بعد الفترة.
 *   → وارد 95، صادر 20، رصيد نهاية الفترة 103.
 *
 * المصروفات (في الفترة): كهرباء 50 (مرافق) · إيجار المحل 100 (إيجار) · مياه 20 («مرافق » بمسافة زائدة) ·
 *   أكياس 15 (supplies) · «أكياس » 5 (Supplies) = 190. مستبعدة: قبل الفترة بجزء من الثانية، بعدها، ومحذوف منطقيًا.
 */
class Phase6ReportsTest : StockTestBase() {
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

    private var userId = 0L
    private var orderSeq = 0
    private var returnSeq = 0

    private fun money(qirsh: Long) = Money.format(qirsh)

    // ------------------------------------------------------------------ البذر

    private suspend fun cashTx(
        type: String,
        amount: Long,
        reason: String,
        category: String,
        at: Long,
        user: Long? = null,
        deleted: Long? = null,
    ) {
        dao.insertCashTransactionRow(
            CashTransaction(
                type = type,
                amount = amount,
                reason = reason,
                timestamp = at,
                category = category,
                userId = user,
                deletedAt = deleted,
            ),
        )
    }

    private suspend fun seedCash() {
        userId = dao.insertUser(User(username = "u1", displayName = "أحمد", passwordHash = "x"))
        cashTx(CashTxType.IN, 10_000, "رصيد عهدة افتتاحي", CashCategory.OPENING_FLOAT, at(5, 12))
        cashTx(CashTxType.SALE, 5_000, "فاتورة #0 - مبيعات نقدية", CashCategory.SALE, at(6, 12))
        cashTx(CashTxType.OUT, 2_000, "سحب مصروف: إيجار", CashCategory.MANUAL, at(7, 12))
        cashTx(CashTxType.OUT, 1_000, "سحب يدوي", CashCategory.MANUAL, from - 1)
        // في الفترة
        cashTx(CashTxType.SALE, 3_000, "فاتورة #1 - مبيعات نقدية", CashCategory.SALE, at(10, 9), user = userId)
        cashTx(CashTxType.OUT, 500, "سحب مصروف: كهرباء", CashCategory.MANUAL, at(10, 10))
        cashTx(CashTxType.IN, 1_200, "سداد دين العميل أحمد", CashCategory.CUSTOMER_PAYMENT, at(11, 9))
        cashTx(CashTxType.OUT, 800, "سداد مورد", CashCategory.SUPPLIER_PAYMENT, at(11, 10))
        // مستبعدة
        cashTx(CashTxType.IN, 9_999, "محذوفة", CashCategory.MANUAL, at(10, 12), deleted = 1L)
        cashTx(CashTxType.IN, 7_000, "بعد الفترة", CashCategory.MANUAL, to + 1)
    }

    private fun order(
        at: Long,
        total: Long,
        method: String,
        name: String = "عميل",
        customerId: Long? = null,
        cash: Long = 0L,
        card: Long = 0L,
        status: String = "COMPLETED",
        cancelledAt: Long? = null,
    ) = Order(
        orderNumber = "T-${++orderSeq}",
        customerId = customerId,
        totalAmount = total,
        paymentMethod = method,
        customerName = name,
        status = status,
        cashPaid = cash,
        cardPaid = card,
        createdAt = at,
        cancelledAt = cancelledAt,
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
        at: Long,
    ) = CustomerPayment(
        customerId = customerId,
        amount = amount,
        method = method,
        note = "",
        createdAt = at,
        shiftId = null,
        userId = null,
    )

    private suspend fun seedCard() {
        val c1 = dao.insertCustomer(Customer(name = "أحمد", phone = "0100", creditBalance = 0L))
        // قبل الفترة
        val old = order(at(5, 12), 2_000, "بطاقة", card = 2_000)
        val oldId = dao.insertOrder(old)
        dao.insertCustomerPayment(pay(c1, 500, "بطاقة", at(6, 11)))
        dao.insertReturnTransaction(ret(oldId, old.orderNumber, 200, 200, "بطاقة بنكية", at(6, 12)))
        dao.insertOrder(order(from - 1, 500, "بطاقة", card = 500))
        // في الفترة
        val mixed = order(at(10, 11), 10_000, "مختلط", name = "أحمد", customerId = c1, cash = 6_000, card = 4_000)
        val mixedId = dao.insertOrder(mixed)
        dao.insertOrder(order(at(10, 12), 3_000, "بطاقة")) // قديمة بلا توزيع: الإجمالي كله بطاقة
        dao.insertOrder(order(at(11, 9), 5_000, "نقدي", cash = 5_000)) // نقدية فقط: لا تظهر
        dao.insertOrder(order(at(11, 10), 1_000, "بطاقة", card = 1_000, status = "CANCELLED", cancelledAt = at(11, 11)))
        dao.insertCustomerPayment(pay(c1, 1_500, "بطاقة", at(10, 13)))
        dao.insertCustomerPayment(pay(c1, 700, "نقدي", at(10, 14))) // نقدي: لا يظهر
        dao.insertCustomerPayment(pay(c1, 600, "QR", at(10, 15))) // QR: لا يظهر
        dao.insertReturnTransaction(ret(mixedId, mixed.orderNumber, 1_000, 1_000, "بطاقة بنكية", at(11, 12)))
        dao.insertReturnTransaction(ret(mixedId, mixed.orderNumber, 400, 400, "نقدي", at(11, 13))) // نقدي: لا يظهر
        dao.insertReturnTransaction(ret(mixedId, mixed.orderNumber, 300, 0, "بطاقة بنكية", at(11, 14))) // بلا مبلغ فعلي: لا يظهر
        // مستبعدة
        dao.insertOrder(order(at(10, 16), 9_999, "بطاقة", card = 9_999).copy(deletedAt = 1L))
        dao.insertOrder(order(to + 1, 700, "بطاقة", card = 700))
    }

    private suspend fun expense(
        title: String,
        amount: Long,
        category: String,
        at: Long,
        notes: String = "",
        user: Long? = null,
        deleted: Long? = null,
    ) {
        dao.insertExpense(
            Expense(title = title, amount = amount, category = category, date = at, notes = notes, userId = user, deletedAt = deleted),
        )
    }

    private suspend fun seedExpenses() {
        if (userId == 0L) userId = dao.insertUser(User(username = "u1", displayName = "أحمد", passwordHash = "x"))
        expense("كهرباء", 5_000, "مرافق", at(10, 9), notes = "شهر 10", user = userId)
        expense("إيجار المحل", 10_000, "إيجار", at(10, 10))
        expense("مياه", 2_000, "مرافق ", at(10, 11))
        expense("أكياس", 1_500, "supplies", at(11, 9))
        expense("أكياس ", 500, "Supplies", at(11, 10))
        // مستبعدة
        expense("قبل", 3_000, "مرافق", from - 1)
        expense("بعد", 4_000, "مرافق", to + 1)
        expense("محذوف", 9_999, "مرافق", at(10, 12), deleted = 1L)
    }

    private suspend fun table(
        id: String,
        method: ReportCashMethod? = null,
        options: Map<String, Boolean> = emptyMap(),
        account: String? = null,
        f: Long = from,
        t: Long = to,
    ): ReportTable {
        val params = if (account == null) emptyMap() else mapOf(ReportParam.ACCOUNT to ReportParamValue(account, account))
        return CashExpenseReports.build(ReportRequest(ReportCatalog.byId(id)!!, f, t, params, options, method), reportRepository, formats)
    }

    private fun summary(
        t: ReportTable,
        label: String,
    ) = t.summary.first { it.label == label }.value

    // ------------------------------------------------------------------ كتالوج المرحلة

    @Test
    fun phase6BuildsSixRowsAllAsTables() {
        assertEquals(6, CashExpenseReports.BUILT_IDS.size)
        val phase6 = ReportCatalog.all.filter { it.phase == 6 && it.section.name == "CASH_EXPENSES" }
        assertEquals(6, phase6.size)
        assertEquals(phase6.map { it.id }.toSet(), CashExpenseReports.BUILT_IDS)
        phase6.forEach { def ->
            assertTrue(CashExpenseReports.isBuilt(def))
            assertNull("${def.id} must not be a legacy view", def.legacyView)
        }
        assertEquals(listOf(ReportParam.ACCOUNT), ReportCatalog.byId("expenses_for_account")!!.params)
        assertTrue(ReportCatalog.byId("cash_movement")!!.hasCashMethodChoice)
    }

    @Test
    fun everyBuiltReportIsWellFormedOnAnEmptyDatabase() =
        runBlocking {
            CashExpenseReports.BUILT_IDS.forEach { id ->
                val needsAccount = ReportParam.ACCOUNT in ReportCatalog.byId(id)!!.params
                listOf(null, ReportCashMethod.CASH, ReportCashMethod.CARD).forEach { method ->
                    listOf(false, true).forEach { flag ->
                        val t =
                            table(
                                id,
                                method,
                                options = mapOf("detailed" to flag, "hide_balance_column" to flag),
                                account = if (needsAccount) "x" else null,
                            )
                        assertTrue("$id not well formed", t.isWellFormed)
                        assertEquals(ReportCatalog.byId(id)!!.titleAr, t.title)
                    }
                }
            }
        }

    @Test
    fun accountReportAsksForTheAccount() =
        runBlocking {
            assertEquals("لم يُختر حساب", table("expenses_for_account").emptyMessage)
        }

    // ------------------------------------------------------------------ حركة الصندوق — نقدًا

    @Test
    fun cashMovementTotalsEqualTheCashTransactionsOfThePeriod() =
        runBlocking {
            seedCash()
            val expectedIn =
                dao
                    .getAllCashTransactionsSync()
                    .filter { it.deletedAt == null && it.timestamp in from..to && it.type != CashTxType.OUT }
                    .sumOf { it.amount }
            val expectedOut =
                dao
                    .getAllCashTransactionsSync()
                    .filter { it.deletedAt == null && it.timestamp in from..to && it.type == CashTxType.OUT }
                    .sumOf { it.amount }
            assertEquals(4_200L, expectedIn)
            assertEquals(1_300L, expectedOut)

            val t = table("cash_movement")
            assertTrue(t.isWellFormed)
            // الأعمدة: التاريخ، النوع، البيان، وارد، صادر، الرصيد
            assertEquals(listOf("التاريخ", "النوع", "البيان", "وارد", "صادر", "الرصيد"), t.columns.map { it.title })
            val totals = t.totals!!.cells
            assertEquals(money(expectedIn), totals[3])
            assertEquals(money(expectedOut), totals[4])
            assertEquals("إجمالي الوارد", t.summary[2].label)
            assertEquals(money(expectedIn), summary(t, "إجمالي الوارد"))
            assertEquals(money(expectedOut), summary(t, "إجمالي الصادر"))
            assertEquals(money(expectedIn - expectedOut), summary(t, "صافي الحركة"))
            assertEquals("نقدًا", summary(t, "طريقة الدفع"))
        }

    @Test
    fun cashMovementOpeningBalanceRunningBalanceAndPeriodBoundaries() =
        runBlocking {
            seedCash()
            val t = table("cash_movement")
            assertEquals(money(12_000), summary(t, "الرصيد قبل الفترة"))
            assertEquals(money(14_900), summary(t, "رصيد نهاية الفترة"))
            assertEquals("4", summary(t, "عدد الحركات"))

            // صف الرصيد الافتتاحي + 4 حركات (المحذوفة وما بعد الفترة وما قبلها مستبعدة)
            assertEquals(5, t.rows.size)
            assertEquals("رصيد ما قبل الفترة", t.rows[0].cells[1])
            assertEquals(money(12_000), t.rows[0].cells[5])
            assertTrue(t.rows[0].isEmphasized)

            // الرصيد الجاري: 120 → +30 → −5 → +12 → −8
            assertEquals(listOf(money(15_000), money(14_500), money(15_700), money(14_900)), t.rows.drop(1).map { it.cells[5] })
            assertEquals(money(14_900), t.totals!!.cells[5])
            // الوارد والصادر في العمودين الصحيحين
            assertEquals(money(3_000), t.rows[1].cells[3])
            assertEquals("", t.rows[1].cells[4])
            assertEquals("", t.rows[2].cells[3])
            assertEquals(money(500), t.rows[2].cells[4])
            // نوع الحركة
            assertEquals(listOf("مبيعات", "مصروف", "سداد عميل", "سداد مورد"), t.rows.drop(1).map { it.cells[1] })
            assertEquals("فاتورة #1 - مبيعات نقدية", t.rows[1].cells[2])
        }

    @Test
    fun cashMovementKeysHideBalanceAndShowDetails() =
        runBlocking {
            seedCash()
            val hidden = table("cash_movement", options = mapOf("hide_balance_column" to true))
            assertTrue(hidden.isWellFormed)
            assertEquals(listOf("التاريخ", "النوع", "البيان", "وارد", "صادر"), hidden.columns.map { it.title })
            assertEquals(4, hidden.rows.size) // بلا صف الرصيد الافتتاحي
            // الرصيدان يبقيان في الملخص
            assertEquals(money(12_000), summary(hidden, "الرصيد قبل الفترة"))
            assertEquals(money(14_900), summary(hidden, "رصيد نهاية الفترة"))

            val detailed = table("cash_movement", options = mapOf("detailed" to true))
            assertTrue(detailed.isWellFormed)
            assertEquals("بواسطة", detailed.columns.last().title)
            assertEquals("أحمد", detailed.rows[1].cells.last()) // مبيعات يوم 10 نفّذها المستخدم
            assertEquals("—", detailed.rows[2].cells.last())

            val both = table("cash_movement", options = mapOf("detailed" to true, "hide_balance_column" to true))
            assertTrue(both.isWellFormed)
            assertEquals(listOf("التاريخ", "النوع", "البيان", "وارد", "صادر", "بواسطة"), both.columns.map { it.title })
        }

    @Test
    fun cashMovementWithNoMovementsKeepsTheOpeningBalance() =
        runBlocking {
            seedCash()
            val t = table("cash_movement", f = at(20, 0), t = at(21, 23, 59, 59))
            assertTrue(t.isWellFormed)
            assertTrue(t.rows.isEmpty())
            assertEquals("لا توجد حركات صندوق في الفترة المحددة", t.emptyMessage)
            // كل الحركات السابقة بما فيها حركة «بعد الفترة» (70) صارت قبل هذه الفترة: 120 + 42 − 13 + 70 = 219
            assertEquals(money(21_900), summary(t, "الرصيد قبل الفترة"))
            assertEquals(money(21_900), summary(t, "رصيد نهاية الفترة"))
            assertEquals(money(0), summary(t, "إجمالي الوارد"))
        }

    @Test
    fun cashCategoryLabelsDistinguishExpensesFromOtherManualMovements() {
        assertEquals("مصروف", CashExpenseReports.cashCategoryLabel(CashCategory.MANUAL, "سحب مصروف: كهرباء"))
        assertEquals("إلغاء مصروف", CashExpenseReports.cashCategoryLabel(CashCategory.MANUAL, "إلغاء مصروف: كهرباء"))
        assertEquals("حركة يدوية", CashExpenseReports.cashCategoryLabel(CashCategory.MANUAL, "إيداع"))
        assertEquals("مبيعات", CashExpenseReports.cashCategoryLabel(CashCategory.SALE, ""))
        assertEquals("مرتجع / إلغاء فاتورة", CashExpenseReports.cashCategoryLabel(CashCategory.RETURN, ""))
        assertEquals("إغلاق وردية", CashExpenseReports.cashCategoryLabel(CashCategory.SHIFT_CLOSE, ""))
        assertEquals("عهدة افتتاحية", CashExpenseReports.cashCategoryLabel(CashCategory.OPENING_FLOAT, ""))
        CashCategory.ALL.forEach { c ->
            assertTrue("$c has no label", CashExpenseReports.cashCategoryLabel(c, "").isNotBlank())
        }
    }

    // ------------------------------------------------------------------ حركة الصندوق — بطاقة

    @Test
    fun cardMovementDerivesSalesPaymentsCancellationsAndRefunds() =
        runBlocking {
            seedCard()
            val t = table("cash_movement", ReportCashMethod.CARD)
            assertTrue(t.isWellFormed)
            assertEquals("بطاقة", summary(t, "طريقة الدفع"))
            assertEquals(money(2_800), summary(t, "الرصيد قبل الفترة"))
            assertEquals(money(9_500), summary(t, "إجمالي الوارد"))
            assertEquals(money(2_000), summary(t, "إجمالي الصادر"))
            assertEquals(money(7_500), summary(t, "صافي الحركة"))
            assertEquals(money(10_300), summary(t, "رصيد نهاية الفترة"))
            assertEquals("6", summary(t, "عدد الحركات"))

            // صف الرصيد الافتتاحي + 6 حركات بترتيب الوقت
            assertEquals(7, t.rows.size)
            assertEquals(
                listOf("مبيعات بالبطاقة", "مبيعات بالبطاقة", "سداد عميل", "مبيعات بالبطاقة", "إلغاء فاتورة", "مرتجع مردود"),
                t.rows.drop(1).map { it.cells[1] },
            )
            // وارد/صادر والرصيد الجاري: 28 → +40 → +30 → +15 → +10 → −10 → −10
            assertEquals(
                listOf(money(6_800), money(9_800), money(11_300), money(12_300), money(11_300), money(10_300)),
                t.rows.drop(1).map { it.cells[5] },
            )
            assertEquals(money(4_000), t.rows[1].cells[3])
            assertEquals("", t.rows[1].cells[4])
            assertEquals("", t.rows[5].cells[3])
            assertEquals(money(1_000), t.rows[5].cells[4])
            assertEquals("", t.rows[6].cells[3])
            assertEquals(money(1_000), t.rows[6].cells[4])
            assertEquals(money(9_500), t.totals!!.cells[3])
            assertEquals(money(2_000), t.totals!!.cells[4])
            assertEquals(money(10_300), t.totals!!.cells[5])
        }

    @Test
    fun cardMovementKeysAndEmptyPeriod() =
        runBlocking {
            seedCard()
            val detailed = table("cash_movement", ReportCashMethod.CARD, options = mapOf("detailed" to true, "hide_balance_column" to true))
            assertTrue(detailed.isWellFormed)
            assertEquals(listOf("التاريخ", "النوع", "المرجع", "وارد", "صادر", "العميل"), detailed.columns.map { it.title })
            assertEquals("أحمد", detailed.rows[0].cells.last()) // أول حركة في الفترة: الفاتورة المختلطة لأحمد
            assertEquals(6, detailed.rows.size)

            val empty = table("cash_movement", ReportCashMethod.CARD, f = at(20, 0), t = at(21, 23, 59, 59))
            assertTrue(empty.isWellFormed)
            assertEquals("لا توجد حركات بطاقة في الفترة المحددة", empty.emptyMessage)
            // بعد الفترة صارت فاتورة 7.00 قبلها: 103 + 7 = 110
            assertEquals(money(11_000), summary(empty, "رصيد نهاية الفترة"))
        }

    @Test
    fun cashMovementWithoutChoiceDefaultsToCash() =
        runBlocking {
            seedCash()
            seedCard()
            val none = table("cash_movement", method = null)
            val cash = table("cash_movement", ReportCashMethod.CASH)
            assertEquals(cash.rows, none.rows)
            assertEquals("نقدًا", summary(none, "طريقة الدفع"))
        }

    // ------------------------------------------------------------------ المصروفات

    @Test
    fun expensesTotalEqualsTheSummaryExpensesTotal() =
        runBlocking {
            seedExpenses()
            val expected = dao.getExpensesTotal(from, to)
            assertEquals(5, expected.count)
            assertEquals(19_000L, expected.total)

            // كل التقارير الخمسة تصل لإجمالي ملخص الأرباح نفسه (expensesTotal)
            val list = table("expenses_report")
            assertEquals(money(expected.total), list.totals!!.cells[3])
            assertEquals(money(expected.total), summary(list, "إجمالي المصروفات"))
            assertEquals(expected.count.toString(), summary(list, "عدد المصروفات"))
            assertEquals(money(expected.total), table("expenses_by_account").totals!!.cells[2])
            assertEquals(money(expected.total), table("expenses_by_statement").totals!!.cells[2])
            assertEquals(money(expected.total), table("expenses_by_payment_method").totals!!.cells[2])
        }

    @Test
    fun expensesListShowsEachExpenseFromTheOldest() =
        runBlocking {
            seedExpenses()
            val t = table("expenses_report")
            assertTrue(t.isWellFormed)
            assertEquals(listOf("التاريخ", "البيان", "الحساب", "المبلغ", "المورد", "بواسطة", "ملاحظات"), t.columns.map { it.title })
            // حدود الفترة والمحذوف: 5 مصروفات فقط
            assertEquals(listOf("كهرباء", "إيجار المحل", "مياه", "أكياس", "أكياس"), t.rows.map { it.cells[1] })
            assertEquals("مرافق", t.rows[2].cells[2]) // الحساب منظَّف من المسافة الزائدة
            assertEquals(money(5_000), t.rows[0].cells[3])
            assertEquals("أحمد", t.rows[0].cells[5])
            assertEquals("شهر 10", t.rows[0].cells[6])
            assertEquals("—", t.rows[1].cells[4]) // بلا مورد
            assertEquals("—", t.rows[1].cells[6]) // بلا ملاحظات
            assertEquals("3", summary(t, "عدد الحسابات"))
            assertEquals("إيجار (${money(10_000)})", summary(t, "الأعلى إنفاقًا"))
        }

    @Test
    fun expensesByAccountGroupsIgnoringCaseAndSpaces() =
        runBlocking {
            seedExpenses()
            val t = table("expenses_by_account")
            assertTrue(t.isWellFormed)
            assertEquals(listOf("الحساب", "العدد", "الإجمالي", "النسبة"), t.columns.map { it.title })
            // الأعلى إنفاقًا أولًا: إيجار 100، مرافق 70 (مجموع «مرافق» و«مرافق »)، supplies 20 (مجموع supplies وSupplies)
            assertEquals(listOf("إيجار", "مرافق", "supplies"), t.rows.map { it.cells[0] })
            assertEquals(listOf("1", "2", "2"), t.rows.map { it.cells[1] })
            assertEquals(listOf(money(10_000), money(7_000), money(2_000)), t.rows.map { it.cells[2] })
            assertEquals(listOf("52.6%", "36.8%", "10.5%"), t.rows.map { it.cells[3] })
            assertEquals(listOf("الإجمالي (3)", "5", money(19_000), "100.0%"), t.totals!!.cells)
            assertEquals("3", summary(t, "عدد الحسابات"))
        }

    @Test
    fun expensesByStatementGroupsTitles() =
        runBlocking {
            seedExpenses()
            val t = table("expenses_by_statement")
            assertTrue(t.isWellFormed)
            assertEquals(listOf("البيان", "العدد", "الإجمالي", "النسبة"), t.columns.map { it.title })
            val byLabel = t.rows.associate { it.cells[0] to it.cells.drop(1) }
            assertEquals(4, t.rows.size)
            assertEquals(listOf("1", money(10_000), "52.6%"), byLabel["إيجار المحل"])
            assertEquals(listOf("1", money(5_000), "26.3%"), byLabel["كهرباء"])
            assertEquals(listOf("1", money(2_000), "10.5%"), byLabel["مياه"])
            // «أكياس» و«أكياس » بيان واحد
            assertEquals(listOf("2", money(2_000), "10.5%"), byLabel["أكياس"])
            assertEquals("إيجار المحل", t.rows.first().cells[0])
        }

    @Test
    fun expensesForAccountListsOnlyThatAccountIgnoringCase() =
        runBlocking {
            seedExpenses()
            val utilities = table("expenses_for_account", account = "مرافق")
            assertTrue(utilities.isWellFormed)
            assertEquals(listOf("التاريخ", "البيان", "المبلغ", "بواسطة", "ملاحظات"), utilities.columns.map { it.title })
            assertEquals(listOf("كهرباء", "مياه"), utilities.rows.map { it.cells[1] })
            assertEquals(money(7_000), utilities.totals!!.cells[2])
            assertEquals("مرافق", summary(utilities, "الحساب"))
            assertEquals("2", summary(utilities, "عدد المصروفات"))

            val supplies = table("expenses_for_account", account = "SUPPLIES")
            assertEquals(2, supplies.rows.size)
            assertEquals(money(2_000), supplies.totals!!.cells[2])

            val none = table("expenses_for_account", account = "غير موجود")
            assertTrue(none.isWellFormed)
            assertTrue(none.rows.isEmpty())
            assertTrue(none.emptyMessage.contains("لا توجد مصروفات على حساب"))
            assertEquals("0", summary(none, "عدد المصروفات"))
        }

    @Test
    fun expensesByPaymentMethodIsAllCashWithTheLimitationNote() =
        runBlocking {
            seedExpenses()
            val def = ReportCatalog.byId("expenses_by_payment_method")!!
            val t = table("expenses_by_payment_method")
            assertTrue(t.isWellFormed)
            assertEquals(listOf("طريقة الدفع", "العدد", "الإجمالي", "النسبة"), t.columns.map { it.title })
            assertEquals(listOf(listOf("نقدي", "5", money(19_000), "100.0%")), t.rows.map { it.cells })
            assertTrue(t.notes.any { it.contains(def.limitationAr!!) })

            val empty = table("expenses_by_payment_method", f = at(20, 0), t = at(21, 23, 59, 59))
            assertTrue(empty.isWellFormed)
            assertTrue(empty.rows.isEmpty())
        }

    @Test
    fun expensePeriodBoundariesAreInclusiveAndEmptyPeriodsAreHandled() =
        runBlocking {
            expense("عند البداية", 100, "أ", from)
            expense("عند النهاية", 200, "أ", to)
            expense("قبل", 400, "أ", from - 1)
            expense("بعد", 800, "أ", to + 1)
            val t = table("expenses_report")
            assertEquals(listOf("عند البداية", "عند النهاية"), t.rows.map { it.cells[1] })
            assertEquals(money(300), t.totals!!.cells[3])

            val empty = table("expenses_report", f = at(20, 0), t = at(21, 23, 59, 59))
            assertTrue(empty.isWellFormed)
            assertTrue(empty.rows.isEmpty())
            assertFalse(empty.emptyMessage.isBlank())
        }
}
