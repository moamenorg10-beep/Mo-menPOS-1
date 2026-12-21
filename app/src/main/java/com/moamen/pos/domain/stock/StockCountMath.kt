package com.moamen.pos.domain.stock

/** سطر مستند جرد: المتوقع عند تاريخ الجرد والفعلي المعدود، كلاهما بالميلي-وحدة. */
data class CountLine(
    val itemId: Long,
    val expected: Long,
    val actual: Long,
) {
    val difference: Long get() = actual - expected
}

/** تسوية يولّدها اعتماد الجرد: [delta] موجب = زيادة رصيد، وسالب = نقص. */
data class StockAdjustment(
    val itemId: Long,
    val delta: Long,
)

/**
 * حسابات مستند الجرد (المرحلة 5أ). المتوقع هو رصيد الصنف **كما كان عند تاريخ الجرد**: الرصيد الحالي ناقص
 * كل الحركات اللاحقة للتاريخ. يُحسب هكذا لا من `balanceAfter` لأن المزامنة تعيد حساب الرصيد من مجموع الحركات،
 * فيبقى `balanceAfter` القادم من جهاز آخر رصيد ذلك الجهاز لا هذا.
 * التسوية عند الاعتماد هي الفرق (الفعلي − المتوقع) فتُطبَّق على الرصيد الحالي ولا تمحو مبيعات ما بعد الجرد.
 */
object StockCountMath {
    fun expectedAt(
        currentQty: Long,
        netDeltaAfter: Long,
    ): Long = currentQty - netDeltaAfter

    /** تسويات الأصناف ذات الفرق فقط، بترتيب رقم الصنف لنتيجة ثابتة. */
    fun adjustments(lines: List<CountLine>): List<StockAdjustment> =
        lines
            .filter { it.difference != 0L }
            .sortedBy { it.itemId }
            .map { StockAdjustment(it.itemId, it.difference) }
}
