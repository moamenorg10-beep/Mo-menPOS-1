package com.moamen.pos.ui.screens.customers

import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import com.moamen.pos.data.model.Order
import com.moamen.pos.data.model.OrderType
import com.moamen.pos.ui.components.LazyKeys
import com.moamen.pos.ui.icons.ReceiptLong
import com.moamen.pos.ui.screens.*
import com.moamen.pos.ui.theme.PosPrimary
import com.moamen.pos.ui.theme.PosSuccess
import com.moamen.pos.util.Money
import com.moamen.pos.util.invoiceNumberLtr

/** قسم فواتير المبيعات: عنوان + كل الفواتير تحت بعضها (ضمن نفس قائمة الصفحة). */
fun LazyListScope.customerProfileOrderItems(
    customerOrders: List<Order>,
    currencySymbol: String,
    onOrderClick: (Order) -> Unit = {},
) {
    item(key = "customer_orders_header") {
        ProfileSectionHeader("فواتير المبيعات", customerOrders.size)
    }
    if (customerOrders.isEmpty()) {
        item(key = "customer_orders_empty") {
            ProfileEmptyState("لا توجد فواتير مبيعات مسجلة لهذا العميل بعد")
        }
        return
    }
    items(customerOrders, key = { LazyKeys.order(it.id) }) { order ->
        ProfileRecordRow(
            icon = Icons.AutoMirrored.Filled.ReceiptLong,
            tone = PosPrimary,
            title = "فاتورة ${invoiceNumberLtr(order.orderNumber)}",
            subtitle = formatProfileDate(order.createdAt),
            detail = "الدفع: ${order.paymentMethod} • ${when (order.orderType) {
                OrderType.DELIVERY -> "دليفري"
                OrderType.TAKEAWAY -> "سفري"
                else -> "صالة"
            }}",
            amount = "${Money.format(order.totalAmount)} $currencySymbol",
            amountColor = PosSuccess,
            onClick = { onOrderClick(order) },
        )
    }
}
