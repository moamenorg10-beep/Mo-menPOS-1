package com.moamen.pos

import com.moamen.pos.domain.pricing.engine.PricingMath
import com.moamen.pos.domain.pricing.engine.PromotionSchedule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime

/** حدود الجدول الزمني للعروض (نهاية بالمللي ثانية، المناطق الزمنية، النوافذ عبر منتصف الليل) وحساب التقريب والتوزيع. */
class PricingScheduleMathTest {
    private val cairo = ZoneId.of("Africa/Cairo")

    // الأربعاء 9 ديسمبر 2026 بتوقيت القاهرة
    private fun at(
        hour: Int,
        minute: Int = 0,
        day: Int = 9,
        zone: ZoneId = cairo,
    ): Long = ZonedDateTime.of(2026, 12, day, hour, minute, 0, 0, zone).toInstant().toEpochMilli()

    @Test
    fun alwaysScheduleIsActiveAtAnyTime() {
        assertTrue(PromotionSchedule.ALWAYS.isActive(at(3), cairo))
        assertTrue(PromotionSchedule.ALWAYS.isActive(at(23, 59), cairo))
    }

    @Test
    fun startIsInclusiveAndEndIsExclusiveToTheMillisecond() {
        val start = at(10)
        val end = at(12)
        val schedule = PromotionSchedule(startMillis = start, endMillis = end)
        assertFalse(schedule.isActive(start - 1L, cairo))
        assertTrue(schedule.isActive(start, cairo))
        assertTrue(schedule.isActive(end - 1L, cairo))
        assertFalse(schedule.isActive(end, cairo))
    }

    @Test
    fun weekdayMaskSelectsTheDays() {
        val wednesdayOnly = PromotionSchedule(daysMask = PromotionSchedule.maskOf(DayOfWeek.WEDNESDAY))
        assertTrue(wednesdayOnly.isActive(at(10), cairo))
        assertFalse(wednesdayOnly.isActive(at(10, day = 10), cairo))
        assertEquals(127, PromotionSchedule.ALL_DAYS)
        assertEquals(1, PromotionSchedule.dayBit(DayOfWeek.MONDAY))
        assertEquals(64, PromotionSchedule.dayBit(DayOfWeek.SUNDAY))
    }

    @Test
    fun dailyWindowStartsInclusiveAndEndsExclusive() {
        val window = PromotionSchedule(dailyStartMinute = 9 * 60, dailyEndMinute = 12 * 60)
        assertFalse(window.isActive(at(8, 59), cairo))
        assertTrue(window.isActive(at(9), cairo))
        assertTrue(window.isActive(at(11, 59), cairo))
        assertFalse(window.isActive(at(12), cairo))
    }

    @Test
    fun windowCanCrossMidnight() {
        val night = PromotionSchedule(dailyStartMinute = 22 * 60, dailyEndMinute = 2 * 60)
        assertTrue(night.isActive(at(23), cairo))
        assertTrue(night.isActive(at(1, 59), cairo))
        assertFalse(night.isActive(at(2), cairo))
        assertFalse(night.isActive(at(12), cairo))
    }

    @Test
    fun brokenWindowsNeverActivateThePromotion() {
        assertFalse(PromotionSchedule(dailyStartMinute = 9 * 60).isActive(at(10), cairo))
        assertFalse(PromotionSchedule(dailyEndMinute = 12 * 60).isActive(at(10), cairo))
        assertFalse(PromotionSchedule(dailyStartMinute = 600, dailyEndMinute = 600).isActive(at(10), cairo))
        assertFalse(PromotionSchedule(dailyStartMinute = 1500, dailyEndMinute = 1600).isActive(at(10), cairo))
        assertFalse(PromotionSchedule(dailyStartMinute = -1, dailyEndMinute = 100).isActive(at(0, 30), cairo))
    }

    @Test
    fun theTimeZoneDecidesTheLocalDayAndHour() {
        val instant = at(22, 30, zone = ZoneOffset.UTC)
        val afterMidnightCairo = PromotionSchedule(dailyStartMinute = 0, dailyEndMinute = 60)
        assertTrue(afterMidnightCairo.isActive(instant, cairo))
        assertFalse(afterMidnightCairo.isActive(instant, ZoneOffset.UTC))
        val thursday = PromotionSchedule(daysMask = PromotionSchedule.maskOf(DayOfWeek.THURSDAY))
        assertTrue(thursday.isActive(instant, cairo))
        assertFalse(thursday.isActive(instant, ZoneOffset.UTC))
    }

    @Test
    fun mulDivRoundsHalfUpOnceAndIgnoresNonPositiveFactors() {
        assertEquals(1L, PricingMath.mulDivHalfUp(1L, 500L, 1000L))
        assertEquals(0L, PricingMath.mulDivHalfUp(1L, 499L, 1000L))
        assertEquals(0L, PricingMath.mulDivHalfUp(0L, 500L, 1000L))
        assertEquals(0L, PricingMath.mulDivHalfUp(-5L, 500L, 1000L))
        assertEquals(125L, PricingMath.mulDivHalfUp(1000L, 1000L, 1250L, 10_000_000L))
    }

    @Test
    fun mulDivDoesNotOverflowOnLargeValues() {
        assertEquals(9_000_000_000L, PricingMath.mulDivHalfUp(3_000_000_000L, 3_000_000_000L, 1_000_000_000L))
        assertEquals(Long.MAX_VALUE, PricingMath.mulDivHalfUp(Long.MAX_VALUE, 3L, 3L))
    }

    @Test
    fun percentIsClampedBetweenZeroAndOneHundredPercent() {
        assertEquals(1000L, PricingMath.percentOf(10_000L, 1000L))
        assertEquals(10_000L, PricingMath.percentOf(10_000L, 50_000L))
        assertEquals(0L, PricingMath.percentOf(10_000L, -100L))
    }

    @Test
    fun allocateGivesTheLargestRemainderFirstAndSumsExactly() {
        assertEquals(listOf(34L, 33L, 33L), PricingMath.allocate(100L, listOf(1L, 1L, 1L)))
        assertEquals(listOf(33L, 33L, 34L), PricingMath.allocate(100L, listOf(333L, 333L, 334L)))
        assertEquals(listOf(0L, 0L), PricingMath.allocate(0L, listOf(5L, 5L)))
        assertEquals(listOf(0L, 0L), PricingMath.allocate(10L, listOf(0L, 0L)))
        assertEquals(listOf(0L, 7L), PricingMath.allocate(7L, listOf(0L, 100L)))
    }

    @Test
    fun allocateTotalsMatchForManyShapes() {
        val weights = listOf(1L, 2L, 3L, 5L, 8L, 13L)
        for (total in 0L..weights.sum()) {
            val shares = PricingMath.allocate(total, weights)
            assertEquals(total, shares.sum())
            assertTrue(shares.indices.all { shares[it] <= weights[it] })
        }
    }
}
