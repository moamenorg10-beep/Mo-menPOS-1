package com.moamen.pos.ui.screens.reports

import com.moamen.pos.data.dao.ReconciliationDao
import com.moamen.pos.data.dao.ReportDao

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
            TaxReturnReports.isBuilt(def)

    suspend fun build(
        request: ReportRequest,
        reportDao: ReportDao,
        reconciliationDao: ReconciliationDao,
        formats: ReportFormats = ReportFormats(),
    ): ReportTable {
        val def = request.def
        return when {
            SalesStoreReports.isBuilt(def) -> SalesStoreReports.build(request, reportDao, formats)
            CustomerReports.isBuilt(def) -> CustomerReports.build(request, reportDao, reconciliationDao, formats)
            SupplierReports.isBuilt(def) -> SupplierReports.build(request, reportDao, formats)
            InventoryReports.isBuilt(def) -> InventoryReports.build(request, reportDao, formats)
            CashExpenseReports.isBuilt(def) -> CashExpenseReports.build(request, reportDao, formats)
            TaxReturnReports.isBuilt(def) -> TaxReturnReports.build(request, reportDao)
            else -> ReportTables.pending(def)
        }
    }
}
