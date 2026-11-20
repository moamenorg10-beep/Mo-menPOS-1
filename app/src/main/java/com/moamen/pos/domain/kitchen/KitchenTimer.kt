package com.moamen.pos.domain.kitchen

import java.util.Locale
import kotlin.math.abs

/**
 * توقيت الطلب على شاشة التحضير (خطة الطاولات، المرحلة 6). دوال نقيّة.
 *
 * - **الوقت المتوقع** = تعديل الشيف للطلب، وإلا **أطول** وقت بين الأصناف الباقية (مش مجموعها، لأن المطبخ بيحضّر مع بعض).
 *   الأصناف من غير وقت بتطلع برّه الحساب، ولو مفيش ولا صنف له وقت ومفيش تعديل يبقى مفيش وقت متوقع.
 * - **العدّاد** بيبدأ من أقدم إرسال لصنف لسه مش جاهز، وبيتلوّن أصفر عند 75% من الوقت وأحمر بعد ما يعدّي.
 * - **ترتيب البدء**: الأطول الأول، وبيتحسب لكل صنف يستنّى قد إيه علشان يخلص مع الأطول.
 */
object KitchenTimer {
    /** نسبة الوقت اللي عندها العدّاد يبقى أصفر. */
    const val WARNING_FRACTION = 0.75

    private const val MILLIS_PER_SECOND = 1000L
    private const val SECONDS_PER_MINUTE = 60L

    /** لحظة بداية العدّاد: أقدم إرسال لصنف مفتوح. */
    fun startedAt(ticket: KitchenTicket): Long? = KitchenDisplayRules.openLines(ticket).mapNotNull { it.sentAt }.minOrNull()

    /** الوقت المتوقع للطلب بالثواني، أو null لو مفيش. */
    fun expectedSeconds(ticket: KitchenTicket): Int? =
        ticket.overrideSeconds ?: KitchenDisplayRules.openLines(ticket).mapNotNull { it.prepSeconds }.maxOrNull()

    /** الوقت اللي عدّى من بداية العدّاد بالثواني (مش سالب). */
    fun elapsedSeconds(
        ticket: KitchenTicket,
        now: Long,
    ): Long? = startedAt(ticket)?.let { ((now - it) / MILLIS_PER_SECOND).coerceAtLeast(0L) }

    /** المتبقي بالثواني، وبيبقى سالب لو الطلب اتأخر. */
    fun remainingSeconds(
        ticket: KitchenTicket,
        now: Long,
    ): Long? {
        val expected = expectedSeconds(ticket)
        val elapsed = elapsedSeconds(ticket, now)
        return if (expected == null || elapsed == null) null else expected - elapsed
    }

    /** لون العدّاد. من غير وقت متوقع أو من غير بداية بيرجع [KitchenTimerLevel.NONE]. */
    fun level(
        ticket: KitchenTicket,
        now: Long,
    ): KitchenTimerLevel {
        val expected = expectedSeconds(ticket)
        val elapsed = elapsedSeconds(ticket, now)
        return when {
            expected == null || elapsed == null -> KitchenTimerLevel.NONE
            elapsed > expected -> KitchenTimerLevel.LATE
            elapsed >= expected * WARNING_FRACTION -> KitchenTimerLevel.WARNING
            else -> KitchenTimerLevel.ON_TIME
        }
    }

    /** الأصناف المفتوحة بترتيب البدء: الأطول وقتاً الأول، اللي من غير وقت في الآخر، وعند التساوي بترتيب الدفعة. */
    fun startOrder(ticket: KitchenTicket): List<KitchenLine> =
        KitchenDisplayRules
            .openLines(ticket)
            .sortedWith(compareByDescending<KitchenLine> { it.prepSeconds ?: -1 }.thenBy { it.batch })

    /**
     * كام ثانية يستنّى [line] قبل ما يبدأ علشان يخلص مع أطول صنف في الطلب (صفر = ابدأ دلوقتي).
     * null لو الصنف من غير وقت أو مفيش أصناف بوقت.
     */
    fun startDelaySeconds(
        ticket: KitchenTicket,
        line: KitchenLine,
    ): Int? {
        val prep = line.prepSeconds
        val longest = KitchenDisplayRules.openLines(ticket).mapNotNull { it.prepSeconds }.maxOrNull()
        return if (prep == null || longest == null) null else (longest - prep).coerceAtLeast(0)
    }

    /** "07:30" أو "-02:10" (سالب = متأخر). */
    fun formatClock(seconds: Long): String {
        val total = abs(seconds)
        val text = String.format(Locale.US, "%02d:%02d", total / SECONDS_PER_MINUTE, total % SECONDS_PER_MINUTE)
        return if (seconds < 0L) "-$text" else text
    }
}
