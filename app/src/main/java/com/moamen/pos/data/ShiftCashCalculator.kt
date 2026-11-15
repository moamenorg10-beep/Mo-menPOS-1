package com.moamen.pos.data

import com.moamen.pos.data.model.CashCategory
import com.moamen.pos.data.model.CashTransaction
import com.moamen.pos.data.model.CashTxType
import com.moamen.pos.data.model.OrderStatus

object ShiftCashCalculator {
    /** حالات الفاتورة التي تُحسب ضمن مبيعات الوردية (المرتجعات تُخصم منفصلة). */
    private val SHIFT_SALE_STATUSES = setOf(OrderStatus.COMPLETED, OrderStatus.PARTIALLY_REFUNDED, OrderStatus.REFUNDED)

    fun countsAsShiftSale(status: String): Boolean = status in SHIFT_SALE_STATUSES

    /**
     * هل الحركة تخص هذه الوردية؟ (المرحلة 5-أ)
     * - الحركة المنسوبة لوردية (shiftId غير null) تخصها إن كان المعرّف نفسه، **بغض النظر عن التوقيت**.
     * - الحركة غير المنسوبة (صفوف قديمة مستوردة من نسخة سابقة) تُحتسب بنافذة التوقيت كما كان قبل المرحلة 5.
     * تنطبق على حركات الكاش والمصروفات والمرتجعات (لكلٍّ منها shiftId).
     */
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
        cashTransactions: List<CashTransaction>,
    ): Long {
        val cashIns =
            cashTransactions
                .filter { it.type == CashTxType.IN && !it.reason.contains("افتتاحي") }
                .sumOf { it.amount }
        val otherCashOuts =
            cashTransactions
                .filter {
                    it.type == CashTxType.OUT &&
                        it.category != CashCategory.RETURN &&
                        it.category != "EXPENSE" &&
                        it.category != CashCategory.SHIFT_CLOSE &&
                        !it.reason.contains("مرتجع") &&
                        !it.reason.startsWith("سحب مصروف:") &&
                        !it.reason.contains("إغلاق الوردية")
                }.sumOf { it.amount }

        return openingCash + cashSales + cashIns - cashReturns - expenses - otherCashOuts
    }
}
