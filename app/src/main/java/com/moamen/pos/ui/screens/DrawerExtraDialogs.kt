package com.moamen.pos.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.moamen.pos.R
import com.moamen.pos.data.DocumentNumbers
import com.moamen.pos.data.model.OrderStatus
import com.moamen.pos.data.model.PurchasePaymentStatus
import com.moamen.pos.data.model.PurchasePaymentType
import com.moamen.pos.domain.permission.ActionPermission
import com.moamen.pos.ui.components.LazyKeys
import com.moamen.pos.ui.components.rememberOrdersWindow
import com.moamen.pos.ui.icons.Close
import com.moamen.pos.ui.icons.Edit
import com.moamen.pos.ui.icons.Search
import com.moamen.pos.ui.viewmodel.PosViewModel
import com.moamen.pos.ui.viewmodel.ReturnsViewModel
import com.moamen.pos.ui.viewmodel.SuppliersViewModel
import com.moamen.pos.util.AppDateFormatter
import com.moamen.pos.util.Money
import com.moamen.pos.util.asLtr
import com.moamen.pos.util.invoiceNumberLtr
import org.koin.androidx.compose.koinViewModel
import java.util.Date
import java.util.Locale

/**
 * Edit Invoice Dialog: Select active invoice to edit in POS cart or Purchases
 */
@Composable
fun EditInvoiceDialog(
    viewModel: PosViewModel,
    onNavigateToPos: () -> Unit,
    onNavigateToPurchases: () -> Unit = {},
    onDismiss: () -> Unit,
) {
    val overrideGate = rememberOverrideGate()
    overrideGate.Host()
    val suppliersViewModel: SuppliersViewModel = koinViewModel()
    val purchaseInvoices by suppliersViewModel.purchaseInvoices.collectAsStateWithLifecycle()
    val appSettings by viewModel.appSettings.collectAsStateWithLifecycle()
    val invoicePreview = rememberInvoicePreviewState()
    val returnsViewModel: ReturnsViewModel = koinViewModel()
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Sales, 1 = Purchases
    var searchQuery by rememberSaveable { mutableStateOf("") }
    val orders by rememberOrdersWindow("edit_invoice", if (searchQuery.isBlank()) null else 0L)
    val sdf = remember { AppDateFormatter("yyyy/MM/dd HH:mm", Locale.forLanguageTag("ar")) }

    val activeOrders =
        orders.filter {
            it.status == OrderStatus.COMPLETED && (
                DocumentNumbers.matches(it.orderNumber, searchQuery.trim()) ||
                    it.customerName.contains(searchQuery.trim(), ignoreCase = true)
            )
        }

    val activePurchases =
        purchaseInvoices.filter {
            it.paymentStatus != PurchasePaymentStatus.CANCELLED && (
                DocumentNumbers.matches(it.invoiceNumber, searchQuery.trim()) ||
                    it.supplierName.contains(searchQuery.trim(), ignoreCase = true) ||
                    it.notes.contains(searchQuery.trim(), ignoreCase = true)
            )
        }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier =
                    Modifier
                        .fillMaxWidth(0.95f)
                        .fillMaxHeight(0.88f)
                        .windowInsetsPadding(WindowInsets.systemBars),
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.primary)
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Edit, contentDescription = null, tint = Color.White)
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text =
                                        if (selectedTab == 0) {
                                            stringResource(
                                                R.string.drawer_extra_dialogs_3,
                                            )
                                        } else {
                                            stringResource(R.string.drawer_extra_dialogs_4)
                                        },
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 17.sp,
                                    color = Color.White,
                                )
                                Text(
                                    text =
                                        if (selectedTab ==
                                            0
                                        ) {
                                            stringResource(R.string.drawer_extra_dialogs_1)
                                        } else {
                                            stringResource(R.string.drawer_extra_dialogs_2)
                                        },
                                    fontSize = 11.sp,
                                    color = Color.White.copy(alpha = 0.85f),
                                )
                            }
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Default.Close, contentDescription = stringResource(R.string.common_close), tint = Color.White)
                        }
                    }

                    TabRow(
                        selectedTabIndex = selectedTab,
                        containerColor = MaterialTheme.colorScheme.surface,
                        contentColor = MaterialTheme.colorScheme.primary,
                    ) {
                        Tab(
                            selected = selectedTab == 0,
                            onClick = {
                                selectedTab = 0
                                searchQuery = ""
                            },
                            text = {
                                Text(
                                    text =
                                        stringResource(
                                            R.string.cancel_invoice_dialog_4,
                                            (orders.count { it.status == OrderStatus.COMPLETED }).toString(),
                                        ),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                )
                            },
                        )
                        Tab(
                            selected = selectedTab == 1,
                            onClick = {
                                selectedTab = 1
                                searchQuery = ""
                            },
                            text = {
                                Text(
                                    text =
                                        stringResource(
                                            R.string.cancel_invoice_dialog_5,
                                            (
                                                purchaseInvoices.count {
                                                    it.paymentStatus != PurchasePaymentStatus.CANCELLED
                                                }
                                            ).toString(),
                                        ),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                )
                            },
                        )
                    }

                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = {
                            Text(
                                if (selectedTab == 0) {
                                    stringResource(R.string.common_11)
                                } else {
                                    stringResource(R.string.common_24)
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Default.Close, contentDescription = stringResource(R.string.common_clear))
                                }
                            }
                        },
                        singleLine = true,
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                    )

                    if (selectedTab == 0) {
                        if (activeOrders.isEmpty()) {
                            Box(modifier = Modifier.fillMaxSize().weight(1f), contentAlignment = Alignment.Center) {
                                Text(stringResource(R.string.drawer_extra_dialogs_5), color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        } else {
                            LazyColumn(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .weight(1f)
                                        .padding(horizontal = 16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                contentPadding = PaddingValues(bottom = 16.dp),
                            ) {
                                items(activeOrders, key = { LazyKeys.order(it.id) }) { order ->
                                    Card(
                                        shape = RoundedCornerShape(12.dp),
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                        modifier = Modifier.fillMaxWidth().clickable { invoicePreview.showOrder(returnsViewModel, order) },
                                    ) {
                                        Row(
                                            modifier =
                                                Modifier
                                                    .fillMaxWidth()
                                                    .padding(14.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    stringResource(R.string.common_1, invoiceNumberLtr(order.orderNumber).toString()),
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 14.sp,
                                                    color = MaterialTheme.colorScheme.primary,
                                                )
                                                Text(
                                                    "${order.customerName} • ${sdf.format(Date(order.createdAt)).asLtr()}",
                                                    fontSize = 11.sp,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                                Text(
                                                    "${Money.format(order.totalAmount)} ${appSettings.currencySymbol}",
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 14.sp,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                )
                                            }

                                            Button(
                                                onClick = {
                                                    overrideGate.run(setOf(ActionPermission.INVOICE_EDIT), order.id) {
                                                        viewModel.loadOrderForEdit(order) {
                                                            onDismiss()
                                                            onNavigateToPos()
                                                        }
                                                    }
                                                },
                                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                                                shape = RoundedCornerShape(8.dp),
                                                modifier = Modifier.height(36.dp),
                                            ) {
                                                Text(
                                                    stringResource(R.string.common_edit),
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 12.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        if (activePurchases.isEmpty()) {
                            Box(modifier = Modifier.fillMaxSize().weight(1f), contentAlignment = Alignment.Center) {
                                Text(stringResource(R.string.drawer_extra_dialogs_6), color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        } else {
                            LazyColumn(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .weight(1f)
                                        .padding(horizontal = 16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                contentPadding = PaddingValues(bottom = 16.dp),
                            ) {
                                items(activePurchases, key = { LazyKeys.purchase(it.id) }) { inv ->
                                    val payTypeLabel =
                                        when (inv.paymentType) {
                                            PurchasePaymentType.CREDIT -> stringResource(R.string.common_credit)
                                            PurchasePaymentType.BANK -> stringResource(R.string.common_25)
                                            else -> stringResource(R.string.common_cash)
                                        }
                                    Card(
                                        shape = RoundedCornerShape(12.dp),
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                        modifier = Modifier.fillMaxWidth().clickable { invoicePreview.showPurchase(suppliersViewModel, inv) },
                                    ) {
                                        Row(
                                            modifier =
                                                Modifier
                                                    .fillMaxWidth()
                                                    .padding(14.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    stringResource(R.string.common_13, invoiceNumberLtr(inv.invoiceNumber).toString()),
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 14.sp,
                                                    color = MaterialTheme.colorScheme.primary,
                                                )
                                                Text(
                                                    stringResource(
                                                        R.string.common_10,
                                                        inv.supplierName.toString(),
                                                        (sdf.format(Date(inv.createdAt)).asLtr()).toString(),
                                                    ),
                                                    fontSize = 11.sp,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                                Text(
                                                    stringResource(
                                                        R.string.drawer_extra_dialogs_7,
                                                        payTypeLabel.toString(),
                                                        Money.format(inv.totalAmount).toString(),
                                                        appSettings.currencySymbol.toString(),
                                                    ),
                                                    fontSize = 11.sp,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                                                )
                                                Text(
                                                    "${Money.format(inv.totalAmount)} ${appSettings.currencySymbol}",
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 14.sp,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                )
                                            }

                                            Button(
                                                onClick = {
                                                    suppliersViewModel.loadPurchaseInvoiceForEdit(inv) {
                                                        onDismiss()
                                                        onNavigateToPurchases()
                                                    }
                                                },
                                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                                                shape = RoundedCornerShape(8.dp),
                                                modifier = Modifier.height(36.dp),
                                            ) {
                                                Text(
                                                    stringResource(R.string.common_edit),
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 12.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    InvoicePreviewHost(state = invoicePreview, viewModel = viewModel)
}
