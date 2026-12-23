package com.moamen.pos.ui.screens.reports

import com.moamen.pos.data.CategoryNames
import com.moamen.pos.data.StockCategories
import com.moamen.pos.data.model.Customer
import com.moamen.pos.data.model.Expense
import com.moamen.pos.data.model.StockItem
import com.moamen.pos.data.model.Supplier

/** خيارات منتقي معاملات التقرير (عميل / مورد / منتج / تصنيف / حساب) — خرجت من ReportsScreen لتقليص حجمه. */
internal fun reportParamOptions(
    param: ReportParam,
    customers: List<Customer>,
    suppliers: List<Supplier>,
    ingredients: List<StockItem>,
    allExpenses: List<Expense>,
): List<ReportParamValue> =
    when (param) {
        ReportParam.CUSTOMER -> {
            customers
                .filter { it.deletedAt == null }
                .map { ReportParamValue(it.id.toString(), it.name) }
        }

        ReportParam.SUPPLIER -> {
            suppliers
                .filter { it.deletedAt == null }
                .map { ReportParamValue(it.id.toString(), it.name) }
        }

        ReportParam.PRODUCT -> {
            ingredients
                .filter { it.deletedAt == null }
                .map { ReportParamValue(it.id.toString(), it.name) }
        }

        // تصنيفات المخزون (المرحلة 5-أ): الموجودة فعلًا بلا تكرار لحالة الأحرف، و«بدون تصنيف» (مفتاحه فارغ) إن وُجدت مواد بلا تصنيف
        ReportParam.CATEGORY -> {
            val live = ingredients.filter { it.deletedAt == null }
            val named =
                live
                    .map { it.category }
                    .filter { it.isNotBlank() }
                    .distinctBy { CategoryNames.key(it) }
                    .sorted()
                    .map { ReportParamValue(it, it) }
            val hasNone = live.any { it.category.isBlank() }
            named + (if (hasNone) listOf(ReportParamValue("", StockCategories.NONE_LABEL)) else emptyList())
        }

        // الكاشير فلتر على القسم كله (CashierFilter) وليس معاملاً يختاره تقرير بعينه
        ReportParam.USER -> {
            emptyList()
        }

        // حسابات المصروفات (المرحلة 6): تصنيفات المصروفات غير المحذوفة، منظَّفة وبلا تكرار لحالة الأحرف (كما يجمّعها التقرير)
        ReportParam.ACCOUNT -> {
            allExpenses
                .filter { it.deletedAt == null }
                .map { CategoryNames.clean(it.category) }
                .filter { it.isNotEmpty() }
                .distinctBy { CategoryNames.key(it) }
                .sorted()
                .map { ReportParamValue(it, it) }
        }
    }

/** صفوف في قسم المبيعات لا يطبّق استعلامها فلتر الكاشير، فلا يُكتب اسمه في ترويستها. */
private val UNFILTERED_SALES_REPORTS = setOf("sales_profit", "shift_handover")

/** التقارير التي تقبل فلتر الكاشير. */
internal fun supportsCashierFilter(def: ReportDef?): Boolean {
    if (def == null || def.section != ReportSection.SALES) return false
    return def.id !in UNFILTERED_SALES_REPORTS
}

internal fun cashierParam(
    def: ReportDef?,
    cashier: ReportParamValue?,
): Map<ReportParam, ReportParamValue> {
    if (cashier == null || !supportsCashierFilter(def)) return emptyMap()
    return mapOf(ReportParam.USER to cashier)
}
