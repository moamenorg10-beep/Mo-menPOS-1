package com.moamen.pos.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moamen.pos.R
import com.moamen.pos.data.DocumentNumbers
import com.moamen.pos.data.model.Order
import com.moamen.pos.data.model.OrderStatus
import com.moamen.pos.data.model.PurchaseInvoice
import com.moamen.pos.data.model.PurchasePaymentStatus
import com.moamen.pos.ui.icons.Close
import com.moamen.pos.ui.icons.DeleteForever
import com.moamen.pos.ui.theme.PosDanger

internal fun filterCancelableOrders(
    orders: List<Order>,
    searchQuery: String,
    selectedFilter: String,
): List<Order> =
    orders.filter { order ->
        val matchesQuery =
            DocumentNumbers.matches(order.orderNumber, searchQuery.trim()) ||
                order.customerName.contains(searchQuery.trim(), ignoreCase = true)
        val matchesFilter =
            when (selectedFilter) {
                "ACTIVE" -> order.status == OrderStatus.COMPLETED
                "CANCELLED" -> order.status == OrderStatus.CANCELLED
                else -> true
            }
        matchesQuery && matchesFilter
    }

internal fun filterCancelablePurchases(
    purchases: List<PurchaseInvoice>,
    searchQuery: String,
    selectedFilter: String,
): List<PurchaseInvoice> =
    purchases.filter { invoice ->
        val matchesQuery =
            searchQuery.isBlank() ||
                DocumentNumbers.matches(invoice.invoiceNumber, searchQuery.trim()) ||
                invoice.supplierName.contains(searchQuery.trim(), ignoreCase = true) ||
                invoice.notes.contains(searchQuery.trim(), ignoreCase = true)
        val matchesFilter =
            when (selectedFilter) {
                "ACTIVE" -> invoice.paymentStatus != PurchasePaymentStatus.CANCELLED
                "CANCELLED" -> invoice.paymentStatus == PurchasePaymentStatus.CANCELLED
                else -> true
            }
        matchesQuery && matchesFilter
    }

@Composable
internal fun CancelInvoiceHeader(
    selectedTab: Int,
    onDismiss: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().background(PosDanger).padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(shape = RoundedCornerShape(10.dp), color = Color.White.copy(alpha = 0.2f), modifier = Modifier.size(40.dp)) {
            Box(contentAlignment = Alignment.Center) {
                Icon(Icons.Default.DeleteForever, contentDescription = null, tint = Color.White, modifier = Modifier.size(24.dp))
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text =
                    if (selectedTab == 0) {
                        stringResource(R.string.cancel_sales_invoice_title)
                    } else {
                        stringResource(R.string.cancel_purchase_invoice_title)
                    },
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text =
                    if (selectedTab == 0) {
                        stringResource(R.string.cancel_sales_invoice_subtitle)
                    } else {
                        stringResource(R.string.cancel_purchase_invoice_subtitle)
                    },
                fontSize = 11.sp,
                lineHeight = 16.sp,
                color = Color.White.copy(alpha = 0.85f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        IconButton(
            onClick = onDismiss,
            modifier = Modifier.size(36.dp).background(Color.White.copy(alpha = 0.2f), CircleShape),
        ) {
            Icon(Icons.Default.Close, contentDescription = stringResource(R.string.common_close), tint = Color.White)
        }
    }
}
