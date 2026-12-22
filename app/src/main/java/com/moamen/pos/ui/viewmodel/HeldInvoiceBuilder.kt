package com.moamen.pos.ui.viewmodel

import com.moamen.pos.data.model.CartItem
import com.moamen.pos.data.model.HeldInvoice
import com.moamen.pos.data.model.HeldInvoiceWithDetails
import com.moamen.pos.data.model.Product
import com.moamen.pos.data.model.ProductAddon
import com.moamen.pos.data.repository.PosRepository

/** يبني تفاصيل الفواتير المعلقة (بنود السلة بإضافاتها ونوعها) من بياناتها الخام المخزنة. */
internal suspend fun buildHeldInvoicesWithDetails(
    repository: PosRepository,
    heldList: List<HeldInvoice>,
    productsList: List<Product>,
    addonsList: List<ProductAddon>,
): List<HeldInvoiceWithDetails> {
    val resultList = mutableListOf<HeldInvoiceWithDetails>()
    for (held in heldList) {
        val items = repository.getHeldInvoiceItems(held.id)
        val cartItems =
            items.mapNotNull { item ->
                val product = productsList.firstOrNull { it.id == item.productId }
                if (product != null) {
                    val storedAddonIds =
                        item.addonIds
                            .split(',')
                            .mapNotNull { it.toLongOrNull() }
                            .toSet()
                    val matchedAddons =
                        if (storedAddonIds.isNotEmpty()) {
                            addonsList.filter { it.id in storedAddonIds }
                        } else {
                            addonsList.filter { item.itemNote.contains(it.name, ignoreCase = true) }
                        }
                    CartItem(
                        product = product,
                        quantity = item.quantity,
                        itemDiscountType = item.itemDiscountType,
                        itemDiscountValue = item.itemDiscountValue,
                        manualUnitPrice = item.manualUnitPrice,
                        itemNote = item.itemNote,
                        selectedAddons = matchedAddons,
                        variant = item.variantId?.let { repository.getProductVariant(it) },
                        kitchenBatch = item.kitchenBatch,
                        kitchenStatus = item.kitchenStatus,
                        kitchenSentAt = item.kitchenSentAt,
                        kitchenReadyAt = item.kitchenReadyAt,
                        kitchenCancelledAt = item.kitchenCancelledAt,
                    )
                } else {
                    null
                }
            }
        if (cartItems.isNotEmpty()) {
            resultList.add(HeldInvoiceWithDetails(held, cartItems))
        }
    }
    return resultList
}
