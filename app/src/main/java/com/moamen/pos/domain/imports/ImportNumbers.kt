package com.moamen.pos.domain.imports

import java.math.BigDecimal
import java.math.RoundingMode

/**
 * قراءة أرقام ملف الاستيراد بلا Double: أرقام عربية وفارسية، وفاصلة عشرية عربية أو لاتينية.
 * القيمة الملتبسة (فاصلة تليها ثلاث خانات بلا نقطة مثل 1,250) أو السالبة أو الأكبر من الحد تُرفض
 * بدل أن تتحول بصمت إلى رقم آخر.
 */
object ImportNumbers {
    private const val BASIS_POINTS_PER_PERCENT = 100L

    /** اسم نسبة ضريبة من أجزاء عشرة آلاف: 1400 → 14%، 850 → 8.5%. */
    fun percentName(basisPoints: Long): String {
        val whole = basisPoints / BASIS_POINTS_PER_PERCENT
        val fraction = basisPoints % BASIS_POINTS_PER_PERCENT
        if (fraction == 0L) return "$whole%"
        return "$whole.${fraction.toString().padStart(2, '0').trimEnd('0')}%"
    }

    private val MAX = BigDecimal("1000000000")
    private val PLAIN = Regex("""\d+(\.\d*)?|\.\d+""")
    private val AMBIGUOUS = Regex("""[1-9]\d{0,2},\d{3}""")
    private val GROUPED = Regex("""\d{1,3}(,\d{3})+\.\d*""")

    fun parse(raw: String): BigDecimal? {
        val text =
            buildString {
                for (c in raw.trim().removeSuffix("%").trim()) {
                    when (c) {
                        in '٠'..'٩' -> append('0' + (c - '٠'))
                        in '۰'..'۹' -> append('0' + (c - '۰'))
                        '٫' -> append('.')
                        '٬' -> Unit
                        else -> append(c)
                    }
                }
            }
        val normalized =
            when {
                AMBIGUOUS.matches(text) -> return null
                GROUPED.matches(text) -> text.replace(",", "")
                else -> text.replace(',', '.')
            }
        val value = if (PLAIN.matches(normalized)) normalized.toBigDecimalOrNull() else null
        return value?.takeIf { it <= MAX }
    }

    /** القيمة مضروبة في 10^[decimals] ومقرّبة (قرش = 2، ميلي-وحدة = 3، ميلي-قرش = 5). */
    fun scaled(
        raw: String,
        decimals: Int,
    ): Long? = parse(raw)?.movePointRight(decimals)?.setScale(0, RoundingMode.HALF_UP)?.toLong()
}
