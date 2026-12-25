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
        // التصنيف وحده يحدد أثر الحركة؛ نص السبب يكتبه المستخدم فلا يُعتمد عليه
        val cashIns =
            cashTransactions
                .filter { it.type == CASH_IN && it.category !in IGNORED_INS }
                .sumOf { it.amount }
        val otherCashOuts =
            cashTransactions
                .filter { it.type == CASH_OUT && it.category !in IGNORED_OUTS }
                .sumOf { it.amount }

        return openingCash + cashSales + cashIns - cashReturns - expenses - otherCashOuts
    }

    private const val CASH_IN = "IN"
    private const val CASH_OUT = "OUT"
    private val IGNORED_INS = setOf("OPENING_FLOAT", "EXPENSE_VOID")

    // محسوبة من جداولها (المرتجعات والمصروفات والمبيعات) أو هي توريد الإغلاق نفسه
    private val IGNORED_OUTS = setOf("RETURN", "SALE_CANCEL", "EXPENSE", "SHIFT_CLOSE")
}

data class ShiftCashEntry(
    val type: String,
    val category: String,
    val amount: Long,
    val reason: String,
)
