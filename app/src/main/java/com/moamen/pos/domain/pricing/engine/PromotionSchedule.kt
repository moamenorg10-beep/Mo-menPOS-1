package com.moamen.pos.domain.pricing.engine

import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId

/**
 * جدول تفعيل العرض: فترة تاريخ اختيارية، وقناع أيام الأسبوع، ونافذة يومية اختيارية.
 * الوقت يُمرَّر دائماً ([nowMillis] والمنطقة الزمنية) ولا تُقرأ الساعة هنا، فالنتيجة حتمية.
 *
 * - [startMillis] شاملة و[endMillis] حصرية: العرض الذي ينتهي عند اللحظة T لا يعمل عند T نفسها.
 * - [daysMask] بت لكل يوم (الإثنين = البت 0 ... الأحد = البت 6) و[ALL_DAYS] كل الأيام.
 * - النافذة اليومية بالدقائق من منتصف الليل: [dailyStartMinute] شاملة و[dailyEndMinute] حصرية، وتقبل العبور بين يومين
 *   (22:00 إلى 02:00). نافذة ناقصة أو فارغة أو خارج النطاق لا تُفعّل العرض أبداً (فشل مغلق، لا خصم بالخطأ).
 */
data class PromotionSchedule(
    val startMillis: Long? = null,
    val endMillis: Long? = null,
    val daysMask: Int = ALL_DAYS,
    val dailyStartMinute: Int? = null,
    val dailyEndMinute: Int? = null,
) {
    fun isActive(
        nowMillis: Long,
        zone: ZoneId,
    ): Boolean {
        val inRange = (startMillis == null || nowMillis >= startMillis) && (endMillis == null || nowMillis < endMillis)
        if (!inRange) return false
        val local = Instant.ofEpochMilli(nowMillis).atZone(zone)
        return daysMask and dayBit(local.dayOfWeek) != 0 && inDailyWindow(local.hour * MINUTES_PER_HOUR + local.minute)
    }

    private fun inDailyWindow(minuteOfDay: Int): Boolean {
        val from = dailyStartMinute
        val to = dailyEndMinute
        return when {
            from == null && to == null -> true
            from == null || to == null -> false
            !isValidWindow(from, to) -> false
            from < to -> minuteOfDay in from until to
            else -> minuteOfDay >= from || minuteOfDay < to
        }
    }

    private fun isValidWindow(
        from: Int,
        to: Int,
    ): Boolean = from != to && from in 0 until MINUTES_PER_DAY && to in 0..MINUTES_PER_DAY

    companion object {
        const val ALL_DAYS = 0b1111111
        private const val MINUTES_PER_HOUR = 60
        private const val MINUTES_PER_DAY = 24 * MINUTES_PER_HOUR

        /** عرض دائم بلا قيود زمنية. */
        val ALWAYS = PromotionSchedule()

        /** بت اليوم في [daysMask]: الإثنين 1 ... الأحد 64. */
        fun dayBit(day: DayOfWeek): Int = 1 shl (day.value - 1)

        fun maskOf(vararg days: DayOfWeek): Int = days.fold(0) { acc, day -> acc or dayBit(day) }
    }
}
