package com.moamen.pos

import com.moamen.pos.domain.stock.CountLine
import com.moamen.pos.domain.stock.LedgerEntry
import com.moamen.pos.domain.stock.StockAdjustment
import com.moamen.pos.domain.stock.StockCountMath
import org.junit.Assert.assertEquals
import org.junit.Test

/** مستند الجرد (المرحلة 5أ): المتوقع حتى تاريخ الجرد فقط، والتسوية بالفرق. */
class StockCountMathTest {
    private val ledger =
        listOf(
            LedgerEntry(1L, 1000L, 10_000L),
            LedgerEntry(2L, 2000L, 7000L),
            LedgerEntry(3L, 3000L, 12_000L),
            LedgerEntry(4L, 5000L, 2000L),
        )

    @Test
    fun expectedIsTheLastBalanceAtOrBeforeTheCountDate() {
        assertEquals(10_000L, StockCountMath.expectedAt(ledger, 1500L))
        assertEquals(7000L, StockCountMath.expectedAt(ledger, 2000L))
        assertEquals(12_000L, StockCountMath.expectedAt(ledger, 4999L))
    }

    @Test
    fun salesAfterTheCountDateDoNotChangeTheExpectedQuantity() {
        val before = StockCountMath.expectedAt(ledger, 3500L)
        val withLaterSales = ledger + LedgerEntry(5L, 9000L, 0L)
        assertEquals(before, StockCountMath.expectedAt(withLaterSales, 3500L))
        assertEquals(12_000L, before)
    }

    @Test
    fun noMovementsBeforeTheDateMeansZero() {
        assertEquals(0L, StockCountMath.expectedAt(ledger, 999L))
        assertEquals(0L, StockCountMath.expectedAt(emptyList(), 5000L))
    }

    @Test
    fun entriesWithTheSameTimeResolveToTheHigherId() {
        val tied = listOf(LedgerEntry(7L, 100L, 50L), LedgerEntry(9L, 100L, 30L), LedgerEntry(8L, 100L, 40L))
        assertEquals(30L, StockCountMath.expectedAt(tied, 100L))
    }

    @Test
    fun theLedgerOrderInTheListDoesNotMatter() {
        assertEquals(StockCountMath.expectedAt(ledger, 4000L), StockCountMath.expectedAt(ledger.reversed(), 4000L))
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
}
