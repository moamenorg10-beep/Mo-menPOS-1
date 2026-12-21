package com.moamen.pos.domain.payments

/** فاتورة آجلة مفتوحة: [remaining] المتبقي عليها بالقرش، و[createdAt] لترتيب الأقدم أولاً. */
data class OpenInvoice(
    val orderId: Long,
    val createdAt: Long,
    val remaining: Long,
)

data class InvoiceShare(
    val orderId: Long,
    val amount: Long,
)

/** نتيجة التوزيع: حصص الفواتير، و[unallocated] ما زاد عن المتبقي (يبقى رصيداً للعميل ولا يضيع). */
data class AllocationResult(
    val shares: List<InvoiceShare>,
    val unallocated: Long,
)

enum class InvalidAllocation { NON_POSITIVE_SHARE, DUPLICATE_INVOICE, UNKNOWN_INVOICE, EXCEEDS_REMAINING, EXCEEDS_PAYMENT }

sealed interface ManualAllocation {
    data class Ok(
        val result: AllocationResult,
    ) : ManualAllocation

    data class Invalid(
        val reason: InvalidAllocation,
    ) : ManualAllocation
}

enum class InvoicePayStatus { PAID, PARTIAL, UNPAID }

/**
 * توزيع سداد العميل على فواتيره الآجلة (المرحلة 4ب): تلقائي على الأقدم أولاً، أو يدوي باختيار الفواتير.
 * في الحالتين: مجموع الحصص + [AllocationResult.unallocated] = الدفعة تماماً، ولا حصة تتجاوز متبقي فاتورتها.
 * الرصيد الإجمالي `creditBalance` يبقى مصدر الحساب؛ هذا التوزيع يُبنى فوقه ويُطابَق معه عند التسوية.
 */
object CustomerPaymentAllocator {
    fun oldestFirst(
        payment: Long,
        invoices: List<OpenInvoice>,
    ): AllocationResult {
        var left = payment.coerceAtLeast(0L)
        val shares = mutableListOf<InvoiceShare>()
        for (invoice in invoices.filter { it.remaining > 0L }.sortedWith(compareBy({ it.createdAt }, { it.orderId }))) {
            if (left <= 0L) break
            val amount = minOf(left, invoice.remaining)
            shares += InvoiceShare(invoice.orderId, amount)
            left -= amount
        }
        return AllocationResult(shares, left)
    }

    fun manual(
        payment: Long,
        requested: List<InvoiceShare>,
        invoices: List<OpenInvoice>,
    ): ManualAllocation {
        val reason = firstProblem(payment, requested, invoices.filter { it.remaining > 0L }.associateBy { it.orderId })
        val total = requested.sumOf { it.amount }
        return if (reason != null) {
            ManualAllocation.Invalid(reason)
        } else {
            ManualAllocation.Ok(AllocationResult(requested, payment.coerceAtLeast(0L) - total))
        }
    }

    /** حالة الفاتورة من الجزء الآجل ([creditAmount]) وما تبقى عليه ([remaining]). */
    fun status(
        creditAmount: Long,
        remaining: Long,
    ): InvoicePayStatus =
        when {
            creditAmount <= 0L || remaining <= 0L -> InvoicePayStatus.PAID
            remaining >= creditAmount -> InvoicePayStatus.UNPAID
            else -> InvoicePayStatus.PARTIAL
        }

    private fun firstProblem(
        payment: Long,
        requested: List<InvoiceShare>,
        open: Map<Long, OpenInvoice>,
    ): InvalidAllocation? =
        when {
            requested.any { it.amount <= 0L } -> InvalidAllocation.NON_POSITIVE_SHARE
            requested.map { it.orderId }.toSet().size != requested.size -> InvalidAllocation.DUPLICATE_INVOICE
            requested.any { it.orderId !in open } -> InvalidAllocation.UNKNOWN_INVOICE
            requested.any { it.amount > open.getValue(it.orderId).remaining } -> InvalidAllocation.EXCEEDS_REMAINING
            requested.sumOf { it.amount } > payment -> InvalidAllocation.EXCEEDS_PAYMENT
            else -> null
        }
}
