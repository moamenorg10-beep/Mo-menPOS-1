package com.moamen.pos

import com.moamen.pos.domain.payments.CreditInvoice
import com.moamen.pos.domain.payments.CreditLedger
import com.moamen.pos.domain.payments.CreditPayment
import com.moamen.pos.domain.payments.PaymentShare
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class CreditLedgerTest {
    private val two = listOf(CreditInvoice(1, 10, 100), CreditInvoice(2, 20, 100))

    @Test
    fun oldPaymentsWithoutSharesGoToOldestFirst() {
        val state = CreditLedger.build(two, listOf(CreditPayment(7, 30, 150)), emptyList())
        assertEquals(mapOf(1L to 0L, 2L to 50L), state.remaining)
        assertEquals(listOf(PaymentShare(7, 1, 100), PaymentShare(7, 2, 50)), state.newShares)
    }

    @Test
    fun manualChoiceIsKept() {
        val state = CreditLedger.build(two, listOf(CreditPayment(7, 30, 100)), listOf(PaymentShare(7, 2, 100)))
        assertEquals(mapOf(1L to 100L, 2L to 0L), state.remaining)
        assertTrue(state.newShares.isEmpty())
    }

    @Test
    fun cancelledInvoiceReleasesItsMoneyToTheOthers() {
        // الفاتورة 1 أُلغيت فخرجت من القائمة وبقيت حصتها المحفوظة
        val state = CreditLedger.build(listOf(two[1]), listOf(CreditPayment(7, 30, 100)), listOf(PaymentShare(7, 1, 100)))
        assertEquals(mapOf(2L to 0L), state.remaining)
    }

    @Test
    fun returnLowersDebtAndFreesTheExcess() {
        val invoices = listOf(CreditInvoice(1, 10, 40), two[1])
        val state = CreditLedger.build(invoices, listOf(CreditPayment(7, 30, 100)), listOf(PaymentShare(7, 1, 100)))
        assertEquals(mapOf(1L to 0L, 2L to 40L), state.remaining)
    }

    @Test
    fun refundToAccountReducesOldestWithoutStoredShare() {
        val state = CreditLedger.build(two, emptyList(), emptyList(), creditRefunds = 130)
        assertEquals(mapOf(1L to 0L, 2L to 70L), state.remaining)
        assertTrue(state.newShares.isEmpty())
    }

    @Test
    fun remainingAlwaysEqualsDebtMinusPayments() {
        val random = Random(4)
        repeat(2_000) {
            val invoices = List(random.nextInt(1, 6)) { CreditInvoice(it + 1L, it.toLong(), random.nextLong(1, 500)) }
            val debt = invoices.sumOf { it.owed }
            var left = debt
            val payments =
                List(random.nextInt(0, 5)) { index ->
                    val amount = if (left > 0) random.nextLong(1, left + 1) else 0L
                    left -= amount
                    CreditPayment(index + 1L, index.toLong(), amount)
                }
            var stored = emptyList<PaymentShare>()
            // دفعة بعد دفعة مع حفظ الحصص، كما يحدث في القاعدة
            for (count in 0..payments.size) {
                val state = CreditLedger.build(invoices, payments.take(count), stored)
                stored = stored + state.newShares
                assertEquals(debt - payments.take(count).sumOf { it.amount }, state.remaining.values.sum())
                assertTrue(state.remaining.values.all { it >= 0 })
            }
        }
    }
}
