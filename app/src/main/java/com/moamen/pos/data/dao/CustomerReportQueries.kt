package com.moamen.pos.data.dao

import androidx.room.Query
import androidx.room.Transaction
import com.moamen.pos.data.CustomerInfoRow
import com.moamen.pos.data.CustomerItemRow
import com.moamen.pos.data.CustomerLedgerRaw
import com.moamen.pos.data.CustomerOrderRow
import com.moamen.pos.data.CustomerPaymentMovementRow
import com.moamen.pos.data.CustomerPaymentRow
import com.moamen.pos.data.CustomerReceivableRow
import com.moamen.pos.data.CustomerReceivablesRaw
import com.moamen.pos.data.CustomerReturnRow

interface CustomerReportQueries {
    // ---- المرحلة 3 (العملاء): استعلامات قراءة فقط، بلا تغيير في المخطط (انظر CustomerReportRows.kt) ----

    @Query("SELECT id AS customerId, name, phone, creditBalance AS storedBalance FROM customers WHERE id = :customerId LIMIT 1")
    suspend fun getCustomerInfoRow(customerId: Long): CustomerInfoRow?

    /** كل العملاء غير المحذوفين (الموقوف يُحذف منطقيًا فيُستثنى أيضًا) بنقاطهم ورصيدهم المخزَّن. */
    @Query(
        "SELECT id AS customerId, name, phone, points, creditBalance AS balance FROM customers " +
            "WHERE deletedAt IS NULL ORDER BY name",
    )
    suspend fun getCustomerReceivableRows(): List<CustomerReceivableRow>

    /** فواتير الفترة المرتبطة بعملاء مسجلين (بنفس تعريف إحصائيات التبويب القديم: كل فواتير الفترة غير المحذوفة). */
    @Query(
        "SELECT COUNT(*) FROM orders WHERE createdAt BETWEEN :from AND :to " +
            "AND customerId IS NOT NULL AND customerId > 0 AND deletedAt IS NULL",
    )
    suspend fun countCustomerLinkedOrders(
        from: Long,
        to: Long,
    ): Int

    /** لقطة قراءة واحدة متسقة لتقرير «ذمم العملاء». */
    @Transaction
    suspend fun loadCustomerReceivables(
        from: Long,
        to: Long,
    ): CustomerReceivablesRaw =
        CustomerReceivablesRaw(
            customers = getCustomerReceivableRows(),
            linkedOrders = countCustomerLinkedOrders(from, to),
        )

    /** فواتير عميل غير الملغاة من أول حركة حتى [to] (لحساب الرصيد قبل الفترة). */
    @Query(
        "SELECT id AS orderId, orderNumber, createdAt, totalAmount, taxAmount, discountAmount, deliveryFee, " +
            "cashPaid, cardPaid, qrPaid, creditAmount, paymentMethod FROM orders " +
            "WHERE customerId = :customerId AND status != 'CANCELLED' AND deletedAt IS NULL AND createdAt <= :to " +
            "ORDER BY createdAt, id",
    )
    suspend fun getCustomerLedgerOrders(
        customerId: Long,
        to: Long,
    ): List<CustomerOrderRow>

    /** مرتجعات فواتير عميل حتى [to] مع آجل الفاتورة وإجماليها (لحساب الدين الملغي). */
    @Query(
        "SELECT rt.id AS returnId, rt.returnNumber AS returnNumber, rt.orderId AS orderId, rt.orderNumber AS orderNumber, " +
            "rt.createdAt AS createdAt, rt.totalRefundAmount AS refundAmount, rt.settledAmount AS settledAmount, " +
            "rt.refundMethod AS refundMethod, rt.reason AS reason, o.creditAmount AS orderCredit, " +
            "o.totalAmount - MAX(o.roundingAdjustment, 0) AS orderTotal, " +
            "CASE WHEN o.status = 'CANCELLED' OR o.deletedAt IS NOT NULL THEN 1 ELSE 0 END AS orderVoided " +
            "FROM return_transactions rt JOIN orders o ON o.id = rt.orderId " +
            "WHERE o.customerId = :customerId AND rt.deletedAt IS NULL AND rt.createdAt <= :to " +
            "ORDER BY rt.createdAt, rt.id",
    )
    suspend fun getCustomerLedgerReturns(
        customerId: Long,
        to: Long,
    ): List<CustomerReturnRow>

    /** دفعات سداد عميل حتى [to]. */
    @Query(
        "SELECT id AS paymentId, createdAt, amount, method, note FROM customer_payments " +
            "WHERE customerId = :customerId AND deletedAt IS NULL AND createdAt <= :to ORDER BY createdAt, id",
    )
    suspend fun getCustomerLedgerPayments(
        customerId: Long,
        to: Long,
    ): List<CustomerPaymentRow>

    /** بنود فواتير عميل غير الملغاة في الفترة فقط. */
    @Query(
        "SELECT o.id AS orderId, oi.productId AS productId, oi.productName AS productName, oi.quantity AS quantity, " +
            "oi.unitPrice AS unitPrice, oi.discountAmount AS discountAmount " +
            "FROM orders o JOIN order_items oi ON oi.orderId = o.id " +
            "WHERE o.customerId = :customerId AND o.createdAt BETWEEN :from AND :to " +
            "AND o.status != 'CANCELLED' AND o.deletedAt IS NULL AND oi.deletedAt IS NULL " +
            "ORDER BY o.createdAt, o.id, oi.id",
    )
    suspend fun getCustomerLedgerItems(
        customerId: Long,
        from: Long,
        to: Long,
    ): List<CustomerItemRow>

    /** لقطة قراءة واحدة متسقة لكل تقارير «عميل محدد» (الفترة [from, to]). */
    @Transaction
    suspend fun loadCustomerLedger(
        customerId: Long,
        from: Long,
        to: Long,
    ): CustomerLedgerRaw =
        CustomerLedgerRaw(
            customer = getCustomerInfoRow(customerId),
            orders = getCustomerLedgerOrders(customerId, to),
            returns = getCustomerLedgerReturns(customerId, to),
            payments = getCustomerLedgerPayments(customerId, to),
            items = getCustomerLedgerItems(customerId, from, to),
        )

    /** دفعات سداد كل العملاء في الفترة، من الأقدم (حركة السداد). */
    @Query(
        "SELECT cp.id AS paymentId, cp.createdAt AS createdAt, cp.customerId AS customerId, c.name AS customerName, " +
            "cp.amount AS amount, cp.method AS method, cp.note AS note " +
            "FROM customer_payments cp JOIN customers c ON c.id = cp.customerId " +
            "WHERE cp.createdAt BETWEEN :from AND :to AND cp.deletedAt IS NULL ORDER BY cp.createdAt, cp.id",
    )
    suspend fun getCustomerPaymentRowsInRange(
        from: Long,
        to: Long,
    ): List<CustomerPaymentMovementRow>
}
