package com.moamen.pos.ui.viewmodel

import com.moamen.pos.data.model.AutoPricing
import com.moamen.pos.domain.permission.ActionPermission

/**
 * تعديل سعر الوحدة عند البيع ([price] بالقرش، وnull يعيد السعر الأصلي). الفرض هنا لا في الواجهة: المنتج يسمح
 * بتغيير سعره، وصلاحية «تعديل السعر» (أو إذن مدير). بند الفاتورة المحفوظة يُعدَّل أيضاً ويبقى عرضه.
 */
@Suppress("ReturnCount") // فحوص مبكرة: كل فحص يخرج بنتيجته
internal fun CartOperations.setPriceOverride(
    productId: Long,
    variantId: Long?,
    price: Long?,
): Boolean {
    val current = _cart.value.toMutableList()
    val index =
        current.indexOfFirst {
            it.product.id == productId && it.variant?.id == variantId && (!it.isSent || _editingOrderId.value != null)
        }
    val item = current.getOrNull(index) ?: return false
    if (price != null) {
        if (price < 0L || !item.product.priceChangeAllowed) return false
        if (!permissions.authorize(ActionPermission.PRICE_OVERRIDE)) return false
    }
    current[index] = item.copy(manualUnitPrice = price, auto = if (item.auto.saved != null) item.auto else AutoPricing())
    _cart.value = current
    return true
}
