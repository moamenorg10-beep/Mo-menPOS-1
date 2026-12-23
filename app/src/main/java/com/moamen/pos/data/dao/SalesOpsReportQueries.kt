package com.moamen.pos.data.dao

import androidx.room.Query
import androidx.room.Transaction
import com.moamen.pos.data.CashierSalesRow
import com.moamen.pos.data.ItemSalesRow
import com.moamen.pos.data.LegacyPaymentTotals
import com.moamen.pos.data.NamedAmountRow
import com.moamen.pos.data.OverrideRow
import com.moamen.pos.data.PaymentTypeSales
import com.moamen.pos.data.PromotionSalesRow
import com.moamen.pos.data.ShiftHandoverRow

private const val SOLD =
    "o.createdAt BETWEEN :from AND :to AND o.status != 'CANCELLED' AND o.deletedAt IS NULL " +
        "AND (:userId IS NULL OR o.userId = :userId)"
private const val LINE_AMOUNT = "((oi.quantity * oi.unitPrice + 500) / 1000 - oi.discountAmount)"

/** تقارير المبيعات حسب الكاشير وطريقة الدفع والصنف، والعروض والتجاوزات (المرحلة 6). */
interface SalesOpsReportQueries {
    @Query(
        "SELECT o.userId AS userId, MAX(u.displayName) AS name, COUNT(*) AS count, " +
            "COALESCE(SUM(o.totalAmount), 0) AS total, COALESCE(SUM(o.creditAmount), 0) AS credit, " +
            "COALESCE(SUM(o.discountAmount + COALESCE((SELECT SUM(oi.discountAmount) FROM order_items oi " +
            "WHERE oi.orderId = o.id AND oi.deletedAt IS NULL), 0)), 0) AS discount " +
            "FROM orders o LEFT JOIN users u ON u.id = o.userId WHERE " + SOLD +
            " GROUP BY o.userId ORDER BY total DESC",
    )
    suspend fun getSalesByCashier(
        from: Long,
        to: Long,
        userId: Long? = null,
    ): List<CashierSalesRow>

    @Query(
        "SELECT p.typeName AS name, COUNT(DISTINCT p.orderId) AS count, COALESCE(SUM(p.amount), 0) AS amount " +
            "FROM order_payments p JOIN orders o ON o.id = p.orderId WHERE " + SOLD +
            " AND p.deletedAt IS NULL AND p.accountingKind != 'CREDIT' GROUP BY p.typeName ORDER BY amount DESC",
    )
    suspend fun getPaymentLineTotals(
        from: Long,
        to: Long,
        userId: Long? = null,
    ): List<NamedAmountRow>

    /** فواتير بلا أسطر دفع (قديمة) من أعمدتها، والآجل من كل الفواتير. */
    @Query(
        "SELECT COALESCE(SUM(CASE WHEN hasLines THEN 0 ELSE " + REPORT_CASH_EXPR + " END), 0) AS cash, " +
            "COALESCE(SUM(CASE WHEN hasLines THEN 0 ELSE " + REPORT_CARD_EXPR + " END), 0) AS card, " +
            "COALESCE(SUM(CASE WHEN hasLines THEN 0 ELSE " + REPORT_QR_EXPR + " END), 0) AS qr, " +
            "COALESCE(SUM(creditAmount), 0) AS credit FROM (SELECT o.*, " +
            "EXISTS(SELECT 1 FROM order_payments p WHERE p.orderId = o.id AND p.deletedAt IS NULL) AS hasLines " +
            "FROM orders o WHERE " + SOLD + ")",
    )
    suspend fun getLegacyPaymentTotals(
        from: Long,
        to: Long,
        userId: Long? = null,
    ): LegacyPaymentTotals

    @Transaction
    suspend fun loadPaymentTypeSales(
        from: Long,
        to: Long,
        userId: Long? = null,
    ): PaymentTypeSales =
        PaymentTypeSales(
            lines = getPaymentLineTotals(from, to, userId),
            legacy = getLegacyPaymentTotals(from, to, userId),
        )

    @Query(
        "SELECT oi.productName AS name, SUM(oi.quantity) AS quantity, SUM(oi.discountAmount) AS discount, " +
            "SUM(" + LINE_AMOUNT + ") AS amount FROM order_items oi JOIN orders o ON o.id = oi.orderId " +
            "WHERE " + SOLD + " AND oi.deletedAt IS NULL GROUP BY oi.productId, oi.productName ORDER BY amount DESC",
    )
    suspend fun getSalesByProduct(
        from: Long,
        to: Long,
        userId: Long? = null,
    ): List<ItemSalesRow>

    @Query(
        "SELECT c.name AS name, SUM(oi.quantity) AS quantity, SUM(oi.discountAmount) AS discount, " +
            "SUM(" + LINE_AMOUNT + ") AS amount FROM order_items oi JOIN orders o ON o.id = oi.orderId " +
            "LEFT JOIN products pr ON pr.id = oi.productId LEFT JOIN categories c ON c.id = pr.categoryId " +
            "WHERE " + SOLD + " AND oi.deletedAt IS NULL GROUP BY c.id ORDER BY amount DESC",
    )
    suspend fun getSalesByCategory(
        from: Long,
        to: Long,
        userId: Long? = null,
    ): List<ItemSalesRow>

    @Query(
        "SELECT oi.promotionName AS name, COUNT(DISTINCT oi.orderId) AS invoices, SUM(oi.quantity) AS quantity, " +
            "SUM(oi.promotionDiscountAmount) AS discount, SUM(" + LINE_AMOUNT + ") AS amount " +
            "FROM order_items oi JOIN orders o ON o.id = oi.orderId WHERE " + SOLD +
            " AND oi.deletedAt IS NULL AND oi.promotionDiscountAmount > 0 " +
            "GROUP BY oi.promotionId, oi.promotionName ORDER BY discount DESC",
    )
    suspend fun getPromotionSales(
        from: Long,
        to: Long,
        userId: Long? = null,
    ): List<PromotionSalesRow>

    /** من سجل التدقيق (تجاوزات، تغيير أسعار، إعفاء ضريبة) مع تعديلات السعر وقت البيع من بنود الفواتير. */
    @Query(
        "SELECT createdAt, action, userName, details FROM audit_log " +
            "WHERE createdAt BETWEEN :from AND :to AND (:userId IS NULL OR userId = :userId) " +
            "AND action IN ('MANAGER_OVERRIDE', 'MANAGER_OVERRIDE_DENIED', 'PRICE_CHANGE', 'TAX_EXEMPT') " +
            "UNION ALL SELECT o.createdAt AS createdAt, 'SALE_PRICE_EDIT' AS `action`, u.displayName AS userName, " +
            "o.orderNumber || ' | ' || oi.productName || ' | ' || printf('%.2f', oi.originalUnitPrice / 100.0) || " +
            "' > ' || printf('%.2f', oi.unitPrice / 100.0) AS details " +
            "FROM order_items oi JOIN orders o ON o.id = oi.orderId LEFT JOIN users u ON u.id = o.userId " +
            "WHERE " + SOLD + " AND oi.deletedAt IS NULL AND oi.originalUnitPrice > 0 " +
            "AND oi.originalUnitPrice != oi.unitPrice ORDER BY createdAt DESC",
    )
    suspend fun getOverrideRows(
        from: Long,
        to: Long,
        userId: Long? = null,
    ): List<OverrideRow>

    /** تسليم الورديات: الورديات المغلقة في الفترة. */
    @Query(
        "SELECT shiftNumber, cashierName, startTime, endTime, openingCash, expectedCash, actualCash, " +
            "cashDifference AS difference FROM shifts " +
            "WHERE status = 'CLOSED' AND endTime BETWEEN :from AND :to ORDER BY endTime DESC",
    )
    suspend fun getShiftHandovers(
        from: Long,
        to: Long,
    ): List<ShiftHandoverRow>
}
