package com.moamen.pos.ui.viewmodel

import com.moamen.pos.data.model.CartItem
import com.moamen.pos.data.model.Customer
import com.moamen.pos.data.model.DiscountType
import com.moamen.pos.data.model.OrderType
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * حالة السلة المشتركة بين منطق السلة والدفع وتحميل الطلب للتعديل: كائنات StateFlow قابلة للتعديل.
 *
 * الـViewModel يبقي أسماءه القديمة (_cart وغيرها) مراجع لهذه الكائنات نفسها، فلا تتغير الواجهة العامة
 * ولا سلوك أي دالة تقرأ هذه الحالة أو تكتبها.
 */
internal class CartState {
    val cart = MutableStateFlow<List<CartItem>>(emptyList())
    val productVariantSelection = MutableStateFlow<ProductVariantSelection?>(null)
    val editingOrderId = MutableStateFlow<Long?>(null)
    val orderType = MutableStateFlow(OrderType.DINE_IN) // DINE_IN (صالة), TAKEAWAY (سفري), DELIVERY (دليفري)
    val deliveryFee = MutableStateFlow(1500L)
    val orderDiscountType = MutableStateFlow(DiscountType.NONE) // NONE, FIXED, PERCENTAGE
    val orderDiscountValue = MutableStateFlow(0.0)
    val redeemedPoints = MutableStateFlow(0)
    val customerPhone = MutableStateFlow("")
    val customerAddress = MutableStateFlow("")
    val selectedCustomer = MutableStateFlow<Customer?>(null)
}
