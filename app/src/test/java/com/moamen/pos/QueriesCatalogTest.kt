package com.moamen.pos

import com.moamen.pos.ui.screens.reports.ReportCashMethod
import com.moamen.pos.ui.screens.reports.ReportCatalog
import com.moamen.pos.ui.screens.reports.ReportReadiness
import com.moamen.pos.ui.screens.reports.ReportRequest
import com.moamen.pos.ui.screens.reports.ReportSection
import com.moamen.pos.ui.screens.reports.ReportTables
import com.moamen.pos.ui.screens.reports.reportCashMethodOf
import com.moamen.pos.ui.screens.reports.reportEndOfDay
import com.moamen.pos.ui.screens.reports.reportMillisOfDate
import com.moamen.pos.ui.screens.reports.reportRangeAfterPicking
import com.moamen.pos.ui.screens.reports.reportStartOfDay
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** خطة صفحة الاستعلامات — المرحلة 1: كتالوج الصفوف الـ53 والجدول المؤقت ومنطق الفترة. */
class QueriesCatalogTest {
    @Test
    fun catalogHas60UniqueRowsInEightSections() {
        assertEquals(60, ReportCatalog.all.size)
        assertEquals(
            60,
            ReportCatalog.all
                .map { it.id }
                .toSet()
                .size,
        )
        assertEquals(8, ReportCatalog.sections.size)
        val counts = ReportCatalog.sections.associate { it.first to it.second.size }
        assertEquals(2, counts[ReportSection.STORE])
        assertEquals(16, counts[ReportSection.SALES])
        assertEquals(13, counts[ReportSection.CUSTOMERS])
        assertEquals(4, counts[ReportSection.PURCHASES])
        assertEquals(11, counts[ReportSection.SUPPLIERS])
        assertEquals(6, counts[ReportSection.INVENTORY])
        assertEquals(6, counts[ReportSection.CASH_EXPENSES])
        assertEquals(2, counts[ReportSection.TAX])
    }

    @Test
    fun readinessMatchesPlan50Ready10Limited() {
        assertEquals(50, ReportCatalog.all.count { it.readiness == ReportReadiness.READY })
        val limited = ReportCatalog.all.filter { it.readiness == ReportReadiness.LIMITED }
        assertEquals(10, limited.size)
        assertTrue(limited.all { !it.limitationAr.isNullOrBlank() })
    }

    @Test
    fun cancelledFeaturesNeverAppear() {
        val banned = listOf("عروض الأسعار", "عرض سعر", "طلبات الشراء", "طلب شراء", "شيك", "رأس المال", "الزكاة")
        val texts =
            ReportCatalog.all.flatMap { def ->
                listOf(def.titleAr) + def.options.map { it.labelAr }
            } + ReportSection.values().map { it.titleAr } + ReportCashMethod.values().map { it.labelAr }
        banned.forEach { word -> assertTrue("found: $word", texts.none { it.contains(word) }) }
        assertEquals(listOf("نقدًا", "بطاقة"), ReportCashMethod.values().map { it.labelAr })
    }

    @Test
    fun oldTabsMigrateToTheirRows() {
        assertNotNull(ReportCatalog.byId("sales_profit")?.legacyView)
        assertNotNull(ReportCatalog.byId("sales_invoices")?.legacyView)
        assertNotNull(ReportCatalog.byId("purchase_invoices")?.legacyView)
        // «تقرير بالمصروفات» صار جدولًا مبنيًّا في المرحلة 6 (لا إجراءات في عرضه القديم)، فلم يعد عرضًا قديمًا
        assertNull(ReportCatalog.byId("expenses_report")!!.legacyView)
        assertNotNull(ReportCatalog.byId("sales_returns")?.legacyView)
        assertNotNull(ReportCatalog.byId("purchase_returns")?.legacyView)
        assertEquals("sales_profit", ReportCatalog.profitSummary.id)
    }

    @Test
    fun inlineTogglesAndCashChoice() {
        assertEquals(4, ReportCatalog.byId("customer_statement")!!.options.size)
        assertEquals(4, ReportCatalog.byId("supplier_statement")!!.options.size)
        assertEquals(1, ReportCatalog.byId("inventory_stocktake")!!.options.size)
        val cash = ReportCatalog.byId("cash_movement")!!
        assertTrue(cash.hasCashMethodChoice && cash.options.isNotEmpty())
        assertEquals(1, ReportCatalog.all.count { it.hasCashMethodChoice })
        assertEquals(ReportCashMethod.CASH, reportCashMethodOf(null))
        assertEquals(ReportCashMethod.CARD, reportCashMethodOf("CARD"))
        assertEquals(ReportCashMethod.CASH, reportCashMethodOf("CHEQUE"))
    }

    @Test
    fun requestOptionDefaults() {
        val def = ReportCatalog.byId("customer_statement")!!
        val request = ReportRequest(def, 0L, Long.MAX_VALUE, options = mapOf("detailed" to true))
        assertTrue(request.isOptionOn("detailed"))
        assertFalse(request.isOptionOn("hide_balance_column"))
    }

    @Test
    fun pendingTableIsWellFormedAndMentionsPhaseAndLimit() {
        val def = ReportCatalog.byId("tax_return")!!
        val table = ReportTables.pending(def)
        assertTrue(table.isWellFormed)
        assertTrue(table.notes.any { it.contains("المرحلة 7") })
        assertTrue(table.notes.any { it.contains(def.limitationAr!!) })
    }

    @Test
    fun pickingDatesKeepsRangeOrdered() {
        val day10 = reportMillisOfDate(2026, 10, 10)
        val day5 = reportMillisOfDate(2026, 10, 5)
        val day20 = reportMillisOfDate(2026, 10, 20)
        val start = reportStartOfDay(day10)
        val end = reportEndOfDay(day10)

        // «من» بعد النهاية الحالية: تنتقل النهاية لنهاية اليوم المختار
        val a = reportRangeAfterPicking(true, day20, start, end)
        assertEquals(reportStartOfDay(day20), a.first)
        assertEquals(reportEndOfDay(day20), a.second)
        // «إلى» قبل البداية الحالية: تنتقل البداية لبداية اليوم المختار
        val b = reportRangeAfterPicking(false, day5, start, end)
        assertEquals(reportStartOfDay(day5), b.first)
        assertEquals(reportEndOfDay(day5), b.second)
        // اختيار عادي: الطرف الآخر كما هو
        val c = reportRangeAfterPicking(true, day5, start, end)
        assertEquals(reportStartOfDay(day5), c.first)
        assertEquals(end, c.second)
        // «حتى الآن» تبقى مفتوحة النهاية عند اختيار البداية
        val d = reportRangeAfterPicking(true, day5, 0L, Long.MAX_VALUE)
        assertEquals(Long.MAX_VALUE, d.second)
    }
}
