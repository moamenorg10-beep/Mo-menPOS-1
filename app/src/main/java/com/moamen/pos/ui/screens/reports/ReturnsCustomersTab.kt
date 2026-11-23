package com.moamen.pos.ui.screens.reports

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moamen.pos.R
import com.moamen.pos.data.PurchaseReturnEntry
import com.moamen.pos.data.model.Customer
import com.moamen.pos.data.model.Order
import com.moamen.pos.data.model.ReturnTransaction
import com.moamen.pos.ui.components.LazyKeys
import com.moamen.pos.ui.screens.InvoicePreviewHost
import com.moamen.pos.ui.screens.rememberInvoicePreviewState
import com.moamen.pos.ui.screens.returns.ReturnVoucherCard
import com.moamen.pos.ui.screens.showPurchase
import com.moamen.pos.ui.screens.showReturn
import com.moamen.pos.ui.theme.Amber700
import com.moamen.pos.ui.theme.PosDanger
import com.moamen.pos.ui.theme.PosPrimary
import com.moamen.pos.ui.theme.PosSuccess
import com.moamen.pos.ui.theme.Rose700
import com.moamen.pos.ui.viewmodel.PosViewModel
import com.moamen.pos.ui.viewmodel.ReturnsViewModel
import com.moamen.pos.ui.viewmodel.SuppliersViewModel
import com.moamen.pos.util.AppDateFormatter
import com.moamen.pos.util.Money
import com.moamen.pos.util.invoiceNumberLtr
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel
import java.util.Date
import java.util.Locale

// -------------------------------------------------------------
// استعلام المرتجعات والعملاء
// -------------------------------------------------------------
@Composable
fun ReturnsAndCustomersTabContent(
    returns: List<ReturnTransaction>,
    purchaseReturns: List<PurchaseReturnEntry>,
    customers: List<Customer>,
    orders: List<Order>,
    currencySymbol: String,
    viewModel: PosViewModel,
    showSalesReturns: Boolean = true,
    showPurchaseReturns: Boolean = true,
    showCustomerStats: Boolean = true,
) {
    val suppliersViewModel: SuppliersViewModel = koinViewModel()
    val invoicePreview = rememberInvoicePreviewState()
    val returnsViewModel: ReturnsViewModel = koinViewModel()
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val sdf = remember { AppDateFormatter("yyyy/MM/dd HH:mm", Locale.forLanguageTag("ar")) }

    LazyColumn(
        modifier =
            Modifier
                .fillMaxSize()
                .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // ---------- مرتجعات المبيعات ----------
        if (showSalesReturns) {
            item {
                Text(
                    text =
                        stringResource(
                            R.string.reports_returns_customers_tab_10,
                            returns.size,
                            (Money.format(returns.sumOf { it.totalRefundAmount })).toString(),
                            currencySymbol.toString(),
                        ),
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = Rose700,
                )
            }
        }

        if (!showSalesReturns) {
            // هذا العرض لا يشمل مرتجعات المبيعات
        } else if (returns.isEmpty()) {
            item {
                Text(
                    text = stringResource(R.string.reports_returns_customers_tab_7),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(vertical = 8.dp),
                )
            }
        } else {
            items(returns, key = { LazyKeys.returnTx(it.id) }) { ret ->
                ReturnVoucherCard(
                    returnTx = ret,
                    currency = currencySymbol,
                    formattedDate = sdf.format(Date(ret.createdAt)),
                    onReprint = { invoicePreview.showReturn(returnsViewModel, ret) },
                    onClick = { invoicePreview.showReturn(returnsViewModel, ret) },
                )
            }
        }

        // ---------- مرتجعات المشتريات (قسم مستقل عن المشتريات والمبيعات) ----------
        if (showPurchaseReturns) {
            item {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text =
                        stringResource(
                            R.string.reports_returns_customers_tab_11,
                            purchaseReturns.size,
                            (Money.format(purchaseReturns.sumOf { it.amount })).toString(),
                            currencySymbol.toString(),
                        ),
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = PosDanger,
                )
            }
        }

        if (!showPurchaseReturns) {
            // هذا العرض لا يشمل مرتجعات المشتريات
        } else if (purchaseReturns.isEmpty()) {
            item {
                Text(
                    text = stringResource(R.string.reports_returns_customers_tab_8),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(vertical = 8.dp),
                )
            }
        } else {
            items(purchaseReturns, key = { "purchase_return_${it.id}" }) { entry ->
                Card(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .clickable {
                                scope.launch {
                                    suppliersViewModel.getPurchaseInvoiceById(entry.purchaseInvoiceId)?.let { invoicePreview.showPurchase(suppliersViewModel, it) }
                                }
                            },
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
                            Text(
                                text =
                                    stringResource(
                                        R.string.reports_returns_customers_tab_9,
                                        invoiceNumberLtr(entry.invoiceNumber).toString(),
                                    ),
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "-${Money.format(entry.amount)} $currencySymbol",
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                color = PosDanger,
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
                            Text(
                                text = stringResource(R.string.common_4, entry.supplierName.toString()),
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = sdf.format(Date(entry.timestamp)),
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                        if (entry.reason.isNotBlank()) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = stringResource(R.string.reports_returns_customers_tab_1, entry.reason.toString()),
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }

        if (showCustomerStats) {
            item {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = stringResource(R.string.reports_returns_customers_tab_5, customers.size),
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = PosPrimary,
                )
            }
        }

        if (showCustomerStats) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        ArabicReportStatRow(
                            label = stringResource(R.string.reports_returns_customers_tab_3),
                            value = stringResource(R.string.customers_list_body_1, customers.size),
                            color = PosPrimary,
                        )
                        val totalPoints = customers.sumOf { it.points }
                        ArabicReportStatRow(
                            label = stringResource(R.string.reports_returns_customers_tab_4),
                            value = stringResource(R.string.common_34, totalPoints.toString()),
                            color = Amber700,
                        )
                        val linkedOrders = orders.count { it.customerId != null && it.customerId > 0 }
                        ArabicReportStatRow(
                            label = stringResource(R.string.reports_returns_customers_tab_6),
                            value = stringResource(R.string.reports_returns_customers_tab_2, linkedOrders.toString()),
                            color = PosSuccess,
                            isBold = true,
                        )
                    }
                }
            }
        }
    }

    InvoicePreviewHost(state = invoicePreview, viewModel = viewModel)
}
