package com.moamen.pos.ui.screens.reports

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moamen.pos.R
import com.moamen.pos.data.DocumentNumbers
import com.moamen.pos.data.model.Order
import com.moamen.pos.data.model.OrderType
import com.moamen.pos.ui.components.LazyKeys
import com.moamen.pos.ui.icons.Close
import com.moamen.pos.ui.icons.Search
import com.moamen.pos.ui.screens.InvoicePreviewHost
import com.moamen.pos.ui.screens.rememberInvoicePreviewState
import com.moamen.pos.ui.screens.showOrder
import com.moamen.pos.ui.theme.Amber500
import com.moamen.pos.ui.theme.Amber700
import com.moamen.pos.ui.theme.PosDanger
import com.moamen.pos.ui.theme.PosPrimary
import com.moamen.pos.ui.theme.PosSuccess
import com.moamen.pos.ui.viewmodel.PosViewModel
import com.moamen.pos.ui.viewmodel.ReturnsViewModel
import com.moamen.pos.util.AppDateFormatter
import com.moamen.pos.util.Money
import com.moamen.pos.util.invoiceNumberLtr
import org.koin.androidx.compose.koinViewModel
import java.util.Date
import java.util.Locale

// -------------------------------------------------------------
// استعلام فواتير المبيعات
// -------------------------------------------------------------
@Composable
fun OrdersQueryTabContent(
    orders: List<Order>,
    currencySymbol: String,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    viewModel: PosViewModel,
) {
    val invoicePreview = rememberInvoicePreviewState()
    val returnsViewModel: ReturnsViewModel = koinViewModel()
    val sdf = remember { AppDateFormatter("yyyy/MM/dd HH:mm", Locale.forLanguageTag("ar")) }

    val filteredList =
        remember(orders, searchQuery) {
            if (searchQuery.isBlank()) {
                orders
            } else {
                orders.filter {
                    DocumentNumbers.matches(it.orderNumber, searchQuery) ||
                        it.customerName.contains(searchQuery, ignoreCase = true) ||
                        it.customerPhone.contains(searchQuery, ignoreCase = true) ||
                        it.paymentMethod.contains(searchQuery, ignoreCase = true)
                }
            }
        }

    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .padding(12.dp),
    ) {
        // حقل البحث
        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchQueryChange,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .testTag("orders_query_search_input"),
            placeholder = { Text(stringResource(R.string.common_11), maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false) },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = stringResource(R.string.common_search)) },
            trailingIcon = {
                if (searchQuery.isNotBlank()) {
                    IconButton(onClick = { onSearchQueryChange("") }) {
                        Icon(Icons.Default.Close, contentDescription = stringResource(R.string.common_clear))
                    }
                }
            },
            singleLine = true,
            maxLines = 1,
            shape = RoundedCornerShape(10.dp),
        )

        Spacer(modifier = Modifier.height(10.dp))

        if (filteredList.isEmpty()) {
            Box(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.reports_orders_query_tab_5),
                    color = Color.Gray,
                    fontSize = 14.sp,
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(filteredList, key = { LazyKeys.order(it.id) }) { order ->
                    Card(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .clickable { invoicePreview.showOrder(returnsViewModel, order) },
                        shape = RoundedCornerShape(10.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = "${invoiceNumberLtr(order.orderNumber)}",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp,
                                        color = PosPrimary,
                                        modifier = Modifier.weight(1f, fill = false),
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Surface(
                                        shape = RoundedCornerShape(4.dp),
                                        color =
                                            when (order.status) {
                                                STATUS_CANCELLED -> PosDanger.copy(alpha = 0.15f)
                                                STATUS_REFUNDED, STATUS_PARTIALLY_REFUNDED -> Amber500.copy(alpha = 0.15f)
                                                else -> PosSuccess.copy(alpha = 0.15f)
                                            },
                                    ) {
                                        Text(
                                            text =
                                                when (order.status) {
                                                    STATUS_CANCELLED -> stringResource(R.string.common_2)
                                                    STATUS_REFUNDED -> stringResource(R.string.reports_orders_query_tab_1)
                                                    STATUS_PARTIALLY_REFUNDED -> stringResource(R.string.reports_orders_query_tab_2)
                                                    else -> stringResource(R.string.common_6)
                                                },
                                            color =
                                                when (order.status) {
                                                    STATUS_CANCELLED -> PosDanger
                                                    STATUS_REFUNDED, STATUS_PARTIALLY_REFUNDED -> Amber700
                                                    else -> PosSuccess
                                                },
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                            maxLines = 1,
                                            softWrap = false,
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "${Money.format(order.totalAmount)} $currencySymbol",
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 16.sp,
                                    color = PosPrimary,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }

                            Spacer(modifier = Modifier.height(6.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = stringResource(R.string.common_22, order.customerName.toString()),
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = sdf.format(Date(order.createdAt)),
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }

                            Spacer(modifier = Modifier.height(4.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                val typeLabel =
                                    when (order.orderType) {
                                        OrderType.DELIVERY -> stringResource(R.string.reports_orders_query_tab_8)
                                        OrderType.TAKEAWAY -> stringResource(R.string.reports_orders_query_tab_7)
                                        else -> stringResource(R.string.reports_orders_query_tab_6)
                                    }
                                Text(
                                    text =
                                        stringResource(
                                            R.string.reports_orders_query_tab_4,
                                            typeLabel.toString(),
                                            order.paymentMethod.toString(),
                                        ),
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                val profit = (order.totalAmount - order.taxAmount) - order.totalFoodCost
                                Text(
                                    text =
                                        stringResource(
                                            R.string.reports_orders_query_tab_3,
                                            Money.format(profit).toString(),
                                            currencySymbol.toString(),
                                        ),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (profit >= 0) PosSuccess else PosDanger,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    InvoicePreviewHost(state = invoicePreview, viewModel = viewModel)
}
