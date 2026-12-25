package com.moamen.pos.util

private val NUMBER_LIKE_CELL = Regex("""^[+-]?\p{Nd}+([.,]\p{Nd}+)?%?$""")

/** حماية من حقن الصيغ في Excel: خلية نصية تبدأ كصيغة تُسبق بفاصلة عليا. */
internal fun neutralizeCsvFormula(s: String): String {
    val first = s.firstOrNull() ?: return s
    val risky =
        first == '=' || first == '@' || first == '\t' ||
            ((first == '+' || first == '-') && s.length > 1 && !NUMBER_LIKE_CELL.matches(s))
    return if (risky) "'$s" else s
}
