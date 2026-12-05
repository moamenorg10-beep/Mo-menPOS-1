package com.moamen.pos

import com.moamen.pos.data.model.Order
import com.moamen.pos.data.model.ReturnTransaction
import com.moamen.pos.ui.screens.reports.ReportCatalog
import com.moamen.pos.ui.screens.reports.ReportReadiness
import com.moamen.pos.ui.screens.reports.ReportRequest
import com.moamen.pos.ui.screens.reports.ReportTable
import com.moamen.pos.ui.screens.reports.TaxReturnReports
import com.moamen.pos.util.Money
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.GregorianCalendar
import java.util.TimeZone

/**
 * خطة صفحة الاستعلامات — المرحلة 7 (الإقرار الضريبي): اختبار التقريرين على بيانات مزروعة، ومطابقة الضريبة
 * لـ `summary.tax` ولضريبة المرتجعات المحسوبة من ملخص الأرباح (`totalRefunds − refundedRevenueWithoutTax`).
 * المنطقة الزمنية ثابتة (GMT+3). الفترة: 10 و11 أكتوبر 2026 (شاملة الطرفين).
 *
 * فواتير الفترة (غير الملغاة): o1 إجمالي 114 ضريبة 14 · o2 إجمالي 50 بلا ضريبة · o3 إجمالي 228 ضريبة 28 ورسوم توصيل 10.
 *   → 3 فواتير، إجمالي 392، ضريبة 42، منها خاضعة 2 (إجمالي 342) وبلا ضريبة 1 (50). الأساس الكلي 350.
 * مستبعدة: فاتورة ملغاة (ضريبة 9.99)، فاتورة محذوفة منطقيًا (7.77)، فاتورة قبل الفترة بجزء من الثانية (5)، وفاتورة بعدها (3).
 * مرتجعات الفترة: R1 على o1 بقيمة 57 (نصف الفاتورة: أساسه 50 وضريبته 7) · R2 على o3 بقيمة 114 (أساسه 99.36 بعد استبعاد التوصيل، وضريبته 14.64).
 *   → ضريبة المرتجعات 21.64 وأساسها 149.36، وصافي الضريبة 20.36.
 * مستبعدة: مرتجع قبل الفترة بجزء من الثانية، ومرتجع يوم 12.
 * يوم 12 وحده: لا مبيعات (فاتورة o6 يوم 13) ومرتجع واحد بقيمة 10 على o1 (أساسه 8.77 وضريبته 1.23).
 */
class Phase7TaxReturnReportsTest : StockTestBase() {
    private val zone = TimeZone.getTimeZone("GMT+03:00")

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

    private fun money(qirsh: Long) = Money.format(qirsh)

    private fun order(
        at: Long,
        total: Long,
        tax: Long,
        delivery: Long = 0L,
        status: String = "COMPLETED",
    ) = Order(
        orderNumber = "T-${++orderSeq}",
        totalAmount = total,
        taxAmount = tax,
        deliveryFee = delivery,
        status = status,
        createdAt = at,
    )

    private fun ret(
        orderId: Long,
        orderNumber: String,
        refund: Long,
        at: Long,
    ) = ReturnTransaction(
        returnNumber = "R-${++returnSeq}",
        orderId = orderId,
        orderNumber = orderNumber,
        totalRefundAmount = refund,
        settledAmount = refund,
        refundMethod = "نقدي",
        createdAt = at,
    )

    private suspend fun seed() {
        val o1 = order(at(10, 10), 11_400, 1_400)
        val o1Id = dao.insertOrder(o1)
        dao.insertOrder(order(at(10, 11), 5_000, 0))
        val o3 = order(at(11, 12), 22_800, 2_800, delivery = 1_000)
        val o3Id = dao.insertOrder(o3)
        // مستبعدة
        dao.insertOrder(order(at(10, 13), 9_999, 999, status = "CANCELLED"))
        dao.insertOrder(order(at(10, 14), 7_777, 777).copy(deletedAt = 1L))
        val o5 = order(from - 1, 5_500, 500)
        val o5Id = dao.insertOrder(o5)
        dao.insertOrder(order(at(13, 10), 3_300, 300)) // o6 بعد الفترة

        dao.insertReturnTransaction(ret(o1Id, o1.orderNumber, 5_700, at(10, 15)))
        dao.insertReturnTransaction(ret(o3Id, o3.orderNumber, 11_400, at(11, 15)))
        // مستبعدة من فترة 10 و11
        dao.insertReturnTransaction(ret(o5Id, o5.orderNumber, 1_100, from - 1))
        dao.insertReturnTransaction(ret(o1Id, o1.orderNumber, 1_000, at(12, 10)))
    }

    private suspend fun table(
        id: String,
        f: Long = from,
        t: Long = to,
    ): ReportTable = TaxReturnReports.build(ReportRequest(ReportCatalog.byId(id)!!, f, t), reportRepository)

    private fun summary(
        t: ReportTable,
        label: String,
    ) = t.summary.first { it.label == label }.value

    // ------------------------------------------------------------------ كتالوج المرحلة

    @Test
    fun phase7BuildsTwoLimitedRowsAsTables() {
        assertEquals(setOf("tax_return", "tax_return_with_returns"), TaxReturnReports.BUILT_IDS)
        val phase7 = ReportCatalog.all.filter { it.phase == 7 }
        assertEquals(2, phase7.size)
        assertEquals(phase7.map { it.id }.toSet(), TaxReturnReports.BUILT_IDS)
        phase7.forEach { def ->
            assertTrue(TaxReturnReports.isBuilt(def))
            assertNull("${def.id} must not be a legacy view", def.legacyView)
            assertEquals(ReportReadiness.LIMITED, def.readiness)
        }
    }

    @Test
    fun everyReportIsWellFormedAndStatesThatPurchaseTaxIsNotCounted() =
        runBlocking {
            TaxReturnReports.BUILT_IDS.forEach { id ->
                // قاعدة فارغة، ثم بيانات مزروعة
                val empty = table(id)
                assertTrue("$id not well formed", empty.isWellFormed)
                assertTrue(empty.notes.contains(TaxReturnReports.PURCHASE_TAX_NOTE))
                assertEquals("غير محتسبة", summary(empty, "ضريبة المشتريات (المدخلات)"))
                assertTrue(empty.rows.isEmpty())
                assertTrue(empty.notes.any { it.contains(ReportCatalog.byId(id)!!.limitationAr!!) })
            }
            seed()
            TaxReturnReports.BUILT_IDS.forEach { id ->
                val t = table(id)
                assertTrue("$id not well formed", t.isWellFormed)
                assertTrue(t.notes.contains(TaxReturnReports.PURCHASE_TAX_NOTE))
                assertEquals(ReportCatalog.byId(id)!!.titleAr, t.title)
            }
        }

    // ------------------------------------------------------------------ الإقرار الضريبي

    @Test
    fun taxReturnEqualsTheSalesTaxOfTheSummary() =
        runBlocking {
            seed()
            val summary = dao.loadReport(from, to).summary
            assertEquals(4_200L, summary.tax)

            val t = table("tax_return")
            assertEquals(listOf("البند", "العدد", "الأساس (بدون ضريبة)", "الضريبة"), t.columns.map { it.title })
            assertEquals(
                listOf(
                    listOf("مبيعات خاضعة للضريبة", "2", money(30_000), money(4_200)),
                    listOf("مبيعات بلا ضريبة", "1", money(5_000), money(0)),
                ),
                t.rows.map { it.cells },
            )
            assertEquals(listOf("الإجمالي", "3", money(summary.revenueWithoutTax), money(summary.tax)), t.totals!!.cells)
            assertEquals(money(summary.grossSales), summary(t, "إجمالي المبيعات شامل الضريبة"))
            assertEquals(money(summary.tax), summary(t, "ضريبة المبيعات (المخرجات)"))
            assertEquals(money(summary.tax), summary(t, "الضريبة المستحقة (بدون مرتجع)"))
            assertEquals("3", summary(t, "عدد الفواتير"))
        }

    @Test
    fun taxReturnWithReturnsEqualsSummaryTaxMinusReturnsTax() =
        runBlocking {
            seed()
            val summary = dao.loadReport(from, to).summary
            val returnsTax = summary.totalRefunds - summary.refundedRevenueWithoutTax
            assertEquals(2_164L, returnsTax)
            assertEquals(14_936L, summary.refundedRevenueWithoutTax)

            val t = table("tax_return_with_returns")
            assertEquals(3, t.rows.size)
            assertEquals(listOf("يخصم: مرتجعات المبيعات", "2", money(-14_936), money(-2_164)), t.rows[2].cells)
            // الصافي = ضريبة المبيعات − ضريبة المرتجعات، وأساسه = إيراد بلا ضريبة − أساس المرتجعات
            assertEquals(
                listOf(
                    "صافي الإقرار",
                    "",
                    money(summary.revenueWithoutTax - summary.refundedRevenueWithoutTax),
                    money(summary.tax - returnsTax),
                ),
                t.totals!!.cells,
            )
            assertEquals(money(2_036), summary(t, "صافي الضريبة المستحقة"))
            assertEquals(money(returnsTax), summary(t, "ضريبة المرتجعات"))
            assertEquals(money(summary.tax), summary(t, "ضريبة المبيعات (المخرجات)"))
            assertEquals("2", summary(t, "عدد المرتجعات"))
        }

    @Test
    fun periodBoundariesExcludeOutsideInvoicesAndReturns() =
        runBlocking {
            seed()
            // الفاتورة قبل الفترة بجزء من الثانية وبعدها لا تدخل؛ والحدّان داخلان إن طابقا الفترة بالضبط
            val inclusive = table("tax_return", f = at(10, 10), t = at(11, 12))
            assertEquals("2", inclusive.rows[0].cells[1]) // o1 عند البداية وo3 عند النهاية
            assertEquals(money(4_200), inclusive.totals!!.cells[3])
            // تضييق الحدّين بجزء من الثانية يُخرج o1 وo3 ويُبقي o2 (بلا ضريبة) وحدها
            val narrow = table("tax_return", f = at(10, 10) + 1, t = at(11, 12) - 1)
            assertEquals(listOf("0", "1"), narrow.rows.map { it.cells[1] })
            assertEquals(money(0), narrow.totals!!.cells[3])
        }

    @Test
    fun periodWithOnlyReturnsShowsNetNegativeTaxAndEmptySalesReport() =
        runBlocking {
            seed()
            val day12From = at(12, 0)
            val day12To = at(12, 23, 59, 59) + 999
            val noReturns = table("tax_return", day12From, day12To)
            assertTrue(noReturns.isWellFormed)
            assertTrue(noReturns.rows.isEmpty())
            assertEquals("لا توجد مبيعات في الفترة المحددة", noReturns.emptyMessage)

            val withReturns = table("tax_return_with_returns", day12From, day12To)
            assertTrue(withReturns.isWellFormed)
            assertEquals(3, withReturns.rows.size)
            // مرتجع 10.00 على o1 (إجمالي 114، ضريبة 14): أساسه 1000×10000/11400 = 877 وضريبته 123
            assertEquals(listOf("يخصم: مرتجعات المبيعات", "1", money(-877), money(-123)), withReturns.rows[2].cells)
            assertEquals(money(-123), withReturns.totals!!.cells[3])
            assertEquals(money(-123), summary(withReturns, "صافي الضريبة المستحقة"))
        }

    @Test
    fun figuresMatchTheSummaryNumbers() =
        runBlocking {
            seed()
            val raw = dao.loadTaxReturn(from, to)
            val summary = dao.loadReport(from, to).summary
            val f = TaxReturnReports.figures(raw)
            assertEquals(summary.ordersCount, f.ordersCount)
            assertEquals(summary.tax, f.salesTax)
            assertEquals(summary.revenueWithoutTax, f.salesBase)
            assertEquals(summary.totalRefunds, f.totalRefunds)
            assertEquals(summary.refundedRevenueWithoutTax, f.returnsBase)
            assertEquals(summary.tax - (summary.totalRefunds - summary.refundedRevenueWithoutTax), f.netTax)
            assertEquals(summary.salesReturnsCount, f.returnsCount)
        }
}
