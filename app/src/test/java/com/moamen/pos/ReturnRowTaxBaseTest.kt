package com.moamen.pos

import com.moamen.pos.data.SalesReturnRow
import org.junit.Assert.assertEquals
import org.junit.Test

/** أساس المرتجع بدون ضريبة في التقارير: من لقطة ضريبة المرتجع إن وُجدت، وإلا بالتوزيع النسبي القديم. */
class ReturnRowTaxBaseTest {
    @Test
    fun returnRowBaseUsesSnapshotTaxWhenPresentElseProportional() {
        val withSnapshot =
            SalesReturnRow(refund = 11400L, orderTotal = 11900L, orderDeliveryFee = 500L, orderTax = 1400L, refundTax = 1400L)
        assertEquals(10000L, withSnapshot.baseExcludingTax)
        val legacy = SalesReturnRow(refund = 11400L, orderTotal = 11400L, orderDeliveryFee = 0L, orderTax = 1400L)
        assertEquals(10000L, legacy.baseExcludingTax)
        assertEquals(500L, SalesReturnRow(refund = 500L, orderTotal = null, orderDeliveryFee = null, orderTax = null).baseExcludingTax)
    }
}
