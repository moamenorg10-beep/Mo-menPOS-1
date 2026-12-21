package com.moamen.pos.domain.pricing.engine

enum class RoundingDirection { NEAREST, UP, DOWN }

/** نتيجة التقريب: [due] المستحق قبله و[rounded] بعده، و[adjustment] الفرق (موجب = العميل يدفع أكثر). */
data class CashRounded(
    val due: Long,
    val rounded: Long,
) {
    val adjustment: Long get() = rounded - due
}

/**
 * تقريب المبلغ المستحق نقداً (المرحلة 4ج): يُطبَّق على المستحق بعد الضريبة والخصم، والفرق يُطبع سطراً مستقلاً
 * ([ReceiptRowKind.ROUNDING]) ويُحفظ منفصلاً عن الخصم والضريبة. المرتجع لا يُعيد التقريب (يستخدم تعديل الفاتورة الأصلية).
 * خطوات الإعداد بالقرش: 0 معطّل، 5 (0.05)، 25 (0.25)، 50 (0.5)، 100 (1). التعادل في [RoundingDirection.NEAREST] يذهب لأعلى.
 */
object CashRounding {
    fun round(
        due: Long,
        step: Long,
        direction: RoundingDirection = RoundingDirection.NEAREST,
    ): CashRounded {
        if (step <= 1L || due <= 0L) return CashRounded(due, due)
        val rounded =
            when (direction) {
                RoundingDirection.NEAREST -> (2L * due + step) / (2L * step) * step
                RoundingDirection.UP -> (due + step - 1L) / step * step
                RoundingDirection.DOWN -> due / step * step
            }
        return CashRounded(due, rounded)
    }
}
