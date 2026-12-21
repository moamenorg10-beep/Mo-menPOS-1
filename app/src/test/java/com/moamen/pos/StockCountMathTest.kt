package com.moamen.pos

import com.moamen.pos.domain.stock.CountLine
import com.moamen.pos.domain.stock.StockAdjustment
import com.moamen.pos.domain.stock.StockCountMath
import org.junit.Assert.assertEquals
import org.junit.Test

/** مستند الجرد (المرحلة 5أ): المتوقع = الرصيد الحالي ناقص حركات ما بعد التاريخ، والتسوية بالفرق. */
class StockCountMathTest {
    @Test
    fun expectedIsTheCurrentBalanceMinusLaterMovements() {
        // رصيد حالي 12 كان 10 عند الجرد، ثم دخل +5 وخرج -3 بعده
        assertEquals(10_000L, StockCountMath.expectedAt(currentQty = 12_000L, netDeltaAfter = 2000L))
    }

    @Test
    fun salesAfterTheCountDateDoNotChangeTheExpectedQuantity() {
        // الرصيد عند الجرد 10. بيع 4 بعده: الرصيد الحالي 6 وصافي ما بعد التاريخ -4، فيبقى المتوقع 10
        assertEquals(10_000L, StockCountMath.expectedAt(6000L, -4000L))
        assertEquals(10_000L, StockCountMath.expectedAt(1000L, -9000L))
    }

    @Test
    fun noMovementsAfterTheDateMeansTheCurrentBalance() {
        assertEquals(7500L, StockCountMath.expectedAt(7500L, 0L))
    }

    @Test
    fun expectedCanBeNegativeWhenTheBalanceWentNegativeBeforeTheDate() {
        assertEquals(-500L, StockCountMath.expectedAt(1500L, 2000L))
    }

    @Test
    fun onlyLinesWithADifferenceProduceAdjustmentsSortedByItem() {
        val lines = listOf(CountLine(9L, 5000L, 5000L), CountLine(4L, 3000L, 2500L), CountLine(2L, 1000L, 1750L))
        assertEquals(
            listOf(StockAdjustment(2L, 750L), StockAdjustment(4L, -500L)),
            StockCountMath.adjustments(lines),
        )
        assertEquals(-500L, lines[1].difference)
    }

    @Test
    fun adjustmentAppliedToTheCurrentBalanceKeepsLaterSales() {
        // عند الجرد كان 10 والمعدود 8 (عجز 2). بيع 4 بعده فالرصيد الحالي 6. بعد التسوية يصير 4 لا 8
        val expected = StockCountMath.expectedAt(6000L, -4000L)
        val delta = CountLine(1L, expected, 8000L).difference
        assertEquals(4000L, 6000L + delta)
    }
}
