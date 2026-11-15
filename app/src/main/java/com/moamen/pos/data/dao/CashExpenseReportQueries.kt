package com.moamen.pos.data.dao

import androidx.room.Query
import androidx.room.Transaction
import com.moamen.pos.data.CardMovementRaw
import com.moamen.pos.data.CardMovementRow
import com.moamen.pos.data.CashMovementRaw
import com.moamen.pos.data.CashMovementRow
import com.moamen.pos.data.ExpenseReportRow

interface CashExpenseReportQueries {
    // الصندوق والمصروفات (المرحلة 6): كله قراءة فقط، والصفوف المحذوفة منطقيًا مستبعدة.
    // ------------------------------------------------------------------

    /** حركات الدرج النقدي في الفترة (كل أنواعها)، من الأقدم إلى الأحدث. */
    @Query(
        "SELECT ct.id AS txId, ct.timestamp AS timestamp, ct.type AS type, ct.category AS category, ct.amount AS amount, " +
            "ct.reason AS reason, u.displayName AS userName " +
            "FROM cash_transactions ct LEFT JOIN users u ON u.id = ct.userId " +
            "WHERE ct.deletedAt IS NULL AND ct.timestamp BETWEEN :from AND :to ORDER BY ct.timestamp, ct.id",
    )
    suspend fun getCashMovementRows(
        from: Long,
        to: Long,
    ): List<CashMovementRow>

    /** صافي حركات الدرج قبل [before]: الوارد (IN وSALE) ناقص الصادر (OUT). */
    @Query(
        "SELECT COALESCE(SUM(CASE WHEN type = 'OUT' THEN -amount ELSE amount END), 0) FROM cash_transactions " +
            "WHERE deletedAt IS NULL AND timestamp < :before",
    )
    suspend fun getCashBalanceBefore(before: Long): Long

    /** لقطة قراءة واحدة متسقة لتقرير «حركة الصندوق» (نقدًا). */
    @Transaction
    suspend fun loadCashMovement(
        from: Long,
        to: Long,
    ): CashMovementRaw =
        CashMovementRaw(
            openingBalance = getCashBalanceBefore(from),
            movements = getCashMovementRows(from, to),
        )

    /**
     * حركة البطاقة المشتقة في الفترة: الجزء المدفوع بالبطاقة من الفواتير (بتاريخ إنشائها، وتشمل الملغاة كما يبقى
     * بيعها النقدي في الدرج)، وإلغاؤها (بتاريخ الإلغاء)، ودفعات سداد العملاء بالبطاقة، والمرتجعات المردودة على البطاقة.
     */
    @Query(
        "SELECT * FROM (" +
            "SELECT 'SALE' AS kind, id AS refId, orderNumber AS number, customerName AS party, createdAt AS timestamp, " +
            "(" + REPORT_CARD_EXPR + ") AS amount FROM orders " +
            "WHERE deletedAt IS NULL AND createdAt BETWEEN :from AND :to " +
            "UNION ALL " +
            "SELECT 'SALE_CANCEL', id, orderNumber, customerName, COALESCE(cancelledAt, createdAt), " +
            "(" + REPORT_CARD_EXPR + ") FROM orders " +
            "WHERE deletedAt IS NULL AND status = 'CANCELLED' AND COALESCE(cancelledAt, createdAt) BETWEEN :from AND :to " +
            "UNION ALL " +
            "SELECT 'CUSTOMER_PAYMENT', cp.id, '', COALESCE(c.name, ''), cp.createdAt, cp.amount " +
            "FROM customer_payments cp LEFT JOIN customers c ON c.id = cp.customerId " +
            "WHERE cp.deletedAt IS NULL AND cp.method COLLATE NOCASE IN " + REPORT_CARD_METHODS + " " +
            "AND cp.createdAt BETWEEN :from AND :to " +
            "UNION ALL " +
            "SELECT 'RETURN_REFUND', id, returnNumber, customerName, createdAt, settledAmount FROM return_transactions " +
            "WHERE deletedAt IS NULL AND refundMethod COLLATE NOCASE IN " + REPORT_CARD_REFUND_METHODS + " " +
            "AND createdAt BETWEEN :from AND :to" +
            ") WHERE amount > 0 ORDER BY timestamp, kind, refId",
    )
    suspend fun getCardMovementRows(
        from: Long,
        to: Long,
    ): List<CardMovementRow>

    /** صافي حركة البطاقة المشتقة قبل [before] (بنفس تعريف [getCardMovementRows]: الوارد موجب والصادر سالب). */
    @Query(
        "SELECT COALESCE(SUM(delta), 0) FROM (" +
            "SELECT (" + REPORT_CARD_EXPR + ") AS delta FROM orders " +
            "WHERE deletedAt IS NULL AND createdAt < :before " +
            "UNION ALL " +
            "SELECT -(" + REPORT_CARD_EXPR + ") FROM orders " +
            "WHERE deletedAt IS NULL AND status = 'CANCELLED' AND COALESCE(cancelledAt, createdAt) < :before " +
            "UNION ALL " +
            "SELECT cp.amount FROM customer_payments cp " +
            "WHERE cp.deletedAt IS NULL AND cp.method COLLATE NOCASE IN " + REPORT_CARD_METHODS + " AND cp.createdAt < :before " +
            "UNION ALL " +
            "SELECT -settledAmount FROM return_transactions " +
            "WHERE deletedAt IS NULL AND settledAmount > 0 AND refundMethod COLLATE NOCASE IN " + REPORT_CARD_REFUND_METHODS + " " +
            "AND createdAt < :before)",
    )
    suspend fun getCardBalanceBefore(before: Long): Long

    /** لقطة قراءة واحدة متسقة لتقرير «حركة الصندوق» (بطاقة). */
    @Transaction
    suspend fun loadCardMovement(
        from: Long,
        to: Long,
    ): CardMovementRaw =
        CardMovementRaw(
            openingBalance = getCardBalanceBefore(from),
            movements = getCardMovementRows(from, to),
        )

    /** مصروفات الفترة غير المحذوفة، من الأقدم؛ مجموعها = expensesTotal في ملخص الأرباح. أساس تقارير المصروفات الخمسة. */
    @Query(
        "SELECT e.id AS expenseId, e.date AS date, e.title AS title, e.category AS category, e.amount AS amount, " +
            "e.notes AS notes, u.displayName AS userName, s.name AS supplierName FROM expenses e " +
            "LEFT JOIN users u ON u.id = e.userId LEFT JOIN suppliers s ON s.id = e.supplierId " +
            "WHERE e.date BETWEEN :from AND :to AND e.deletedAt IS NULL ORDER BY e.date, e.id",
    )
    suspend fun getExpenseReportRows(
        from: Long,
        to: Long,
    ): List<ExpenseReportRow>

    // ------------------------------------------------------------------
}
