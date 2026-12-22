// دفتر الآجل لكل فاتورة (المرحلة 4ب). جزء من PosDao عبر CustomerDao.
package com.moamen.pos.data.dao

import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.moamen.pos.data.CustomerAmount
import com.moamen.pos.data.OrderPaymentSplit
import com.moamen.pos.data.ReturnSettlement
import com.moamen.pos.data.model.CustomerPaymentAllocation
import com.moamen.pos.domain.payments.CreditInvoice
import com.moamen.pos.domain.payments.CreditLedger
import com.moamen.pos.domain.payments.CreditPayment
import com.moamen.pos.domain.payments.CustomerPaymentAllocator
import com.moamen.pos.domain.payments.InvoiceShare
import com.moamen.pos.domain.payments.LedgerState
import com.moamen.pos.domain.payments.PaymentShare
import kotlinx.coroutines.flow.Flow

/** [totalAmount] هنا هو أقصى ما يُسترد (بلا تقريب لأعلى). */
data class CreditInvoiceRow(
    val orderId: Long,
    val orderUuid: String,
    val orderNumber: String,
    val customerId: Long,
    val createdAt: Long,
    val creditAmount: Long,
    val totalAmount: Long,
    val refunded: Long,
) {
    val owed: Long
        get() =
            creditAmount -
                OrderPaymentSplit.proportion(creditAmount, refunded, totalAmount).coerceIn(0L, creditAmount)
}

data class CreditPaymentRow(
    val id: Long,
    val uuid: String,
    val customerId: Long,
    val createdAt: Long,
    val amount: Long,
)

data class CustomerLedger(
    val invoices: List<CreditInvoiceRow>,
    val payments: List<CreditPaymentRow>,
    val state: LedgerState,
)

interface CreditLedgerDao {
    @Query(
        "SELECT o.id AS orderId, o.uuid AS orderUuid, o.orderNumber AS orderNumber, o.customerId AS customerId, " +
            "o.createdAt AS createdAt, o.creditAmount AS creditAmount, " +
            "o.totalAmount - MAX(o.roundingAdjustment, 0) AS totalAmount, " +
            "COALESCE(SUM(rt.totalRefundAmount), 0) AS refunded " +
            "FROM orders o LEFT JOIN return_transactions rt ON rt.orderId = o.id AND rt.deletedAt IS NULL " +
            "WHERE o.customerId IS NOT NULL AND o.creditAmount > 0 AND o.status != 'CANCELLED' " +
            "AND o.deletedAt IS NULL AND (:customerId IS NULL OR o.customerId = :customerId) GROUP BY o.id",
    )
    suspend fun getCreditInvoiceRows(customerId: Long?): List<CreditInvoiceRow>

    @Query(
        "SELECT id, uuid, customerId, createdAt, amount FROM customer_payments " +
            "WHERE deletedAt IS NULL AND (:customerId IS NULL OR customerId = :customerId)",
    )
    suspend fun getCreditPaymentRows(customerId: Long?): List<CreditPaymentRow>

    @Query(
        "SELECT a.customerPaymentId AS paymentId, a.orderId AS orderId, a.amount AS amount " +
            "FROM customer_payment_allocations a JOIN customer_payments p ON p.id = a.customerPaymentId " +
            "WHERE a.deletedAt IS NULL AND p.deletedAt IS NULL AND (:customerId IS NULL OR p.customerId = :customerId) " +
            "ORDER BY a.createdAt, a.id",
    )
    suspend fun getStoredShares(customerId: Long?): List<PaymentShare>

    @Query(
        "SELECT o.customerId AS customerId, COALESCE(SUM(rt.settledAmount), 0) AS amount " +
            "FROM return_transactions rt JOIN orders o ON o.id = rt.orderId " +
            "WHERE o.customerId IS NOT NULL AND rt.deletedAt IS NULL " +
            "AND rt.refundMethod COLLATE NOCASE IN (:methods) " +
            "AND (:customerId IS NULL OR o.customerId = :customerId) GROUP BY o.customerId",
    )
    suspend fun getLedgerCreditRefunds(
        customerId: Long?,
        methods: List<String>,
    ): List<CustomerAmount>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAllocation(allocation: CustomerPaymentAllocation)

    /** يتغير مع أي تعديل في جداول الدفتر الأربعة فيعيد الشاشات حسابه. */
    @Query(
        "SELECT (SELECT COUNT(*) + COALESCE(MAX(updatedAt), 0) FROM orders) + " +
            "(SELECT COUNT(*) FROM return_transactions) + (SELECT COUNT(*) FROM customer_payments) + " +
            "(SELECT COUNT(*) FROM customer_payment_allocations)",
    )
    fun observeLedgerChanges(): Flow<Long>

    /** [customerId] = null لكل العملاء. */
    @Transaction
    suspend fun loadLedgers(customerId: Long?): Map<Long, CustomerLedger> {
        val invoices = getCreditInvoiceRows(customerId).groupBy { it.customerId }
        val payments = getCreditPaymentRows(customerId).groupBy { it.customerId }
        val shares = getStoredShares(customerId)
        val refunds =
            getLedgerCreditRefunds(customerId, ReturnSettlement.CUSTOMER_CREDIT_METHODS.toList()).associate { it.customerId to it.amount }
        return invoices.mapValues { (id, rows) ->
            val paid = payments[id].orEmpty()
            val paymentIds = paid.map { it.id }.toSet()
            val state =
                CreditLedger.build(
                    rows.map { CreditInvoice(it.orderId, it.createdAt, it.owed) },
                    paid.map { CreditPayment(it.id, it.createdAt, it.amount) },
                    shares.filter { it.paymentId in paymentIds },
                    refunds[id] ?: 0L,
                )
            CustomerLedger(rows, paid, state)
        }
    }

    /** يحفظ حصصاً لدفعات العميل؛ uuid مشتق من الدفعة والفاتورة فلا تتكرر بين جهازين. */
    suspend fun saveShares(
        ledger: CustomerLedger,
        shares: List<PaymentShare>,
        now: Long,
    ) {
        val payments = ledger.payments.associateBy { it.id }
        val invoices = ledger.invoices.associateBy { it.orderId }
        for (share in shares) {
            val payment = payments[share.paymentId]
            val invoice = invoices[share.orderId]
            if (payment == null || invoice == null) continue
            insertAllocation(
                CustomerPaymentAllocation(
                    customerPaymentId = share.paymentId,
                    orderId = share.orderId,
                    amount = share.amount,
                    createdAt = now,
                    uuid = "alloc:${payment.uuid}:${invoice.orderUuid}",
                ),
            )
        }
    }

    /**
     * قبل تسجيل دفعة جديدة: يحفظ توزيع الدفعات القديمة (حتى لا تأخذ الجديدة مكانها) ثم يوزّع [amount] على الأقدم
     * من [chosenInvoices] أو من كل المفتوحة. null = اختيار غير صالح (فاتورة غير مفتوحة أو متبقيها لا يغطي المبلغ).
     */
    suspend fun planAllocation(
        customerId: Long,
        amount: Long,
        chosenInvoices: Set<Long>,
        now: Long,
    ): List<InvoiceShare>? {
        loadLedgers(customerId)[customerId]?.let { saveShares(it, it.state.newShares, now) }
        val ledger = loadLedgers(customerId)[customerId]
        val open =
            ledger
                ?.let { l -> CreditLedger.open(l.invoices.map { CreditInvoice(it.orderId, it.createdAt, it.owed) }, l.state.remaining) }
                .orEmpty()
        val chosen = open.filter { it.orderId in chosenInvoices }
        val invalid = chosenInvoices.isNotEmpty() && (chosen.size != chosenInvoices.size || chosen.sumOf { it.remaining } < amount)
        return if (invalid) {
            null
        } else {
            CustomerPaymentAllocator.oldestFirst(amount, if (chosenInvoices.isEmpty()) open else chosen).shares
        }
    }

    suspend fun saveAllocation(
        customerId: Long,
        paymentId: Long,
        shares: List<InvoiceShare>,
        now: Long,
    ) {
        val ledger = loadLedgers(customerId)[customerId] ?: return
        saveShares(ledger, shares.map { PaymentShare(paymentId, it.orderId, it.amount) }, now)
    }
}
