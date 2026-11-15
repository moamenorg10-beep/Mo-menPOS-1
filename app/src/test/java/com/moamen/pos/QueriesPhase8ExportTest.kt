package com.moamen.pos

import com.moamen.pos.data.FinancialSummary
import com.moamen.pos.data.model.Order
import com.moamen.pos.data.model.ReturnTransaction
import com.moamen.pos.ui.screens.reports.LegacyListReports
import com.moamen.pos.ui.screens.reports.ProfitSummaryReport
import com.moamen.pos.ui.screens.reports.ReportCatalog
import com.moamen.pos.ui.screens.reports.ReportChart
import com.moamen.pos.ui.screens.reports.ReportChartSeries
import com.moamen.pos.ui.screens.reports.ReportColumn
import com.moamen.pos.ui.screens.reports.ReportColumnAlign
import com.moamen.pos.ui.screens.reports.ReportExportMeta
import com.moamen.pos.ui.screens.reports.ReportExporter
import com.moamen.pos.ui.screens.reports.ReportParam
import com.moamen.pos.ui.screens.reports.ReportParamValue
import com.moamen.pos.ui.screens.reports.ReportSummaryLine
import com.moamen.pos.ui.screens.reports.ReportTable
import com.moamen.pos.ui.screens.reports.ReportTableRow
import com.moamen.pos.ui.screens.reports.ReportTables
import com.moamen.pos.ui.screens.reports.ReportThermalLayout
import com.moamen.pos.util.Money
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * خطة صفحة الاستعلامات — المرحلة 8 (التصدير): اختبارات نقية (بلا أندرويد) للنص وCSV وقرار شكل الطباعة الحرارية
 * وجداول الصفوف القديمة وملخص الأرباح.
 */
class QueriesPhase8ExportTest {
    private val meta =
        ReportExportMeta(
            storeName = "مطعم الاختبار",
            branchName = "الفرع الرئيسي",
            taxNumber = "123-456",
            periodText = "الفترة: من 2026/11/01 إلى 2026/11/08",
            generatedAt = "2026/11/08 10:00",
            paramLines = listOf("العميل: أحمد"),
        )

    private fun sample() =
        ReportTable(
            title = "كشف حساب عميل",
            columns =
                listOf(
                    ReportColumn("البيان", 2f),
                    ReportColumn("المبلغ", 1f, ReportColumnAlign.END),
                ),
            rows =
                listOf(
                    ReportTableRow(listOf("فاتورة, رقم \"7\"", "100.50")),
                    ReportTableRow(listOf("=SUM(A1:A9)", "-25.00")),
                    ReportTableRow(listOf("+سطر", "-")),
                ),
            totals = ReportTableRow(listOf("الإجمالي", "75.50"), isEmphasized = true),
            summary = listOf(ReportSummaryLine("الرصيد", "75.50")),
            notes = listOf("ملاحظة تجريبية"),
        )

    // ------------------------------------------------------------------ CSV

    @Test
    fun csv_startsWithBom_usesCrlf_andQuotesSpecialCells() {
        val csv = ReportExporter.toCsv(sample(), meta)
        assertTrue(csv.startsWith(ReportExporter.UTF8_BOM))
        assertTrue(csv.contains("\r\n"))
        assertFalse(csv.replace("\r\n", "").contains("\n"))
        // فاصلة وعلامة اقتباس داخل الخلية: تُحاط بعلامات اقتباس وتُضاعف علامة الاقتباس
        assertTrue(csv.contains("\"فاتورة, رقم \"\"7\"\"\",100.50"))
    }

    @Test
    fun csv_neutralizesFormulas_butKeepsNegativeNumbers() {
        val csv = ReportExporter.toCsv(sample(), meta)
        assertTrue("صيغة تبدأ بـ = تُسبق بفاصلة عليا", csv.contains("'=SUM(A1:A9)"))
        assertTrue("نص يبدأ بـ + وليس رقمًا يُسبق بفاصلة عليا", csv.contains("'+سطر"))
        assertTrue("الرقم السالب يبقى كما هو", csv.contains(",-25.00"))
        assertEquals("علامة - وحدها لا تُمس", "-", ReportExporter.neutralizeFormula("-"))
        assertEquals("'@cmd", ReportExporter.neutralizeFormula("@cmd"))
        assertEquals("+12.5", ReportExporter.neutralizeFormula("+12.5"))
        assertEquals("-3%", ReportExporter.neutralizeFormula("-3%"))
    }

    @Test
    fun csv_containsHeaderRowTotalsSummaryAndNotes() {
        val lines = ReportExporter.toCsv(sample(), meta).removePrefix(ReportExporter.UTF8_BOM).split("\r\n")
        assertEquals("مطعم الاختبار", lines[0])
        assertTrue(lines.contains("البيان,المبلغ"))
        assertTrue(lines.contains("الإجمالي,75.50"))
        assertTrue(lines.contains("الرصيد,75.50"))
        assertTrue(lines.contains("ملاحظة تجريبية"))
    }

    // ------------------------------------------------------------------ نص

    @Test
    fun text_hasHeaderSummaryRowsTotalsAndNotes() {
        val text = ReportExporter.toText(sample(), meta)
        assertTrue(text.startsWith("مطعم الاختبار"))
        assertTrue(text.contains("الرقم الضريبي: 123-456"))
        assertTrue(text.contains("العميل: أحمد"))
        assertTrue(text.contains("الرصيد: 75.50"))
        assertTrue(text.contains("البيان | المبلغ"))
        assertTrue(text.contains("الإجمالي | 75.50"))
        assertTrue(text.contains("- ملاحظة تجريبية"))
    }

    @Test
    fun text_emptyTableShowsEmptyMessage() {
        val table = ReportTable(title = "فارغ", emptyMessage = "لا توجد بيانات")
        assertTrue(ReportExporter.toText(table, meta).contains("لا توجد بيانات"))
    }

    // ------------------------------------------------------------------ الرسم البياني

    @Test
    fun chartTable_formatsValuesWithMoneyFormat_andIsWellFormed() {
        val chart =
            ReportChart(
                labels = listOf("1 نوفمبر", "2 نوفمبر"),
                series =
                    listOf(
                        ReportChartSeries("مقبوضات", 0xFF00AA00, listOf(12_345L, 0L)),
                        ReportChartSeries("مدفوعات", 0xFFAA0000, listOf(500L, 1_000L)),
                    ),
            )
        val table = ReportExporter.chartTable(chart)
        assertTrue(table.isWellFormed)
        assertEquals(3, table.columns.size)
        assertEquals(listOf("1 نوفمبر", Money.format(12_345L), Money.format(500L)), table.rows[0].cells)
        val withChart = ReportTable(title = "حركة", chart = chart)
        assertTrue(ReportExporter.toText(withChart, meta).contains(Money.format(12_345L)))
        assertTrue(ReportExporter.toCsv(withChart, meta).contains(Money.format(12_345L)))
    }

    // ------------------------------------------------------------------ أسماء الملفات والمعاملات

    @Test
    fun fileName_isSafeAndStamped() {
        assertEquals("كشف_حساب_عميل_20261108_1000.pdf", ReportExporter.fileName("كشف حساب عميل", "pdf", "20261108_1000"))
        assertEquals("a_b_c_s.csv", ReportExporter.fileName("a/b:c*", "csv", "s"))
        assertEquals("report_s.csv", ReportExporter.fileName("///", "csv", "s"))
        assertTrue(ReportExporter.fileName("x".repeat(300), "pdf", "s").length < 100)
    }

    @Test
    fun paramLines_keepSelectionOrder() {
        val lines =
            ReportExporter.paramLines(
                linkedMapOf(
                    ReportParam.CUSTOMER to ReportParamValue("1", "أحمد"),
                    ReportParam.PRODUCT to ReportParamValue("2", "دقيق"),
                ),
            )
        assertEquals(listOf("العميل: أحمد", "المنتج: دقيق"), lines)
    }

    // ------------------------------------------------------------------ الطباعة الحرارية

    @Test
    fun thermalLayout_stacksWideTables() {
        assertEquals(ReportThermalLayout.TABLE, ReportExporter.thermalLayout(3, 384))
        assertEquals(ReportThermalLayout.STACKED, ReportExporter.thermalLayout(4, 384))
        assertEquals(ReportThermalLayout.TABLE, ReportExporter.thermalLayout(4, 576))
        assertEquals(ReportThermalLayout.STACKED, ReportExporter.thermalLayout(5, 576))
    }

    @Test
    fun limitRows_truncatesWithNote_andKeepsTotals() {
        val rows = (1..500).map { ReportTableRow(listOf("صف $it", "1.00")) }
        val table =
            ReportTable(
                title = "كبير",
                columns = listOf(ReportColumn("أ"), ReportColumn("ب")),
                rows = rows,
                totals = ReportTableRow(listOf("الإجمالي", "500.00")),
            )
        val limited = ReportExporter.limitRows(table)
        assertEquals(ReportExporter.THERMAL_MAX_ROWS, limited.rows.size)
        assertEquals(table.totals, limited.totals)
        assertTrue(limited.notes.last().contains("500"))
        assertEquals("لا اقتطاع تحت الحد", table, ReportExporter.limitRows(table, maxRows = 500))
    }

    // ------------------------------------------------------------------ جداول الانتظار لا تُصدَّر

    @Test
    fun placeholderTables_areFlagged() {
        val def = ReportCatalog.all.first()
        assertTrue(ReportTables.loading(def).isPlaceholder)
        assertTrue(ReportTables.failed(def, "خطأ").isPlaceholder)
        assertTrue(ReportTables.pending(def).isPlaceholder)
        assertFalse(sample().isPlaceholder)
    }

    // ------------------------------------------------------------------ الصفوف القديمة

    @Test
    fun profitSummary_isWellFormed_andShowsNetProfit() {
        val summary = FinancialSummary()
        val table = ProfitSummaryReport.build(summary, "ج.م")
        assertTrue(table.isWellFormed)
        assertTrue(table.rows.any { it.cells[0] == "صافي الربح النهائي" && it.cells[1] == Money.format(summary.netProfit) })
        assertTrue(table.notes.first().contains("ج.م"))
        assertFalse(table.isPlaceholder)
    }

    @Test
    fun salesInvoices_totalExcludesCancelled() {
        val orders =
            listOf(
                Order(orderNumber = "A-1", totalAmount = 10_000L, status = "COMPLETED", createdAt = 1L),
                Order(orderNumber = "A-2", totalAmount = 5_000L, status = "COMPLETED", createdAt = 2L),
                Order(orderNumber = "A-3", totalAmount = 99_000L, status = "CANCELLED", createdAt = 3L),
            )
        val table = LegacyListReports.salesInvoices(orders)
        assertTrue(table.isWellFormed)
        assertEquals(3, table.rows.size)
        assertEquals(Money.format(15_000L), table.totals?.cells?.get(4))
        assertEquals("ملغاة", table.rows[2].cells[5])
    }

    @Test
    fun salesReturns_totalsRefunds() {
        val returns =
            listOf(
                ReturnTransaction(
                    returnNumber = "R-1",
                    orderId = 1L,
                    orderNumber = "A-1",
                    totalRefundAmount = 3_000L,
                    settledAmount = 3_000L,
                    refundMethod = "نقدي",
                    createdAt = 1L,
                ),
                ReturnTransaction(
                    returnNumber = "R-2",
                    orderId = 2L,
                    orderNumber = "A-2",
                    totalRefundAmount = 2_000L,
                    settledAmount = 2_000L,
                    refundMethod = "نقدي",
                    createdAt = 2L,
                ),
            )
        val table = LegacyListReports.salesReturns(returns)
        assertTrue(table.isWellFormed)
        assertEquals(Money.format(5_000L), table.totals?.cells?.get(4))
    }
}
