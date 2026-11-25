package com.moamen.pos.data

import com.moamen.pos.data.model.CashTransaction
import com.moamen.pos.domain.shift.ShiftCashEntry
import com.moamen.pos.domain.shift.ShiftCashCalculator as DomainShiftCashCalculator

object ShiftCashCalculator {
    fun countsAsShiftSale(status: String): Boolean = DomainShiftCashCalculator.countsAsShiftSale(status)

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
    ): Boolean = DomainShiftCashCalculator.belongsToShift(rowShiftId, timestamp, shiftId, startTime, endTime)

    fun calculateExpectedCash(
        openingCash: Long,
        cashSales: Long,
        cashReturns: Long,
        expenses: Long,
        cashTransactions: List<CashTransaction>,
    ): Long =
        DomainShiftCashCalculator.calculateExpectedCash(
            openingCash = openingCash,
            cashSales = cashSales,
            cashReturns = cashReturns,
            expenses = expenses,
            cashTransactions =
                cashTransactions.map { ShiftCashEntry(it.type, it.category, it.amount, it.reason) },
        )
}
