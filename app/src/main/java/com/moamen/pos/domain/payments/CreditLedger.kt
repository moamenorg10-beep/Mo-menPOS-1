package com.moamen.pos.domain.payments

/** فاتورة آجلة: [owed] الدين الأصلي بعد خصم ما ألغته المرتجعات. */
data class CreditInvoice(
    val orderId: Long,
    val createdAt: Long,
    val owed: Long,
)

data class CreditPayment(
    val id: Long,
    val createdAt: Long,
    val amount: Long,
)

/** حصة محفوظة أو جديدة من دفعة على فاتورة. */
data class PaymentShare(
    val paymentId: Long,
    val orderId: Long,
    val amount: Long,
)

/** [remaining] المتبقي لكل فاتورة، و[newShares] توزيع دفعات لم يُحفظ بعد (دفعات قديمة أو مبلغ تحرر بمرتجع). */
data class LedgerState(
    val remaining: Map<Long, Long>,
    val newShares: List<PaymentShare>,
)

/**
 * دفتر الآجل لعميل واحد (المرحلة 4ب). الحصص المحفوظة لا تُعدَّل أبداً (حركة مالية)؛ الإلغاء والمرتجع ينقصان
 * دين الفاتورة، فيُحسب من الحصة ما لا يتجاوز الدين ويعود الزائد رصيداً يُوزَّع على الأقدم.
 * [creditRefunds]: استرداد مرتجعات على حساب العميل، ينقص الأقدم أولاً دون حصة محفوظة.
 */
object CreditLedger {
    fun build(
        invoices: List<CreditInvoice>,
        payments: List<CreditPayment>,
        stored: List<PaymentShare>,
        creditRefunds: Long = 0L,
    ): LedgerState {
        val remaining = LinkedHashMap<Long, Long>()
        invoices.forEach { remaining[it.orderId] = it.owed.coerceAtLeast(0L) }
        val amounts = payments.associate { it.id to it.amount }
        val used = HashMap<Long, Long>()
        for (share in stored) {
            val left = remaining[share.orderId] ?: continue
            val available = (amounts[share.paymentId] ?: 0L) - (used[share.paymentId] ?: 0L)
            val effective = minOf(share.amount, left, available).coerceAtLeast(0L)
            remaining[share.orderId] = left - effective
            used[share.paymentId] = (used[share.paymentId] ?: 0L) + effective
        }
        val newShares = mutableListOf<PaymentShare>()
        val alreadyStored = stored.map { it.paymentId to it.orderId }.toSet()
        for (payment in payments.sortedWith(compareBy({ it.createdAt }, { it.id }))) {
            val free = payment.amount - (used[payment.id] ?: 0L)
            // زوج (دفعة، فاتورة) محفوظ سلفاً لا يتكرر
            val open = open(invoices, remaining).filterNot { (payment.id to it.orderId) in alreadyStored }
            for (share in CustomerPaymentAllocator.oldestFirst(free, open).shares) {
                newShares += PaymentShare(payment.id, share.orderId, share.amount)
                remaining[share.orderId] = remaining.getValue(share.orderId) - share.amount
            }
        }
        for (share in CustomerPaymentAllocator.oldestFirst(creditRefunds, open(invoices, remaining)).shares) {
            remaining[share.orderId] = remaining.getValue(share.orderId) - share.amount
        }
        return LedgerState(remaining, newShares)
    }

    fun open(
        invoices: List<CreditInvoice>,
        remaining: Map<Long, Long>,
    ): List<OpenInvoice> = invoices.map { OpenInvoice(it.orderId, it.createdAt, remaining[it.orderId] ?: 0L) }.filter { it.remaining > 0L }
}
