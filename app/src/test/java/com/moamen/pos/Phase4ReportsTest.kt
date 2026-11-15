package com.moamen.pos

import com.moamen.pos.data.StatementEntryType
import com.moamen.pos.data.SupplierStatementEngine
import com.moamen.pos.data.model.CashCategory
import com.moamen.pos.data.model.CashTransaction
import com.moamen.pos.data.model.CashTxType
import com.moamen.pos.data.model.PurchaseInvoice
import com.moamen.pos.data.model.PurchaseItem
import com.moamen.pos.data.model.PurchasePaymentStatus
import com.moamen.pos.data.model.PurchasePaymentType
import com.moamen.pos.data.model.PurchaseReturnTransaction
import com.moamen.pos.data.model.Supplier
import com.moamen.pos.ui.screens.reports.ReportCatalog
import com.moamen.pos.ui.screens.reports.ReportFormats
import com.moamen.pos.ui.screens.reports.ReportParam
import com.moamen.pos.ui.screens.reports.ReportParamValue
import com.moamen.pos.ui.screens.reports.ReportRequest
import com.moamen.pos.ui.screens.reports.ReportTable
import com.moamen.pos.ui.screens.reports.SupplierReports
import com.moamen.pos.util.Money
import com.moamen.pos.util.Qty
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.GregorianCalendar
import java.util.TimeZone

/**
 * خطة صفحة الاستعلامات — المرحلة 4 (المشتريات والموردون): اختبار كل تقرير على بيانات مزروعة، ومطابقة الرصيد الأخير في
 * كشف المورد لـ `suppliers.balance`، واختبار فاتورة آجل + سداد جزئي + مرتجع + إلغاء بمعاملات الـ DAO الحقيقية.
 * المنطقة الزمنية ثابتة (GMT+3) كما في Phase2ReportsTest وPhase3ReportsTest. الفترة: 10 و11 أكتوبر 2026.
 *
 * المورد «الأول» (s1) — الرصيد المخزَّن 65:
 *   قبل الفترة: فاتورة A1 (100، مدفوع 40) يوم 5 → +60 · مرتجع R1 (20، يُخصم من حسابه) يوم 6 → −20 · سداد 10 يوم 7 → −10 (الرصيد قبل الفترة 30)
 *   في الفترة: B1 آجل 50 (10:00) · B2 مدفوعة بالكامل نقدًا 30 (11:00، لا أثر) · B3 بنكية 20 مدفوع 5 (12:00) → +15 · سداد 15 (12:30) →
 *     مرتجع R2 (25، يُخصم من حسابه) يوم 11 → −25 · مرتجع R3 (10، نقدًا، لا أثر) · فاتورة C1 ملغاة (90 مدفوعة نقدًا، أُلغيت يوم 11 08:00)
 *   بعد الفترة: فاتورة D1 (10 آجل) يوم 12 → +10.   رصيد نهاية الفترة 55، والمخزَّن بعد D1 = 65.
 * المورد «الثاني» (s2): فاتورة آجل 40 يوم 10 وسداد 5 يوم 11 (المخزَّن 35). المورد «الثالث» (s3): بلا حركات.
 */
class Phase4ReportsTest : StockTestBase() {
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

    private var invoiceSeq = 0
    private var returnSeq = 0

    private fun invoice(
        supplierId: Long,
        supplierName: String,
        total: Long,
        paid: Long,
        type: String,
        at: Long,
        status: String? = null,
        cancelledAt: Long? = null,
        reason: String? = null,
    ): PurchaseInvoice {
        val resolved =
            status ?: when {
                paid >= total -> PurchasePaymentStatus.PAID
                paid > 0L -> PurchasePaymentStatus.PARTIAL
                else -> PurchasePaymentStatus.UNPAID
            }
        return PurchaseInvoice(
            invoiceNumber = "P-${++invoiceSeq}",
            supplierId = supplierId,
            supplierName = supplierName,
            totalAmount = total,
            paidAmount = paid,
            paymentType = type,
            paymentStatus = resolved,
            createdAt = at,
            cancelledAt = cancelledAt,
            cancelReason = reason,
        )
    }

    private fun ret(
        invoiceId: Long,
        invoiceNumber: String,
        supplierId: Long,
        name: String,
        amount: Long,
        method: String,
        at: Long,
    ) = PurchaseReturnTransaction(
        returnNumber = "PR-${++returnSeq}",
        purchaseInvoiceId = invoiceId,
        invoiceNumber = invoiceNumber,
        supplierId = supplierId,
        supplierName = name,
        totalAmount = amount,
        reason = "تالف",
        refundMethod = method,
        createdAt = at,
    )

    private suspend fun supplierPayment(
        supplierId: Long,
        name: String,
        amount: Long,
        note: String,
        at: Long,
    ) {
        dao.insertCashTransaction(
            CashTransaction(
                type = CashTxType.OUT,
                amount = amount,
                reason = "سداد مستحقات للمورد: $name ${if (note.isNotBlank()) "($note)" else ""}",
                timestamp = at,
                category = CashCategory.SUPPLIER_PAYMENT,
                refId = supplierId,
            ),
        )
    }

    private var s1 = 0L
    private var s2 = 0L
    private var s3 = 0L
    private var c1Number = ""

    private suspend fun seed() {
        val sugar = newSimpleProduct("سكر", 100.0).stockItemId!!
        val flour = newSimpleProduct("دقيق", 100.0).stockItemId!!
        val salt = newSimpleProduct("ملح", 100.0).stockItemId!!

        s1 = dao.insertSupplier(Supplier(name = "مورد الأول", phone = "0100", balance = m(65.0)))
        s2 = dao.insertSupplier(Supplier(name = "مورد ثانٍ", balance = m(35.0)))
        s3 = dao.insertSupplier(Supplier(name = "بلا حركات"))

        val a1 = dao.insertPurchaseInvoice(invoice(s1, "مورد الأول", m(100.0), m(40.0), "CASH", at(5, 12)))
        val b1 = dao.insertPurchaseInvoice(invoice(s1, "مورد الأول", m(50.0), 0L, "CREDIT", at(10, 10)))
        val b2 = dao.insertPurchaseInvoice(invoice(s1, "مورد الأول", m(30.0), m(30.0), "CASH", at(10, 11)))
        val b3 = dao.insertPurchaseInvoice(invoice(s1, "مورد الأول", m(20.0), m(5.0), "BANK", at(10, 12)))
        val c1 =
            invoice(
                s1,
                "مورد الأول",
                m(90.0),
                m(90.0),
                "CASH",
                at(10, 13),
                status = PurchasePaymentStatus.CANCELLED,
                cancelledAt = at(11, 8),
                reason = "غلط",
            )
        c1Number = c1.invoiceNumber
        val c1Id = dao.insertPurchaseInvoice(c1)
        dao.insertPurchaseInvoice(invoice(s1, "مورد الأول", m(10.0), 0L, "CREDIT", at(12, 9))) // D1 بعد الفترة
        dao.insertPurchaseInvoice(invoice(s2, "مورد ثانٍ", m(40.0), 0L, "CREDIT", at(10, 14)))

        fun item(
            invoiceId: Long,
            stockItemId: Long,
            name: String,
            qty: Double,
            total: Long,
        ) = PurchaseItem(
            purchaseInvoiceId = invoiceId,
            stockItemId = stockItemId,
            itemName = name,
            unit = "كجم",
            quantity = q(qty),
            unitCostMilli = c(5.0),
            totalCost = total,
        )
        dao.insertPurchaseItems(
            listOf(
                item(b1, sugar, "سكر", 10.0, m(50.0)),
                item(b3, sugar, "سكر", 4.0, m(20.0)),
                item(b2, flour, "دقيق", 3.0, m(30.0)),
                item(c1Id, salt, "ملح", 9.0, m(90.0)),
            ),
        )

        dao.insertPurchaseReturn(ret(a1, "P-1", s1, "مورد الأول", m(20.0), "SUPPLIER_BALANCE", at(6, 10)))
        dao.insertPurchaseReturn(ret(b1, "P-2", s1, "مورد الأول", m(25.0), "SUPPLIER_BALANCE", at(11, 9)))
        dao.insertPurchaseReturn(ret(b2, "P-3", s1, "مورد الأول", m(10.0), "CASH", at(11, 10)))

        supplierPayment(s1, "مورد الأول", m(10.0), "", at(7, 12))
        supplierPayment(s1, "مورد الأول", m(15.0), "دفعة", at(10, 12, 30))
        supplierPayment(s2, "مورد ثانٍ", m(5.0), "", at(11, 15))
    }

    private suspend fun table(
        id: String,
        supplierId: Long? = null,
        options: Map<String, Boolean> = emptyMap(),
        f: Long = from,
        t: Long = to,
    ): ReportTable {
        val params = if (supplierId == null) emptyMap() else mapOf(ReportParam.SUPPLIER to ReportParamValue(supplierId.toString(), "مورد"))
        return SupplierReports.build(ReportRequest(ReportCatalog.byId(id)!!, f, t, params, options), reportRepository, formats)
    }

    private fun money(pounds: Double) = Money.format(m(pounds))

    // ------------------------------------------------------------------ كتالوج المرحلة

    @Test
    fun phase4BuildsThirteenRowsAndKeepsTwoLegacyViews() {
        assertEquals(13, SupplierReports.BUILT_IDS.size)
        SupplierReports.BUILT_IDS.forEach { id ->
            val def = ReportCatalog.byId(id)
            assertTrue("missing $id", def != null)
            assertEquals(4, def!!.phase)
            assertTrue(SupplierReports.isBuilt(def))
            assertNull("$id must not be a legacy view", def.legacyView)
            if (id.startsWith("supplier_")) assertEquals(listOf(ReportParam.SUPPLIER), def.params)
        }
        val phase4 = ReportCatalog.all.filter { it.phase == 4 }
        assertEquals(15, phase4.size)
        val legacy = phase4.filter { it.legacyView != null }.map { it.id }.toSet()
        assertEquals(setOf("purchase_invoices", "purchase_returns"), legacy)
        assertEquals(phase4.map { it.id }.toSet(), SupplierReports.BUILT_IDS + legacy)
    }

    @Test
    fun everyBuiltReportIsWellFormedOnAnEmptyDatabase() =
        runBlocking {
            val supplier = dao.insertSupplier(Supplier(name = "مورد"))
            SupplierReports.BUILT_IDS.forEach { id ->
                val needsSupplier = ReportCatalog.byId(id)!!.params.isNotEmpty()
                val t = table(id, if (needsSupplier) supplier else null)
                assertTrue("$id not well formed", t.isWellFormed)
                assertEquals(ReportCatalog.byId(id)!!.titleAr, t.title)
            }
        }

    // ------------------------------------------------------------------ المحرك

    @Test
    fun engineDecidesWhichRefundsTouchTheSupplierAccount() {
        assertFalse(SupplierStatementEngine.isAccountRefund("CASH"))
        assertFalse(SupplierStatementEngine.isAccountRefund("cash"))
        assertFalse(SupplierStatementEngine.isAccountRefund("نقدي"))
        assertTrue(SupplierStatementEngine.isAccountRefund("SUPPLIER_BALANCE"))
        assertTrue(SupplierStatementEngine.isAccountRefund("خصم من حساب المورد"))
    }

    @Test
    fun paymentNoteIsReadFromTheCashMovementText() {
        assertEquals("دفعة", SupplierStatementEngine.paymentNote("سداد مستحقات للمورد: مورد الأول (دفعة)", "مورد الأول"))
        assertEquals("", SupplierStatementEngine.paymentNote("سداد مستحقات للمورد: مورد الأول ", "مورد الأول"))
        assertEquals("دفعة", SupplierStatementEngine.paymentNote("سداد مستحقات للمورد: غير معروف (دفعة)"))
        assertEquals("", SupplierStatementEngine.paymentNote("سداد مستحقات للمورد: غير معروف"))
    }

    // ------------------------------------------------------------------ المشتريات

    @Test
    fun purchasesReportGroupsByDayWithReturnsAndExcludesCancelled() =
        runBlocking {
            seed()
            val t = table("purchases_report")
            assertTrue(t.isWellFormed)
            assertEquals(listOf("التاريخ", "الفواتير", "الإجمالي", "المدفوع", "الآجل", "المرتجعات", "الصافي"), t.columns.map { it.title })
            // يوم 10: B1 50 + B2 30 + B3 20 + فاتورة المورد الثاني 40 = 140 (مدفوع 35)؛ يوم 11: مرتجعات R2 + R3 = 35 بلا فواتير
            assertEquals(2, t.rows.size)
            assertEquals(
                listOf("2026/10/10", "4", money(140.0), money(35.0), money(105.0), money(0.0), money(140.0)),
                t.rows[0].cells,
            )
            assertEquals(
                listOf("2026/10/11", "0", money(0.0), money(0.0), money(0.0), money(35.0), Money.format(-m(35.0))),
                t.rows[1].cells,
            )
            assertEquals(
                listOf("الإجمالي", "4", money(140.0), money(35.0), money(105.0), money(35.0), money(105.0)),
                t.totals!!.cells,
            )
            val summary = t.summary.associate { it.label to it.value }
            assertEquals(money(30.0), summary["المدفوع نقدًا"])
            assertEquals(money(5.0), summary["المدفوع بنكيًا"])
            assertEquals(money(105.0), summary["الآجل (غير المدفوع)"])
            assertEquals(money(105.0), summary["صافي المشتريات بعد المرتجعات"])
            assertEquals(money(35.0), summary["مرتجعات المشتريات (2)"])
        }

    @Test
    fun purchasesTotalsMatchTheProfitSummaryNumbers() =
        runBlocking {
            seed()
            val summary = dao.loadReport(from, to).summary
            val t = table("purchases_report")
            // المشتريات النشطة وعدد الفواتير ومرتجعات المشتريات تطابق FinancialSummary نفسه بالقرش
            assertEquals(summary.purchasesCount.toString(), t.totals!!.cells[1])
            assertEquals(Money.format(summary.purchasesTotal), t.totals!!.cells[2])
            assertEquals(Money.format(summary.purchaseReturnsTotal), t.totals!!.cells[5])
            assertEquals(summary.purchaseReturnsCount, 2)
        }

    @Test
    fun purchasesPeriodBoundariesAreInclusive() =
        runBlocking {
            val s = dao.insertSupplier(Supplier(name = "مورد"))
            dao.insertPurchaseInvoice(invoice(s, "مورد", m(10.0), m(10.0), "CASH", from - 1))
            dao.insertPurchaseInvoice(invoice(s, "مورد", m(20.0), m(20.0), "CASH", from))
            dao.insertPurchaseInvoice(invoice(s, "مورد", m(30.0), m(30.0), "CASH", to))
            dao.insertPurchaseInvoice(invoice(s, "مورد", m(40.0), m(40.0), "CASH", to + 1))
            val t = table("purchases_report")
            assertEquals("2", t.totals!!.cells[1])
            assertEquals(money(50.0), t.totals!!.cells[2])
            // فترة فارغة: أعمدة بلا صفوف
            val empty = table("purchases_report", f = at(20, 0), t = at(21, 0))
            assertTrue(empty.rows.isEmpty() && empty.totals == null && empty.columns.isNotEmpty())
        }

    @Test
    fun cancelledPurchasesShowReasonAndTime() =
        runBlocking {
            seed()
            val t = table("purchase_cancelled")
            assertTrue(t.isWellFormed)
            assertEquals(1, t.rows.size)
            val row = t.rows.single().cells
            assertEquals(c1Number, row[0])
            assertEquals("مورد الأول", row[2])
            assertEquals(money(90.0), row[3])
            assertEquals(Money.format(dao.loadReport(from, to).summary.cancelledPurchasesValue), row[3])
            assertTrue(row[4].contains("غلط") && row[4].contains(formats.dateTime(at(11, 8))))
            assertEquals("—", row[5])
            assertEquals(money(90.0), t.totals!!.cells[3])
        }

    // ------------------------------------------------------------------ المتبقي للموردين

    @Test
    fun suppliersRemainingListsNonZeroBalancesHighestFirst() =
        runBlocking {
            seed()
            val t = table("suppliers_remaining")
            assertTrue(t.isWellFormed)
            assertEquals(listOf("مورد الأول", "مورد ثانٍ"), t.rows.map { it.cells[0] })
            assertEquals(listOf(money(65.0), money(35.0)), t.rows.map { it.cells[2] })
            assertEquals(money(100.0), t.totals!!.cells[2])
            val summary = t.summary.associate { it.label to it.value }
            assertEquals("3 مورد", summary["إجمالي الموردين المسجلين بالنظام"])
            assertEquals(money(100.0), summary["إجمالي المستحق للموردين"])
            assertEquals(money(0.0), summary["إجمالي أرصدتنا عند الموردين"])
            // فواتير الفترة غير المسددة: B1 (50) وB3 (15) وفاتورة الثاني (40)
            assertEquals("3 فاتورة", summary["فواتير الفترة التي بقي منها غير مدفوع"])
            assertEquals(money(105.0), summary["المتبقي من فواتير الفترة"])
        }

    @Test
    fun suppliersRemainingShowsOurBalanceAtASupplier() =
        runBlocking {
            dao.insertSupplier(Supplier(name = "له عندنا", balance = m(30.0)))
            dao.insertSupplier(Supplier(name = "لنا عنده", balance = -m(12.0)))
            val t = table("suppliers_remaining")
            val summary = t.summary.associate { it.label to it.value }
            assertEquals(money(30.0), summary["إجمالي المستحق للموردين"])
            assertEquals(money(12.0), summary["إجمالي أرصدتنا عند الموردين"])
            assertEquals(money(18.0), summary["صافي المستحق"])
            assertEquals(money(18.0), t.totals!!.cells[2])
        }

    @Test
    fun suppliersRemainingWithoutBalancesShowsEmptyMessage() =
        runBlocking {
            dao.insertSupplier(Supplier(name = "مسدد"))
            val t = table("suppliers_remaining")
            assertTrue(t.rows.isEmpty() && t.totals == null)
            assertEquals("لا توجد مبالغ متبقية لأي مورد", t.emptyMessage)
        }

    // ------------------------------------------------------------------ كشف الحساب

    @Test
    fun statementShowsOpeningBalanceMovementsAndRunningBalance() =
        runBlocking {
            seed()
            val t = table("supplier_statement", s1)
            assertTrue(t.isWellFormed)
            assertEquals(listOf("التاريخ", "المرجع", "البيان", "مدين", "دائن", "الرصيد"), t.columns.map { it.title })
            // رصيد قبل الفترة + B1 + B3 + السداد + R2 (B2 وR3 مخفيان افتراضيًا)
            assertEquals(5, t.rows.size)
            assertEquals("رصيد ما قبل الفترة", t.rows[0].cells[2])
            assertEquals(money(30.0), t.rows[0].cells[5])
            assertEquals(listOf(money(0.0), money(50.0), money(80.0)), t.rows[1].cells.subList(3, 6))
            assertEquals(listOf(money(0.0), money(15.0), money(95.0)), t.rows[2].cells.subList(3, 6))
            assertEquals("سداد: دفعة", t.rows[3].cells[2])
            assertEquals(listOf(money(15.0), money(0.0), money(80.0)), t.rows[3].cells.subList(3, 6))
            assertTrue(t.rows[4].cells[2].startsWith("مرتجع"))
            assertEquals(listOf(money(25.0), money(0.0), money(55.0)), t.rows[4].cells.subList(3, 6))
            // الإجماليات: مدين = سداد 15 + مرتجع 25، دائن = 50 + 15، ورصيد النهاية 55
            assertEquals(listOf("الإجمالي", "", "", money(40.0), money(65.0), money(55.0)), t.totals!!.cells)
            val summary = t.summary.associate { it.label to it.value }
            assertEquals(money(30.0), summary["الرصيد قبل الفترة"])
            assertEquals(money(55.0), summary["الرصيد في نهاية الفترة"])
            assertEquals(money(65.0), summary["الرصيد الحالي المخزَّن للمورد"])
        }

    @Test
    fun statementOptionsShowCashInvoicesHideColumnsAndDetail() =
        runBlocking {
            seed()
            val withCash = table("supplier_statement", s1, mapOf("show_cash_invoices" to true))
            assertEquals(7, withCash.rows.size) // + B2 المدفوعة بالكامل + R3 المردود نقدًا
            assertTrue(withCash.rows.any { it.cells[2] == "فاتورة مدفوعة بالكامل" })
            assertTrue(withCash.rows.any { it.cells[2].startsWith("مرتجع رُدّ نقدًا") })
            // الأسطر الإعلامية لا تدخل في الإجماليات ولا تغيّر الرصيد
            assertEquals(listOf("الإجمالي", "", "", money(40.0), money(65.0), money(55.0)), withCash.totals!!.cells)

            val noBalance = table("supplier_statement", s1, mapOf("hide_balance_column" to true, "hide_opening_balance" to true))
            assertEquals(5, noBalance.columns.size)
            assertEquals(4, noBalance.rows.size)
            assertTrue(noBalance.rows.none { it.cells[2] == "رصيد ما قبل الفترة" })
            assertTrue(noBalance.isWellFormed)

            val detailed = table("supplier_statement", s1, mapOf("detailed" to true))
            assertTrue(detailed.isWellFormed)
            assertTrue(detailed.rows.any { it.cells[2] == "• سكر × ${Qty.format(q(10.0), "كجم")} — ${money(50.0)}" })
            assertEquals(7, detailed.rows.size) // 5 أسطر + بند B1 + بند B3 (الفاتورتان الآجلتان فقط)
        }

    @Test
    fun lastBalanceEqualsStoredSupplierBalanceForEverySupplier() =
        runBlocking {
            seed()
            val checks = dao.reconcileSupplierBalances().associateBy { it.supplierId }
            listOf(s1 to m(65.0), s2 to m(35.0), s3 to 0L).forEach { (id, stored) ->
                val raw = dao.loadSupplierLedger(id, 0L, Long.MAX_VALUE)
                val st = SupplierStatementEngine.build(raw, 0L)
                assertEquals("closing of $id", stored, st.closingBalance)
                assertEquals("stored of $id", stored, raw.supplier!!.storedBalance)
                // معادلة الكشف هي معادلة ReconciliationDao بالقرش
                assertEquals("expected of $id", checks.getValue(id).expected, st.components.expected)
                assertEquals("last row of $id", st.closingBalance, st.entries.lastOrNull { it.affectsBalance }?.balanceAfter ?: 0L)
            }
        }

    @Test
    fun supplierWithoutMovementsAndSupplierWithMovementsBeforeThePeriod() =
        runBlocking {
            seed()
            val none = table("supplier_statement", s3)
            assertTrue(none.isWellFormed)
            assertEquals(1, none.rows.size) // رصيد ما قبل الفترة فقط
            assertEquals(money(0.0), none.rows[0].cells[5])
            assertNull(none.totals)
            assertEquals("لا توجد حركات للمورد في الفترة المحددة", none.emptyMessage)

            // فترة بعد كل الحركات: لا أسطر، والرصيد قبل الفترة = رصيد s1 بعد كل شيء
            val late = table("supplier_statement", s1, f = at(20, 0), t = at(21, 0))
            assertEquals(1, late.rows.size)
            assertEquals(money(65.0), late.rows[0].cells[5])
            assertNull(late.totals)
        }

    @Test
    fun supplierRowsNeedAnExistingSupplier() =
        runBlocking {
            seed()
            val missing = table("supplier_statement", null)
            assertTrue(missing.notes.single().contains("اختر موردًا"))
            assertEquals("لم يُختر مورد", missing.emptyMessage)
            val unknown = table("supplier_invoices", 987_654L)
            assertEquals("المورد غير موجود", unknown.emptyMessage)
        }

    // ------------------------------------------------------------------ الرصيد الافتتاحي والنقد

    @Test
    fun openingAndCashReportSplitsPaidAndReceived() =
        runBlocking {
            seed()
            val def = ReportCatalog.byId("supplier_opening_cash")!!
            val t = table("supplier_opening_cash", s1)
            assertTrue(t.isWellFormed)
            // سداد 15 · رد مرتجع نقدي R3 (10) · رد فاتورة C1 الملغاة (90)؛ مرتجع R2 على حسابه ليس نقدًا
            assertEquals(3, t.rows.size)
            assertEquals(listOf("سداد", "إلغاء فاتورة", "رد مرتجع"), t.rows.map { it.cells[1] })
            assertEquals(money(15.0), t.rows[0].cells[3])
            assertEquals(money(90.0), t.rows[1].cells[4])
            assertEquals(money(10.0), t.rows[2].cells[4])
            assertEquals(listOf("الإجمالي", "", "", money(15.0), money(100.0)), t.totals!!.cells)
            val summary = t.summary.associate { it.label to it.value }
            assertEquals(money(30.0), summary["الرصيد قبل الفترة (من الحركات)"])
            assertEquals(money(65.0), summary["مشتريات آجلة في الفترة"])
            assertEquals(money(25.0), summary["مرتجعات خُصمت من حساب المورد"])
            assertEquals(money(15.0), summary["مسدَّد للمورد في الفترة"])
            assertEquals(money(55.0), summary["الرصيد في نهاية الفترة"])
            assertTrue(t.notes.any { it.contains(def.limitationAr!!) })
        }

    // ------------------------------------------------------------------ فواتير المورد

    @Test
    fun supplierInvoicesListPeriodInvoicesNewestFirst() =
        runBlocking {
            seed()
            val t = table("supplier_invoices", s1)
            assertTrue(t.isWellFormed)
            // B3 ثم B2 ثم B1 (الملغاة C1 وفواتير ما قبل الفترة وبعدها مستبعدة)
            assertEquals(listOf(money(20.0), money(30.0), money(50.0)), t.rows.map { it.cells[2] })
            assertEquals(listOf(money(15.0), money(0.0), money(50.0)), t.rows.map { it.cells[4] })
            assertEquals(listOf("الإجمالي (3)", "", money(100.0), money(35.0), money(65.0)), t.totals!!.cells)
        }

    @Test
    fun supplierInvoicesTotalSplitsCashBankAndCredit() =
        runBlocking {
            seed()
            val t = table("supplier_invoices_total", s1)
            assertTrue(t.isWellFormed)
            assertEquals(
                listOf(listOf("نقدي", money(30.0)), listOf("بنكي", money(5.0)), listOf("آجل", money(65.0))),
                t.rows.map { it.cells },
            )
            assertEquals(listOf("الإجمالي", money(100.0)), t.totals!!.cells)
            val summary = t.summary.associate { it.label to it.value }
            assertEquals("3", summary["عدد الفواتير"])
            assertEquals(money(100.0), summary["إجمالي الفواتير"])
            assertEquals(money(35.0), summary["المدفوع وقت الشراء"])
            assertEquals(money(65.0), summary["المتبقي (الآجل)"])
        }

    // ------------------------------------------------------------------ سندات الصرف والقبض

    @Test
    fun paymentVouchersAreThePeriodSettlementPayments() =
        runBlocking {
            seed()
            val def = ReportCatalog.byId("supplier_payment_vouchers")!!
            val t = table("supplier_payment_vouchers", s1)
            assertTrue(t.isWellFormed)
            assertEquals(1, t.rows.size) // سداد يوم 7 قبل الفترة مستبعد
            assertEquals(listOf(formats.dateTime(at(10, 12, 30)), "نقدي", money(15.0), "دفعة"), t.rows[0].cells)
            assertEquals(money(15.0), t.totals!!.cells[2])
            assertTrue(t.notes.any { it.contains(def.limitationAr!!) })
        }

    @Test
    fun receiptsAreCashRefundsFromTheSupplierOldestFirst() =
        runBlocking {
            seed()
            val def = ReportCatalog.byId("supplier_receipts")!!
            val t = table("supplier_receipts", s1)
            assertTrue(t.isWellFormed)
            // إلغاء C1 (يوم 11 08:00) ثم مرتجع R3 النقدي (10:00)؛ R2 المخصوم من الحساب ليس قبضًا
            assertEquals(listOf("رد فاتورة مُلغاة", "رد مرتجع نقدًا"), t.rows.map { it.cells[1] })
            assertEquals(c1Number, t.rows[0].cells[2])
            assertEquals(listOf(money(90.0), money(10.0)), t.rows.map { it.cells[3] })
            assertEquals(money(100.0), t.totals!!.cells[3])
            assertTrue(t.notes.any { it.contains(def.limitationAr!!) })

            val none = table("supplier_receipts", s2)
            assertTrue(none.rows.isEmpty() && none.columns.isNotEmpty() && none.notes.isNotEmpty())
        }

    // ------------------------------------------------------------------ التسديد والأصناف

    @Test
    fun settlementMovementShowsBalanceBeforeAndAfterEachPayment() =
        runBlocking {
            seed()
            val t = table("supplier_settlement_movement", s1)
            assertTrue(t.isWellFormed)
            assertEquals(1, t.rows.size)
            assertEquals(listOf(formats.dateTime(at(10, 12, 30)), "نقدي", money(15.0), money(95.0), money(80.0)), t.rows[0].cells)
            val summary = t.summary.associate { it.label to it.value }
            assertEquals(money(30.0), summary["الرصيد قبل الفترة"])
            assertEquals(money(55.0), summary["الرصيد في نهاية الفترة"])
            assertTrue(table("supplier_settlement_movement", s3).rows.isEmpty())
        }

    @Test
    fun itemsTotalGroupsByItemAndSkipsCancelledInvoices() =
        runBlocking {
            seed()
            val t = table("supplier_items_total", s1)
            assertTrue(t.isWellFormed)
            assertEquals(2, t.rows.size) // «ملح» من الفاتورة الملغاة مستبعد
            assertEquals(listOf("سكر", Qty.format(q(14.0), "كجم"), money(70.0)), t.rows[0].cells)
            assertEquals(listOf("دقيق", Qty.format(q(3.0), "كجم"), money(30.0)), t.rows[1].cells)
            assertEquals(money(100.0), t.totals!!.cells[2])
            assertTrue(table("supplier_items_total", s3).rows.isEmpty())
        }

    // ------------------------------------------------------------------ حركة السداد للموردين

    @Test
    fun paymentsMovementListsAllSuppliersInThePeriod() =
        runBlocking {
            seed()
            val t = table("suppliers_payments_movement")
            assertTrue(t.isWellFormed)
            assertEquals(2, t.rows.size) // سداد يوم 7 قبل الفترة مستبعد
            assertEquals(listOf("مورد الأول", "مورد ثانٍ"), t.rows.map { it.cells[1] })
            assertEquals(listOf(money(15.0), money(5.0)), t.rows.map { it.cells[3] })
            assertEquals(listOf("دفعة", "—"), t.rows.map { it.cells[4] })
            assertEquals(money(20.0), t.totals!!.cells[3])
        }

    @Test
    fun paymentsByMethodAreAllCashAndCarryTheLimitationNote() =
        runBlocking {
            seed()
            val def = ReportCatalog.byId("suppliers_payments_by_method")!!
            val t = table("suppliers_payments_by_method")
            assertTrue(t.isWellFormed)
            assertEquals(listOf("المورد", "الدفعات", "نقدي", "الإجمالي"), t.columns.map { it.title })
            assertEquals(
                listOf(
                    listOf("مورد الأول", "1", money(15.0), money(15.0)),
                    listOf("مورد ثانٍ", "1", money(5.0), money(5.0)),
                ),
                t.rows.map {
                    it.cells
                },
            )
            assertEquals(listOf("الإجمالي (2)", "2", money(20.0), money(20.0)), t.totals!!.cells)
            assertTrue(t.notes.any { it.contains(def.limitationAr!!) })
            // فترة بلا دفعات: الملاحظة تبقى
            assertTrue(table("suppliers_payments_by_method", f = at(20, 0), t = at(21, 0)).notes.any { it.contains(def.limitationAr!!) })
        }

    // ------------------------------------------------------------------ معاملات الـ DAO الحقيقية

    @Test
    fun creditInvoicePartialPaymentReturnAndCancelEndAtTheStoredBalance() =
        runBlocking {
            val supplierId = dao.insertSupplier(Supplier(name = "مورد حقيقي"))
            val p = newSimpleProduct("قماش", 10.0, 20.0)

            fun purchase(
                total: Long,
                paid: Long,
                type: String,
                status: String,
                qty: Double,
            ) = PurchaseInvoice(
                invoiceNumber = "x",
                supplierId = supplierId,
                supplierName = "مورد حقيقي",
                totalAmount = total,
                paidAmount = paid,
                paymentType = type,
                paymentStatus = status,
            ) to
                listOf(
                    PurchaseItem(
                        purchaseInvoiceId = 0L,
                        stockItemId = p.stockItemId!!,
                        itemName = "قماش",
                        unit = "متر",
                        quantity = q(qty),
                        unitCostMilli = m(10.0) * 1000L,
                        totalCost = total,
                    ),
                )

            // 1) فاتورة 500 مدفوع منها 200 (آجل 300)، 2) فاتورة آجل 100 كاملة
            val (inv1, items1) = purchase(m(500.0), m(200.0), PurchasePaymentType.CASH, PurchasePaymentStatus.PARTIAL, 50.0)
            val invoice1 = dao.executePurchaseTransaction(inv1, items1)
            val (inv2, items2) = purchase(m(100.0), 0L, PurchasePaymentType.CREDIT, PurchasePaymentStatus.UNPAID, 10.0)
            val invoice2 = dao.executePurchaseTransaction(inv2, items2)
            assertTrue(invoice1 > 0L && invoice2 > 0L)
            // 3) سداد جزئي 100، 4) مرتجع 10 وحدات (100) يُخصم من حساب المورد، 5) إلغاء الفاتورة الثانية
            assertTrue(dao.paySupplierDebt(supplierId, m(100.0), "سداد جزئي"))
            val item = dao.getPurchaseItemsForInvoiceSync(invoice1).single()
            assertEquals(m(100.0), dao.executePurchaseReturnTransaction(invoice1, mapOf(item.id to q(10.0)), "SUPPLIER_BALANCE", "تالف"))
            assertTrue(dao.executeCancelPurchaseInvoiceTransaction(invoice2, "غلط"))

            val stored = dao.getSupplierById(supplierId)!!.balance
            assertEquals(m(100.0), stored) // 300 − 100 سداد − 100 مرتجع (الفاتورة الثانية أُلغيت فخرجت من الحساب)

            val raw = dao.loadSupplierLedger(supplierId, 0L, Long.MAX_VALUE)
            val st = SupplierStatementEngine.build(raw, 0L)
            assertEquals(stored, st.closingBalance)
            assertEquals(dao.reconcileSupplierBalances().single { it.supplierId == supplierId }.expected, st.components.expected)
            // الفاتورة الملغاة مستبعدة من الكشف، والمرتجع على الحساب والسداد ظاهران
            assertEquals(1, st.entries.count { it.type == StatementEntryType.INVOICE })
            assertEquals(1, st.entries.count { it.type == StatementEntryType.RETURN && it.affectsBalance })
            assertEquals(1, st.entries.count { it.type == StatementEntryType.PAYMENT })
            // ويظهر ردّ مدفوع الفاتورة الملغاة نقدًا فقط إن كان لها مدفوع (هنا لا مدفوع)
            assertTrue(raw.cancelRefunds.isEmpty())
        }
}
