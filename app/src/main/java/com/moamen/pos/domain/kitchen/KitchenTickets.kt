package com.moamen.pos.domain.kitchen

import com.moamen.pos.data.model.CartItem
import com.moamen.pos.data.model.HeldInvoiceWithDetails
import com.moamen.pos.data.model.Order
import com.moamen.pos.data.model.OrderItem
import com.moamen.pos.data.model.OrderType

/**
 * بناء [KitchenTicket] من مصادره التلاتة (خطة الطاولات، المرحلة 6): السلة الحالية، والفاتورة المعلّقة، والطلب المدفوع.
 * بياخد بس الأصناف اللي اتبعتت للمطبخ (`kitchenBatch > 0`)، ويرجّع null لو مفيش.
 *
 * @param prepSecondsOf وقت تحضير المنتج بالثواني من الكتالوج الحالي (null = من غير وقت)، علشان تعديل وقت المنتج
 * بعد الإرسال يتحسب من القيمة الجديدة.
 */
object KitchenTickets {
    /** السلة الحالية. الطاولة بتتعرض للصالة بس. */
    fun fromCart(
        cart: List<CartItem>,
        meta: KitchenCartMeta,
        prepSecondsOf: (Long) -> Int?,
    ): KitchenTicket? {
        val lines = cart.filter { it.isSent }.map { lineOf(it, prepSecondsOf).copy(lineId = it.lineId) }
        if (lines.isEmpty()) return null
        return KitchenTicket(
            key = KitchenTicketKey(KitchenTicketSource.CART, 0L),
            orderType = meta.orderType,
            tableNumber = meta.tableNumber?.takeIf { meta.orderType == OrderType.DINE_IN },
            customerName = meta.customerName,
            orderNumber = "",
            overrideSeconds = meta.overrideSeconds,
            lines = lines,
        )
    }

    /** فاتورة معلّقة. [defaultCustomerName] اسم العميل النقدي العام (بيتشال من العرض). */
    fun fromHeld(
        details: HeldInvoiceWithDetails,
        defaultCustomerName: String,
        prepSecondsOf: (Long) -> Int?,
    ): KitchenTicket? {
        val held = details.heldInvoice
        val lines = details.cartItems.filter { it.isSent }.map { lineOf(it, prepSecondsOf).copy(rowId = it.heldRowId) }
        if (lines.isEmpty()) return null
        return KitchenTicket(
            key = KitchenTicketKey(KitchenTicketSource.HELD, held.id),
            orderType = held.orderType,
            tableNumber = held.tableNumber?.takeIf { held.orderType == OrderType.DINE_IN },
            customerName = held.customerName.realNameOrNull(defaultCustomerName),
            orderNumber = "",
            overrideSeconds = held.prepSecondsOverride,
            lines = lines,
        )
    }

    /** طلب مدفوع وبنوده. بتتشال الأصناف اللي ما اتبعتتش للمطبخ. */
    fun fromOrder(
        order: Order,
        items: List<OrderItem>,
        defaultCustomerName: String,
        prepSecondsOf: (Long) -> Int?,
    ): KitchenTicket? {
        val lines = items.filter { it.kitchenBatch > 0 }.map { lineOf(it, prepSecondsOf) }
        if (lines.isEmpty()) return null
        return KitchenTicket(
            key = KitchenTicketKey(KitchenTicketSource.ORDER, order.id),
            orderType = order.orderType,
            tableNumber = order.tableNumber?.takeIf { order.orderType == OrderType.DINE_IN },
            customerName = order.customerName.realNameOrNull(defaultCustomerName),
            orderNumber = order.orderNumber,
            overrideSeconds = order.prepSecondsOverride,
            lines = lines,
        )
    }

    private fun lineOf(
        item: CartItem,
        prepSecondsOf: (Long) -> Int?,
    ): KitchenLine =
        KitchenLine(
            productId = item.product.id,
            variantId = item.variant?.id,
            batch = item.kitchenBatch,
            productName = item.product.name,
            variantName = item.variant?.name.orEmpty(),
            quantity = item.quantity,
            note = item.itemNote.trim(),
            addons = item.selectedAddons.map { it.name },
            status = item.kitchenStatus,
            sentAt = item.kitchenSentAt,
            readyAt = item.kitchenReadyAt,
            cancelled = item.isCancelled,
            prepSeconds = prepSecondsOf(item.product.id),
        )

    private fun lineOf(
        item: OrderItem,
        prepSecondsOf: (Long) -> Int?,
    ): KitchenLine =
        KitchenLine(
            productId = item.productId,
            variantId = item.variantId,
            batch = item.kitchenBatch,
            productName = item.productName,
            variantName = item.variantName,
            quantity = item.quantity,
            note = item.itemNote.trim(),
            addons = item.addonNames,
            status = item.kitchenStatus,
            sentAt = item.kitchenSentAt,
            readyAt = item.kitchenReadyAt,
            cancelled = item.kitchenCancelledAt != null,
            prepSeconds = prepSecondsOf(item.productId),
            rowId = item.id,
        )

    private fun String.realNameOrNull(defaultName: String): String? = trim().takeIf { it.isNotEmpty() && it != defaultName }
}
