package com.moamen.pos

import com.moamen.pos.data.RefundCalculator
import com.moamen.pos.data.model.Order
import com.moamen.pos.data.model.OrderItem
import org.junit.Assert.assertEquals
import org.junit.Test

class PromotionReturnTest {
    /** وحدتان بسعر 100 ج وعليهما عرض 20 ج: المرتجع يرد المدفوع فعلاً لا سعر القائمة. */
    @Test
    fun partialReturnRefundsTheDiscountedUnitPrice() {
        val item =
            OrderItem(
                id = 1,
                orderId = 1,
                productId = 1,
                productName = "x",
                quantity = 2000,
                unitPrice = 10_000,
                discountAmount = 2_000,
                promotionDiscountAmount = 2_000,
            )
        val order = Order(id = 1, orderNumber = "A-1", totalAmount = 18_000)
        assertEquals(9_000L, RefundCalculator.calculate(order, listOf(item), mapOf(1L to 1000L)))
    }
}
