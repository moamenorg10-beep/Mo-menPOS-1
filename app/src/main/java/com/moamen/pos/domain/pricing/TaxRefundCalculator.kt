package com.moamen.pos.domain.pricing

/** حصة مرتجع بند: الصافي بدون ضريبة والضريبة المستردة بنسبة اللقطة المحفوظة وقت البيع. */
data class TaxRefundShare(
    val netAmount: Long,
    val taxAmount: Long,
) {
    val totalAmount: Long get() = netAmount + taxAmount
}

/**
 * استرداد البند بلقطته (صافي وضريبة محفوظان وقت البيع) لا بنسبة اليوم، فتبقى الضريبة المستردة مطابقة للمحصّلة
 * حتى لو تغيّرت النسبة بعد البيع. الحساب تراكمي: حصة المرتجع = حصة (المرتجع سابقاً + الآن) − حصة (المرتجع سابقاً)،
 * فلا يتراكم خطأ تقريب عبر مرتجعات جزئية متتالية، وإرجاع كامل الكمية يعيد البند كاملاً بالقرش.
 */
object TaxRefundCalculator {
    fun lineRefund(
        lineNet: Long,
        lineTax: Long,
        lineQuantityMilli: Long,
        alreadyReturnedMilli: Long,
        returningMilli: Long,
    ): TaxRefundShare {
        if (lineQuantityMilli <= 0L || returningMilli <= 0L) return TaxRefundShare(0L, 0L)
        val before = alreadyReturnedMilli.coerceIn(0L, lineQuantityMilli)
        val after = (before + returningMilli).coerceIn(0L, lineQuantityMilli)

        fun cumulative(
            amount: Long,
            quantity: Long,
        ): Long = TaxCalculator.mulDivRound(amount.coerceAtLeast(0L), quantity, lineQuantityMilli)
        return TaxRefundShare(
            netAmount = cumulative(lineNet, after) - cumulative(lineNet, before),
            taxAmount = cumulative(lineTax, after) - cumulative(lineTax, before),
        )
    }
}
