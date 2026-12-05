package com.moamen.pos

import com.moamen.pos.data.RefundCalculator
import com.moamen.pos.data.model.Order
import com.moamen.pos.data.model.OrderItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

/** المرتجع يسترد بلقطة الضريبة المحفوظة وقت البيع (لا بنسبة اليوم) بفرق تراكمي، والفاتورة القديمة تبقى نسبية. */
class RefundTaxSnapshotTest {
    private fun snapshotItem(
        id: Long,
        qtyMilli: Long,
        net: Long,
        tax: Long,
    ) = OrderItem(
        id = id,
        orderId = 1L,
        productId = id,
        productName = "p$id",
        quantity = qtyMilli,
        unitPrice = (net + tax) * 1000 / qtyMilli,
        taxKind = "PERCENT",
        taxValue = 1400L,
        taxName = "VAT",
        taxNetAmount = net,
        taxAmount = tax,
    )

    private val order = Order(orderNumber = "T-1", totalAmount = 11401L + 500L, taxAmount = 1400L, deliveryFee = 500L)

    @Test
    fun successiveSingleUnitReturnsRefundExactlyTheSale() {
        val item = snapshotItem(1L, 3000L, 10001L, 1400L)
        var returned = 0L
        var refundTotal = 0L
        var taxTotal = 0L
        val already = mutableMapOf<Long, Long>()
        repeat(3) {
            val amount = RefundCalculator.calculate(order, listOf(item), mapOf(1L to 1000L), already)
            taxTotal += RefundCalculator.refundTax(order, item, 1000L, amount, already)
            refundTotal += amount
            returned += 1000L
            already[1L] = returned
        }
        assertEquals(11401L, refundTotal)
        assertEquals(1400L, taxTotal)
    }

    @Test
    fun refundIgnoresAnyCurrentRate_onlyTheSnapshotCounts() {
        // نفس اللقطة تعطي نفس الاسترداد مهما كانت نسبة اليوم؛ الحساب لا يقرأ إلا حقول البند
        val item = snapshotItem(1L, 1000L, 10000L, 1400L)
        assertEquals(11400L, RefundCalculator.calculate(order, listOf(item), mapOf(1L to 1000L)))
        assertEquals(1400L, RefundCalculator.refundTax(order, item, 1000L, 11400L, emptyMap()))
    }

    @Test
    fun legacyItemsKeepProportionalRefund() {
        val legacy = OrderItem(id = 1L, orderId = 1L, productId = 1L, productName = "old", quantity = 1000L, unitPrice = 10000L)
        assertFalse(legacy.hasTaxSnapshot)
        val legacyOrder = Order(orderNumber = "T-2", totalAmount = 11400L, taxAmount = 1400L)
        val amount = RefundCalculator.calculate(legacyOrder, listOf(legacy), mapOf(1L to 1000L))
        assertEquals(11400L, amount)
        assertEquals(1400L, RefundCalculator.refundTax(legacyOrder, legacy, 1000L, amount, emptyMap()))
    }
}
