package com.moamen.pos.ui.screens.customers

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.moamen.pos.data.model.Customer
import com.moamen.pos.data.model.Order
import com.moamen.pos.ui.screens.*
import com.moamen.pos.ui.viewmodel.PosViewModel

/** صفحة ملف العميل الكاملة (بيانات + رصيد + سندات السداد + فواتير المبيعات). */
@Composable
fun CustomerProfileDialog(
    customer: Customer,
    viewModel: PosViewModel,
    currencySymbol: String,
    onDismiss: () -> Unit,
) {
    val customersNow by viewModel.allCustomers.collectAsStateWithLifecycle()
    val liveCustomer = customersNow.firstOrNull { it.id == customer.id } ?: customer
    val allPayments by viewModel.allCustomerPayments.collectAsStateWithLifecycle()
    val customerPayments =
        remember(allPayments, customer.id) {
            allPayments.filter { it.customerId == customer.id }.sortedByDescending { it.createdAt }
        }
    val uiState = remember { CustomerProfileState() }
    val debtContext = LocalContext.current
    val ordersFlow = remember(customer.id) { viewModel.getOrdersForCustomer(customer.id) }
    val customerOrders by ordersFlow.collectAsStateWithLifecycle(initialValue = emptyList<Order>())
    val totalSpent = remember(customerOrders) { customerOrders.sumOf { it.totalAmount } }

    val extraPhones by viewModel.observeExtraPhones(liveCustomer.id).collectAsStateWithLifecycle(initialValue = emptyList())
    val extraAddresses by viewModel.observeExtraAddresses(liveCustomer.id).collectAsStateWithLifecycle(initialValue = emptyList())

    CustomerProfileSubDialogs(
        viewModel = viewModel,
        liveCustomer = liveCustomer,
        currencySymbol = currencySymbol,
        debtContext = debtContext,
        uiState = uiState,
    )

    val invoicePreview = rememberInvoicePreviewState()

    ProfilePageScaffold(title = "ملف العميل", onBack = onDismiss) {
        customerProfileContent(
            liveCustomer = liveCustomer,
            customerPayments = customerPayments,
            customerOrders = customerOrders,
            totalSpent = totalSpent,
            extraPhones = extraPhones,
            extraAddresses = extraAddresses,
            currencySymbol = currencySymbol,
            uiState = uiState,
            onOrderClick = { invoicePreview.showOrder(viewModel, it) },
        )
    }

    InvoicePreviewHost(state = invoicePreview, viewModel = viewModel)
}
