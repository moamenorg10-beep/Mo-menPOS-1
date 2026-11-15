package com.moamen.pos

import com.moamen.pos.domain.pricing.PricingCalculator
import org.junit.Assert.assertEquals
import org.junit.Test

class PricingCalculatorTest {
    @Test
    fun percentageDiscountClampsAndRoundsHalfUp() {
        assertEquals(2L, PricingCalculator.percentageDiscount(5L, 30.0))
        assertEquals(5L, PricingCalculator.percentageDiscount(5L, 150.0))
        assertEquals(0L, PricingCalculator.percentageDiscount(5L, Double.NaN))
    }

    @Test
    fun taxCalculationUsesQirshAndRoundsHalfUp() {
        assertEquals(1L, PricingCalculator.calculateTax(5L, 10.0))
        assertEquals(0L, PricingCalculator.calculateTax(5L, -1.0))
        assertEquals(0L, PricingCalculator.calculateTax(-5L, 10.0))
    }
}
