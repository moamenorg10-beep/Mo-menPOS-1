package com.moamen.pos.ui.screens.reports

import com.moamen.pos.R

/** صفوف تقارير التشغيل (خطة سد الفجوات، المرحلة 6)، تظهر في آخر قسم المبيعات. */
internal val OPS_REPORT_DEFS: List<ReportDef> =
    listOf(
        opsReport("sales_by_cashier", R.string.report_title_sales_by_cashier),
        opsReport("sales_by_payment_type", R.string.report_title_sales_by_payment_type),
        opsReport("sales_by_product", R.string.report_title_sales_by_product),
        opsReport("sales_by_category", R.string.report_title_sales_by_category),
        opsReport("sales_promotions", R.string.report_title_sales_promotions),
        opsReport("sales_overrides", R.string.report_title_sales_overrides),
        opsReport("shift_handover", R.string.report_title_shift_handover),
    )

private fun opsReport(
    id: String,
    titleRes: Int,
): ReportDef = ReportDef(id, ReportSection.SALES, id, phase = 6, titleRes = titleRes)
