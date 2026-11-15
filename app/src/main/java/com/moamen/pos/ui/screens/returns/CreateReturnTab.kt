package com.moamen.pos.ui.screens.returns

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Tab
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import com.moamen.pos.util.AppDateFormatter
import com.moamen.pos.util.invoiceNumberLtr
import org.koin.androidx.compose.koinViewModel
import java.util.Locale
import java.util.concurrent.TimeUnit

private const val RETURN_WINDOW_DAYS = 365L

/**
 * Tab 1: Create New Return (تبويب مرتجع المبيعات)
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CreateReturnTab(
    viewModel: PosViewModel,
    orders: List<Order>,
    currency: String,
    onReturnProcessed: (String) -> Unit,
) {
    val ordersViewModel: OrdersViewModel = koinViewModel()
    var searchQuery by remember { mutableStateOf("") }
    // المرتجع يغطي سنة كاملة افتراضياً، والبحث/المسح يوسّعان النافذة لكل الفواتير (المرحلة 4.1)
    val oneYearAgo = remember { System.currentTimeMillis() - TimeUnit.DAYS.toMillis(RETURN_WINDOW_DAYS) }
    OrdersWindowEffect(ordersViewModel, "sales_return", if (searchQuery.isBlank()) oneYearAgo else 0L)
    // نفس فلاتر صفحة الإلغاء: قابلة للإرجاع (الافتراضي) / الكل / مرتجعة
    var selectedFilter by remember { mutableStateOf(INVOICE_FILTER_ACTIVE) }
    val invoicePreview = rememberInvoicePreviewState()
    var showBarcodeScanner by remember { mutableStateOf(false) }
    var selectedOrder by remember { mutableStateOf<Order?>(null) }
    var orderItems by remember { mutableStateOf<List<OrderItem>>(emptyList()) }
    // الكميات كلها بالألف (1 قطعة = 1000 ، 0.5 كجم = 500) لتدعم الأصناف ذات الكميات الكسرية
    val returnedQuantities = remember { mutableStateMapOf<Long, Long>() } // orderItemId -> qtyToReturn
    // orderItemId -> أقصى كمية يمكن إرجاعها (المباع − المرتجع سابقاً)
    val maxQuantities = remember { mutableStateMapOf<Long, Long>() }
    // بنود الفاتورة التي يسمح تصنيفها بالكميات الكسرية (حقل إدخال دقيق بدل أزرار + / − فقط)
    var decimalItemIds by remember { mutableStateOf<Set<Long>>(emptySet()) }

    var selectedReason by remember { mutableStateOf("طلب العميل") }
    var customReason by remember { mutableStateOf("") }
    var refundMethod by remember { mutableStateOf("نقدي") }
    var shouldRestockBOM by remember { mutableStateOf(true) }
    var showConfirmDialog by remember { mutableStateOf(false) }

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
        viewModel.loadOrderItems(order.id) { loadedItems ->
            viewModel.loadReturnableQuantities(order.id) { returnable ->
                viewModel.loadDecimalQtyOrderItemIds(order.id) { decimalIds ->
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
                onPreviewOrder = { invoicePreview.showOrder(viewModel, it) },
            )
        } else {
            // An order is selected! Show Return Workflow
            val order = orderForReturn

            ReturnSelectedOrderBanner(
                order = order,
                currency = currency,
                onPreview = { invoicePreview.showOrder(viewModel, order) },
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
                order = order,
                orderItems = orderItems,
                returnedQuantities = returnedQuantities,
                maxQuantities = maxQuantities,
                decimalItemIds = decimalItemIds,
                currency = currency,
            )

            ReturnReasonItem(
                selectedReason = selectedReason,
                customReason = customReason,
                refundMethod = refundMethod,
                shouldRestockBOM = shouldRestockBOM,
                onSelectedReasonChange = { selectedReason = it },
                onCustomReasonChange = { customReason = it },
                onRefundMethodChange = { refundMethod = it },
                onShouldRestockBOMChange = { shouldRestockBOM = it },
            )

            ReturnSubmitItem(
                order = order,
                orderItems = orderItems,
                returnedQuantities = returnedQuantities,
                currency = currency,
                viewModel = viewModel,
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
            viewModel = viewModel,
            onDismiss = { showConfirmDialog = false },
            onReturnProcessed = { receiptText ->
                // لا يوجد تبويب سجل بعد الآن: نفرّغ الاختيار حتى لا يُعاد إرسال نفس الكميات بالخطأ، ثم نعرض الإشعار
                selectedOrder = null
                orderItems = emptyList()
                returnedQuantities.clear()
                maxQuantities.clear()
                decimalItemIds = emptySet()
                customReason = ""
                onReturnProcessed(receiptText)
            },
        )
    }

    InvoicePreviewHost(state = invoicePreview, viewModel = viewModel)
}
