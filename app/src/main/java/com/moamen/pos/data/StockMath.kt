package com.moamen.pos.data

object StockMath {
    fun applyDelta(
        current: Long,
        delta: Long,
        allowNegative: Boolean,
    ): Long? {
        val result = current + delta
        if (!allowNegative && result < 0L) return null
        return result
    }
}
