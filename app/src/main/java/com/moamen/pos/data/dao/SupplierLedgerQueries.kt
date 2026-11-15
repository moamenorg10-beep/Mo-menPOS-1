package com.moamen.pos.data.dao

import androidx.room.Query
import androidx.room.Transaction
import com.moamen.pos.data.SupplierCancelRefundRow
import com.moamen.pos.data.SupplierInfoRow
import com.moamen.pos.data.SupplierInvoiceRow
import com.moamen.pos.data.SupplierItemRow
import com.moamen.pos.data.SupplierLedgerRaw
import com.moamen.pos.data.SupplierPaymentMovementRow
import com.moamen.pos.data.SupplierPaymentRow
import com.moamen.pos.data.SupplierReturnRow

interface SupplierLedgerQueries {
    @Query("SELECT id AS supplierId, name, phone, balance AS storedBalance FROM suppliers WHERE id = :supplierId LIMIT 1")
    suspend fun getSupplierInfoRow(supplierId: Long): SupplierInfoRow?

    /** فواتير مورد غير الملغاة من أول حركة حتى [to] (لحساب الرصيد قبل الفترة). */
    @Query(
        "SELECT id AS invoiceId, invoiceNumber, createdAt, totalAmount, paidAmount, paymentType FROM purchase_invoices " +
            "WHERE supplierId = :supplierId AND paymentStatus != 'CANCELLED' AND deletedAt IS NULL AND createdAt <= :to " +
            "ORDER BY createdAt, id",
    )
    suspend fun getSupplierLedgerInvoices(
        supplierId: Long,
        to: Long,
    ): List<SupplierInvoiceRow>

    /** مرتجعات المشتريات لمورد حتى [to]. */
    @Query(
        "SELECT id AS returnId, returnNumber, invoiceNumber, createdAt, totalAmount AS amount, refundMethod, reason " +
            "FROM purchase_return_transactions " +
            "WHERE supplierId = :supplierId AND deletedAt IS NULL AND createdAt <= :to ORDER BY createdAt, id",
    )
    suspend fun getSupplierLedgerReturns(
        supplierId: Long,
        to: Long,
    ): List<SupplierReturnRow>

    /** دفعات سداد مورد حتى [to]: حركات الصندوق الخارجة بفئة SUPPLIER_PAYMENT ومرجعها المورد. */
    @Query(
        "SELECT id AS paymentId, timestamp AS createdAt, amount, reason FROM cash_transactions " +
            "WHERE category = 'SUPPLIER_PAYMENT' AND type = 'OUT' AND refId = :supplierId " +
            "AND deletedAt IS NULL AND timestamp <= :to ORDER BY timestamp, id",
    )
    suspend fun getSupplierLedgerPayments(
        supplierId: Long,
        to: Long,
    ): List<SupplierPaymentRow>

    /** ما رُدّ نقدًا من المورد عند إلغاء فواتير مدفوعة نقدًا (حتى [to])؛ لا يمس رصيده لأن الفاتورة كلها تُستبعد. */
    @Query(
        "SELECT id AS invoiceId, invoiceNumber, COALESCE(cancelledAt, createdAt) AS refundedAt, paidAmount AS amount " +
            "FROM purchase_invoices WHERE supplierId = :supplierId AND paymentStatus = 'CANCELLED' AND deletedAt IS NULL " +
            "AND paidAmount > 0 AND paymentType COLLATE NOCASE IN " + REPORT_CASH_METHODS + " " +
            "AND COALESCE(cancelledAt, createdAt) <= :to ORDER BY COALESCE(cancelledAt, createdAt), id",
    )
    suspend fun getSupplierCancelRefunds(
        supplierId: Long,
        to: Long,
    ): List<SupplierCancelRefundRow>

    /** بنود فواتير مورد غير الملغاة في الفترة فقط. */
    @Query(
        "SELECT p.id AS invoiceId, pi.stockItemId AS stockItemId, pi.itemName AS itemName, pi.unit AS unit, " +
            "pi.quantity AS quantity, pi.totalCost AS totalCost " +
            "FROM purchase_invoices p JOIN purchase_items pi ON pi.purchaseInvoiceId = p.id " +
            "WHERE p.supplierId = :supplierId AND p.createdAt BETWEEN :from AND :to " +
            "AND p.paymentStatus != 'CANCELLED' AND p.deletedAt IS NULL AND pi.deletedAt IS NULL " +
            "ORDER BY p.createdAt, p.id, pi.id",
    )
    suspend fun getSupplierLedgerItems(
        supplierId: Long,
        from: Long,
        to: Long,
    ): List<SupplierItemRow>

    /** لقطة قراءة واحدة متسقة لكل تقارير «مورد محدد» (الفترة [from, to]). */
    @Transaction
    suspend fun loadSupplierLedger(
        supplierId: Long,
        from: Long,
        to: Long,
    ): SupplierLedgerRaw =
        SupplierLedgerRaw(
            supplier = getSupplierInfoRow(supplierId),
            invoices = getSupplierLedgerInvoices(supplierId, to),
            returns = getSupplierLedgerReturns(supplierId, to),
            payments = getSupplierLedgerPayments(supplierId, to),
            cancelRefunds = getSupplierCancelRefunds(supplierId, to),
            items = getSupplierLedgerItems(supplierId, from, to),
        )

    /** دفعات سداد كل الموردين في الفترة، من الأقدم (حركة السداد). */
    @Query(
        "SELECT ct.id AS paymentId, ct.timestamp AS createdAt, ct.refId AS supplierId, COALESCE(s.name, '') AS supplierName, " +
            "ct.amount AS amount, ct.reason AS reason " +
            "FROM cash_transactions ct LEFT JOIN suppliers s ON s.id = ct.refId " +
            "WHERE ct.category = 'SUPPLIER_PAYMENT' AND ct.type = 'OUT' AND ct.deletedAt IS NULL " +
            "AND ct.timestamp BETWEEN :from AND :to ORDER BY ct.timestamp, ct.id",
    )
    suspend fun getSupplierPaymentRowsInRange(
        from: Long,
        to: Long,
    ): List<SupplierPaymentMovementRow>
}
