package com.moamen.pos.data.dao

import androidx.room.Query
import androidx.room.Transaction
import com.moamen.pos.data.AmountBucketRow
import com.moamen.pos.data.SalesBucketRow
import com.moamen.pos.data.StoreMovementRaw

interface StoreSalesSummaryQueries : ReportPeriodQueries {
    // ---- المرحلة 2 (المتجر والمبيعات): تقارير الفترة بدلاء زمنية من 15 دقيقة (انظر ReportRowModels.kt) ----

    @Query(
        "SELECT (createdAt / 900000) * 900000 AS bucketStart, COUNT(*) AS count, " +
            "COALESCE(SUM(totalAmount), 0) AS gross, COALESCE(SUM(taxAmount), 0) AS tax, " +
            "COALESCE(SUM(deliveryFee), 0) AS delivery, " +
            "COALESCE(SUM(" + REPORT_CASH_EXPR + "), 0) AS cash, " +
            "COALESCE(SUM(" + REPORT_CARD_EXPR + "), 0) AS card, " +
            "COALESCE(SUM(" + REPORT_QR_EXPR + "), 0) AS qr, " +
            "COALESCE(SUM(" + REPORT_CREDIT_EXPR + "), 0) AS credit " +
            "FROM orders WHERE createdAt BETWEEN :from AND :to AND status != 'CANCELLED' AND deletedAt IS NULL " +
            "AND (:userId IS NULL OR userId = :userId) " +
            "GROUP BY createdAt / 900000 ORDER BY bucketStart",
    )
    suspend fun getSalesBuckets(
        from: Long,
        to: Long,
        userId: Long? = null,
    ): List<SalesBucketRow>

    @Query(
        "SELECT (createdAt / 900000) * 900000 AS bucketStart, COUNT(*) AS count, " +
            "COALESCE(SUM(totalRefundAmount), 0) AS amount FROM return_transactions " +
            "WHERE createdAt BETWEEN :from AND :to AND deletedAt IS NULL " +
            "GROUP BY createdAt / 900000 ORDER BY bucketStart",
    )
    suspend fun getSalesReturnBuckets(
        from: Long,
        to: Long,
    ): List<AmountBucketRow>

    @Query(
        "SELECT (createdAt / 900000) * 900000 AS bucketStart, COUNT(*) AS count, " +
            "COALESCE(SUM(totalAmount), 0) AS amount FROM purchase_invoices " +
            "WHERE createdAt BETWEEN :from AND :to AND paymentStatus != 'CANCELLED' AND deletedAt IS NULL " +
            "GROUP BY createdAt / 900000 ORDER BY bucketStart",
    )
    suspend fun getPurchaseBuckets(
        from: Long,
        to: Long,
    ): List<AmountBucketRow>

    @Query(
        "SELECT (createdAt / 900000) * 900000 AS bucketStart, COUNT(*) AS count, " +
            "COALESCE(SUM(totalAmount), 0) AS amount FROM purchase_return_transactions " +
            "WHERE createdAt BETWEEN :from AND :to AND deletedAt IS NULL " +
            "GROUP BY createdAt / 900000 ORDER BY bucketStart",
    )
    suspend fun getPurchaseReturnBuckets(
        from: Long,
        to: Long,
    ): List<AmountBucketRow>

    @Query(
        "SELECT (date / 900000) * 900000 AS bucketStart, COUNT(*) AS count, " +
            "COALESCE(SUM(amount), 0) AS amount FROM expenses " +
            "WHERE date BETWEEN :from AND :to AND deletedAt IS NULL " +
            "GROUP BY date / 900000 ORDER BY bucketStart",
    )
    suspend fun getExpenseBuckets(
        from: Long,
        to: Long,
    ): List<AmountBucketRow>

    /** لقطة قراءة واحدة متسقة لتقريري «حركة المتجر». */
    @Transaction
    suspend fun loadStoreMovement(
        from: Long,
        to: Long,
    ): StoreMovementRaw =
        StoreMovementRaw(
            sales = getSalesBuckets(from, to),
            salesReturns = getSalesReturnBuckets(from, to),
            purchases = getPurchaseBuckets(from, to),
            purchaseReturns = getPurchaseReturnBuckets(from, to),
            expenses = getExpenseBuckets(from, to),
        )
}
