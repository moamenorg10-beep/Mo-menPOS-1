package com.moamen.pos.data

import com.moamen.pos.data.model.OrderItem
import com.moamen.pos.data.model.ReturnItem

/**
 * الكمية التي ما زال مسموحاً إرجاعها لكل بند في الفاتورة (بالألف: 2 قطعة = 2000)
 * = المباع − ما سبق إرجاعه.
 *
 * نفس منطق التحقق في ReturnsDao.executeReturnTransaction: المرتجعات الحديثة مرتبطة بـ orderItemId،
 * والقديمة (orderItemId = null) تُوزَّع على بنود نفس المنتج بترتيب الـ id.
 * تُستخدم في واجهة المرتجعات حتى لا يسمح زر "+" بكمية سيرفضها التنفيذ.
 */
fun computeReturnableQuantities(
    orderItems: List<OrderItem>,
    previousReturnItems: List<ReturnItem>,
): Map<Long, Long> {
    val exactByOrderItem =
        previousReturnItems
            .mapNotNull { item -> item.orderItemId?.let { orderItemId -> orderItemId to item } }
            .groupBy({ it.first }, { it.second })
            .mapValues { (_, rows) -> rows.sumOf { it.quantityReturned } }

    val legacyByProduct =
        previousReturnItems
            .filter { it.orderItemId == null }
            .groupBy { it.productId }
            .mapValues { (_, rows) -> rows.sumOf { it.quantityReturned } }

    val legacyByOrderItem = mutableMapOf<Long, Long>()
    for ((productId, legacyQuantity) in legacyByProduct) {
        var remainingLegacy = legacyQuantity
        for (item in orderItems.filter { it.productId == productId }.sortedBy { it.id }) {
            val available = (item.quantity - (exactByOrderItem[item.id] ?: 0L)).coerceAtLeast(0L)
            val allocated = minOf(remainingLegacy, available)
            if (allocated > 0L) legacyByOrderItem[item.id] = allocated
            remainingLegacy -= allocated
        }
    }

    return orderItems.associate { item ->
        val already = (exactByOrderItem[item.id] ?: 0L) + (legacyByOrderItem[item.id] ?: 0L)
        item.id to (item.quantity - already).coerceAtLeast(0L)
    }
}
