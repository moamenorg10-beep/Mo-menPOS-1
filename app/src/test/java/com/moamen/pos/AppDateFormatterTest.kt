package com.moamen.pos

import com.moamen.pos.util.AppDateFormatter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Date
import java.util.Locale
import java.util.concurrent.Callable
import java.util.concurrent.Executors

/** المرحلة 4.2: المنسّق الوحيد للتواريخ: منطقة ولغة صريحتان، وآمن مع الخيوط، وحدود اليوم والتوقيت الصيفي. */
class AppDateFormatterTest {
    private val cairo = ZoneId.of("Africa/Cairo")
    private val newYork = ZoneId.of("America/New_York")

    @Suppress("LongParameterList") // مساعد اختبار يبني تاريخاً من مكوناته
    private fun millis(
        zone: ZoneId,
        y: Int,
        mo: Int,
        d: Int,
        h: Int,
        mi: Int,
        s: Int = 0,
    ) = ZonedDateTime.of(y, mo, d, h, mi, s, 0, zone).toInstant().toEpochMilli()

    @Test
    fun format_usesTheExplicitZone_notTheDeviceZone() {
        val instant = millis(ZoneId.of("UTC"), 2026, 11, 12, 22, 30)
        assertEquals("2026/11/12 22:30", AppDateFormatter("yyyy/MM/dd HH:mm", Locale.US, ZoneId.of("UTC")).format(instant))
        assertEquals("2026/11/13 00:30", AppDateFormatter("yyyy/MM/dd HH:mm", Locale.US, cairo).format(instant))
    }

    @Test
    fun businessDayBoundary_midnightBelongsToTheNewDay() {
        val f = AppDateFormatter("yyyy/MM/dd", Locale.US, cairo)
        assertEquals("2026/11/12", f.format(millis(cairo, 2026, 11, 12, 23, 59, 59)))
        assertEquals("2026/11/13", f.format(millis(cairo, 2026, 11, 13, 0, 0, 0)))
    }

    @Test
    fun dstChangeDay_stillFormatsEachInstantInLocalTime() {
        // نيويورك 2026-03-08: 02:00 يقفز إلى 03:00 (يوم من 23 ساعة)
        val f = AppDateFormatter("yyyy/MM/dd HH:mm", Locale.US, newYork)
        assertEquals("2026/03/08 01:59", f.format(millis(newYork, 2026, 3, 8, 1, 59)))
        assertEquals("2026/03/08 03:00", f.format(millis(newYork, 2026, 3, 8, 3, 0)))
        // parseStartOfDayMillis يقرأ تاريخاً بلا وقت، فيحتاج منسّقاً بنمط التاريخ فقط
        val dayOnly = AppDateFormatter("yyyy/MM/dd", Locale.US, newYork)
        val dayStart = requireNotNull(dayOnly.parseStartOfDayMillis("2026/03/08"))
        val nextStart = requireNotNull(dayOnly.parseStartOfDayMillis("2026/03/09"))
        assertEquals(23L * 3_600_000L, nextStart - dayStart)
    }

    @Test
    fun formatAcceptsDateAndMillis_withSameResult() {
        val f = AppDateFormatter("yyyy-MM-dd HH:mm", Locale.US, cairo)
        val t = millis(cairo, 2026, 1, 5, 9, 7)
        assertEquals(f.format(t), f.format(Date(t)))
    }

    @Test
    fun amPmPatternWithUsLocale_isLatinAndStable() {
        val f = AppDateFormatter("yyyy/MM/dd hh:mm a", Locale.US, cairo)
        assertEquals("2026/11/12 03:05 PM", f.format(millis(cairo, 2026, 11, 12, 15, 5)))
    }

    @Test
    fun parse_roundTripsAndRejectsGarbage() {
        val f = AppDateFormatter("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US, AppDateFormatter.UTC)
        assertEquals(1_700_000_000_123L, f.parseToEpochMillis(f.format(1_700_000_000_123L)))
        assertNull(f.parseToEpochMillis("ليس تاريخاً"))
        assertNull(AppDateFormatter("yyyy/MM/dd", Locale.US, cairo).parseToEpochMillis("2026/11/12"))
    }

    @Test
    fun httpDateHeader_parses() {
        val f = AppDateFormatter("EEE, dd MMM yyyy HH:mm:ss z", Locale.US)
        assertEquals(1_700_000_000_000L, f.parseToEpochMillis("Tue, 14 Nov 2023 22:13:20 GMT"))
    }

    @Test
    fun sharedInstance_isThreadSafe() {
        val f = AppDateFormatter("yyyy/MM/dd HH:mm:ss", Locale.US, ZoneId.of("UTC"))
        val pool = Executors.newFixedThreadPool(8)
        try {
            val tasks =
                (0 until 400).map { i ->
                    Callable {
                        val t = 1_700_000_000_000L + i * 1_000L
                        f.format(t) to f.format(Date(t))
                    }
                }
            val results = pool.invokeAll(tasks).map { it.get() }
            results.forEachIndexed { i, (a, b) ->
                val expected = AppDateFormatter("yyyy/MM/dd HH:mm:ss", Locale.US, ZoneId.of("UTC")).format(1_700_000_000_000L + i * 1_000L)
                assertEquals(expected, a)
                assertEquals(expected, b)
            }
        } finally {
            pool.shutdownNow()
        }
    }
}
