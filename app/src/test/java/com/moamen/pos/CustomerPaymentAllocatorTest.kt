package com.moamen.pos

import com.moamen.pos.domain.payments.AllocationResult
import com.moamen.pos.domain.payments.CustomerPaymentAllocator
import com.moamen.pos.domain.payments.InvalidAllocation
import com.moamen.pos.domain.payments.InvoicePayStatus
import com.moamen.pos.domain.payments.InvoiceShare
import com.moamen.pos.domain.payments.ManualAllocation
import com.moamen.pos.domain.payments.OpenInvoice
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/** توزيع سداد الآجل (المرحلة 4ب): الأقدم أولاً أو يدوي، ولا يضيع قرش. */
class CustomerPaymentAllocatorTest {
    private val invoices =
        listOf(
            OpenInvoice(3L, 3000L, 300L),
            OpenInvoice(1L, 1000L, 500L),
            OpenInvoice(2L, 2000L, 400L),
        )

    @Test
    fun theOldestInvoiceIsSettledFirstAndTheLastOneMayBePartial() {
        val result = CustomerPaymentAllocator.oldestFirst(700L, invoices)
        assertEquals(AllocationResult(listOf(InvoiceShare(1L, 500L), InvoiceShare(2L, 200L)), 0L), result)
    }

    @Test
    fun anExcessPaymentStaysUnallocatedInsteadOfBeingLost() {
        val result = CustomerPaymentAllocator.oldestFirst(1500L, invoices)
        assertEquals(1200L, result.shares.sumOf { it.amount })
        assertEquals(300L, result.unallocated)
    }

    @Test
    fun invoicesWithNothingLeftAndNonPositivePaymentsAllocateNothing() {
        val paidUp = listOf(OpenInvoice(1L, 1L, 0L), OpenInvoice(2L, 2L, -5L))
        assertEquals(AllocationResult(emptyList(), 100L), CustomerPaymentAllocator.oldestFirst(100L, paidUp))
        assertEquals(AllocationResult(emptyList(), 0L), CustomerPaymentAllocator.oldestFirst(0L, invoices))
        assertEquals(AllocationResult(emptyList(), 0L), CustomerPaymentAllocator.oldestFirst(-50L, invoices))
    }

    @Test
    fun sameDateInvoicesAreOrderedByNumber() {
        val tied = listOf(OpenInvoice(8L, 100L, 50L), OpenInvoice(4L, 100L, 50L))
        assertEquals(listOf(4L, 8L), CustomerPaymentAllocator.oldestFirst(60L, tied).shares.map { it.orderId })
    }

    @Test
    fun aValidManualChoiceKeepsTheRemainderUnallocated() {
        val result = CustomerPaymentAllocator.manual(600L, listOf(InvoiceShare(2L, 400L), InvoiceShare(3L, 100L)), invoices)
        assertEquals(ManualAllocation.Ok(AllocationResult(listOf(InvoiceShare(2L, 400L), InvoiceShare(3L, 100L)), 100L)), result)
    }

    private fun reason(
        payment: Long,
        vararg shares: InvoiceShare,
    ) = (CustomerPaymentAllocator.manual(payment, shares.toList(), invoices) as ManualAllocation.Invalid).reason

    @Test
    fun invalidManualChoicesAreRejectedWithTheirReason() {
        assertEquals(InvalidAllocation.NON_POSITIVE_SHARE, reason(500L, InvoiceShare(1L, 0L)))
        assertEquals(InvalidAllocation.DUPLICATE_INVOICE, reason(500L, InvoiceShare(1L, 10L), InvoiceShare(1L, 20L)))
        assertEquals(InvalidAllocation.UNKNOWN_INVOICE, reason(500L, InvoiceShare(99L, 10L)))
        assertEquals(InvalidAllocation.EXCEEDS_REMAINING, reason(900L, InvoiceShare(3L, 301L)))
        assertEquals(InvalidAllocation.EXCEEDS_PAYMENT, reason(100L, InvoiceShare(1L, 60L), InvoiceShare(2L, 50L)))
    }

    @Test
    fun statusFollowsTheRemainingCreditOfTheInvoice() {
        assertEquals(InvoicePayStatus.UNPAID, CustomerPaymentAllocator.status(1000L, 1000L))
        assertEquals(InvoicePayStatus.PARTIAL, CustomerPaymentAllocator.status(1000L, 1L))
        assertEquals(InvoicePayStatus.PAID, CustomerPaymentAllocator.status(1000L, 0L))
        assertEquals(InvoicePayStatus.PAID, CustomerPaymentAllocator.status(0L, 0L))
    }

    @Test
    fun randomPaymentsNeverLoseOrInventAnAmount() {
        val random = Random(11)
        repeat(500) {
            val open = List(random.nextInt(0, 7)) { OpenInvoice(it + 1L, random.nextLong(0, 50), random.nextLong(-10, 1000)) }
            val payment = random.nextLong(-100, 4000)
            val result = CustomerPaymentAllocator.oldestFirst(payment, open)
            assertEquals(payment.coerceAtLeast(0L), result.shares.sumOf { it.amount } + result.unallocated)
            assertTrue(result.shares.all { s -> s.amount > 0L && s.amount <= open.first { it.orderId == s.orderId }.remaining })
            // لا فاتورة أحدث تأخذ شيئاً قبل أن تُسدَّد الأقدم منها بالكامل
            val paid = result.shares.associate { it.orderId to it.amount }
            val remainingAfter = open.filter { it.remaining > 0L }.associate { it.orderId to it.remaining - (paid[it.orderId] ?: 0L) }
            val sorted = open.filter { it.remaining > 0L }.sortedWith(compareBy({ it.createdAt }, { it.orderId }))
            val firstUnpaid = sorted.indexOfFirst { remainingAfter.getValue(it.orderId) > 0L }
            if (firstUnpaid >= 0) {
                assertTrue(sorted.drop(firstUnpaid + 1).all { o -> result.shares.none { it.orderId == o.orderId } })
            }
        }
    }
}
