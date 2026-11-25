package com.moamen.pos

import com.moamen.pos.domain.stock.UnitConversionCalculator
import org.junit.Assert.assertEquals
import org.junit.Test

class UnitConversionCalculatorTest {
    @Test
    fun testPurchaseCalculation() {
        // Example: 2 cartons, each carton has 24 pieces (conversionFactor = 24_000 milli-units), costing 240.00 EGP (24000 qirsh) per carton.
        val res =
            UnitConversionCalculator.calculatePurchase(
                packageQty = 2000L, // 2.0 cartons in milli-units
                conversionFactor = 24_000L, // 24 pieces
                packageCostQirsh = 24000L, // 240.00 EGP per carton
            )

        // Total stock units = 2 * 24 = 48 pieces = 48_000 milli-units
        assertEquals(48_000L, res.totalStockMilliUnits)
        // Total cost = 2 * 24000 = 48000 qirsh
        assertEquals(48000L, res.totalCostQirsh)
        // Unit cost in milli-qirsh = (24000 * 1,000,000) / 24000 = 1,000,000 milli-qirsh (= 1000 qirsh per piece = 10 EGP)
        assertEquals(1_000_000L, res.baseUnitCostMilliQirsh)
    }
}
