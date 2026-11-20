package com.moamen.pos.data.repository

import com.moamen.pos.data.dao.KitchenDisplayDao
import com.moamen.pos.data.model.HeldInvoice
import com.moamen.pos.data.model.Order
import com.moamen.pos.data.model.OrderItem
import com.moamen.pos.domain.kitchen.KitchenLineRef
import kotlinx.coroutines.flow.Flow

/**
 * قراءة وتحديث بيانات شاشة التحضير (خطة الطاولات، المرحلة 6). دوال التحديث بترجّع عدد الصفوف اللي اتغيّرت
 * (صفر = السطر ما اتلقاش أو اتلغى).
 */
class KitchenDisplayRepository(
    private val dao: KitchenDisplayDao,
) {
    fun observeHeldWithSentItems(): Flow<List<HeldInvoice>> = dao.observeHeldWithSentItems()

    fun observeOrdersWithSentItems(sinceMillis: Long): Flow<List<Order>> = dao.observeOrdersWithSentItems(sinceMillis)

    suspend fun getKitchenOrderItems(orderIds: List<Long>): List<OrderItem> =
        if (orderIds.isEmpty()) emptyList() else dao.getKitchenOrderItems(orderIds)

    suspend fun setHeldItemStatus(
        heldInvoiceId: Long,
        ref: KitchenLineRef,
        status: String,
    ): Int = dao.setHeldItemKitchenStatus(heldInvoiceId, ref.productId, ref.variantId, ref.batch, status)

    suspend fun setOrderItemStatus(
        orderId: Long,
        ref: KitchenLineRef,
        status: String,
    ): Int = dao.setOrderItemKitchenStatus(orderId, ref.productId, ref.variantId, ref.batch, status)

    suspend fun markAllHeldItemsReady(heldInvoiceId: Long): Int = dao.markAllHeldItemsReady(heldInvoiceId)

    suspend fun markAllOrderItemsReady(orderId: Long): Int = dao.markAllOrderItemsReady(orderId)

    suspend fun setHeldPrepOverride(
        heldInvoiceId: Long,
        seconds: Int?,
    ): Int = dao.setHeldPrepOverride(heldInvoiceId, seconds)

    suspend fun setOrderPrepOverride(
        orderId: Long,
        seconds: Int?,
    ): Int = dao.setOrderPrepOverride(orderId, seconds)
}
