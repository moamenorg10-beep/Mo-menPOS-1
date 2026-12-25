package com.moamen.pos.ui.screens.returns

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.moamen.pos.data.DocumentNumbers
import com.moamen.pos.data.model.Order
import com.moamen.pos.data.model.OrderItem
import com.moamen.pos.ui.components.OrdersWindowEffect
import com.moamen.pos.ui.screens.INVOICE_FILTER_ACTIVE
import com.moamen.pos.ui.screens.INVOICE_FILTER_RETURNED
import com.moamen.pos.ui.screens.InvoicePreviewHost
import com.moamen.pos.ui.screens.barcode.BarcodeScannerModal
import com.moamen.pos.ui.screens.rememberInvoicePreviewState
import com.moamen.pos.ui.screens.showOrder
import com.moamen.pos.ui.viewmodel.OrdersViewModel
import com.moamen.pos.ui.viewmodel.PosViewModel
import com.moamen.pos.ui.viewmodel.ReturnsViewModel
import com.moamen.pos.util.AppDateFormatter
import com.moamen.pos.util.invoiceNumberLtr
import org.koin.androidx.compose.koinViewModel
import java.util.Locale
import java.util.concurrent.TimeUnit

private const val RETURN_WINDOW_DAYS = 365L

/**
 * Tab 1: Create New Return (تبويب مرتجع المبيعات)
 */
@Suppress("LongMethod", "CyclomaticComplexMethod") // واجهة أو كتلة واحدة متسلسلة، تفرعات عرض الحالات
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CreateReturnTab(
    viewModel: PosViewModel,
    orders: List<Order>,
    currency: String,
    onReturnProcessed: (String, Long) -> Unit,
) {
    val ordersViewModel: OrdersViewModel = koinViewModel()
    val returnsViewModel: ReturnsViewModel = koinViewModel()
    var searchQuery by rememberSaveable { mutableStateOf("") }
    // المرتجع يغطي سنة كاملة افتراضياً، والبحث/المسح يوسّعان النافذة لكل الفواتير (المرحلة 4.1)
    val oneYearAgo = remember { System.currentTimeMillis() - TimeUnit.DAYS.toMillis(RETURN_WINDOW_DAYS) }
    OrdersWindowEffect(ordersViewModel, "sales_return", if (searchQuery.isBlank()) oneYearAgo else 0L)
    // نفس فلاتر صفحة الإلغاء: قابلة للإرجاع (الافتراضي) / الكل / مرتجعة
    var selectedFilter by rememberSaveable { mutableStateOf(INVOICE_FILTER_ACTIVE) }
    val invoicePreview = rememberInvoicePreviewState()
    var showBarcodeScanner by rememberSaveable { mutableStateOf(false) }
    var selectedOrder by remember { mutableStateOf<Order?>(null) }
    var orderItems by remember { mutableStateOf<List<OrderItem>>(emptyList()) }
    // الكميات كلها بالألف (1 قطعة = 1000 ، 0.5 كجم = 500) لتدعم الأصناف ذات الكميات الكسرية
    val returnedQuantities = remember { mutableStateMapOf<Long, Long>() } // orderItemId -> qtyToReturn
    // orderItemId -> أقصى كمية يمكن إرجاعها (المباع − المرتجع سابقاً)
    val maxQuantities = remember { mutableStateMapOf<Long, Long>() }
    // بنود الفاتورة التي يسمح تصنيفها بالكميات الكسرية (حقل إدخال دقيق بدل أزرار + / − فقط)
    var decimalItemIds by remember { mutableStateOf<Set<Long>>(emptySet()) }

    var selectedReason by rememberSaveable { mutableStateOf("طلب العميل") }
    var customReason by rememberSaveable { mutableStateOf("") }
    var refundMethod by rememberSaveable { mutableStateOf("نقدي") }
    var shouldRestockBOM by rememberSaveable { mutableStateOf(true) }
    var showConfirmDialog by rememberSaveable { mutableStateOf(false) }

    val sdf = remember { AppDateFormatter("yyyy/MM/dd HH:mm", Locale.forLanguageTag("ar")) }

    // نفس منطق فلاتر صفحة الإلغاء: بحث + (قابلة للإرجاع / الكل / مرتجعة)
    val filteredOrders =
        remember(orders, searchQuery, selectedFilter) {
            orders.filter { order ->
                val matchesQuery =
                    searchQuery.isBlank() ||
                        DocumentNumbers.matches(order.orderNumber, searchQuery.trim()) ||
                        order.customerName.contains(searchQuery.trim(), ignoreCase = true) ||
                        order.paymentMethod.contains(searchQuery.trim(), ignoreCase = true)
                val matchesFilter =
                    when (selectedFilter) {
                        INVOICE_FILTER_ACTIVE -> order.isReturnable()
                        INVOICE_FILTER_RETURNED -> order.hasReturns()
                        else -> true
                    }
                matchesQuery && matchesFilter
            }
        }

    // Load order items when order is selected
    fun onSelectOrder(order: Order) {
        selectedOrder = order
        orderItems = emptyList()
        returnedQuantities.clear()
        maxQuantities.clear()
        decimalItemIds = emptySet()
        returnsViewModel.loadOrderItems(order.id) { loadedItems ->
            returnsViewModel.loadReturnableQuantities(order.id) { returnable ->
                returnsViewModel.loadDecimalQtyOrderItemIds(order.id) { decimalIds ->
                    if (selectedOrder?.id == order.id) {
                        loadedItems.forEach { item ->
                            val maxQty = (returnable[item.id] ?: item.quantity).coerceAtLeast(0L)
                            maxQuantities[item.id] = maxQty
                            // الافتراضي: إرجاع كل المتاح (صفر للبند الذي أُرجع بالكامل سابقاً)
                            returnedQuantities[item.id] = maxQty
                        }
                        decimalItemIds = decimalIds
                        orderItems = loadedItems
                    }
                }
            }
        }
    }

    val orderForReturn = selectedOrder
    LazyColumn(
        modifier =
            Modifier
                .fillMaxSize()
                .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Step 1: Select Invoice Search Card
        ReturnSearchItem(
            searchQuery = searchQuery,
            onSearchQueryChange = { searchQuery = it },
            onScanClick = { showBarcodeScanner = true },
            availableCount = filteredOrders.size,
            isOrderSelected = orderForReturn != null,
            selectedFilter = selectedFilter,
            onFilterSelected = { selectedFilter = it },
        )

        // List of selectable orders if none is selected
        if (orderForReturn == null) {
            returnOrderPickerItems(
                filteredOrders = filteredOrders,
                currency = currency,
                sdf = sdf,
                onSelectOrder = { onSelectOrder(it) },
                onPreviewOrder = { invoicePreview.showOrder(returnsViewModel, it) },
            )
        } else {
            // An order is selected! Show Return Workflow
            val order = orderForReturn

            ReturnSelectedOrderBanner(
                order = order,
                currency = currency,
                onPreview = { invoicePreview.showOrder(returnsViewModel, order) },
                onChangeOrder = {
                    selectedOrder = null
                    orderItems = emptyList()
                    returnedQuantities.clear()
                    maxQuantities.clear()
                    decimalItemIds = emptySet()
                },
            )

            ReturnInvoiceDetailsItem(
                order = order,
                orderItems = orderItems,
                currency = currency,
            )

            ReturnItemsSelectionItem(
                orderItems = orderItems,
                returnedQuantities = returnedQuantities,
                maxQuantities = maxQuantities,
                decimalItemIds = decimalItemIds,
                currency = currency,
            )

            returnReasonItem(
                state =
                    ReturnReasonState(
                        selectedReason = selectedReason,
                        customReason = customReason,
                        refundMethod = refundMethod,
                        allowCustomerCredit = (order.customerId ?: 0L) > 0L,
                        shouldRestockBOM = shouldRestockBOM,
                    ),
                actions =
                    ReturnReasonActions(
                        onSelectedReasonChange = { selectedReason = it },
                        onCustomReasonChange = { customReason = it },
                        onRefundMethodChange = { refundMethod = it },
                        onShouldRestockBOMChange = { shouldRestockBOM = it },
                    ),
            )

            ReturnSubmitItem(
                order = order,
                orderItems = orderItems,
                returnedQuantities = returnedQuantities,
                alreadyReturned = orderItems.associate { it.id to (it.quantity - (maxQuantities[it.id] ?: it.quantity)).coerceAtLeast(0L) },
                currency = currency,
                viewModel = returnsViewModel,
                onConfirmRequest = { showConfirmDialog = true },
            )
        }
    }

    // Confirmation Dialog
    if (showBarcodeScanner) {
        BarcodeScannerModal(
            onDismiss = { showBarcodeScanner = false },
            onBarcodeScanned = { scannedCode, onResult ->
                searchQuery = scannedCode
                val matchingOrder = DocumentNumbers.findUnique(orders, scannedCode) { it.orderNumber }
                if (matchingOrder != null && matchingOrder.isReturnable()) {
                    onSelectOrder(matchingOrder)
                    onResult(true, "تم العثور على الفاتورة ${invoiceNumberLtr(matchingOrder.orderNumber)}")
                    showBarcodeScanner = false
                } else if (matchingOrder != null) {
                    onResult(false, "الفاتورة ${invoiceNumberLtr(matchingOrder.orderNumber)} غير قابلة للإرجاع (ملغاة أو مرتجعة بالكامل)")
                    showBarcodeScanner = false
                } else {
                    onResult(false, "تم مسح الباركود: $scannedCode")
                    showBarcodeScanner = false
                }
            },
        )
    }

    val orderForConfirmation = selectedOrder
    if (showConfirmDialog && orderForConfirmation != null) {
        ReturnConfirmDialog(
            order = orderForConfirmation,
            orderItems = orderItems,
            returnedQuantities = returnedQuantities,
            selectedReason = selectedReason,
            customReason = customReason,
            refundMethod = refundMethod,
            shouldRestockBOM = shouldRestockBOM,
            viewModel = returnsViewModel,
            onDismiss = { showConfirmDialog = false },
            onReturnProcessed = { receiptText, returnId ->
                // لا يوجد تبويب سجل بعد الآن: نفرّغ الاختيار حتى لا يُعاد إرسال نفس الكميات بالخطأ، ثم نعرض الإشعار
                selectedOrder = null
                orderItems = emptyList()
                returnedQuantities.clear()
                maxQuantities.clear()
                decimalItemIds = emptySet()
                customReason = ""
                onReturnProcessed(receiptText, returnId)
            },
        )
    }

    InvoicePreviewHost(state = invoicePreview, viewModel = viewModel)
}
