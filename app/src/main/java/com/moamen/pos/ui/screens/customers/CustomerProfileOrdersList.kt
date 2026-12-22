package com.moamen.pos.ui.screens.customers

import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.ui.res.stringResource
import com.moamen.pos.R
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
    remaining: Map<Long, Long> = emptyMap(),
    uiState: CustomerProfileState? = null,
) {
    item(key = "customer_orders_header") {
        ProfileSectionHeader(stringResource(R.string.customers_customer_profile_26), customerOrders.size)
    }
    if (customerOrders.isEmpty()) {
        item(key = "customer_orders_empty") {
            ProfileEmptyState(stringResource(R.string.customers_customer_profile_27))
        }
        return
    }
    if (uiState != null && customerOrders.any { (remaining[it.id] ?: 0L) > 0L }) {
        item(key = "customer_orders_unpaid_filter") {
            FilterChip(
                selected = uiState.unpaidOnly,
                onClick = { uiState.unpaidOnly = !uiState.unpaidOnly },
                label = { Text(stringResource(R.string.invoices_unpaid_only)) },
            )
        }
    }
    val shown =
        if (uiState?.unpaidOnly == true) customerOrders.filter { (remaining[it.id] ?: 0L) > 0L } else customerOrders
    items(shown, key = { LazyKeys.order(it.id) }) { order ->
        val remainingText =
            remaining[order.id]
                ?.takeIf { it > 0L }
                ?.let { " • " + stringResource(R.string.invoice_remaining, Money.format(it)) }
                .orEmpty()
        ProfileRecordRow(
            icon = Icons.AutoMirrored.Filled.ReceiptLong,
            tone = PosPrimary,
            title = stringResource(R.string.common_1, invoiceNumberLtr(order.orderNumber).toString()),
            subtitle = formatProfileDate(order.createdAt),
            detail =
                stringResource(
                    R.string.customers_customer_profile_10,
                    order.paymentMethod.toString(),
                    (
                        when (order.orderType) {
                            OrderType.DELIVERY -> stringResource(R.string.orders_screen_20)
                            OrderType.TAKEAWAY -> stringResource(R.string.orders_screen_21)
                            else -> stringResource(R.string.orders_screen_22)
                        }
                    ).toString(),
                ) +
                    remainingText,
            amount = "${Money.format(order.totalAmount)} $currencySymbol",
            amountColor = PosSuccess,
            onClick = { onOrderClick(order) },
        )
    }
}
