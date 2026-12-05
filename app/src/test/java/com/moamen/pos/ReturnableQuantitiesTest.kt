package com.moamen.pos

import com.moamen.pos.data.computeReturnableQuantities
import com.moamen.pos.data.model.OrderItem
import com.moamen.pos.data.model.ReturnItem
import org.junit.Assert.assertEquals
import org.junit.Test

/** الكمية القابلة للإرجاع = المباع − المرتجع سابقاً (بالألف)، وهي سقف زر "+" في شاشة المرتجعات. */
class ReturnableQuantitiesTest {
    private val items =
        listOf(
            OrderItem(id = 1, orderId = 1, productId = 10, productName = "a", quantity = 3000, unitPrice = 100),
            OrderItem(id = 2, orderId = 1, productId = 10, productName = "a", quantity = 2000, unitPrice = 100),
            OrderItem(id = 3, orderId = 1, productId = 11, productName = "b", quantity = 1000, unitPrice = 50),
        )

    private fun ret(
        productId: Long,
        qty: Long,
        orderItemId: Long?,
    ) = ReturnItem(
        returnTransactionId = 1,
        productId = productId,
        productName = "x",
        quantityReturned = qty,
        unitPrice = 100,
        refundSubtotal = 0,
        orderItemId = orderItemId,
    )

    @Test
    fun noPreviousReturns_allSoldQuantityIsReturnable() {
        assertEquals(mapOf(1L to 3000L, 2L to 2000L, 3L to 1000L), computeReturnableQuantities(items, emptyList()))
    }

    @Test
    fun exactReturns_areSubtractedPerOrderItem() {
        val result = computeReturnableQuantities(items, listOf(ret(10, 1000, 1), ret(11, 1000, 3)))
        assertEquals(mapOf(1L to 2000L, 2L to 2000L, 3L to 0L), result)
    }

    @Test
    fun legacyReturns_areAllocatedByOrderItemIdOrder() {
        val result = computeReturnableQuantities(items, listOf(ret(10, 4000, null)))
        assertEquals(mapOf(1L to 0L, 2L to 1000L, 3L to 1000L), result)
    }

    @Test
    fun result_isNeverNegative() {
        assertEquals(0L, computeReturnableQuantities(items, listOf(ret(10, 9000, 1)))[1L])
    }
}
