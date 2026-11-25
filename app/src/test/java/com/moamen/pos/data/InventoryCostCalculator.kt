package com.moamen.pos.data

import com.moamen.pos.util.Money

object InventoryCostCalculator {
    fun weightedAverageUnitCost(
        currentStockMilli: Long,
        currentUnitCostMilliQirsh: Long,
        receivedStockMilli: Long,
        totalCostQirsh: Long,
    ): Long? {
        if (currentStockMilli < 0L || currentUnitCostMilliQirsh < 0L ||
            receivedStockMilli <= 0L || totalCostQirsh < 0L
        ) {
            return null
        }

        val newStock = currentStockMilli + receivedStockMilli
        if (newStock <= 0L) return null

        return Money.weightedAverageUnitCostFromTotalCost(
            currentStockMilli,
            currentUnitCostMilliQirsh,
            receivedStockMilli,
            totalCostQirsh,
        )
    }
}
