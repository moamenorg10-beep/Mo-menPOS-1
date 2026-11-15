package com.moamen.pos

import com.moamen.pos.data.ReturnSettlement
import com.moamen.pos.data.model.ReturnTransaction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** المرحلة 7-د: منطق التسوية النقي (بلا قاعدة بيانات). المبالغ بالقرش. */
class ReturnSettlementTest {
    private fun ret(
        method: String,
        total: Long,
        settled: Long = total,
    ) = ReturnTransaction(
        returnNumber = "R-$method-$total",
        orderId = 1L,
        orderNumber = "O-1",
        totalRefundAmount = total,
        refundMethod = method,
        settledAmount = settled,
    )

    @Test
    fun creditReversal_isProportionalToTheReturnedShare() {
        // فاتورة 4000 منها آجل 2000
        assertEquals(1000L, ReturnSettlement.creditReversal(2000L, 4000L, 0L, 2000L))
        assertEquals(2000L, ReturnSettlement.creditReversal(2000L, 4000L, 0L, 4000L))
        assertEquals(1000L, ReturnSettlement.creditReversal(2000L, 4000L, 2000L, 2000L))
    }

    @Test
    fun creditReversal_isZeroWithoutCreditAmountTotalOrRefund() {
        assertEquals(0L, ReturnSettlement.creditReversal(0L, 4000L, 0L, 2000L))
        assertEquals(0L, ReturnSettlement.creditReversal(2000L, 0L, 0L, 2000L))
        assertEquals(0L, ReturnSettlement.creditReversal(2000L, 4000L, 0L, 0L))
    }

    @Test
    fun creditReversal_overSeveralReturnsSumsToTheExactCreditShare() {
        // آجل 1000 من فاتورة 6000 يُرجَع على ثلاث دفعات 2000: التقريب لا يتراكم ولا يضيع قرش
        val reversals = mutableListOf<Long>()
        var previouslyRefunded = 0L
        repeat(3) {
            reversals += ReturnSettlement.creditReversal(1000L, 6000L, previouslyRefunded, 2000L)
            previouslyRefunded += 2000L
        }
        assertEquals(listOf(333L, 333L, 334L), reversals)
        assertEquals(1000L, reversals.sum())
    }

    @Test
    fun settledAmount_isTheRefundMinusTheCancelledCredit() {
        assertEquals(1667L, ReturnSettlement.settledAmount(2000L, 333L))
        assertEquals(0L, ReturnSettlement.settledAmount(2000L, 2000L))
    }

    @Test
    fun refundMethods_areClassifiedIgnoringCaseAndLanguage() {
        listOf("CASH", "نقدي", "نقد", "cash").forEach { assertTrue(it, ReturnSettlement.isCashRefund(it)) }
        listOf("رصيد عميل", "CUSTOMER_CREDIT", "customer_credit").forEach {
            assertTrue(it, ReturnSettlement.isCustomerCreditRefund(it))
        }
        assertFalse(ReturnSettlement.isCashRefund("بطاقة بنكية"))
        assertFalse(ReturnSettlement.isCashRefund("رصيد عميل"))
        assertFalse(ReturnSettlement.isCustomerCreditRefund("نقدي"))
    }

    @Test
    fun cashRefundsOf_countsOnlyTheSettledAmountOfCashReturns() {
        val returns =
            listOf(
                ret("نقدي", total = 4000L, settled = 2000L), // 2000 خرجت من الدرج
                ret("CASH", total = 1000L), // 1000 خرجت من الدرج
                ret("بطاقة بنكية", total = 3000L), // لا أثر على الدرج
                ret("رصيد عميل", total = 5000L, settled = 0L), // لا أثر على الدرج
            )
        assertEquals(3000L, ReturnSettlement.cashRefundsOf(returns))
    }

    @Test
    fun returnTransaction_settledAmountDefaultsToTheFullRefund() {
        assertEquals(4000L, ret("نقدي", total = 4000L).settledAmount)
    }
}
