package com.moamen.pos.data.dao

import androidx.room.Query
import androidx.room.Transaction
import com.moamen.pos.data.NamedAmountRow
import com.moamen.pos.data.ZReportDetails
import com.moamen.pos.data.ZTaxRow
import com.moamen.pos.data.model.Shift

/* نفس قاعدة نسبة الحركة للوردية في الحساب اللحظي: بالمعرّف، والصفوف القديمة بلا معرّف بنافذة التوقيت. */
private const val SHIFT_ORDERS =
    "(o.shiftId = :shiftId OR (o.shiftId IS NULL AND o.createdAt BETWEEN :start AND :end)) " +
        "AND o.status != 'CANCELLED' AND o.deletedAt IS NULL"

data class ZOrderTotals(
    val tax: Long,
    val discounts: Long,
    val firstOrderNumber: String?,
    val lastOrderNumber: String?,
)

data class ZCashTotals(
    val cashIn: Long,
    val cashOut: Long,
)

interface ZReportQueries {
    @Query(
        "SELECT COALESCE(SUM(o.taxAmount), 0) AS tax, " +
            "COALESCE(SUM(o.discountAmount + COALESCE((SELECT SUM(oi.discountAmount) FROM order_items oi " +
            "WHERE oi.orderId = o.id AND oi.deletedAt IS NULL), 0)), 0) AS discounts, " +
            "(SELECT o.orderNumber FROM orders o WHERE " + SHIFT_ORDERS +
            " ORDER BY o.createdAt, o.id LIMIT 1) AS firstOrderNumber, " +
            "(SELECT o.orderNumber FROM orders o WHERE " + SHIFT_ORDERS +
            " ORDER BY o.createdAt DESC, o.id DESC LIMIT 1) AS lastOrderNumber " +
            "FROM orders o WHERE " + SHIFT_ORDERS,
    )
    suspend fun getZOrderTotals(
        shiftId: Long,
        start: Long,
        end: Long,
    ): ZOrderTotals

    @Query(
        "SELECT oi.taxName AS name, oi.taxKind AS kind, oi.taxValue AS value, " +
            "COALESCE(SUM(oi.taxNetAmount), 0) AS net, COALESCE(SUM(oi.taxAmount), 0) AS tax " +
            "FROM order_items oi JOIN orders o ON o.id = oi.orderId WHERE " + SHIFT_ORDERS +
            " AND oi.deletedAt IS NULL AND oi.taxKind != '' " +
            "GROUP BY oi.taxName, oi.taxKind, oi.taxValue ORDER BY oi.taxValue DESC",
    )
    suspend fun getZTaxByRate(
        shiftId: Long,
        start: Long,
        end: Long,
    ): List<ZTaxRow>

    @Query(
        "SELECT COALESCE(SUM(CASE WHEN type = 'IN' AND category != 'OPENING_FLOAT' THEN amount ELSE 0 END), 0) AS cashIn, " +
            "COALESCE(SUM(CASE WHEN type = 'OUT' AND category != 'SHIFT_CLOSE' THEN amount ELSE 0 END), 0) AS cashOut " +
            "FROM cash_transactions WHERE deletedAt IS NULL AND " +
            "(shiftId = :shiftId OR (shiftId IS NULL AND timestamp BETWEEN :start AND :end))",
    )
    suspend fun getZCashTotals(
        shiftId: Long,
        start: Long,
        end: Long,
    ): ZCashTotals

    @Query(
        "SELECT refundMethod AS name, COUNT(*) AS count, COALESCE(SUM(totalRefundAmount), 0) AS amount " +
            "FROM return_transactions WHERE deletedAt IS NULL AND " +
            "(shiftId = :shiftId OR (shiftId IS NULL AND createdAt BETWEEN :start AND :end)) " +
            "GROUP BY refundMethod ORDER BY amount DESC",
    )
    suspend fun getZRefunds(
        shiftId: Long,
        start: Long,
        end: Long,
    ): List<NamedAmountRow>

    @Transaction
    suspend fun loadZReportDetails(shift: Shift): ZReportDetails {
        val start = shift.startTime
        val end = shift.endTime ?: System.currentTimeMillis()
        val orders = getZOrderTotals(shift.id, start, end)
        val rates = getZTaxByRate(shift.id, start, end)
        val cash = getZCashTotals(shift.id, start, end)
        return ZReportDetails(
            taxByRate = rates,
            otherTax = (orders.tax - rates.sumOf { it.tax }).coerceAtLeast(0L),
            discounts = orders.discounts,
            firstOrderNumber = orders.firstOrderNumber,
            lastOrderNumber = orders.lastOrderNumber,
            cashIn = cash.cashIn,
            cashOut = cash.cashOut,
            refundsByMethod = getZRefunds(shift.id, start, end),
        )
    }
}
