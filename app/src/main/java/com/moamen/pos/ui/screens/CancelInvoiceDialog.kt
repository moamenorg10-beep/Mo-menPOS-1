package com.moamen.pos.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.moamen.pos.data.DocumentNumbers
import com.moamen.pos.data.model.Order
import com.moamen.pos.data.model.OrderStatus
import com.moamen.pos.data.model.PurchaseInvoice
import com.moamen.pos.data.model.PurchasePaymentStatus
import com.moamen.pos.data.model.PurchasePaymentType
import com.moamen.pos.ui.components.LazyKeys
import com.moamen.pos.ui.components.rememberOrdersWindow
import com.moamen.pos.ui.icons.Close
import com.moamen.pos.ui.icons.DeleteForever
import com.moamen.pos.ui.icons.Receipt
import com.moamen.pos.ui.icons.Search
import com.moamen.pos.ui.icons.Visibility
import com.moamen.pos.ui.icons.Warning
import com.moamen.pos.ui.theme.Orange600
import com.moamen.pos.ui.theme.PosDanger
import com.moamen.pos.ui.theme.PosPrimary
import com.moamen.pos.ui.theme.PosSuccess
import com.moamen.pos.ui.viewmodel.PosViewModel
import com.moamen.pos.ui.viewmodel.SuppliersViewModel
import com.moamen.pos.util.AppDateFormatter
import com.moamen.pos.util.Money
import com.moamen.pos.util.ReceiptLayout
import com.moamen.pos.util.asLtr
import com.moamen.pos.util.formatQty
import com.moamen.pos.util.invoiceNumberLtr
import com.moamen.pos.util.orderTypeLabelAr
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
    val purchaseInvoices by suppliersViewModel.purchaseInvoices.collectAsStateWithLifecycle()
    val appSettings by viewModel.appSettings.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Sales, 1 = Purchases
    var searchQuery by remember { mutableStateOf("") }
    val orders by rememberOrdersWindow("cancel_invoice", if (searchQuery.isBlank()) null else 0L)
    var selectedFilter by remember { mutableStateOf("ACTIVE") } // ALL, ACTIVE, CANCELLED
    var orderToCancel by remember { mutableStateOf<Order?>(null) }
    var purchaseInvoiceToCancel by remember { mutableStateOf<PurchaseInvoice?>(null) }
    var cancelReason by remember { mutableStateOf("طلب العميل") }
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
                            Icon(Icons.Default.Close, contentDescription = "إغلاق", tint = Color.White)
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
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .testTag("cancel_search_input"),
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        // نفس مكوّن الفلاتر المستعمل في صفحة الإرجاع (InvoiceStatusFilterChips)
                        InvoiceStatusFilterChips(
                            selectedFilter = selectedFilter,
                            onFilterSelected = { selectedFilter = it },
                            activeLabel = "قابلة للإلغاء",
                            doneLabel = "ملغاة",
                            accent = PosDanger,
                            doneKey = INVOICE_FILTER_CANCELLED,
                        )
                    }

                    if (selectedTab == 0) {
                        // Orders List (Sales)
                        if (filteredOrders.isEmpty()) {
                            CancelEmptyState(
                                message = "لا توجد فواتير مبيعات مطابقة لخيارات البحث",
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
                                            viewModel.reprintOrder(order) { text ->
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
                                message = "لا توجد فواتير مشتريات مطابقة لخيارات البحث",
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
                                            viewModel.reprintPurchaseInvoice(inv) { text ->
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
            viewModel.loadPurchaseItemsSync(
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
                    text = "تأكيد إلغاء فاتورة مشتريات ${invoiceNumberLtr(targetInvoice.invoiceNumber)}",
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
                        text = "المورد: ${targetInvoice.supplierName}",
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
                        label = { Text("سبب الإلغاء", maxLines = 1, overflow = TextOverflow.Ellipsis) },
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
                        viewModel.cancelPurchaseInvoice(toCancel.id, cancelReason) { success, msg ->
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
                    Text("تراجع", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            },
        )
    }

    // Confirmation Alert
    orderToCancel?.let { targetOrder ->
        var previewLines by remember(targetOrder.id) { mutableStateOf<List<CancelPreviewLine>?>(null) }
        LaunchedEffect(targetOrder.id) {
            viewModel.loadOrderItems(targetOrder.id) { items ->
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
                    text = "تأكيد إلغاء الفاتورة ${invoiceNumberLtr(targetOrder.orderNumber)}",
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
                        text = "عند تأكيد الإلغاء سيتم فوراً:\n1. إرجاع جميع كميات المواد المباعة إلى المخزون تلقائياً.\n2. خصم المبلغ من رصيد الصندوق وإثبات حركة استرداد نقدية.\n3. تغيير حالة الفاتورة إلى 'ملغاة'.",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 18.sp,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = cancelReason,
                        onValueChange = { cancelReason = it },
                        label = { Text("سبب الإلغاء", maxLines = 1, overflow = TextOverflow.Ellipsis) },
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
                        viewModel.cancelOrder(toCancel.id, cancelReason) { success, msg ->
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
                TextButton(onClick = { orderToCancel = null }, modifier = Modifier.height(44.dp)) {
                    Text("تراجع", maxLines = 1, overflow = TextOverflow.Ellipsis)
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

/** سطر مبسّط من أصناف الفاتورة يُعرض داخل نافذة تأكيد الإلغاء. */
private data class CancelPreviewLine(
    val name: String,
    val qty: String,
    val value: String,
)

@Composable
private fun CancelItemsPreview(
    lines: List<CancelPreviewLine>?,
    currency: String,
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(
                text = "أصناف الفاتورة",
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                color = PosPrimary,
            )
            Spacer(modifier = Modifier.height(4.dp))
            when {
                lines == null -> {
                    Text(
                        "جارٍ تحميل الأصناف...",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                lines.isEmpty() -> {
                    Text(
                        "لا توجد أصناف لعرضها",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                else -> {
                    Column(
                        modifier =
                            Modifier
                                .heightIn(max = 150.dp)
                                .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        lines.forEach { line ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = line.name,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "× ${line.qty}",
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    softWrap = false,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "${line.value} $currency",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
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
}

// ---------------------------------------------------------------------------------------------
// Invoice cards
//
// Layout (RTL, top to bottom):
//   1. title (takes all remaining width, may wrap to 2 lines)  |  status chip (never wraps)
//   2. customer/supplier • date
//   3. payment / type details
//   4. amount (never wraps)                                    |  cancel button (never wraps)
//
// The previous layout put the title, chip, amount and button in two competing columns, so the long
// invoice number squeezed the chip and the amount to a few dp and their text wrapped letter by letter.
// ---------------------------------------------------------------------------------------------

@Composable
private fun CancelEmptyState(
    message: String,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                Icons.Default.Receipt,
                contentDescription = null,
                tint = Color.LightGray,
                modifier = Modifier.size(54.dp),
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = message,
                color = Color.Gray,
                fontSize = 14.sp,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
internal fun CancelStatusChip(
    label: String,
    color: Color,
) {
    Surface(shape = RoundedCornerShape(6.dp), color = color) {
        Text(
            text = label,
            color = Color.White,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
        )
    }
}

@Composable
internal fun CancelInvoiceCardFrame(
    isCancelled: Boolean,
    onClick: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors =
            CardDefaults.cardColors(
                containerColor = if (isCancelled) PosDanger.copy(alpha = 0.1f) else MaterialTheme.colorScheme.surface,
            ),
        border =
            BorderStroke(
                1.dp,
                if (isCancelled) PosDanger.copy(alpha = 0.4f) else MaterialTheme.colorScheme.outlineVariant,
            ),
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick),
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
            content = content,
        )
    }
}

/** Bottom row of a card: amount on the start side, cancel button (or a state label) on the end side. */
@Composable
private fun CancelCardFooter(
    amountText: String,
    isCancelled: Boolean,
    canCancel: Boolean,
    stateLabel: String,
    buttonTag: String?,
    onPreviewClick: () -> Unit,
    onCancelClick: () -> Unit,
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
                        .then(if (buttonTag != null) Modifier.testTag(buttonTag.replace("cancel_btn_", "preview_btn_")) else Modifier),
            ) {
                Icon(
                    Icons.Default.Visibility,
                    contentDescription = "معاينة الفاتورة",
                    tint = PosPrimary,
                    modifier = Modifier.size(20.dp),
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            if (canCancel) {
                Button(
                    onClick = onCancelClick,
                    colors = ButtonDefaults.buttonColors(containerColor = PosDanger),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                    modifier =
                        Modifier
                            .height(38.dp)
                            .then(if (buttonTag != null) Modifier.testTag(buttonTag) else Modifier),
                ) {
                    Icon(Icons.Default.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        "إلغاء",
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

@Composable
private fun CancelSalesInvoiceCard(
    order: Order,
    currency: String,
    dateText: String,
    onPreviewClick: () -> Unit,
    onCancelClick: () -> Unit,
) {
    val isCancelled = order.status == OrderStatus.CANCELLED
    val isRefunded = order.status == OrderStatus.REFUNDED || order.status == OrderStatus.PARTIALLY_REFUNDED

    CancelInvoiceCardFrame(isCancelled = isCancelled, onClick = onPreviewClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "فاتورة ${invoiceNumberLtr(order.orderNumber)}",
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
                    when {
                        isCancelled -> "ملغاة"
                        isRefunded -> "مرتجعة"
                        else -> "مكتملة"
                    },
                color =
                    when {
                        isCancelled -> PosDanger
                        isRefunded -> Orange600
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
            text = "طريقة الدفع: ${order.paymentMethod} • النوع: ${orderTypeLabelAr(order.orderType)}",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )

        Spacer(modifier = Modifier.height(10.dp))

        CancelCardFooter(
            amountText = "${Money.format(order.totalAmount)} $currency",
            isCancelled = isCancelled,
            canCancel = !isCancelled && !isRefunded,
            stateLabel = if (isCancelled) "ملغاة" else "مرتجعة",
            buttonTag = "cancel_btn_${order.id}",
            onPreviewClick = onPreviewClick,
            onCancelClick = onCancelClick,
        )
    }
}

@Composable
private fun CancelPurchaseInvoiceCard(
    invoice: PurchaseInvoice,
    currency: String,
    dateText: String,
    onPreviewClick: () -> Unit,
    onCancelClick: () -> Unit,
) {
    val isCancelled = invoice.paymentStatus == PurchasePaymentStatus.CANCELLED
    val paymentTypeLabel =
        when (invoice.paymentType) {
            PurchasePaymentType.CREDIT -> "آجل"
            PurchasePaymentType.BANK -> "تحويل بنكي"
            else -> "نقدي"
        }

    CancelInvoiceCardFrame(isCancelled = isCancelled, onClick = onPreviewClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "فاتورة توريد ${invoiceNumberLtr(invoice.invoiceNumber)}",
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                color = if (isCancelled) PosDanger else PosPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Spacer(modifier = Modifier.width(8.dp))
            CancelStatusChip(
                label = if (isCancelled) "ملغاة" else "نشطة",
                color = if (isCancelled) PosDanger else PosSuccess,
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = "المورد: ${invoice.supplierName} • ${dateText.asLtr()}",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = "نوع الدفع: $paymentTypeLabel • مسدد: ${Money.format(invoice.paidAmount)} $currency",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (invoice.notes.isNotBlank()) {
            Text(
                text = "ملاحظات: ${invoice.notes}",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        CancelCardFooter(
            amountText = "${Money.format(invoice.totalAmount)} $currency",
            isCancelled = isCancelled,
            canCancel = !isCancelled,
            stateLabel = "ملغاة",
            buttonTag = null,
            onPreviewClick = onPreviewClick,
            onCancelClick = onCancelClick,
        )
    }
}
