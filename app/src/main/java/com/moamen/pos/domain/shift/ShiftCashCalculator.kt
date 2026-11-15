package com.moamen.pos.domain.shift

import com.moamen.pos.data.model.OrderStatus

object ShiftCashCalculator {
    private val SHIFT_SALE_STATUSES =
        setOf(OrderStatus.COMPLETED, OrderStatus.PARTIALLY_REFUNDED, OrderStatus.REFUNDED)

    fun countsAsShiftSale(status: String): Boolean = status in SHIFT_SALE_STATUSES

    fun belongsToShift(
        rowShiftId: Long?,
        timestamp: Long,
        shiftId: Long,
        startTime: Long,
        endTime: Long,
    ): Boolean = if (rowShiftId != null) rowShiftId == shiftId else timestamp in startTime..endTime

    fun calculateExpectedCash(
        openingCash: Long,
        cashSales: Long,
        cashReturns: Long,
        expenses: Long,
        cashTransactions: List<ShiftCashEntry>,
    ): Long {
        val cashIns =
            cashTransactions
                .filter { it.type == CASH_IN && !it.reason.contains(OPENING_LABEL) }
                .sumOf { it.amount }
        val otherCashOuts =
            cashTransactions
                .filter {
                    it.type == CASH_OUT &&
                        it.category != CASH_RETURN &&
                        it.category != CASH_EXPENSE &&
                        it.category != CASH_SHIFT_CLOSE &&
                        !it.reason.contains(RETURN_LABEL) &&
                        !it.reason.startsWith(EXPENSE_PREFIX) &&
                        !it.reason.contains(SHIFT_CLOSE_LABEL)
                }.sumOf { it.amount }

        return openingCash + cashSales + cashIns - cashReturns - expenses - otherCashOuts
    }

    private const val CASH_IN = "IN"
    private const val CASH_OUT = "OUT"
    private const val CASH_RETURN = "RETURN"
    private const val CASH_EXPENSE = "EXPENSE"
    private const val CASH_SHIFT_CLOSE = "SHIFT_CLOSE"
    private const val OPENING_LABEL = "افتتاحي"
    private const val RETURN_LABEL = "مرتجع"
    private const val EXPENSE_PREFIX = "سحب مصروف:"
    private const val SHIFT_CLOSE_LABEL = "إغلاق الوردية"
}

data class ShiftCashEntry(
    val type: String,
    val category: String,
    val amount: Long,
    val reason: String,
)
