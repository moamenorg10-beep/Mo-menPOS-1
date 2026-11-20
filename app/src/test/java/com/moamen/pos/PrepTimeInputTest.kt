package com.moamen.pos

import com.moamen.pos.domain.kitchen.PrepTimeInput
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** المرحلة 6: قراءة وقت التحضير بالدقايق وتحويله لثواني (وبالعكس)، بما فيه الأرقام العربية والقيم الغلط. */
class PrepTimeInputTest {
    private fun seconds(text: String): Int? = (PrepTimeInput.parse(text) as? PrepTimeInput.Parsed.Value)?.seconds

    @Test
    fun wholeMinutes_becomeSeconds() {
        assertEquals(480, seconds("8"))
        assertEquals(480, seconds("  8  "))
        assertEquals(60, seconds("1"))
    }

    @Test
    fun decimalMinutes_areSupported_withDotCommaOrArabicSeparator() {
        assertEquals(450, seconds("7.5"))
        assertEquals(450, seconds("7,5"))
        assertEquals(450, seconds("7\u066B5"))
    }

    @Test
    fun arabicIndicAndExtendedDigits_areNormalized() {
        assertEquals(600, seconds("\u0661\u0660"))
        assertEquals(600, seconds("\u06F1\u06F0"))
    }

    @Test
    fun blankOrZero_meansNoTime() {
        assertEquals(PrepTimeInput.Parsed.Empty, PrepTimeInput.parse(""))
        assertEquals(PrepTimeInput.Parsed.Empty, PrepTimeInput.parse("   "))
        assertEquals(PrepTimeInput.Parsed.Empty, PrepTimeInput.parse("0"))
        assertEquals(PrepTimeInput.Parsed.Empty, PrepTimeInput.parse("0.0"))
    }

    @Test
    fun invalidValues_areRejected() {
        listOf("abc", "-3", "1441", "NaN", "Infinity", "1e9", "5 min").forEach {
            assertEquals("'$it' لازم يتحسب غلط", PrepTimeInput.Parsed.Invalid, PrepTimeInput.parse(it))
        }
    }

    @Test
    fun upperBound_is24Hours_inclusive() {
        assertEquals(PrepTimeInput.MAX_MINUTES * 60, seconds(PrepTimeInput.MAX_MINUTES.toString()))
    }

    @Test
    fun verySmallPositive_isAtLeastOneSecond() {
        assertEquals(1, seconds("0.001"))
    }

    @Test
    fun secondsOrNull_skipsEmptyAndInvalid() {
        assertEquals(300, PrepTimeInput.secondsOrNull("5"))
        assertNull(PrepTimeInput.secondsOrNull(""))
        assertNull(PrepTimeInput.secondsOrNull("x"))
    }

    @Test
    fun toMinutesText_formatsForTheInputField() {
        assertEquals("", PrepTimeInput.toMinutesText(null))
        assertEquals("", PrepTimeInput.toMinutesText(0))
        assertEquals("8", PrepTimeInput.toMinutesText(480))
        assertEquals("7.5", PrepTimeInput.toMinutesText(450))
    }

    @Test
    fun toMinutesText_roundTripsThroughParse() {
        listOf(60, 90, 450, 480, 3_600).forEach {
            assertEquals(it, seconds(PrepTimeInput.toMinutesText(it)))
        }
    }
}
