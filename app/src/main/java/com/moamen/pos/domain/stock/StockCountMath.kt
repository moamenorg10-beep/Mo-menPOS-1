package com.moamen.pos.domain.stock

/** سطر من دفتر حركات صنف: وقت الحركة ورقمها والرصيد بعدها بالميلي-وحدة (كما في `stock_movements`). */
data class LedgerEntry(
    val id: Long,
    val atMillis: Long,
    val balanceAfter: Long,
)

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
 * حسابات مستند الجرد (المرحلة 5أ). المتوقع يُحسب من دفتر الحركات **حتى تاريخ الجرد فقط**: آخر رصيد
 * مسجَّل عند أو قبل [asOfMillis] (وعند تساوي الوقت تُؤخذ الحركة الأعلى رقماً)، فلا تؤثر فيه مبيعات لاحقة.
 * لا حركات قبل التاريخ = صفر. التسوية عند الاعتماد هي الفرق (الفعلي − المتوقع) فتُطبَّق على الرصيد الحالي.
 */
object StockCountMath {
    fun expectedAt(
        ledger: List<LedgerEntry>,
        asOfMillis: Long,
    ): Long =
        ledger
            .filter { it.atMillis <= asOfMillis }
            .maxWithOrNull(compareBy<LedgerEntry> { it.atMillis }.thenBy { it.id })
            ?.balanceAfter ?: 0L

    /** تسويات الأصناف ذات الفرق فقط، بترتيب رقم الصنف لنتيجة ثابتة. */
    fun adjustments(lines: List<CountLine>): List<StockAdjustment> =
        lines
            .filter { it.difference != 0L }
            .sortedBy { it.itemId }
            .map { StockAdjustment(it.itemId, it.difference) }
}
