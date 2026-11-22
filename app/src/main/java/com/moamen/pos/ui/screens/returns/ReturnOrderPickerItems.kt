package com.moamen.pos.ui.screens.returns

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moamen.pos.R
import com.moamen.pos.data.model.Order
import com.moamen.pos.data.model.OrderStatus
import com.moamen.pos.ui.components.LazyKeys
import com.moamen.pos.ui.icons.KeyboardReturn
import com.moamen.pos.ui.icons.Receipt
import com.moamen.pos.ui.icons.Visibility
import com.moamen.pos.ui.screens.CancelInvoiceCardFrame
import com.moamen.pos.ui.screens.CancelStatusChip
import com.moamen.pos.ui.theme.Orange600
import com.moamen.pos.ui.theme.PosDanger
import com.moamen.pos.ui.theme.PosPrimary
import com.moamen.pos.ui.theme.PosSuccess
import com.moamen.pos.ui.theme.Rose600
import com.moamen.pos.util.AppDateFormatter
import com.moamen.pos.util.Money
import com.moamen.pos.util.asLtr
import com.moamen.pos.util.invoiceNumberLtr
import com.moamen.pos.util.orderTypeLabelAr
import java.util.Date

/** الفاتورة التي يمكن إرجاعها (مكتملة أو مرتجعة جزئياً)؛ الملغاة والمرتجعة بالكامل لا يمكن إرجاعها. */
internal fun Order.isReturnable(): Boolean = status == OrderStatus.COMPLETED || status == OrderStatus.PARTIALLY_REFUNDED

/** فاتورة نُفِّذ عليها مرتجع (جزئي أو كلي). */
internal fun Order.hasReturns(): Boolean = status == OrderStatus.REFUNDED || status == OrderStatus.PARTIALLY_REFUNDED

fun LazyListScope.returnOrderPickerItems(
    filteredOrders: List<Order>,
    currency: String,
    sdf: AppDateFormatter,
    onSelectOrder: (Order) -> Unit,
    onPreviewOrder: (Order) -> Unit,
) {
    if (filteredOrders.isEmpty()) {
        item {
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 32.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        Icons.Default.Receipt,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.size(56.dp),
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.cancel_invoice_dialog_6),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 14.sp,
                    )
                }
            }
        }
    } else {
        items(filteredOrders, key = { LazyKeys.order(it.id) }) { order ->
            ReturnSalesInvoiceCard(
                order = order,
                currency = currency,
                dateText = sdf.format(Date(order.createdAt)),
                onPreviewClick = { onPreviewOrder(order) },
                onReturnClick = { onSelectOrder(order) },
            )
        }
    }
}

@Composable
internal fun ReturnSalesInvoiceCard(
    order: Order,
    currency: String,
    dateText: String,
    onPreviewClick: () -> Unit,
    onReturnClick: () -> Unit,
) {
    val isCancelled = order.status == OrderStatus.CANCELLED

    CancelInvoiceCardFrame(isCancelled = isCancelled, onClick = onPreviewClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(R.string.common_1, invoiceNumberLtr(order.orderNumber).toString()),
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                color = if (isCancelled) PosDanger else PosPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Spacer(modifier = Modifier.width(8.dp))
            CancelStatusChip(
                label =
                    when (order.status) {
                        OrderStatus.CANCELLED -> stringResource(R.string.common_2)
                        OrderStatus.REFUNDED -> stringResource(R.string.reports_orders_query_tab_1)
                        OrderStatus.PARTIALLY_REFUNDED -> stringResource(R.string.reports_orders_query_tab_2)
                        else -> stringResource(R.string.common_6)
                    },
                color =
                    when (order.status) {
                        OrderStatus.CANCELLED -> PosDanger
                        OrderStatus.REFUNDED, OrderStatus.PARTIALLY_REFUNDED -> Orange600
                        else -> PosSuccess
                    },
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = "${order.customerName} • ${dateText.asLtr()}",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text =
                stringResource(
                    R.string.cancel_invoice_cards_1,
                    order.paymentMethod.toString(),
                    orderTypeLabelAr(order.orderType).toString(),
                ),
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )

        Spacer(modifier = Modifier.height(10.dp))

        ReturnCardFooter(
            amountText = "${Money.format(order.totalAmount)} $currency",
            isCancelled = isCancelled,
            canReturn = order.isReturnable(),
            stateLabel = if (isCancelled) stringResource(R.string.common_2) else stringResource(R.string.reports_orders_query_tab_1),
            previewTag = "preview_btn_${order.id}",
            returnTag = "select_order_${order.id}",
            onPreviewClick = onPreviewClick,
            onReturnClick = onReturnClick,
        )
    }
}

/** أسفل البطاقة: المبلغ، زر المعاينة، وزر الإرجاع (أو حالة الفاتورة إن لم تكن قابلة للإرجاع) — نفس تصميم صفحة الإلغاء. */
@Composable
internal fun ReturnCardFooter(
    amountText: String,
    isCancelled: Boolean,
    canReturn: Boolean,
    stateLabel: String,
    previewTag: String?,
    returnTag: String?,
    onPreviewClick: () -> Unit,
    onReturnClick: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = amountText,
            fontWeight = FontWeight.Bold,
            fontSize = 16.sp,
            maxLines = 1,
            softWrap = false,
            color = if (isCancelled) PosDanger else MaterialTheme.colorScheme.onSurface,
        )

        Spacer(modifier = Modifier.width(12.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = onPreviewClick,
                modifier =
                    Modifier
                        .size(38.dp)
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(8.dp))
                        .then(if (previewTag != null) Modifier.testTag(previewTag) else Modifier),
            ) {
                Icon(
                    Icons.Default.Visibility,
                    contentDescription = stringResource(R.string.common_15),
                    tint = PosPrimary,
                    modifier = Modifier.size(20.dp),
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            if (canReturn) {
                Button(
                    onClick = onReturnClick,
                    colors = ButtonDefaults.buttonColors(containerColor = Rose600),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                    modifier =
                        Modifier
                            .height(38.dp)
                            .then(if (returnTag != null) Modifier.testTag(returnTag) else Modifier),
                ) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardReturn, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        stringResource(R.string.returns_return_order_picker_1),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Text(
                        text = stateLabel,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 12.sp,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }
            }
        }
    }
}
