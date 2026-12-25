package com.moamen.pos.util

import com.moamen.pos.domain.pricing.PricingCalculator
import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Locale

/**
 * Single source of truth for all monetary calculations, conversions, and formatting.
 *
 * All financial amounts are stored as [Long] in Qirsh (قرش):
 * 1 EGP = 100 Qirsh (قرش).
 *
 * Unit costs for raw stock items are stored in Milli-Qirsh (جزء من ألف من القرش)
 * to maintain high precision for small gram/milliliter portions:
 * 1 Qirsh = 1,000 Milli-Qirsh -> 1 EGP = 100,000 Milli-Qirsh.
 */
object Money {
    /** كمية بالألف × تكلفة بالألف: معامل تحويل إجمالي القرش إلى تكلفة وحدة. */
    private const val MILLI_QIRSH_SCALE = 1_000_000L

    const val QIRSH_PER_UNIT = 100L
    const val MILLI_QIRSH_PER_UNIT = 100_000L

    private val BD_100 = BigDecimal.valueOf(100)
    private val BD_1000 = BigDecimal.valueOf(1000)
    private val BD_100_000 = BigDecimal.valueOf(100_000)
    private val BD_1_000_000 = BigDecimal.valueOf(1_000_000)

    /**
     * Converts a Pound amount (e.g. 15.50) to Qirsh (1550L).
     */
    fun fromPounds(pounds: Double): Long {
        if (!pounds.isFinite()) return 0L
        return BigDecimal
            .valueOf(pounds)
            .multiply(BD_100)
            .setScale(0, RoundingMode.HALF_UP)
            .longValueExact()
    }

    /**
     * Parses a string representation of a number, supporting Arabic-Indic digits and commas.
     */
    fun parseDouble(str: String): Double? {
        val normalized =
            str
                .trim()
                .map { ch ->
                    when (ch) {
                        in '٠'..'٩' -> ('0'.code + (ch.code - '٠'.code)).toChar()
                        in '۰'..'۹' -> ('0'.code + (ch.code - '۰'.code)).toChar()
                        ',' -> '.'
                        else -> ch
                    }
                }.joinToString("")
        return normalized.toDoubleOrNull()
    }

    /**
     * Converts a Pound string (e.g. "15.50" or "15" or "٥٠٠") to Qirsh (1550L).
     */
    fun fromPounds(str: String): Long {
        val d = parseDouble(str) ?: return 0L
        if (!d.isFinite()) return 0L
        return BigDecimal
            .valueOf(d)
            .multiply(BD_100)
            .setScale(0, RoundingMode.HALF_UP)
            .longValueExact()
    }

    /**
     * Converts Qirsh (1550L) to Pounds (15.50).
     */
    fun toPounds(qirsh: Long): Double = qirsh.toDouble() / QIRSH_PER_UNIT.toDouble()

    /**
     * Converts a Pound unit cost (e.g. 0.05 EGP per gram) to Milli-Qirsh (5000L).
     */
    fun costFromPounds(pounds: Double): Long {
        if (!pounds.isFinite()) return 0L
        return BigDecimal
            .valueOf(pounds)
            .multiply(BD_100_000)
            .setScale(0, RoundingMode.HALF_UP)
            .longValueExact()
    }

    /**
     * Converts a Pound unit cost string to Milli-Qirsh.
     */
    fun costFromPounds(str: String): Long {
        val trimmed = str.trim().replace(',', '.')
        if (trimmed.isEmpty()) return 0L
        val bd = trimmed.toBigDecimalOrNull() ?: return 0L
        return bd
            .multiply(BD_100_000)
            .setScale(0, RoundingMode.HALF_UP)
            .longValueExact()
    }

    /**
     * Converts Milli-Qirsh unit cost to Pounds (e.g. 5000L -> 0.05).
     */
    fun costToPounds(milliQirsh: Long): Double = milliQirsh.toDouble() / MILLI_QIRSH_PER_UNIT.toDouble()

    /**
     * Converts Milli-Qirsh to Qirsh with standard rounding.
     */
    fun milliQirshToQirsh(milliQirsh: Long): Long =
        BigDecimal
            .valueOf(milliQirsh)
            .divide(BD_1000, 0, RoundingMode.HALF_UP)
            .longValueExact()

    /**
     * Calculates line subtotal in Qirsh:
     * (unitPriceInQirsh * quantityInMilliUnits) / 1000
     */
    fun multiplyPriceByQty(
        unitPriceQirsh: Long,
        qtyMilliUnits: Long,
    ): Long {
        if (unitPriceQirsh == 0L || qtyMilliUnits == 0L) return 0L
        return BigDecimal
            .valueOf(unitPriceQirsh)
            .multiply(BigDecimal.valueOf(qtyMilliUnits))
            .divide(BD_1000, 0, RoundingMode.HALF_UP)
            .longValueExact()
    }

    /**
     * Calculates total cost in Qirsh from quantity in milli-units and unitCostMilli in milli-qirsh:
     * (qtyMilliUnits * unitCostMilliQirsh) / 1,000,000
     */
    fun costForQty(
        qtyMilliUnits: Long,
        unitCostMilliQirsh: Long,
    ): Long {
        if (qtyMilliUnits == 0L || unitCostMilliQirsh == 0L) return 0L
        return BigDecimal
            .valueOf(qtyMilliUnits)
            .multiply(BigDecimal.valueOf(unitCostMilliQirsh))
            .divide(BD_1_000_000, 0, RoundingMode.HALF_UP)
            .longValueExact()
    }

    /**
     * Calculates unit cost in Milli-Qirsh from total cost in Qirsh and quantity in milli-units:
     * (totalCostQirsh * 1,000,000) / qtyMilliUnits
     */
    fun unitCostFromTotal(
        totalCostQirsh: Long,
        qtyMilliUnits: Long,
    ): Long {
        if (totalCostQirsh <= 0L || qtyMilliUnits <= 0L) return 0L
        return BigDecimal
            .valueOf(totalCostQirsh)
            .multiply(BD_1_000_000)
            .divide(BigDecimal.valueOf(qtyMilliUnits), 0, RoundingMode.HALF_UP)
            .longValueExact()
    }

    /**
     * Calculates weighted average unit cost in Milli-Qirsh:
     * (currentStockMilli * currentCostMilliQirsh + receivedQtyMilli * newCostMilliQirsh) / totalStockMilli
     */
    fun weightedAverageUnitCost(
        currentStockMilli: Long,
        currentCostMilliQirsh: Long,
        receivedQtyMilli: Long,
        newCostMilliQirsh: Long,
    ): Long {
        val coercedCurrentStock = currentStockMilli.coerceAtLeast(0L)
        val totalQtyMilli = coercedCurrentStock + receivedQtyMilli
        if (totalQtyMilli <= 0L) return newCostMilliQirsh // Or keep currentCostMilliQirsh? The report implies the new cost should dictate if stock is 0.
        val currentTotal = BigDecimal.valueOf(coercedCurrentStock).multiply(BigDecimal.valueOf(currentCostMilliQirsh))
        val newTotal = BigDecimal.valueOf(receivedQtyMilli).multiply(BigDecimal.valueOf(newCostMilliQirsh))
        return currentTotal
            .add(newTotal)
            .divide(BigDecimal.valueOf(totalQtyMilli), 0, RoundingMode.HALF_UP)
            .longValueExact()
    }

    /**
     * Calculates weighted average unit cost when new shipment total cost is known in Qirsh.
     */
    fun weightedAverageUnitCostFromTotalCost(
        currentStockMilli: Long,
        currentCostMilliQirsh: Long,
        receivedQtyMilli: Long,
        totalCostQirsh: Long,
    ): Long {
        val coercedCurrentStock = currentStockMilli.coerceAtLeast(0L)
        val totalQtyMilli = coercedCurrentStock + receivedQtyMilli
        if (totalQtyMilli <= 0L) return (totalCostQirsh * MILLI_QIRSH_SCALE) / receivedQtyMilli.coerceAtLeast(1L)
        val currentTotalMilli = BigDecimal.valueOf(coercedCurrentStock).multiply(BigDecimal.valueOf(currentCostMilliQirsh))
        val shipmentTotalMilli = BigDecimal.valueOf(totalCostQirsh).multiply(BD_1000).multiply(BD_1000)
        return currentTotalMilli
            .add(shipmentTotalMilli)
            .divide(BigDecimal.valueOf(totalQtyMilli), 0, RoundingMode.HALF_UP)
            .longValueExact()
    }

    /** متوسط التكلفة بعد إخراج شحنة دخلت بتكلفتها؛ null إن لم يبق رصيد أو نتج رقم سالب. */
    fun reversedAverageUnitCost(
        currentStockMilli: Long,
        currentCostMilliQirsh: Long,
        removedQtyMilli: Long,
        removedCostMilliQirsh: Long,
    ): Long? {
        val remaining = currentStockMilli - removedQtyMilli
        if (remaining <= 0L) return null
        val value =
            BigDecimal
                .valueOf(currentStockMilli)
                .multiply(BigDecimal.valueOf(currentCostMilliQirsh))
                .subtract(BigDecimal.valueOf(removedQtyMilli).multiply(BigDecimal.valueOf(removedCostMilliQirsh)))
        return if (value.signum() < 0) null else value.divide(BigDecimal.valueOf(remaining), 0, RoundingMode.HALF_UP).toLong()
    }

    /**
     * Applies percentage discount:
     * round(grossQirsh * (percentage / 100))
     */
    fun percentageDiscount(
        grossQirsh: Long,
        percentage: Double,
    ): Long = PricingCalculator.percentageDiscount(grossQirsh, percentage)

    /**
     * Applies percentage tax:
     * round(taxableQirsh * (taxRatePercent / 100))
     */
    fun calculateTax(
        taxableQirsh: Long,
        taxRatePercent: Double,
    ): Long = PricingCalculator.calculateTax(taxableQirsh, taxRatePercent)

    /**
     * Formats Qirsh as a standard 2-decimal currency string (e.g. 1550L -> "15.50").
     */
    fun format(
        qirsh: Long,
        includeCurrency: Boolean = false,
        currencySymbol: String = "ج.م",
    ): String {
        val pounds = qirsh.toDouble() / QIRSH_PER_UNIT.toDouble()
        return format(pounds, includeCurrency, currencySymbol)
    }

    /**
     * Formats Pounds as a standard 2-decimal currency string (e.g. 15.5 -> "15.50").
     */
    fun format(
        pounds: Double,
        includeCurrency: Boolean = false,
        currencySymbol: String = "ج.م",
    ): String {
        val formatted = String.format(Locale.US, "%.2f", pounds)
        return if (includeCurrency) "$formatted $currencySymbol" else formatted
    }

    /**
     * Formats Milli-Qirsh unit cost as a decimal currency string.
     */
    fun formatCost(
        milliQirsh: Long,
        includeCurrency: Boolean = false,
        currencySymbol: String = "ج.م",
    ): String {
        val pounds = milliQirsh.toDouble() / MILLI_QIRSH_PER_UNIT.toDouble()
        val formatted =
            if (milliQirsh % 1000L == 0L) {
                String.format(Locale.US, "%.2f", pounds)
            } else {
                BigDecimal
                    .valueOf(pounds)
                    .setScale(4, RoundingMode.HALF_UP)
                    .stripTrailingZeros()
                    .toPlainString()
            }
        return if (includeCurrency) "$formatted $currencySymbol" else formatted
    }
}
