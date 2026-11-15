package com.moamen.pos

import com.moamen.pos.domain.shift.ShiftCashCalculator
import com.moamen.pos.domain.shift.ShiftCashEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ShiftCashCalculatorTest {
    @Test
    fun shiftSaleAndLegacyMembershipRulesArePure() {
        assertTrue(ShiftCashCalculator.countsAsShiftSale("PARTIALLY_REFUNDED"))
        assertFalse(ShiftCashCalculator.countsAsShiftSale("CANCELLED"))
        assertTrue(ShiftCashCalculator.belongsToShift(null, 150L, 8L, 100L, 200L))
        assertFalse(ShiftCashCalculator.belongsToShift(7L, 150L, 8L, 100L, 200L))
    }

    @Test
    fun expectedCashExcludesOpeningFloatReturnsAndAlreadyCountedExpenses() {
        val entries =
            listOf(
                ShiftCashEntry("IN", "OPENING_FLOAT", 50L, "افتتاحي"),
                ShiftCashEntry("IN", "MANUAL", 20L, "إيداع يدوي"),
                ShiftCashEntry("OUT", "EXPENSE", 10L, "سحب مصروف: مستلزمات"),
                ShiftCashEntry("OUT", "RETURN", 5L, "مرتجع"),
                ShiftCashEntry("OUT", "MANUAL", 7L, "سحب يدوي"),
            )

        assertEquals(
            148L,
            ShiftCashCalculator.calculateExpectedCash(
                openingCash = 100L,
                cashSales = 50L,
                cashReturns = 5L,
                expenses = 10L,
                cashTransactions = entries,
            ),
        )
    }
}
