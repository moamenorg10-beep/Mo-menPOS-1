package com.moamen.pos.ui.screens

import android.widget.Toast
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.moamen.pos.R
import com.moamen.pos.data.DocumentNumbers
import com.moamen.pos.data.model.Order
import com.moamen.pos.data.model.OrderStatus
import com.moamen.pos.data.model.PurchaseInvoice
import com.moamen.pos.data.model.PurchasePaymentStatus
import com.moamen.pos.ui.components.LazyKeys
import com.moamen.pos.ui.components.rememberOrdersWindow
import com.moamen.pos.ui.icons.Close
import com.moamen.pos.ui.icons.DeleteForever
import com.moamen.pos.ui.icons.Search
import com.moamen.pos.ui.icons.Warning
import com.moamen.pos.ui.screens.barcode.InvoiceScanButton
import com.moamen.pos.ui.theme.PosDanger
import com.moamen.pos.ui.viewmodel.PosViewModel
import com.moamen.pos.ui.viewmodel.ReturnsViewModel
import com.moamen.pos.ui.viewmodel.SuppliersViewModel
import com.moamen.pos.util.AppDateFormatter
import com.moamen.pos.util.Money
import com.moamen.pos.util.ReceiptLayout
import com.moamen.pos.util.formatQty
import com.moamen.pos.util.invoiceNumberLtr
import org.koin.androidx.compose.koinViewModel
import java.util.Date
import java.util.Locale

/**
 * Modal dialog for searching and canceling invoices with stock restoration and cash safe balance.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CancelInvoiceDialog(
    viewModel: PosViewModel,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val suppliersViewModel: SuppliersViewModel = koinViewModel()
    val returnsViewModel: ReturnsViewModel = koinViewModel()
    val purchaseInvoices by suppliersViewModel.purchaseInvoices.collectAsStateWithLifecycle()
    val appSettings by viewModel.appSettings.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Sales, 1 = Purchases
    var searchQuery by androidx.compose.runtime.saveable
        .rememberSaveable { mutableStateOf("") }
    val orders by rememberOrdersWindow("cancel_invoice", if (searchQuery.isBlank()) null else 0L)
    var selectedFilter by androidx.compose.runtime.saveable
        .rememberSaveable { mutableStateOf("ACTIVE") } // ALL, ACTIVE, CANCELLED
    var orderToCancel by remember { mutableStateOf<Order?>(null) }
    var purchaseInvoiceToCancel by remember { mutableStateOf<PurchaseInvoice?>(null) }
    var cancelReason by androidx.compose.runtime.saveable
        .rememberSaveable { mutableStateOf("طلب العميل") }
    // معاينة الفاتورة (نفس نافذة الإيصال المستخدمة في الطلبات والمشتريات)
    var receiptToView by remember { mutableStateOf<String?>(null) }
    var orderToPreview by remember { mutableStateOf<Order?>(null) }

    val sdf = remember { AppDateFormatter("yyyy/MM/dd HH:mm", Locale.forLanguageTag("ar")) }

    val filteredOrders =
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

    val filteredPurchases =
        purchaseInvoices.filter { inv ->
            val matchesQuery =
                searchQuery.isBlank() ||
                    DocumentNumbers.matches(inv.invoiceNumber, searchQuery.trim()) ||
                    inv.supplierName.contains(searchQuery.trim(), ignoreCase = true) ||
                    inv.notes.contains(searchQuery.trim(), ignoreCase = true)

            val matchesFilter =
                when (selectedFilter) {
                    "ACTIVE" -> inv.paymentStatus != PurchasePaymentStatus.CANCELLED
                    "CANCELLED" -> inv.paymentStatus == PurchasePaymentStatus.CANCELLED
                    else -> true
                }

            matchesQuery && matchesFilter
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
                        .fillMaxHeight(0.90f)
                        .windowInsetsPadding(WindowInsets.systemBars)
                        .testTag("cancel_invoice_dialog"),
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Header: decorative icon | title + subtitle (takes the remaining width) | close button
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .background(PosDanger)
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color.White.copy(alpha = 0.2f),
                            modifier = Modifier.size(40.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Default.DeleteForever,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(24.dp),
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (selectedTab == 0) "إلغاء فاتورة مبيعات" else "إلغاء فاتورة مشتريات",
                                fontWeight = FontWeight.Bold,
                                fontSize = 17.sp,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = if (selectedTab == 0) "إلغاء الفاتورة واسترجاع المواد للمخزون وتسوية الصندوق" else "إلغاء فاتورة التوريد وخصم المواد من المخزون واسترداد المبالغ",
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
                            modifier =
                                Modifier
                                    .size(36.dp)
                                    .background(Color.White.copy(alpha = 0.2f), CircleShape),
                        ) {
                            Icon(Icons.Default.Close, contentDescription = stringResource(R.string.common_close), tint = Color.White)
                        }
                    }

                    // Invoice Type Tab Navigation
                    TabRow(
                        selectedTabIndex = selectedTab,
                        containerColor = MaterialTheme.colorScheme.surface,
                        contentColor = PosDanger,
                    ) {
                        Tab(
                            selected = selectedTab == 0,
                            onClick = {
                                selectedTab = 0
                                cancelReason = "طلب العميل"
                            },
                            text = {
                                Text(
                                    text = "فواتير المبيعات (${orders.count { it.status == OrderStatus.COMPLETED }})",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            },
                        )
                        Tab(
                            selected = selectedTab == 1,
                            onClick = {
                                selectedTab = 1
                                cancelReason = "إلغاء توريد / بضاعة معيبة"
                            },
                            text = {
                                Text(
                                    text = "فواتير المشتريات (${purchaseInvoices.count { it.paymentStatus != PurchasePaymentStatus.CANCELLED }})",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            },
                        )
                    }

                    // Search and Filter Bar
                    Column(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                    ) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text(if (selectedTab == 0) "بحث برقم الفاتورة أو العميل..." else "بحث برقم الفاتورة أو المورد...", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = "بحث الفواتير", tint = Color.Gray) },
                            trailingIcon = { InvoiceScanButton(onScanned = { searchQuery = it }, testTag = "cancel_scan_button") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().testTag("cancel_search_input"),
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        // نفس مكوّن الفلاتر المستعمل في صفحة الإرجاع (InvoiceStatusFilterChips)
                        InvoiceStatusFilterChips(
                            selectedFilter = selectedFilter,
                            onFilterSelected = { selectedFilter = it },
                            activeLabel = stringResource(R.string.cancel_invoice_dialog_18),
                            doneLabel = stringResource(R.string.common_2),
                            accent = PosDanger,
                            doneKey = INVOICE_FILTER_CANCELLED,
                        )
                    }

                    if (selectedTab == 0) {
                        // Orders List (Sales)
                        if (filteredOrders.isEmpty()) {
                            CancelEmptyState(
                                message = stringResource(R.string.cancel_invoice_dialog_6),
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .weight(1f),
                            )
                        } else {
                            LazyColumn(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .weight(1f)
                                        .padding(horizontal = 16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                contentPadding = PaddingValues(bottom = 16.dp),
                            ) {
                                items(filteredOrders, key = { LazyKeys.order(it.id) }) { order ->
                                    CancelSalesInvoiceCard(
                                        order = order,
                                        currency = appSettings.currencySymbol,
                                        dateText = sdf.format(Date(order.createdAt)),
                                        onPreviewClick = {
                                            returnsViewModel.reprintOrder(order) { text ->
                                                orderToPreview = order
                                                receiptToView = text
                                            }
                                        },
                                        onCancelClick = { orderToCancel = order },
                                    )
                                }
                            }
                        }
                    } else {
                        // Purchase Invoices List
                        if (filteredPurchases.isEmpty()) {
                            CancelEmptyState(
                                message = stringResource(R.string.cancel_invoice_dialog_7),
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .weight(1f),
                            )
                        } else {
                            LazyColumn(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .weight(1f)
                                        .padding(horizontal = 16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                contentPadding = PaddingValues(bottom = 16.dp),
                            ) {
                                items(filteredPurchases, key = { LazyKeys.purchase(it.id) }) { inv ->
                                    CancelPurchaseInvoiceCard(
                                        invoice = inv,
                                        currency = appSettings.currencySymbol,
                                        dateText = sdf.format(Date(inv.createdAt)),
                                        onPreviewClick = {
                                            suppliersViewModel.reprintPurchaseInvoice(inv) { text ->
                                                orderToPreview = null
                                                receiptToView = text
                                            }
                                        },
                                        onCancelClick = { purchaseInvoiceToCancel = inv },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Purchase Invoice Confirmation Alert
    purchaseInvoiceToCancel?.let { targetInvoice ->
        var previewLines by remember(targetInvoice.id) { mutableStateOf<List<CancelPreviewLine>?>(null) }
        LaunchedEffect(targetInvoice.id) {
            suppliersViewModel.loadPurchaseItemsSync(
                targetInvoice.id,
                onLoaded = { items ->
                    previewLines =
                        items.map {
                            CancelPreviewLine(it.itemName, it.quantity.formatQty(it.unit), Money.format(it.totalCost))
                        }
                },
                onFailure = { previewLines = emptyList() },
            )
        }
        AlertDialog(
            onDismissRequest = { purchaseInvoiceToCancel = null },
            icon = {
                Icon(
                    Icons.Default.Warning,
                    contentDescription = null,
                    tint = PosDanger,
                    modifier = Modifier.size(42.dp),
                )
            },
            title = {
                Text(
                    text = stringResource(R.string.cancel_invoice_dialog_15, invoiceNumberLtr(targetInvoice.invoiceNumber).toString()),
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            text = {
                Column {
                    Text(
                        text = stringResource(R.string.common_4, targetInvoice.supplierName.toString()),
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                    )
                    Text(
                        text = "القيمة الإجمالية: ${Money.format(targetInvoice.totalAmount)} ${appSettings.currencySymbol}",
                        fontWeight = FontWeight.Bold,
                        color = PosDanger,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    CancelItemsPreview(lines = previewLines, currency = appSettings.currencySymbol)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "عند تأكيد الإلغاء سيتم فوراً:\n1. خصم المواد الموردة من المخزون تلقائياً.\n2. استرجاع المبلغ المسدد نقداً (${Money.format(targetInvoice.paidAmount)} ${appSettings.currencySymbol}) إلى خزينة الصندوق.\n3. خصم المتبقي الآجل من رصيد ومستحقات المورد.\n4. تغيير حالة الفاتورة إلى 'ملغاة'.",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 18.sp,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = cancelReason,
                        onValueChange = { cancelReason = it },
                        label = { Text(stringResource(R.string.cancel_invoice_dialog_3), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val toCancel = targetInvoice
                        purchaseInvoiceToCancel = null
                        suppliersViewModel.cancelPurchaseInvoice(toCancel.id, cancelReason) { success, msg ->
                            Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PosDanger),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.height(44.dp),
                ) {
                    Text("تأكيد الإلغاء", fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            },
            dismissButton = {
                TextButton(onClick = { purchaseInvoiceToCancel = null }, modifier = Modifier.height(44.dp)) {
                    Text(stringResource(R.string.cancel_invoice_dialog_2), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            },
        )
    }

    // Confirmation Alert
    val overrideGate = rememberOverrideGate()
    overrideGate.Host()
    orderToCancel?.let { targetOrder ->
        var previewLines by remember(targetOrder.id) { mutableStateOf<List<CancelPreviewLine>?>(null) }
        LaunchedEffect(targetOrder.id) {
            returnsViewModel.loadOrderItems(targetOrder.id) { items ->
                previewLines =
                    items.map {
                        CancelPreviewLine(
                            name = ReceiptLayout.itemTitle(it.productName, it.variantName),
                            qty = it.quantity.formatQty(),
                            value = Money.format((Money.multiplyPriceByQty(it.unitPrice, it.quantity) - it.discountAmount).coerceAtLeast(0L)),
                        )
                    }
            }
        }
        AlertDialog(
            onDismissRequest = { orderToCancel = null },
            icon = {
                Icon(
                    Icons.Default.Warning,
                    contentDescription = null,
                    tint = PosDanger,
                    modifier = Modifier.size(42.dp),
                )
            },
            title = {
                Text(
                    text = stringResource(R.string.cancel_invoice_dialog_14, invoiceNumberLtr(targetOrder.orderNumber).toString()),
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            text = {
                Column {
                    Text(
                        text = "القيمة الإجمالية: ${Money.format(targetOrder.totalAmount)} ${appSettings.currencySymbol}",
                        fontWeight = FontWeight.Bold,
                        color = PosDanger,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    CancelItemsPreview(lines = previewLines, currency = appSettings.currencySymbol)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.cancel_invoice_dialog_16),
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 18.sp,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = cancelReason,
                        onValueChange = { cancelReason = it },
                        label = { Text(stringResource(R.string.cancel_invoice_dialog_3), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val toCancel = targetOrder
                        orderToCancel = null
                        overrideGate.cancelOrder(returnsViewModel, toCancel.id, cancelReason, context)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PosDanger),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.height(44.dp),
                ) {
                    Text("تأكيد الإلغاء", fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            },
            dismissButton = {
                TextButton(onClick = { orderToCancel = null }, modifier = Modifier.height(44.dp)) {
                    Text(stringResource(R.string.cancel_invoice_dialog_2), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            },
        )
    }

    // معاينة الفاتورة قبل الإلغاء
    receiptToView?.let { receipt ->
        val previewOrder = orderToPreview
        ReceiptDialog(
            receiptText = receipt,
            receiptImage = previewOrder?.let { o -> suspend { viewModel.renderReceiptBitmap(o) } },
            onDismiss = {
                receiptToView = null
                orderToPreview = null
            },
        )
    }
}
