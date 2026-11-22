package com.moamen.pos.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moamen.pos.R
import com.moamen.pos.data.model.Order
import com.moamen.pos.data.model.OrderStatus
import com.moamen.pos.data.model.OrderType
import com.moamen.pos.ui.components.SearchableStringDropdown
import com.moamen.pos.ui.icons.Print
import com.moamen.pos.ui.theme.Amber600
import com.moamen.pos.ui.theme.Orange600
import com.moamen.pos.ui.theme.PosDanger
import com.moamen.pos.ui.theme.PosPrimary
import com.moamen.pos.ui.theme.PosSuccess
import com.moamen.pos.ui.theme.Sky600
import com.moamen.pos.util.AppSettingsManager
import com.moamen.pos.util.Money
import com.moamen.pos.util.asLtr
import com.moamen.pos.util.invoiceNumberLtr

@Composable
fun ArabicOrderCard(
    order: Order,
    formattedDate: String,
    currencySymbol: String = "ج.م",
    isAdmin: Boolean = false,
    onReprint: () -> Unit,
    onCancelOrder: () -> Unit = {},
) {
    val showTable = AppSettingsManager.isTableNumbersEnabled(LocalContext.current)
    val isCancelled = order.status == OrderStatus.CANCELLED
    val isRefunded = order.status == OrderStatus.REFUNDED || order.status == OrderStatus.PARTIALLY_REFUNDED

    Card(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onReprint)
                .testTag("order_card_${order.id}"),
        shape = RoundedCornerShape(14.dp),
        colors =
            CardDefaults.cardColors(
                containerColor = if (isCancelled) MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.25f) else MaterialTheme.colorScheme.surface,
            ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        border =
            BorderStroke(
                1.dp,
                if (isCancelled) MaterialTheme.colorScheme.error.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outlineVariant,
            ),
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.common_1, invoiceNumberLtr(order.orderNumber).toString()),
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = if (isCancelled) PosDanger else PosPrimary,
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        // Status Badge
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color =
                                when {
                                    isCancelled -> PosDanger
                                    isRefunded -> Orange600
                                    else -> PosSuccess
                                },
                        ) {
                            Text(
                                text =
                                    when {
                                        isCancelled -> stringResource(R.string.common_2)
                                        isRefunded -> stringResource(R.string.common_5)
                                        else -> stringResource(R.string.common_6)
                                    },
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                maxLines = 1,
                                softWrap = false,
                            )
                        }

                        // Order Type Badge
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color =
                                when (order.orderType) {
                                    OrderType.DELIVERY -> Sky600
                                    OrderType.TAKEAWAY -> Amber600
                                    else -> PosPrimary.copy(alpha = 0.85f)
                                },
                        ) {
                            Text(
                                text =
                                    when (order.orderType) {
                                        OrderType.DELIVERY -> stringResource(R.string.orders_list_components_1)
                                        OrderType.TAKEAWAY -> stringResource(R.string.common_29)
                                        else -> stringResource(R.string.common_30)
                                    },
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                maxLines = 1,
                                softWrap = false,
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                        ) {
                            Text(
                                text = order.paymentMethod,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Text(
                        text = "${order.customerName} ${if (order.customerPhone.isNotBlank()) "(${order.customerPhone})" else ""} • ${formattedDate.asLtr()}",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    order.tableNumber?.takeIf { showTable }?.let { table ->
                        Text(
                            text = stringResource(R.string.cart_table_value, table),
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = Amber600,
                        )
                    }

                    if (order.customerAddress.isNotBlank()) {
                        Text(
                            text = stringResource(R.string.common_9, order.customerAddress.toString()),
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "${Money.format(order.totalAmount)} $currencySymbol",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 16.sp,
                        color = if (isCancelled) PosDanger else MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text =
                            stringResource(
                                R.string.orders_list_components_2,
                                Money.format(order.taxAmount).toString(),
                                currencySymbol.toString(),
                            ),
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Action row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Per-item cancel button removed for security. Voids must be done through dedicated Management/Cancel screen.
                Button(
                    onClick = onReprint,
                    colors = ButtonDefaults.buttonColors(containerColor = PosPrimary),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier.height(32.dp),
                ) {
                    Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        stringResource(R.string.orders_list_components_4),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FilterDropdownMenu(
    label: String,
    selectedValue: String,
    options: List<String>,
    onOptionSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    SearchableStringDropdown(
        label = label,
        options = options,
        selectedOption = selectedValue,
        onOptionSelected = onOptionSelected,
        placeholder = stringResource(R.string.common_all),
        searchPlaceholder = stringResource(R.string.orders_list_components_3),
        modifier = modifier,
    )
}
