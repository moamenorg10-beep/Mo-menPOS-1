package com.moamen.pos

import com.moamen.pos.data.RefundCalculator
import com.moamen.pos.data.model.Order
import com.moamen.pos.data.model.OrderItem
import com.moamen.pos.data.refundableTotal
import org.junit.Assert.assertEquals
import org.junit.Test

class RoundingTotalsTest {
    private fun order(
        total: Long,
        adjustment: Long,
    ) = Order(orderNumber = "A-1", totalAmount = total, roundingAdjustment = adjustment)

    private val item = OrderItem(orderId = 0, productId = 1, productName = "x", quantity = 1000, unitPrice = 10_010)

    @Test
    fun roundedUpInvoiceRefundsTheItemsNotTheRounding() {
        val order = order(10_025, 15)
        assertEquals(10_010L, order.refundableTotal)
        assertEquals(10_010L, RefundCalculator.calculate(order, listOf(item), mapOf(item.id to 1000L)))
    }

    @Test
    fun roundedDownInvoiceNeverRefundsMoreThanPaid() {
        val order = order(10_000, -10)
        assertEquals(10_000L, order.refundableTotal)
        assertEquals(10_000L, RefundCalculator.calculate(order, listOf(item), mapOf(item.id to 1000L)))
    }
}
