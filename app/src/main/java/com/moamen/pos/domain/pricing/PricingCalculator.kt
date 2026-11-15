package com.moamen.pos.domain.pricing

import java.math.BigDecimal
import java.math.RoundingMode

/** Pure pricing rules operating on integer qirsh amounts. */
object PricingCalculator {
    private const val PERCENTAGE_BASE = 100L
    private const val MAX_PERCENTAGE = 100.0
    private val HUNDRED = BigDecimal.valueOf(PERCENTAGE_BASE)

    fun percentageDiscount(
        grossQirsh: Long,
        percentage: Double,
    ): Long {
        if (grossQirsh <= 0L || !percentage.isFinite() || percentage <= 0.0) return 0L
        val clampedPercent = percentage.coerceIn(0.0, MAX_PERCENTAGE)
        return BigDecimal
            .valueOf(grossQirsh)
            .multiply(BigDecimal.valueOf(clampedPercent))
            .divide(HUNDRED, 0, RoundingMode.HALF_UP)
            .longValueExact()
            .coerceIn(0L, grossQirsh)
    }

    fun calculateTax(
        taxableQirsh: Long,
        taxRatePercent: Double,
    ): Long {
        if (taxableQirsh <= 0L || !taxRatePercent.isFinite() || taxRatePercent <= 0.0) return 0L
        return BigDecimal
            .valueOf(taxableQirsh)
            .multiply(BigDecimal.valueOf(taxRatePercent))
            .divide(HUNDRED, 0, RoundingMode.HALF_UP)
            .longValueExact()
            .coerceAtLeast(0L)
    }
}
