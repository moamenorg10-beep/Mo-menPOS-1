package com.moamen.pos.data
import com.moamen.pos.data.dao.ReportDao

/*
 * خطة صفحة الاستعلامات — المرحلة 7 (الإقرار الضريبي): ما يقرؤه [ReportDao.loadTaxReturn].
 * قراءة فقط ولا تغيير في المخطط. المبالغ بالقرش.
 */

/**
 * كل ما يحتاجه تقريرا الإقرار الضريبي في لقطة قراءة واحدة متسقة:
 * - [sales]: مجاميع الفواتير غير الملغاة (بينها `tax` = ضريبة المبيعات، وهي نفس `summary.tax`).
 * - [taxedSales]: عدد وإجمالي الفواتير غير الملغاة التي عليها ضريبة (`taxAmount > 0`)، والباقي مبيعات بلا ضريبة.
 * - [returns]: مرتجعات المبيعات بتاريخ تنفيذها (نفس مدخلات `refundedRevenueWithoutTax` في ملخص الأرباح).
 */
data class TaxReturnRaw(
    val sales: SalesTotals,
    val taxedSales: CountTotal,
    val returns: List<SalesReturnRow>,
)
