package com.moamen.pos

import com.moamen.pos.data.model.CartItem
import com.moamen.pos.data.model.HeldInvoice
import com.moamen.pos.data.model.HeldInvoiceWithDetails
import com.moamen.pos.data.model.KitchenItemStatus
import com.moamen.pos.data.model.Order
import com.moamen.pos.data.model.OrderItem
import com.moamen.pos.data.model.OrderType
import com.moamen.pos.data.model.Product
import com.moamen.pos.data.model.ProductAddon
import com.moamen.pos.data.model.ProductVariant
import com.moamen.pos.domain.kitchen.KitchenBatches
import com.moamen.pos.domain.kitchen.KitchenCartMeta
import com.moamen.pos.domain.kitchen.KitchenCartStatus
import com.moamen.pos.domain.kitchen.KitchenLineRef
import com.moamen.pos.domain.kitchen.KitchenTicketSource
import com.moamen.pos.domain.kitchen.KitchenTickets
import com.moamen.pos.util.Money
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** المرحلة 6: بناء طلبات شاشة التحضير من السلة والمعلّقة والمدفوعة، وتغيير حالة أسطر السلة. */
class KitchenTicketsTest {
    private val defaultName = Order(orderNumber = "").customerName
    private val prep = mapOf(1L to 300, 2L to 600)

    private fun product(id: Long) = Product(id = id, name = "صنف$id", price = Money.fromPounds(20.0))

    private fun cartLine(
        productId: Long,
        batch: Int = 1,
        note: String = "",
    ) = CartItem(product = product(productId), quantity = 2000L, itemNote = note, kitchenBatch = batch, kitchenSentAt = 5_000L)

    @Test
    fun cart_onlySentLinesAppear_andTableIsDineInOnly() {
        val cart = listOf(cartLine(1), CartItem(product = product(2), quantity = 1000L))
        val dineIn = KitchenTickets.fromCart(cart, KitchenCartMeta(OrderType.DINE_IN, "7", null, null)) { prep[it] }
        assertNotNull(dineIn)
        assertEquals(KitchenTicketSource.CART, dineIn?.key?.source)
        assertEquals(listOf(1L), dineIn?.lines?.map { it.productId })
        assertEquals("7", dineIn?.tableNumber)
        assertEquals(300, dineIn?.lines?.single()?.prepSeconds)
        val takeaway = KitchenTickets.fromCart(cart, KitchenCartMeta(OrderType.TAKEAWAY, "7", "سامي", 900)) { prep[it] }
        assertNull(takeaway?.tableNumber)
        assertEquals("سامي", takeaway?.customerName)
        assertEquals(900, takeaway?.overrideSeconds)
    }

    @Test
    fun cart_withoutSentLines_hasNoTicket() {
        val cart = listOf(CartItem(product = product(1), quantity = 1000L))
        assertNull(KitchenTickets.fromCart(cart, KitchenCartMeta(OrderType.DINE_IN, null, null, null)) { null })
        assertNull(KitchenTickets.fromCart(emptyList(), KitchenCartMeta(OrderType.DINE_IN, null, null, null)) { null })
    }

    @Test
    fun cart_keepsVariantAddonsNoteAndCancelledFlag() {
        val line =
            CartItem(
                product = product(1),
                quantity = 1000L,
                itemNote = "  بدون سكر ",
                selectedAddons = listOf(ProductAddon(id = 9, name = "لبن", price = 0L)),
                variant = ProductVariant(id = 4, productId = 1, name = "كبير", combinationKey = "size=large"),
                kitchenBatch = 2,
                kitchenSentAt = 1L,
                kitchenCancelledAt = 3L,
            )
        val ticket = KitchenTickets.fromCart(listOf(line), KitchenCartMeta(OrderType.DINE_IN, null, null, null)) { null }
        val mapped = ticket?.lines?.single()
        assertEquals("كبير", mapped?.variantName)
        assertEquals(4L, mapped?.variantId)
        assertEquals(listOf("لبن"), mapped?.addons)
        assertEquals("بدون سكر", mapped?.note)
        assertEquals(true, mapped?.cancelled)
        assertEquals(true, mapped?.isAddition)
    }

    @Test
    fun held_usesOverride_andHidesTheDefaultCustomerName() {
        val held = HeldInvoice(id = 3, orderType = OrderType.TAKEAWAY, prepSecondsOverride = 420)
        val details = HeldInvoiceWithDetails(held, listOf(cartLine(2)))
        val ticket = KitchenTickets.fromHeld(details, defaultName) { prep[it] }
        assertEquals(KitchenTicketSource.HELD, ticket?.key?.source)
        assertEquals(3L, ticket?.key?.id)
        assertEquals(420, ticket?.overrideSeconds)
        assertNull(ticket?.customerName)
        assertEquals(600, ticket?.lines?.single()?.prepSeconds)
        val named = HeldInvoiceWithDetails(held.copy(customerName = "منى"), listOf(cartLine(2)))
        assertEquals("منى", KitchenTickets.fromHeld(named, defaultName) { null }?.customerName)
    }

    @Test
    fun order_mapsKitchenItems_andSkipsNeverSentOnes() {
        val order = Order(id = 8, orderNumber = "INV-8", orderType = OrderType.DINE_IN, tableNumber = "3", prepSecondsOverride = 200)
        val items =
            listOf(
                OrderItem(
                    orderId = 8,
                    productId = 1,
                    productName = "صنف1",
                    quantity = 1000L,
                    unitPrice = 100L,
                    addonsText = "جبنة",
                    kitchenBatch = 1,
                    kitchenStatus = KitchenItemStatus.PREPARING,
                    kitchenSentAt = 9L,
                ),
                OrderItem(orderId = 8, productId = 2, productName = "صنف2", quantity = 1000L, unitPrice = 100L),
            )
        val ticket = KitchenTickets.fromOrder(order, items, defaultName) { prep[it] }
        assertEquals(KitchenTicketSource.ORDER, ticket?.key?.source)
        assertEquals("INV-8", ticket?.orderNumber)
        assertEquals("3", ticket?.tableNumber)
        assertEquals(200, ticket?.overrideSeconds)
        assertEquals(1, ticket?.lines?.size)
        assertEquals(listOf("جبنة"), ticket?.lines?.single()?.addons)
        assertEquals(KitchenItemStatus.PREPARING, ticket?.lines?.single()?.status)
    }

    @Test
    fun cartStatus_setStatus_changesOnlyTheMatchingSentLine() {
        val cart = listOf(cartLine(1), cartLine(1, batch = 2), cartLine(2))
        val updated =
            KitchenCartStatus.setStatus(
                cart,
                KitchenLineRef(cart.single { it.kitchenBatch == 2 }.lineId),
                KitchenItemStatus.READY,
                now = 50L,
            )
        assertNotNull(updated)
        assertEquals(
            listOf(KitchenItemStatus.NEW, KitchenItemStatus.READY, KitchenItemStatus.NEW),
            updated?.map { it.kitchenStatus },
        )
        assertEquals(listOf(null, 50L, null), updated?.map { it.kitchenReadyAt })
        val reopened =
            KitchenCartStatus.setStatus(
                updated.orEmpty(),
                KitchenLineRef(cart.single { it.kitchenBatch == 2 }.lineId),
                KitchenItemStatus.PREPARING,
                now = 60L,
            )
        assertNull(reopened?.get(1)?.kitchenReadyAt)
    }

    @Test
    fun cartStatus_setStatus_ignoresUnknownOrCancelledLines() {
        val cancelled = cartLine(1).copy(kitchenCancelledAt = 1L)
        assertNull(KitchenCartStatus.setStatus(listOf(cancelled), KitchenLineRef(cancelled.lineId), KitchenItemStatus.READY, now = 1L))
        assertNull(KitchenCartStatus.setStatus(listOf(cartLine(1)), KitchenLineRef("missing"), KitchenItemStatus.READY, now = 1L))
    }

    @Test
    fun cartStatus_setAllReady_skipsPendingCancelledAndAlreadyReady() {
        val pending = CartItem(product = product(3), quantity = 1000L)
        val cancelled = cartLine(2).copy(kitchenCancelledAt = 1L)
        val ready = cartLine(1, batch = 2).copy(kitchenStatus = KitchenItemStatus.READY, kitchenReadyAt = 7L)
        val result = KitchenCartStatus.setAllReady(listOf(cartLine(1), pending, cancelled, ready), now = 100L)
        assertEquals(KitchenItemStatus.READY, result[0].kitchenStatus)
        assertEquals(100L, result[0].kitchenReadyAt)
        assertEquals(KitchenItemStatus.NEW, result[1].kitchenStatus)
        assertEquals(KitchenItemStatus.NEW, result[2].kitchenStatus)
        assertEquals(7L, result[3].kitchenReadyAt)
        assertTrue(KitchenBatches.activeLines(result).isNotEmpty())
    }
}
