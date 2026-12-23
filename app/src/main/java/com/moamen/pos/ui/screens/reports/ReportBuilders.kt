package com.moamen.pos.ui.screens.reports

import com.moamen.pos.data.repository.ReportRepository

/**
 * توجيه موحّد من صف الاستعلام إلى مُنشئ جدوله (المراحل 2 إلى 7). كانت سلسلة if داخل الشاشة؛ نُقلت هنا كي
 * تستعملها الشاشة واختبار التدقيق النهائي نفسه (المرحلة 8) فلا ينحرف أحدهما عن الآخر.
 * الصفوف ذات العرض القديم المنقول ([ReportDef.legacyView]) لا تمر من هنا.
 */
object ReportBuilders {
    fun isBuilt(def: ReportDef): Boolean =
        SalesStoreReports.isBuilt(def) ||
            CustomerReports.isBuilt(def) ||
            SupplierReports.isBuilt(def) ||
            InventoryReports.isBuilt(def) ||
            CashExpenseReports.isBuilt(def) ||
            TaxReturnReports.isBuilt(def) ||
            SalesOpsReports.isBuilt(def)

    suspend fun build(
        request: ReportRequest,
        reportRepository: ReportRepository,
        formats: ReportFormats = ReportFormats(),
    ): ReportTable {
        val def = request.def
        return when {
            SalesStoreReports.isBuilt(def) -> SalesStoreReports.build(request, reportRepository, formats)
            CustomerReports.isBuilt(def) -> CustomerReports.build(request, reportRepository, formats)
            SupplierReports.isBuilt(def) -> SupplierReports.build(request, reportRepository, formats)
            InventoryReports.isBuilt(def) -> InventoryReports.build(request, reportRepository, formats)
            CashExpenseReports.isBuilt(def) -> CashExpenseReports.build(request, reportRepository, formats)
            TaxReturnReports.isBuilt(def) -> TaxReturnReports.build(request, reportRepository, formats.taxLabels)
            SalesOpsReports.isBuilt(def) -> SalesOpsReports.build(request, reportRepository, formats)
            else -> ReportTables.pending(def)
        }
    }
}
