package com.moamen.pos.data

object StockAvailability {
    fun canFulfill(
        currentStock: Map<Long, Long>,
        requiredStock: Map<Long, Long>,
    ): Boolean =
        requiredStock.all { (itemId, required) ->
            val available = currentStock[itemId] ?: return@all false
            required >= 0L && available >= required
        }
}
