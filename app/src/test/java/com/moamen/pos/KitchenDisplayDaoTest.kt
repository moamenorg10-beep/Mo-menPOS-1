package com.moamen.pos

import com.moamen.pos.data.model.HeldInvoice
import com.moamen.pos.data.model.HeldInvoiceItem
import com.moamen.pos.data.model.KitchenItemStatus
import com.moamen.pos.data.model.OrderItem
import com.moamen.pos.data.model.PaymentMethod
import com.moamen.pos.data.repository.KitchenDisplayRepository
import com.moamen.pos.domain.kitchen.KitchenLineRef
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** المرحلة 6: استعلامات شاشة التحضير وتحديث حالة البنود ووقت الطلب على القاعدة (held_invoice_items وorder_items). */
class KitchenDisplayDaoTest : StockTestBase() {
    private val repository by lazy { KitchenDisplayRepository(dao) }

    private fun heldItem(
        productId: Long,
        batch: Int,
        variantId: Long? = null,
        status: String = KitchenItemStatus.NEW,
        cancelledAt: Long? = null,
    ) = HeldInvoiceItem(
        heldInvoiceId = 0,
        productId = productId,
        variantId = variantId,
        kitchenBatch = batch,
        kitchenStatus = status,
        kitchenSentAt = if (batch > 0) System.currentTimeMillis() else null,
        kitchenCancelledAt = cancelledAt,
    )

    private fun orderItem(
        orderId: Long,
        productId: Long,
        batch: Int,
        sentAt: Long? = System.currentTimeMillis(),
    ) = OrderItem(
        orderId = orderId,
        productId = productId,
        productName = "صنف",
        quantity = q(1.0),
        unitPrice = m(10.0),
        kitchenBatch = batch,
        kitchenSentAt = sentAt,
    )

    private fun validOrder() = newOrder().copy(paymentMethod = PaymentMethod.CASH)

    @Test
    fun heldWithSentItems_listsOnlyInvoicesWithKitchenLines() =
        runBlocking {
            val product = newSimpleProduct("شاي", opening = 5.0)
            val sent = dao.insertHeldInvoiceWithItems(HeldInvoice(tableNumber = "1"), listOf(heldItem(product.id, batch = 1)))
            dao.insertHeldInvoiceWithItems(HeldInvoice(tableNumber = "2"), listOf(heldItem(product.id, batch = 0)))
            val ids = repository.observeHeldWithSentItems().first().map { it.id }
            assertEquals(listOf(sent), ids)
        }

    @Test
    fun heldStatus_updatesOnlyTheMatchingLine_andSetsReadyTime() =
        runBlocking {
            val product = newSimpleProduct("شاي", opening = 5.0)
            val other = newSimpleProduct("قهوة", opening = 5.0)
            val heldId =
                dao.insertHeldInvoiceWithItems(
                    HeldInvoice(tableNumber = "1"),
                    listOf(heldItem(product.id, 1), heldItem(product.id, 2), heldItem(other.id, 1)),
                )
            val target = dao.getHeldInvoiceItems(heldId).single { it.productId == product.id && it.kitchenBatch == 2 }
            val changed = repository.setHeldItemStatus(heldId, KitchenLineRef(rowId = target.id), KitchenItemStatus.READY)
            assertEquals(1, changed)
            val items = dao.getHeldInvoiceItems(heldId)
            val byKey = items.associateBy { it.productId to it.kitchenBatch }
            assertEquals(KitchenItemStatus.NEW, byKey.getValue(product.id to 1).kitchenStatus)
            assertEquals(KitchenItemStatus.READY, byKey.getValue(product.id to 2).kitchenStatus)
            assertTrue((byKey.getValue(product.id to 2).kitchenReadyAt ?: 0L) > 0L)
            assertEquals(KitchenItemStatus.NEW, byKey.getValue(other.id to 1).kitchenStatus)

            repository.setHeldItemStatus(heldId, KitchenLineRef(rowId = target.id), KitchenItemStatus.PREPARING)
            val reopened = dao.getHeldInvoiceItems(heldId).single { it.productId == product.id && it.kitchenBatch == 2 }
            assertEquals(KitchenItemStatus.PREPARING, reopened.kitchenStatus)
            assertNull(reopened.kitchenReadyAt)
        }

    @Test
    fun heldStatus_skipsCancelledLines_andMatchesNullVariant() =
        runBlocking {
            val product = newSimpleProduct("شاي", opening = 5.0)
            val heldId =
                dao.insertHeldInvoiceWithItems(
                    HeldInvoice(tableNumber = "1"),
                    listOf(heldItem(product.id, 1, cancelledAt = 5L)),
                )
            val rowId = dao.getHeldInvoiceItems(heldId).single().id
            val changed = repository.setHeldItemStatus(heldId, KitchenLineRef(rowId = rowId), KitchenItemStatus.READY)
            assertEquals(0, changed)
            assertEquals(KitchenItemStatus.NEW, dao.getHeldInvoiceItems(heldId).single().kitchenStatus)
        }

    @Test
    fun heldMarkAllReady_touchesOnlyOpenSentLines() =
        runBlocking {
            val product = newSimpleProduct("شاي", opening = 5.0)
            val heldId =
                dao.insertHeldInvoiceWithItems(
                    HeldInvoice(tableNumber = "1"),
                    listOf(
                        heldItem(product.id, 1),
                        heldItem(product.id, 2, status = KitchenItemStatus.PREPARING),
                        heldItem(product.id, 3, cancelledAt = 9L),
                        heldItem(product.id, 0),
                    ),
                )
            assertEquals(2, repository.markAllHeldItemsReady(heldId))
            val byBatch = dao.getHeldInvoiceItems(heldId).associateBy { it.kitchenBatch }
            assertEquals(KitchenItemStatus.READY, byBatch.getValue(1).kitchenStatus)
            assertEquals(KitchenItemStatus.READY, byBatch.getValue(2).kitchenStatus)
            assertEquals(KitchenItemStatus.NEW, byBatch.getValue(3).kitchenStatus)
            assertEquals(KitchenItemStatus.NEW, byBatch.getValue(0).kitchenStatus)
        }

    @Test
    fun heldOverride_isSavedAndCanBeCleared() =
        runBlocking {
            val product = newSimpleProduct("شاي", opening = 5.0)
            val heldId = dao.insertHeldInvoiceWithItems(HeldInvoice(tableNumber = "1"), listOf(heldItem(product.id, 1)))
            repository.setHeldPrepOverride(heldId, 600)
            assertEquals(600, dao.getHeldInvoiceById(heldId)?.prepSecondsOverride)
            repository.setHeldPrepOverride(heldId, null)
            assertNull(dao.getHeldInvoiceById(heldId)?.prepSecondsOverride)
        }

    @Test
    fun orders_listOnlyRecentSentOnes_andExcludeCancelled() =
        runBlocking {
            val product = newSimpleProduct("شاي", opening = 5.0)
            val now = System.currentTimeMillis()
            val recent = dao.insertOrder(validOrder())
            val old = dao.insertOrder(validOrder())
            val notSent = dao.insertOrder(validOrder())
            val cancelled = dao.insertOrder(validOrder().copy(status = "CANCELLED"))
            dao.insertOrderItems(
                listOf(
                    orderItem(recent, product.id, 1),
                    orderItem(old, product.id, 1, sentAt = now - 3 * 24 * 60 * 60 * 1000L),
                    orderItem(notSent, product.id, 0, sentAt = null),
                    orderItem(cancelled, product.id, 1),
                ),
            )
            val ids = repository.observeOrdersWithSentItems(now - 24 * 60 * 60 * 1000L).first().map { it.id }
            assertEquals(listOf(recent), ids)
            val items = repository.getKitchenOrderItems(listOf(recent, old, notSent))
            assertEquals(listOf(recent, old), items.map { it.orderId })
            assertTrue(repository.getKitchenOrderItems(emptyList()).isEmpty())
        }

    @Test
    fun orderStatus_markAllReady_andOverride() =
        runBlocking {
            val product = newSimpleProduct("شاي", opening = 5.0)
            val orderId = dao.insertOrder(validOrder())
            dao.insertOrderItems(listOf(orderItem(orderId, product.id, 1), orderItem(orderId, product.id, 2)))
            val rowId = dao.getOrderItemsForOrderSync(orderId).single { it.kitchenBatch == 1 }.id
            assertEquals(1, repository.setOrderItemStatus(orderId, KitchenLineRef(rowId = rowId), KitchenItemStatus.PREPARING))
            assertEquals(2, repository.markAllOrderItemsReady(orderId))
            val items = dao.getOrderItemsForOrderSync(orderId)
            assertTrue(items.all { it.kitchenStatus == KitchenItemStatus.READY && (it.kitchenReadyAt ?: 0L) > 0L })
            assertEquals(0, repository.markAllOrderItemsReady(orderId))

            repository.setOrderPrepOverride(orderId, 420)
            assertEquals(420, dao.getOrderById(orderId)?.prepSecondsOverride)
            repository.setOrderPrepOverride(orderId, null)
            assertNull(dao.getOrderById(orderId)?.prepSecondsOverride)
        }
}
