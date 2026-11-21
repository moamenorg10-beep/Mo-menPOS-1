package com.moamen.pos.domain.kitchen

import kotlin.math.roundToInt

/**
 * تحويل وقت التحضير بين الدقايق اللي بتتكتب في الشاشة والثواني اللي بتتخزن (خطة الطاولات، المرحلة 6).
 * دوال نقيّة. الحقل فاضي أو صفر = من غير وقت (المنتج بيطلع برّه حساب الوقت).
 */
object PrepTimeInput {
    /** أقصى وقت تحضير مقبول بالدقايق (24 ساعة). */
    const val MAX_MINUTES = 1_440

    private const val SECONDS_PER_MINUTE = 60
    private const val DECIMAL_BASE = 10
    private const val ARABIC_INDIC_ZERO = '\u0660'
    private const val EXTENDED_INDIC_ZERO = '\u06F0'
    private const val ARABIC_DECIMAL_SEPARATOR = '\u066B'

    /** نتيجة قراءة حقل الوقت. */
    sealed interface Parsed {
        /** فاضي أو صفر: من غير وقت. */
        data object Empty : Parsed

        /** وقت صالح بالثواني. */
        data class Value(
            val seconds: Int,
        ) : Parsed

        /** مش رقم، أو سالب، أو أكبر من [MAX_MINUTES]. */
        data object Invalid : Parsed
    }

    /** يقرا [text] (دقايق، بأرقام لاتينية أو عربية، وفاصلة عشرية اختيارية) ويرجّع الثواني. */
    fun parse(text: String): Parsed {
        val clean = normalize(text)
        val minutes = clean.toDoubleOrNull()
        return when {
            clean.isEmpty() -> Parsed.Empty
            minutes == null || minutes !in 0.0..MAX_MINUTES.toDouble() -> Parsed.Invalid
            minutes == 0.0 -> Parsed.Empty
            else -> Parsed.Value((minutes * SECONDS_PER_MINUTE).roundToInt().coerceAtLeast(1))
        }
    }

    /** الثواني من نص الدقايق، أو null لو فاضي أو غلط (لمسارات الاستيراد اللي بتتخطى القيمة الغلط). */
    fun secondsOrNull(text: String): Int? = (parse(text) as? Parsed.Value)?.seconds

    /** نص الدقايق لحقل الإدخال: "" من غير وقت، "8" لدقايق صحيحة، "7.5" لو فيه كسر. */
    fun toMinutesText(seconds: Int?): String =
        when {
            seconds == null || seconds <= 0 -> ""
            seconds % SECONDS_PER_MINUTE == 0 -> (seconds / SECONDS_PER_MINUTE).toString()
            else -> fractionalMinutesText(seconds)
        }

    /** دقايق بكسر عشري واحد، بتقريب لأقرب عُشر (بديل "%.1f" من غير String.format الخام). */
    private fun fractionalMinutesText(seconds: Int): String {
        val tenths = (seconds * DECIMAL_BASE + SECONDS_PER_MINUTE / 2) / SECONDS_PER_MINUTE
        return "${tenths / DECIMAL_BASE}.${tenths % DECIMAL_BASE}"
    }

    private fun normalize(text: String): String =
        text
            .trim()
            .map { ch ->
                when (ch) {
                    in ARABIC_INDIC_ZERO..'\u0669' -> '0' + (ch - ARABIC_INDIC_ZERO)
                    in EXTENDED_INDIC_ZERO..'\u06F9' -> '0' + (ch - EXTENDED_INDIC_ZERO)
                    ARABIC_DECIMAL_SEPARATOR, ',' -> '.'
                    else -> ch
                }
            }.joinToString("")
}
