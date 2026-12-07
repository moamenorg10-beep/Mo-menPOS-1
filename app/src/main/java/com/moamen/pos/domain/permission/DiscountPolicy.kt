package com.moamen.pos.domain.permission

/**
 * سياسة الخصم اليدوي الخالصة: أي صلاحيات عمليات يحتاجها خصم مقترح. الأرقام بالقرش والنسب بالأجزاء من عشرة آلاف
 * (100% = 10000) فلا كسور عائمة في المقارنة بالحد.
 */
object DiscountPolicy {
    const val BASIS_POINTS = 10_000L

    /** النسبة المئوية الكاملة (100%). */
    const val MAX_PERCENT = 100

    /** النسبة المئوية الصحيحة للحد (مثل 20 = 20%) إلى أجزاء من عشرة آلاف. الحد صفر أو سالب = بلا حد. */
    fun limitBasisPoints(limitPercent: Int): Long = if (limitPercent <= 0) Long.MAX_VALUE else limitPercent * (BASIS_POINTS / MAX_PERCENT)

    /**
     * نسبة الخصم من الأساس بالأجزاء من عشرة آلاف، مقرَّبة للأعلى حتى لا يفلت خصم زائد بفارق كسر.
     * أساس غير موجب ← 0 (لا خصم على لا شيء). الخصم لا يتجاوز الأساس.
     */
    fun discountBasisPoints(
        discountAmount: Long,
        baseAmount: Long,
    ): Long {
        if (baseAmount <= 0L || discountAmount <= 0L) return 0L
        val capped = discountAmount.coerceAtMost(baseAmount)
        return (capped * BASIS_POINTS + baseAmount - 1L) / baseAmount
    }

    /** هل يتجاوز الخصم الحد؟ بلا حد (صفر) لا يتجاوز أبداً. */
    fun exceedsLimit(
        discountAmount: Long,
        baseAmount: Long,
        limitPercent: Int,
    ): Boolean = limitPercent > 0 && discountBasisPoints(discountAmount, baseAmount) > limitBasisPoints(limitPercent)

    /**
     * الصلاحيات الناقصة لتطبيق خصم: [DISCOUNT_APPLY] إن لم يملكها، و[DISCOUNT_LIMIT_OVERRIDE] إن تجاوز الحد ولم يملكها.
     * فارغة = يطبّقه بلا تجاوز. إزالة الخصم (قيمة صفر) لا تحتاج شيئاً.
     */
    fun required(
        isRemoval: Boolean,
        exceedsLimit: Boolean,
        holds: (ActionPermission) -> Boolean,
    ): Set<ActionPermission> {
        if (isRemoval) return emptySet()
        val needed = linkedSetOf<ActionPermission>()
        if (!holds(ActionPermission.DISCOUNT_APPLY)) needed += ActionPermission.DISCOUNT_APPLY
        if (exceedsLimit && !holds(ActionPermission.DISCOUNT_LIMIT_OVERRIDE)) needed += ActionPermission.DISCOUNT_LIMIT_OVERRIDE
        return needed
    }
}
