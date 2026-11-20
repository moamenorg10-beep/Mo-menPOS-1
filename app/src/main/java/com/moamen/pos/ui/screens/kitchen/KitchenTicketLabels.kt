package com.moamen.pos.ui.screens.kitchen

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import com.moamen.pos.R
import com.moamen.pos.data.model.OrderType
import com.moamen.pos.domain.kitchen.KitchenTicket
import com.moamen.pos.domain.kitchen.KitchenTicketSource
import com.moamen.pos.ui.theme.PosAccent
import com.moamen.pos.ui.theme.PosPrimary
import com.moamen.pos.ui.theme.PosSecondary

/** عنوان الطلب: الطاولة للصالة، وإلا اسم العميل، وإلا رقم الفاتورة، وإلا نوع الطلب. */
@Composable
fun kitchenTicketTitle(ticket: KitchenTicket): String {
    val table = ticket.tableNumber
    val customer = ticket.customerName
    return when {
        !table.isNullOrBlank() -> stringResource(R.string.kitchen_display_ticket_table, table)
        !customer.isNullOrBlank() -> customer
        ticket.orderNumber.isNotBlank() -> stringResource(R.string.kitchen_display_ticket_order_number, ticket.orderNumber)
        else -> kitchenOrderTypeLabel(ticket.orderType)
    }
}

/** اسم نوع الطلب (صالة، سفري، دليفري). */
@Composable
fun kitchenOrderTypeLabel(orderType: String): String =
    when (orderType) {
        OrderType.TAKEAWAY -> stringResource(R.string.kitchen_display_ticket_takeaway)
        OrderType.DELIVERY -> stringResource(R.string.kitchen_display_ticket_delivery)
        else -> stringResource(R.string.kitchen_display_ticket_dine_in)
    }

/** مصدر الطلب (السلة الحالية، معلّقة، مدفوعة). */
@Composable
fun kitchenSourceLabel(source: KitchenTicketSource): String =
    when (source) {
        KitchenTicketSource.CART -> stringResource(R.string.kitchen_display_source_cart)
        KitchenTicketSource.HELD -> stringResource(R.string.kitchen_display_source_held)
        KitchenTicketSource.ORDER -> stringResource(R.string.kitchen_display_source_order)
    }

/** لون نوع الطلب على رأس الكارت. */
fun kitchenOrderTypeColor(orderType: String): Color =
    when (orderType) {
        OrderType.TAKEAWAY -> PosAccent
        OrderType.DELIVERY -> PosSecondary
        else -> PosPrimary
    }
