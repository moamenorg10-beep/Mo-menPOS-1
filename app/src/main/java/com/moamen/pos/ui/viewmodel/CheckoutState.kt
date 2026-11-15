package com.moamen.pos.ui.viewmodel

import com.moamen.pos.data.model.Order
import com.moamen.pos.data.model.OrderItem
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * حالة الإيصال والطباعة بعد البيع، المشتركة بين إتمام البيع في [CheckoutOperations] وإعادة الطباعة
 * وإغلاق الإيصال في [PosViewModel]: كائنات StateFlow قابلة للتعديل.
 *
 * الـViewModel يبقي أسماءه القديمة (_lastCheckoutReceipt وغيرها) مراجع لهذه الكائنات نفسها، فلا تتغير
 * الواجهة العامة ولا سلوك أي دالة تقرأ هذه الحالة أو تكتبها.
 */
internal class CheckoutState {
    val lastCheckoutReceipt = MutableStateFlow<String?>(null)
    val checkoutInProgress = MutableStateFlow(false)
    val lastCheckoutOrder = MutableStateFlow<Order?>(null)
    val lastCheckoutItems = MutableStateFlow<List<OrderItem>>(emptyList())
    val printErrorNotification = MutableStateFlow<String?>(null)
}
