package com.moamen.pos.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.moamen.pos.R
import com.moamen.pos.data.DocumentNumbers
import com.moamen.pos.data.model.Order
import com.moamen.pos.data.model.OrderStatus
import com.moamen.pos.data.model.OrderType
import com.moamen.pos.ui.components.LazyKeys
import com.moamen.pos.ui.components.rememberOrdersFilterWindow
import com.moamen.pos.ui.icons.ArrowBack
import com.moamen.pos.ui.icons.Receipt
import com.moamen.pos.ui.icons.RestartAlt
import com.moamen.pos.ui.icons.Search
import com.moamen.pos.ui.icons.Warning
import com.moamen.pos.ui.screens.barcode.InvoiceSearchTrailing
import com.moamen.pos.ui.theme.PosDanger
import com.moamen.pos.ui.theme.PosPrimary
import com.moamen.pos.ui.theme.PosSuccess
import com.moamen.pos.ui.viewmodel.PosViewModel
import com.moamen.pos.ui.viewmodel.ReturnsViewModel
import com.moamen.pos.ui.viewmodel.SessionViewModel
import com.moamen.pos.ui.viewmodel.ShiftsViewModel
import com.moamen.pos.util.AppDateFormatter
import com.moamen.pos.util.Money
import com.moamen.pos.util.invoiceNumberLtr
import org.koin.androidx.compose.koinViewModel
import java.util.Calendar
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OrdersScreen(
    viewModel: PosViewModel,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val sessionViewModel: SessionViewModel = koinViewModel()
    val shiftsViewModel: ShiftsViewModel = koinViewModel()
    val returnsViewModel: ReturnsViewModel = koinViewModel()
    val appSettings by viewModel.appSettings.collectAsStateWithLifecycle()
    val activeShift by shiftsViewModel.activeShift.collectAsStateWithLifecycle()
    val allShifts by shiftsViewModel.shifts.collectAsStateWithLifecycle()
    val currentUser by sessionViewModel.currentUser.collectAsStateWithLifecycle()

    var receiptToView by remember { mutableStateOf<String?>(null) }
    var kitchenToView by remember { mutableStateOf<String?>(null) }
    var orderToReprint by remember { mutableStateOf<Order?>(null) }
    var orderToCancel by remember { mutableStateOf<Order?>(null) }
    var cancelReason by androidx.compose.runtime.saveable
        .rememberSaveable { mutableStateOf("طلب العميل") }
    var showFullCancelDialog by androidx.compose.runtime.saveable
        .rememberSaveable { mutableStateOf(false) }

    var searchQuery by androidx.compose.runtime.saveable
        .rememberSaveable { mutableStateOf("") }
    var statusFilter by androidx.compose.runtime.saveable
        .rememberSaveable { mutableStateOf("الكل") } // الكل, مكتملة, ملغاة, مرتجعة
    var typeFilter by androidx.compose.runtime.saveable
        .rememberSaveable { mutableStateOf("الكل") } // الكل, صالة, سفري, دليفري
    val currentShiftPreset = stringResource(R.string.orders_screen_10)
    var datePreset by remember { mutableStateOf(currentShiftPreset) } // الشفت الحالي, اليوم, الأمس, آخر 7 أيام, هذا الشهر, الكل, تاريخ مخصص
    val dateFormater = remember { AppDateFormatter("yyyy/MM/dd", Locale.US) }
    val todayStr = remember { dateFormater.format(Date()) }

    var fromDateStr by androidx.compose.runtime.saveable
        .rememberSaveable { mutableStateOf("") }
    var toDateStr by androidx.compose.runtime.saveable
        .rememberSaveable { mutableStateOf("") }
    var fromTimeStr by androidx.compose.runtime.saveable
        .rememberSaveable { mutableStateOf("00:00") }
    var toTimeStr by androidx.compose.runtime.saveable
        .rememberSaveable { mutableStateOf("23:59") }

    val sdf = remember { AppDateFormatter("yyyy/MM/dd HH:mm", Locale.forLanguageTag("ar")) }

    fun applyPreset(preset: String) {
        datePreset = preset
        val cal = Calendar.getInstance()
        when (preset) {
            currentShiftPreset -> {
                fromDateStr = ""
                toDateStr = ""
            }

            "اليوم" -> {
                fromDateStr = todayStr
                toDateStr = todayStr
            }

            "الأمس" -> {
                cal.add(Calendar.DAY_OF_YEAR, -1)
                val yest = dateFormater.format(cal.time)
                fromDateStr = yest
                toDateStr = yest
            }

            "آخر 7 أيام" -> {
                cal.add(Calendar.DAY_OF_YEAR, -6)
                fromDateStr = dateFormater.format(cal.time)
                toDateStr = todayStr
            }

            "هذا الشهر" -> {
                cal.set(Calendar.DAY_OF_MONTH, 1)
                fromDateStr = dateFormater.format(cal.time)
                toDateStr = todayStr
            }

            "الكل" -> {
                fromDateStr = ""
                toDateStr = ""
            }
        }
    }

    val orders by rememberOrdersFilterWindow(datePreset == currentShiftPreset, fromDateStr, dateFormater)
    val filteredOrders =
        remember(orders, searchQuery, statusFilter, typeFilter, datePreset, activeShift, allShifts, fromDateStr, toDateStr, fromTimeStr, toTimeStr) {
            orders.filter { order ->
                val matchesQuery =
                    searchQuery.isBlank() ||
                        DocumentNumbers.matches(order.orderNumber, searchQuery) ||
                        order.customerName.contains(searchQuery, ignoreCase = true) ||
                        order.customerPhone.contains(searchQuery, ignoreCase = true)

                val matchesStatus =
                    when (statusFilter) {
                        "مكتملة" -> order.status == OrderStatus.COMPLETED
                        "ملغاة" -> order.status == OrderStatus.CANCELLED
                        "مرتجعة" -> order.status == OrderStatus.REFUNDED || order.status == OrderStatus.PARTIALLY_REFUNDED
                        else -> true
                    }

                val matchesType =
                    when (typeFilter) {
                        "صالة" -> order.orderType == OrderType.DINE_IN
                        "سفري" -> order.orderType == OrderType.TAKEAWAY
                        "دليفري" -> order.orderType == OrderType.DELIVERY
                        else -> true
                    }

                val orderDateStr = dateFormater.format(Date(order.createdAt))
                val orderTimeStr = AppDateFormatter("HH:mm", Locale.US).format(Date(order.createdAt))

                val matchesPreset =
                    when (datePreset) {
                        currentShiftPreset -> {
                            val currentShift = activeShift
                            if (currentShift != null) {
                                order.shiftId == currentShift.id || order.createdAt >= currentShift.startTime
                            } else {
                                val latestShift = allShifts.maxByOrNull { it.id }
                                if (latestShift != null) {
                                    val latestShiftEndTime = latestShift.endTime
                                    order.shiftId == latestShift.id || (latestShiftEndTime != null && order.createdAt >= latestShift.startTime && order.createdAt <= latestShiftEndTime) || (latestShiftEndTime == null && order.createdAt >= latestShift.startTime)
                                } else {
                                    orderDateStr == todayStr
                                }
                            }
                        }

                        else -> {
                            true
                        }
                    }

                val matchesFromDate = fromDateStr.isBlank() || orderDateStr >= fromDateStr
                val matchesToDate = toDateStr.isBlank() || orderDateStr <= toDateStr
                val matchesFromTime = fromTimeStr.isBlank() || orderTimeStr >= fromTimeStr
                val matchesToTime = toTimeStr.isBlank() || orderTimeStr <= toTimeStr

                matchesQuery && matchesStatus && matchesType && matchesPreset && matchesFromDate && matchesToDate && matchesFromTime && matchesToTime
            }
        }

    // Filtered Totals
    val validOrders = filteredOrders.filter { it.status != OrderStatus.CANCELLED }
    val totalSalesSum = validOrders.sumOf { it.totalAmount }
    val totalDeliverySum = validOrders.sumOf { it.deliveryFee }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.orders_screen_3),
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        fontSize = 18.sp,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("orders_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع", tint = Color.White)
                    }
                },
                actions = {
                    // The print button has been removed from the header per user request.
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = PosPrimary),
            )
        },
    ) { innerPadding ->
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .background(MaterialTheme.colorScheme.background),
        ) {
            // --- Search & Filter Header ---
            Card(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Column(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    // Row 1: Search Field + Reset Button
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            modifier = Modifier.weight(1f),
                            placeholder = { Text("بحث برقم الفاتورة أو العميل...", maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false) },
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = "بحث", tint = PosPrimary) },
                            trailingIcon = { InvoiceSearchTrailing(searchQuery, { searchQuery = "" }, { searchQuery = it }, "orders_scan_button") },
                            singleLine = true,
                            maxLines = 1,
                            shape = RoundedCornerShape(10.dp),
                            colors =
                                OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = PosPrimary,
                                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                                    focusedTextColor = MaterialTheme.colorScheme.onSurface,
                                    unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                                ),
                        )

                        if (isFiltered(searchQuery, statusFilter, typeFilter, datePreset, currentShiftPreset, fromDateStr, toDateStr)) {
                            IconButton(
                                onClick = {
                                    searchQuery = ""
                                    statusFilter = "الكل"
                                    typeFilter = "الكل"
                                    applyPreset(currentShiftPreset)
                                },
                                modifier =
                                    Modifier
                                        .size(48.dp)
                                        .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(10.dp)),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.RestartAlt,
                                    contentDescription = stringResource(R.string.orders_screen_7),
                                    tint = PosPrimary,
                                )
                            }
                        }
                    }

                    // Row 2: Filter Dropdowns (Period & Status)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        // 1. Date Period Dropdown
                        FilterDropdownMenu(
                            label = stringResource(R.string.orders_screen_11),
                            selectedValue = datePreset,
                            options = listOf(currentShiftPreset, "اليوم", "الأمس", "آخر 7 أيام", "هذا الشهر", "الكل", "تاريخ مخصص"),
                            onOptionSelected = { selected ->
                                if (selected == "تاريخ مخصص") {
                                    datePreset = "تاريخ مخصص"
                                } else {
                                    applyPreset(selected)
                                }
                            },
                            modifier = Modifier.weight(1f),
                        )

                        // 2. Status Dropdown
                        FilterDropdownMenu(
                            label = stringResource(R.string.orders_screen_17),
                            selectedValue = statusFilter,
                            options = listOf("الكل", "مكتملة", "ملغاة", "مرتجعة"),
                            onOptionSelected = { statusFilter = it },
                            modifier = Modifier.weight(1f),
                        )
                    }

                    // Row 3: Order Type Dropdown
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilterDropdownMenu(
                            label = stringResource(R.string.orders_screen_5),
                            selectedValue = typeFilter,
                            options = listOf("الكل", "صالة", "سفري", "دليفري"),
                            onOptionSelected = { typeFilter = it },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    // Row 3: Custom Date Range Inputs (visible if "تاريخ مخصص" or if date fields are non-empty)
                    if (datePreset == "تاريخ مخصص" || fromDateStr.isNotEmpty() || toDateStr.isNotEmpty()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedTextField(
                                value = fromDateStr,
                                onValueChange = {
                                    fromDateStr = it
                                    datePreset = "تاريخ مخصص"
                                },
                                label = { Text("من", fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false) },
                                singleLine = true,
                                maxLines = 1,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f),
                                colors =
                                    OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = PosPrimary,
                                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                                        focusedTextColor = MaterialTheme.colorScheme.onSurface,
                                        unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                                    ),
                            )
                            OutlinedTextField(
                                value = toDateStr,
                                onValueChange = {
                                    toDateStr = it
                                    datePreset = "تاريخ مخصص"
                                },
                                label = { Text("إلى", fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false) },
                                singleLine = true,
                                maxLines = 1,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f),
                                colors =
                                    OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = PosPrimary,
                                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                                        focusedTextColor = MaterialTheme.colorScheme.onSurface,
                                        unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                                    ),
                            )
                        }
                    }
                }
            }

            // --- Summary Bar (Responsive Mobile Layout) ---
            Surface(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 2.dp),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.orders_screen_12, filteredOrders.size),
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text =
                                stringResource(
                                    R.string.orders_screen_16,
                                    Money.format(totalDeliverySum).toString(),
                                    appSettings.currencySymbol.toString(),
                                ),
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }

                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = stringResource(R.string.orders_screen_1),
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = "${Money.format(totalSalesSum)} ${appSettings.currencySymbol}",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 15.sp,
                            color = PosSuccess,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            // --- Orders List ---
            if (filteredOrders.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            Icons.Default.Receipt,
                            contentDescription = stringResource(R.string.orders_screen_4),
                            tint = MaterialTheme.colorScheme.outline,
                            modifier = Modifier.size(64.dp),
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = stringResource(R.string.orders_screen_19),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 14.sp,
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(filteredOrders, key = { LazyKeys.order(it.id) }) { order ->
                        ArabicOrderCard(
                            order = order,
                            formattedDate = sdf.format(Date(order.createdAt)),
                            currencySymbol = appSettings.currencySymbol,
                            onReprint = {
                                returnsViewModel.reprintOrderWithKitchen(order) { receiptText, kitchenText ->
                                    orderToReprint = order
                                    kitchenToView = kitchenText
                                    receiptToView = receiptText
                                }
                            },
                        )
                    }
                }
            }
        }
    }

    // Modal to view receipt / print report preview
    receiptToView?.let { receipt ->
        val reprintOrder = orderToReprint
        ReceiptDialog(
            receiptText = receipt,
            kitchenText = kitchenToView,
            onPrintReceipt =
                reprintOrder?.let { o ->
                    { viewModel.printOrderDirectly(o) { _, msg -> Toast.makeText(context, msg, Toast.LENGTH_SHORT).show() } }
                },
            onPrintKitchen =
                reprintOrder?.let { o ->
                    { viewModel.printKitchenTicket(o) { _, msg -> Toast.makeText(context, msg, Toast.LENGTH_SHORT).show() } }
                },
            receiptImage =
                reprintOrder?.let { o ->
                    suspend { viewModel.renderReceiptBitmap(o) }
                },
            kitchenImage =
                reprintOrder?.let { o ->
                    suspend { viewModel.renderKitchenBitmap(o) }
                },
            whatsappPhone = reprintOrder?.customerPhone,
            onDismiss = {
                receiptToView = null
                kitchenToView = null
                orderToReprint = null
            },
        )
    }

    // Modal for full cancel invoice list & search
    if (showFullCancelDialog) {
        CancelInvoiceDialog(
            viewModel = viewModel,
            onDismiss = { showFullCancelDialog = false },
        )
    }

    // Confirmation Alert for Canceling Order
    val overrideGate = rememberOverrideGate()
    overrideGate.Host()
    orderToCancel?.let { targetOrder ->
        AlertDialog(
            onDismissRequest = { orderToCancel = null },
            icon = {
                Icon(
                    Icons.Default.Warning,
                    contentDescription = null,
                    tint = PosDanger,
                    modifier = Modifier.size(38.dp),
                )
            },
            title = {
                Text(
                    text = stringResource(R.string.orders_screen_8, invoiceNumberLtr(targetOrder.orderNumber).toString()),
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp,
                )
            },
            text = {
                Column {
                    Text(
                        text =
                            stringResource(
                                R.string.orders_screen_13,
                                Money.format(targetOrder.totalAmount).toString(),
                                appSettings.currencySymbol.toString(),
                            ),
                        fontWeight = FontWeight.Bold,
                        color = PosDanger,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.orders_screen_18),
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = cancelReason,
                        onValueChange = { cancelReason = it },
                        label = { Text("سبب الإلغاء", maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false) },
                        singleLine = true,
                        maxLines = 1,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                        colors =
                            OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = PosDanger,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                                focusedTextColor = MaterialTheme.colorScheme.onSurface,
                                unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                            ),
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
                ) {
                    Text("تأكيد الإلغاء", fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false)
                }
            },
            dismissButton = {
                TextButton(onClick = { orderToCancel = null }) {
                    Text(stringResource(R.string.cancel_invoice_dialog_2), maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false)
                }
            },
        )
    }
}
