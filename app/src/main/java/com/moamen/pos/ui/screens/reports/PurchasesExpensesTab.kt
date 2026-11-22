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
import com.moamen.pos.data.PurchaseReturnReport
import com.moamen.pos.data.model.Expense
import com.moamen.pos.data.model.PurchaseInvoice
import com.moamen.pos.ui.components.LazyKeys
import com.moamen.pos.ui.screens.InvoicePreviewHost
import com.moamen.pos.ui.screens.rememberInvoicePreviewState
import com.moamen.pos.ui.screens.showPurchase
import com.moamen.pos.ui.theme.PosDanger
import com.moamen.pos.ui.theme.PosPrimary
import com.moamen.pos.ui.theme.PosSuccess
import com.moamen.pos.ui.viewmodel.PosViewModel
import com.moamen.pos.ui.viewmodel.SuppliersViewModel
import com.moamen.pos.util.AppDateFormatter
import com.moamen.pos.util.Money
import com.moamen.pos.util.asLtr
import com.moamen.pos.util.invoiceNumberLtr
import org.koin.androidx.compose.koinViewModel
import java.util.Date
import java.util.Locale

// -------------------------------------------------------------
// استعلام المشتريات والمصروفات
// -------------------------------------------------------------
@Composable
fun PurchasesAndExpensesTabContent(
    expenses: List<Expense>,
    purchases: List<PurchaseInvoice>,
    currencySymbol: String,
    viewModel: PosViewModel,
    showPurchases: Boolean = true,
    showExpenses: Boolean = true,
) {
    val suppliersViewModel: SuppliersViewModel = koinViewModel()
    val invoicePreview = rememberInvoicePreviewState()
    val sdf = remember { AppDateFormatter("yyyy/MM/dd HH:mm", Locale.forLanguageTag("ar")) }

    LazyColumn(
        modifier =
            Modifier
                .fillMaxSize()
                .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // قسم فواتير المشتريات
        if (showPurchases) {
            item {
                Text(
                    text = stringResource(R.string.reports_purchases_expenses_tab_5, purchases.size),
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = PosPrimary,
                )
            }
        }

        if (!showPurchases) {
            // هذا العرض لا يشمل فواتير المشتريات
        } else if (purchases.isEmpty()) {
            item {
                Text(
                    text = stringResource(R.string.reports_purchases_expenses_tab_6),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(vertical = 8.dp),
                )
            }
        } else {
            items(purchases, key = { LazyKeys.purchase(it.id) }) { p ->
                val isCancelledPurchase = PurchaseReturnReport.isCancelled(p)
                Card(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .clickable { invoicePreview.showPurchase(suppliersViewModel, p) },
                    shape = RoundedCornerShape(10.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, if (isCancelledPurchase) PosDanger.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text =
                                    stringResource(R.string.common_13, invoiceNumberLtr(p.invoiceNumber).toString()) +
                                        if (isCancelledPurchase) stringResource(R.string.reports_purchases_expenses_tab_1) else "",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "${Money.format(p.totalAmount)} $currencySymbol",
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                color = if (isCancelledPurchase) PosDanger else PosPrimary,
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
                                text = stringResource(R.string.common_4, p.supplierName.toString()),
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = sdf.format(Date(p.createdAt)),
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
                            Text(
                                text =
                                    stringResource(
                                        R.string.reports_purchases_expenses_tab_3,
                                        Money.format(p.paidAmount).toString(),
                                        (Money.format(p.totalAmount - p.paidAmount)).toString(),
                                    ),
                                fontSize = 11.sp,
                                color = if (p.totalAmount > p.paidAmount) PosDanger else PosSuccess,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.reports_purchases_expenses_tab_8, p.paymentType.toString()),
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }
            }
        }

        // قسم المصروفات
        if (showExpenses) {
            item {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.reports_purchases_expenses_tab_4, expenses.size),
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = PosDanger,
                )
            }
        }

        if (!showExpenses) {
            // هذا العرض لا يشمل المصروفات
        } else if (expenses.isEmpty()) {
            item {
                Text(
                    text = stringResource(R.string.reports_purchases_expenses_tab_7),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(vertical = 8.dp),
                )
            }
        } else {
            items(expenses, key = { LazyKeys.expense(it.id) }) { exp ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = exp.title,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text =
                                    stringResource(
                                        R.string.reports_purchases_expenses_tab_2,
                                        exp.category.toString(),
                                        (sdf.format(Date(exp.date)).asLtr()).toString(),
                                    ),
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (exp.notes.isNotBlank()) {
                                Text(
                                    text = stringResource(R.string.common_16, exp.notes.toString()),
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "-${Money.format(exp.amount)} $currencySymbol",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 15.sp,
                            color = PosDanger,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }
        }
    }

    InvoicePreviewHost(state = invoicePreview, viewModel = viewModel)
}
