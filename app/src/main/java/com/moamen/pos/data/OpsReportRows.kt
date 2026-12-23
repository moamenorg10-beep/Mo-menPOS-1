package com.moamen.pos.data

/** صفوف تقارير التشغيل وتفاصيل تقرير Z (خطة سد الفجوات، المرحلة 6). المبالغ بالقرش. */
data class CashierSalesRow(
    val userId: Long?,
    val name: String?,
    val count: Int,
    val total: Long,
    val credit: Long,
    val discount: Long,
)

data class NamedAmountRow(
    val name: String?,
    val count: Int,
    val amount: Long,
)

data class LegacyPaymentTotals(
    val cash: Long,
    val card: Long,
    val qr: Long,
    val credit: Long,
)

data class PaymentTypeSales(
    val lines: List<NamedAmountRow>,
    val legacy: LegacyPaymentTotals,
)

data class ItemSalesRow(
    val name: String?,
    val quantity: Long,
    val discount: Long,
    val amount: Long,
)

data class PromotionSalesRow(
    val name: String?,
    val invoices: Int,
    val quantity: Long,
    val discount: Long,
    val amount: Long,
)

data class OverrideRow(
    val createdAt: Long,
    val action: String,
    val userName: String?,
    val details: String,
)

data class ShiftHandoverRow(
    val shiftNumber: String,
    val cashierName: String,
    val startTime: Long,
    val endTime: Long?,
    val openingCash: Long,
    val expectedCash: Long,
    val actualCash: Long?,
    val difference: Long,
)

data class ZTaxRow(
    val name: String,
    val kind: String,
    val value: Long,
    val net: Long,
    val tax: Long,
)

/** تفاصيل تقرير Z المشتقة من فواتير الوردية (بلا أعمدة مخزّنة في `shifts`). */
data class ZReportDetails(
    val taxByRate: List<ZTaxRow>,
    /** ضريبة فواتير بلا لقطة ضريبة على بنودها. */
    val otherTax: Long,
    val discounts: Long,
    val firstOrderNumber: String?,
    val lastOrderNumber: String?,
    val cashIn: Long,
    val cashOut: Long,
    val refundsByMethod: List<NamedAmountRow>,
)
