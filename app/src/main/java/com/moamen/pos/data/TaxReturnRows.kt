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
    /** مبيعات الفواتير ذات لقطة الضريبة مجمّعة بحسب النسبة (فارغة لمتجر كل فواتيره قديمة). */
    val byRate: List<TaxRateSalesRow> = emptyList(),
    /** الفواتير القديمة بلا لقطة: ضريبتها وأساسها يبقيان كما سُجّلا وقت البيع. */
    val legacySales: LegacyTaxSales = LegacyTaxSales(),
    /** رسوم توصيل الفواتير ذات اللقطة (خارج الضريبة وتدخل في أساس الإقرار كما في ملخص الأرباح). */
    val snapshotDelivery: Long = 0L,
)

/** صافي وضريبة نسبة واحدة (اسمها ونوعها وقيمتها كما سُجّلت على البنود). */
data class TaxRateSalesRow(
    val name: String,
    val kind: String,
    val value: Long,
    val lines: Int,
    val net: Long,
    val tax: Long,
)

/** فواتير بلا لقطة ضريبة (قبل نظام النسب): عددها وأساسها (الإجمالي − الضريبة) وضريبتها. */
data class LegacyTaxSales(
    val count: Int = 0,
    val base: Long = 0L,
    val tax: Long = 0L,
)
