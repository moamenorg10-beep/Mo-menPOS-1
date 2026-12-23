package com.moamen.pos

import com.moamen.pos.data.model.Customer
import com.moamen.pos.data.model.Expense
import com.moamen.pos.data.model.Order
import com.moamen.pos.data.model.Supplier
import com.moamen.pos.data.repository.ReportRepository
import com.moamen.pos.ui.screens.reports.LegacyReportView
import com.moamen.pos.ui.screens.reports.ReportBuilders
import com.moamen.pos.ui.screens.reports.ReportCatalog
import com.moamen.pos.ui.screens.reports.ReportDef
import com.moamen.pos.ui.screens.reports.ReportExportMeta
import com.moamen.pos.ui.screens.reports.ReportExporter
import com.moamen.pos.ui.screens.reports.ReportParam
import com.moamen.pos.ui.screens.reports.ReportParamValue
import com.moamen.pos.ui.screens.reports.ReportRenderer
import com.moamen.pos.ui.screens.reports.ReportRequest
import com.moamen.pos.ui.screens.reports.ReportTable
import com.moamen.pos.util.PrinterSettings
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * خطة صفحة الاستعلامات — المرحلة 8 (التدقيق النهائي): كل صف من الـ53 يُبنى فعليًا على قاعدة بيانات مزروعة، وجدوله سليم
 * (لا انتظار ولا خطأ، أعمدته تطابق صفوفه)، ويُصدَّر نصًا وCSV وحراريًا بلا أخطاء. الصفوف الخمسة القديمة المنقولة لها
 * جداول تصدير من قوائمها (ExportSourceReports)، وكل قيمة من LegacyReportView لها صف واحد بالضبط.
 */
class QueriesPhase8AuditTest : StockTestBase() {
    private val exportMeta = ReportExportMeta("متجر", "الفرع", "", "الفترة: الكل", "2026/11/08 10:00")

    private var customerId = 0L
    private var supplierId = 0L
    private var productId = 0L

    private suspend fun seed(orderCount: Int) {
        customerId = dao.insertCustomer(Customer(name = "عميل تجربة"))
        supplierId = dao.insertSupplier(Supplier(name = "مورد تجربة"))
        productId = newSimpleProduct("دقيق", opening = 50.0).id
        val now = System.currentTimeMillis()
        repeat(orderCount) { index ->
            dao.insertOrder(
                Order(
                    orderNumber = "AUD-$index",
                    customerId = if (index % 3 == 0) customerId else null,
                    totalAmount = 10_000L + index,
                    taxAmount = 1_000L,
                    status = if (index % 17 == 0) "CANCELLED" else "COMPLETED",
                    createdAt = now - index * 1_000L,
                ),
            )
        }
        dao.insertExpense(Expense(title = "إيجار", amount = 50_000L, category = "إيجار", date = now))
    }

    private fun paramValue(param: ReportParam): ReportParamValue =
        when (param) {
            ReportParam.CUSTOMER -> ReportParamValue(customerId.toString(), "عميل تجربة")
            ReportParam.SUPPLIER -> ReportParamValue(supplierId.toString(), "مورد تجربة")
            ReportParam.PRODUCT -> ReportParamValue(productId.toString(), "دقيق")
            ReportParam.CATEGORY -> ReportParamValue("", "بدون تصنيف")
            ReportParam.ACCOUNT -> ReportParamValue("إيجار", "إيجار")
            ReportParam.USER -> ReportParamValue("1", "كاشير")
        }

    private fun requestFor(def: ReportDef) =
        ReportRequest(
            def = def,
            fromMillis = 0L,
            toMillis = Long.MAX_VALUE,
            params = def.params.associateWith { paramValue(it) },
        )

    private fun assertExportable(
        def: ReportDef,
        table: ReportTable,
    ) {
        val label = def.id + " / " + def.titleAr
        assertFalse("$label: جدول انتظار أو خطأ", table.isPlaceholder)
        assertTrue("$label: صفوف لا تطابق الأعمدة", table.isWellFormed)
        table.chart?.let { assertTrue("$label: رسم غير سليم", it.isWellFormed) }
        assertTrue("$label: عنوان فارغ", table.title.isNotBlank())
        assertTrue("$label: نص التصدير فارغ", ReportExporter.toText(table, exportMeta).isNotBlank())
        assertTrue("$label: CSV بلا BOM", ReportExporter.toCsv(table, exportMeta).startsWith(ReportExporter.UTF8_BOM))
        assertTrue(
            "$label: بايتات الطباعة فارغة",
            ReportRenderer.buildThermalBytes(table, exportMeta, PrinterSettings()).size > 10,
        )
    }

    @Test
    fun everyNonLegacyRow_isBuilt_andExportable() =
        runBlocking {
            seed(orderCount = 40)
            val defs = ReportCatalog.all.filter { it.legacyView == null }
            assertEquals(60 - LegacyReportView.values().size, defs.size)
            for (def in defs) {
                assertTrue("${def.id}: لا مُنشئ له", ReportBuilders.isBuilt(def))
                val table = ReportBuilders.build(requestFor(def), ReportRepository(dao, dao))
                assertExportable(def, table)
            }
        }

    @Test
    fun legacyRows_eachViewIsUsedByExactlyOneRow() {
        val legacy = ReportCatalog.all.filter { it.legacyView != null }
        assertEquals(LegacyReportView.values().size, legacy.size)
        assertEquals(LegacyReportView.values().toSet(), legacy.map { it.legacyView }.toSet())
        legacy.forEach { assertFalse("${it.id}: الصف القديم لا يمر من المُنشئات", ReportBuilders.isBuilt(it)) }
    }

    @Test
    fun noRowOpensAPendingScreen_everyDefIsLegacyOrBuilt() {
        ReportCatalog.all.forEach { def ->
            assertTrue(def.id, def.titleAr.isNotBlank())
            assertTrue("${def.id}: لا مُنشئ ولا عرض قديم", def.legacyView != null || ReportBuilders.isBuilt(def))
        }
    }
}
