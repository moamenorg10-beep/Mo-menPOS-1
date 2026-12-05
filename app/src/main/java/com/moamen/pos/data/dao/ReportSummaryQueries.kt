package com.moamen.pos.data.dao

import androidx.room.Query
import com.moamen.pos.data.CountTotal
import com.moamen.pos.data.RestockedLine
import com.moamen.pos.data.SalesReturnRow
import com.moamen.pos.data.SalesTotals

interface ReportSummaryQueries {
    @Query(
        "SELECT COUNT(*) AS ordersCount, " +
            "COALESCE(SUM(totalAmount), 0) AS grossSales, " +
            "COALESCE(SUM(taxAmount), 0) AS tax, " +
            "COALESCE(SUM(discountAmount), 0) AS orderDiscounts, " +
            "COALESCE(SUM(deliveryFee), 0) AS deliveryFees, " +
            "COALESCE(SUM(totalFoodCost), 0) AS foodCost, " +
            "COALESCE(SUM(CASE WHEN " + REPORT_HAS_SPLIT + " THEN cashPaid " +
            "WHEN paymentMethod COLLATE NOCASE IN " + REPORT_CASH_METHODS + " THEN totalAmount ELSE 0 END), 0) AS cashSales, " +
            "COALESCE(SUM(CASE WHEN " + REPORT_HAS_SPLIT + " THEN cardPaid " +
            "WHEN paymentMethod COLLATE NOCASE IN " + REPORT_CARD_METHODS + " THEN totalAmount ELSE 0 END), 0) AS cardSales, " +
            "COALESCE(SUM(CASE WHEN " + REPORT_HAS_SPLIT + " THEN qrPaid " +
            "WHEN paymentMethod COLLATE NOCASE NOT IN " + REPORT_CASH_METHODS + " " +
            "AND paymentMethod COLLATE NOCASE NOT IN " + REPORT_CARD_METHODS + " THEN totalAmount ELSE 0 END), 0) AS qrSales, " +
            "COALESCE(SUM(CASE WHEN " + REPORT_HAS_SPLIT + " THEN creditAmount ELSE 0 END), 0) AS creditSales, " +
            "COALESCE(SUM(CASE WHEN orderType = 'DINE_IN' THEN 1 ELSE 0 END), 0) AS dineInCount, " +
            "COALESCE(SUM(CASE WHEN orderType = 'TAKEAWAY' THEN 1 ELSE 0 END), 0) AS takeawayCount, " +
            "COALESCE(SUM(CASE WHEN orderType = 'DELIVERY' THEN 1 ELSE 0 END), 0) AS deliveryCount " +
            "FROM orders WHERE createdAt BETWEEN :from AND :to AND status != 'CANCELLED' AND deletedAt IS NULL",
    )
    suspend fun getSalesTotals(
        from: Long,
        to: Long,
    ): SalesTotals

    @Query(
        "SELECT COALESCE(SUM(oi.discountAmount), 0) FROM order_items oi JOIN orders o ON o.id = oi.orderId " +
            "WHERE o.createdAt BETWEEN :from AND :to AND o.status != 'CANCELLED' " +
            "AND o.deletedAt IS NULL AND oi.deletedAt IS NULL",
    )
    suspend fun getItemDiscountsTotal(
        from: Long,
        to: Long,
    ): Long

    @Query(
        "SELECT COUNT(*) AS count, COALESCE(SUM(totalAmount), 0) AS total FROM orders " +
            "WHERE createdAt BETWEEN :from AND :to AND status = 'CANCELLED' AND deletedAt IS NULL",
    )
    suspend fun getCancelledSalesTotal(
        from: Long,
        to: Long,
    ): CountTotal

    @Query(
        "SELECT COUNT(*) AS count, COALESCE(SUM(amount), 0) AS total FROM expenses " +
            "WHERE date BETWEEN :from AND :to AND deletedAt IS NULL",
    )
    suspend fun getExpensesTotal(
        from: Long,
        to: Long,
    ): CountTotal

    @Query(
        "SELECT COUNT(*) AS count, COALESCE(SUM(totalAmount), 0) AS total FROM purchase_invoices " +
            "WHERE createdAt BETWEEN :from AND :to AND paymentStatus != 'CANCELLED' AND deletedAt IS NULL",
    )
    suspend fun getActivePurchasesTotal(
        from: Long,
        to: Long,
    ): CountTotal

    @Query(
        "SELECT COUNT(*) AS count, COALESCE(SUM(totalAmount), 0) AS total FROM purchase_invoices " +
            "WHERE createdAt BETWEEN :from AND :to AND paymentStatus = 'CANCELLED' AND deletedAt IS NULL",
    )
    suspend fun getCancelledPurchasesTotal(
        from: Long,
        to: Long,
    ): CountTotal

    /** مرتجعات المشتريات بتاريخ تنفيذها (وليس تاريخ فاتورة التوريد). */
    @Query(
        "SELECT COUNT(*) AS count, COALESCE(SUM(totalAmount), 0) AS total FROM purchase_return_transactions " +
            "WHERE createdAt BETWEEN :from AND :to AND deletedAt IS NULL",
    )
    suspend fun getPurchaseReturnsTotal(
        from: Long,
        to: Long,
    ): CountTotal

    @Query(
        "SELECT rt.totalRefundAmount AS refund, o.totalAmount AS orderTotal, " +
            "o.deliveryFee AS orderDeliveryFee, o.taxAmount AS orderTax, " +
            // ضريبة المرتجع من لقطات بنوده؛ null إن لم تكن كل بنوده بلقطة (فيُحسب نسبياً)
            "CASE WHEN EXISTS(SELECT 1 FROM return_items ri WHERE ri.returnTransactionId = rt.id AND ri.deletedAt IS NULL) " +
            "AND NOT EXISTS(SELECT 1 FROM return_items ri WHERE ri.returnTransactionId = rt.id AND ri.deletedAt IS NULL " +
            "AND ri.taxKind = '') THEN (SELECT COALESCE(SUM(ri.refundTaxAmount), 0) FROM return_items ri " +
            "WHERE ri.returnTransactionId = rt.id AND ri.deletedAt IS NULL) ELSE NULL END AS refundTax " +
            "FROM return_transactions rt LEFT JOIN orders o ON o.id = rt.orderId " +
            "WHERE rt.createdAt BETWEEN :from AND :to AND rt.deletedAt IS NULL",
    )
    suspend fun getSalesReturnRows(
        from: Long,
        to: Long,
    ): List<SalesReturnRow>

    @Query(
        "SELECT ri.quantityReturned AS quantity, " +
            "COALESCE((SELECT oi.unitCostQirsh FROM order_items oi WHERE oi.orderId = rt.orderId " +
            "AND oi.productId = ri.productId ORDER BY oi.id LIMIT 1), 0) AS unitCost " +
            "FROM return_items ri JOIN return_transactions rt ON rt.id = ri.returnTransactionId " +
            "WHERE rt.createdAt BETWEEN :from AND :to AND rt.restockedToInventory = 1 " +
            "AND rt.deletedAt IS NULL AND ri.deletedAt IS NULL",
    )
    suspend fun getRestockedLines(
        from: Long,
        to: Long,
    ): List<RestockedLine>
}
