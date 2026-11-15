package com.moamen.pos.util

import java.math.BigDecimal
import java.math.RoundingMode

/**
 * Single source of truth for all inventory and sales quantities.
 *
 * All quantities are stored as [Long] in milli-units (بوحدة الأساس × 1000):
 * 1 base unit (e.g. 1 kg, 1 pc, 1 liter) = 1,000 milli-units.
 * 0.250 kg = 250 milli-units.
 */
object Qty {
    const val FACTOR = 1000L
    val BD_FACTOR: BigDecimal = BigDecimal.valueOf(FACTOR)

    val ZERO = 0L
    val ONE = 1000L

    /**
     * Converts a Double quantity (e.g. 1.5) to milli-units (1500L).
     */
    fun fromDouble(qty: Double): Long {
        if (!qty.isFinite()) return 0L
        return BigDecimal
            .valueOf(qty)
            .multiply(BD_FACTOR)
            .setScale(0, RoundingMode.HALF_UP)
            .longValueExact()
    }

    /**
     * Converts a string quantity to milli-units.
     */
    fun fromString(str: String): Long {
        val trimmed = str.trim().replace(',', '.')
        if (trimmed.isEmpty()) return 0L
        val bd = trimmed.toBigDecimalOrNull() ?: return 0L
        return bd
            .multiply(BD_FACTOR)
            .setScale(0, RoundingMode.HALF_UP)
            .longValueExact()
    }

    /**
     * Converts milli-units (1500L) to Double (1.5).
     */
    fun toDouble(milliUnits: Long): Double = milliUnits.toDouble() / FACTOR.toDouble()

    /**
     * Formats milli-units cleanly without trailing zeros (e.g. 1000L -> "1", 1500L -> "1.5").
     */
    fun format(
        milliUnits: Long,
        unit: String = "",
    ): String {
        val doubleVal = toDouble(milliUnits)
        val numStr =
            if (milliUnits % FACTOR == 0L) {
                (milliUnits / FACTOR).toString()
            } else {
                BigDecimal(doubleVal)
                    .setScale(3, RoundingMode.HALF_UP)
                    .stripTrailingZeros()
                    .toPlainString()
            }
        val trimmedUnit = unit.trim()
        return if (trimmedUnit.isNotEmpty()) "$numStr $trimmedUnit" else numStr
    }
}

/**
 * Extension function for backward compatibility with formatQty().
 */
fun Double.formatQty(): String {
    if (!isFinite()) return "0"
    return Qty.format(Qty.fromDouble(this))
}

fun Long.formatQty(unit: String = ""): String = Qty.format(this, unit)
