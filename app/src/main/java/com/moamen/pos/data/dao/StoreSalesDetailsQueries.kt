package com.moamen.pos.data.dao

import androidx.room.Query
import androidx.room.Transaction
import com.moamen.pos.data.CancelledOrderRow
import com.moamen.pos.data.CreditOrderRow
import com.moamen.pos.data.CustomerTaxRow
import com.moamen.pos.data.DiscountOrderRow
import com.moamen.pos.data.TaxByItemRaw
import com.moamen.pos.data.TaxItemRow

interface StoreSalesDetailsQueries :
    ReportPeriodQueries,
    CreditLedgerDao {
    /** فواتير غير ملغاة فيها خصم (على الفاتورة أو على بنودها)، من الأحدث. مجموعها = discounts في FinancialSummary. */
    @Query(
        "SELECT * FROM (SELECT o.id AS orderId, o.orderNumber AS orderNumber, o.createdAt AS createdAt, " +
            "o.customerName AS customerName, o.discountAmount AS orderDiscount, " +
            "COALESCE((SELECT SUM(oi.discountAmount) FROM order_items oi " +
            "WHERE oi.orderId = o.id AND oi.deletedAt IS NULL), 0) AS itemDiscount, " +
            "COALESCE((SELECT SUM(oi.promotionDiscountAmount) FROM order_items oi " +
            "WHERE oi.orderId = o.id AND oi.deletedAt IS NULL), 0) AS promotionDiscount, " +
            "COALESCE((SELECT SUM(oi.customerDiscountAmount) FROM order_items oi " +
            "WHERE oi.orderId = o.id AND oi.deletedAt IS NULL), 0) AS customerDiscount " +
            "FROM orders o WHERE o.createdAt BETWEEN :from AND :to AND o.status != 'CANCELLED' AND o.deletedAt IS NULL " +
            "AND (:userId IS NULL OR o.userId = :userId)) " +
            "WHERE orderDiscount + itemDiscount > 0 ORDER BY createdAt DESC",
    )
    suspend fun getDiscountOrders(
        from: Long,
        to: Long,
        userId: Long? = null,
    ): List<DiscountOrderRow>

    /** فواتير غير ملغاة فيها جزء آجل (بتعريف creditSales في FinancialSummary). */
    @Query(
        "SELECT id AS orderId, orderNumber, createdAt, customerName, totalAmount, creditAmount FROM orders " +
            "WHERE createdAt BETWEEN :from AND :to AND status != 'CANCELLED' AND deletedAt IS NULL " +
            "AND (:userId IS NULL OR userId = :userId) AND creditAmount > 0 ORDER BY createdAt DESC",
    )
    suspend fun getCreditOrders(
        from: Long,
        to: Long,
        userId: Long? = null,
    ): List<CreditOrderRow>

    /** فواتير المبيعات الملغاة بتاريخ إنشائها (كما في cancelledSalesValue) مع السبب ومن ألغاها. */
    @Query(
        "SELECT o.orderNumber AS orderNumber, o.createdAt AS createdAt, o.customerName AS customerName, " +
            "o.totalAmount AS totalAmount, o.cancelledAt AS cancelledAt, o.cancelReason AS cancelReason, " +
            "u.displayName AS cancelledByName FROM orders o LEFT JOIN users u ON u.id = o.cancelledBy " +
            "WHERE o.createdAt BETWEEN :from AND :to AND o.status = 'CANCELLED' AND o.deletedAt IS NULL " +
            "AND (:userId IS NULL OR o.userId = :userId) ORDER BY o.createdAt DESC",
    )
    suspend fun getCancelledOrders(
        from: Long,
        to: Long,
        userId: Long? = null,
    ): List<CancelledOrderRow>

    /** بنود الفواتير غير الملغاة ذات الضريبة: لقطة البند إن وُجدت، وإلا تُوزَّع ضريبة الفاتورة القديمة عليها. */
    @Query(
        "SELECT o.id AS orderId, o.taxAmount AS orderTax, oi.productId AS productId, oi.productName AS productName, " +
            "oi.quantity AS quantity, oi.unitPrice AS unitPrice, oi.discountAmount AS discountAmount, " +
            "oi.taxKind AS taxKind, oi.taxNetAmount AS taxNetAmount, oi.taxAmount AS itemTax " +
            "FROM orders o JOIN order_items oi ON oi.orderId = o.id " +
            "WHERE o.createdAt BETWEEN :from AND :to AND o.status != 'CANCELLED' AND o.deletedAt IS NULL " +
            "AND oi.deletedAt IS NULL AND o.taxAmount > 0 AND (:userId IS NULL OR o.userId = :userId) ORDER BY o.id, oi.id",
    )
    suspend fun getTaxItemRows(
        from: Long,
        to: Long,
        userId: Long? = null,
    ): List<TaxItemRow>

    /** لقطة قراءة واحدة متسقة لتقرير «إجمالي الضرائب حسب الصنف». */
    @Transaction
    suspend fun loadTaxByItem(
        from: Long,
        to: Long,
        userId: Long? = null,
    ): TaxByItemRaw {
        val rows = getTaxItemRows(from, to, userId)
        val salesTax = if (userId == null) getSalesTotals(from, to).tax else getSalesTaxOfCashier(from, to, userId)
        return TaxByItemRaw(rows = rows, salesTax = salesTax)
    }

    @Query(
        "SELECT COALESCE(SUM(taxAmount), 0) FROM orders WHERE createdAt BETWEEN :from AND :to " +
            "AND status != 'CANCELLED' AND deletedAt IS NULL AND userId = :userId",
    )
    suspend fun getSalesTaxOfCashier(
        from: Long,
        to: Long,
        userId: Long,
    ): Long

    /** ضريبة المبيعات لكل عميل (الفواتير غير الملغاة ذات الضريبة). الأعلى ضريبة أولاً. */
    @Query(
        "SELECT o.customerId AS customerId, COALESCE(MAX(c.name), MAX(o.customerName)) AS customerName, " +
            "COUNT(*) AS ordersCount, COALESCE(SUM(o.totalAmount), 0) AS total, COALESCE(SUM(o.taxAmount), 0) AS tax " +
            "FROM orders o LEFT JOIN customers c ON c.id = o.customerId " +
            "WHERE o.createdAt BETWEEN :from AND :to AND o.status != 'CANCELLED' AND o.deletedAt IS NULL " +
            "AND (:userId IS NULL OR o.userId = :userId) GROUP BY o.customerId HAVING SUM(o.taxAmount) > 0 ORDER BY tax DESC, customerName",
    )
    suspend fun getTaxByCustomer(
        from: Long,
        to: Long,
        userId: Long? = null,
    ): List<CustomerTaxRow>
}
