package com.moamen.pos

import com.moamen.pos.domain.pricing.engine.CashRounding
import com.moamen.pos.domain.pricing.engine.RoundingDirection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** تقريب المبلغ المستحق (المرحلة 4ج): خطوات 0.05 و0.25 و0.5 و1 بالقرش، والتعادل لأعلى، والمعطّل لا يغيّر شيئاً. */
class CashRoundingTest {
    private fun nearest(
        due: Long,
        step: Long,
    ) = CashRounding.round(due, step).rounded

    @Test
    fun disabledStepAndNonPositiveAmountsAreUntouched() {
        assertEquals(1234L, CashRounding.round(1234L, 0L).rounded)
        assertEquals(1234L, CashRounding.round(1234L, 1L).rounded)
        assertEquals(0L, CashRounding.round(0L, 5L).rounded)
        assertEquals(-7L, CashRounding.round(-7L, 5L).rounded)
    }

    @Test
    fun nearestToFiveQirsh() {
        assertEquals(1000L, nearest(1002L, 5L))
        assertEquals(1005L, nearest(1003L, 5L))
        assertEquals(1005L, nearest(1005L, 5L))
        assertEquals(1010L, nearest(1008L, 5L))
    }

    @Test
    fun nearestToTwentyFiveQirshHasNoTiesBecauseTheStepIsOdd() {
        assertEquals(1000L, nearest(1012L, 25L))
        assertEquals(1025L, nearest(1013L, 25L))
        assertEquals(1025L, nearest(1037L, 25L))
        assertEquals(1050L, nearest(1038L, 25L))
    }

    @Test
    fun halfwayGoesUpForEvenSteps() {
        assertEquals(1050L, nearest(1025L, 50L))
        assertEquals(1000L, nearest(1024L, 50L))
        assertEquals(1100L, nearest(1050L, 100L))
        assertEquals(1000L, nearest(1049L, 100L))
    }

    @Test
    fun upAndDownDirectionsIgnoreHowCloseTheAmountIs() {
        assertEquals(1050L, CashRounding.round(1001L, 50L, RoundingDirection.UP).rounded)
        assertEquals(1000L, CashRounding.round(1049L, 50L, RoundingDirection.DOWN).rounded)
        assertEquals(1050L, CashRounding.round(1050L, 50L, RoundingDirection.UP).rounded)
        assertEquals(1050L, CashRounding.round(1050L, 50L, RoundingDirection.DOWN).rounded)
    }

    @Test
    fun adjustmentIsPositiveWhenTheCustomerPaysMore() {
        assertEquals(2L, CashRounding.round(1003L, 5L).adjustment)
        assertEquals(-3L, CashRounding.round(1003L, 25L, RoundingDirection.DOWN).adjustment)
        assertEquals(0L, CashRounding.round(1000L, 25L).adjustment)
    }

    @Test
    fun theAdjustmentIsAlwaysSmallerThanTheStepAndLandsOnAMultiple() {
        for (step in listOf(5L, 25L, 50L, 100L)) {
            for (direction in RoundingDirection.values()) {
                for (due in 1L..400L) {
                    val result = CashRounding.round(due, step, direction)
                    assertEquals(0L, result.rounded % step)
                    assertTrue(kotlin.math.abs(result.adjustment) < step)
                }
            }
        }
    }
}
