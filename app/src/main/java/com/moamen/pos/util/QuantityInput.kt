package com.moamen.pos.util

import kotlin.math.roundToLong

/** أكبر كمية تتقبل من الكتابة المباشرة، علشان ضغطة غلط (أو مسح باركود في الحقل) ما تتحسبش كمية. */
private const val MAX_TYPED_QUANTITY = 100_000.0
private const val MILLI = 1000.0

/**
 * كمية مكتوبة بإيد المستخدم (أرقام عربية أو لاتينية، وفاصلة عشرية) إلى ميلي وحدة.
 * null لو مش رقم، أو صفر أو أقل (الحذف له زر)، أو أكبر من الحد.
 */
fun parseQuantityInput(text: String): Long? =
    Money
        .parseDouble(text.replace('٫', '.'))
        ?.takeIf { it.isFinite() && it > 0.0 && it <= MAX_TYPED_QUANTITY }
        ?.let { (it * MILLI).roundToLong() }
        ?.takeIf { it > 0L }
