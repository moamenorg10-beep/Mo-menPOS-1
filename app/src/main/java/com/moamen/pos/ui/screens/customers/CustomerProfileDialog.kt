package com.moamen.pos.ui.screens.customers

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.moamen.pos.R
import com.moamen.pos.data.model.Customer
import com.moamen.pos.data.model.Order
import com.moamen.pos.ui.screens.*
import com.moamen.pos.ui.viewmodel.CustomersViewModel
import com.moamen.pos.ui.viewmodel.PaymentsViewModel
import com.moamen.pos.ui.viewmodel.PosViewModel
import com.moamen.pos.ui.viewmodel.ReturnsViewModel
import org.koin.androidx.compose.koinViewModel

/** صفحة ملف العميل الكاملة (بيانات + رصيد + سندات السداد + فواتير المبيعات). */
@Composable
fun CustomerProfileDialog(
    customer: Customer,
    viewModel: PosViewModel,
    customersViewModel: CustomersViewModel,
    currencySymbol: String,
    onDismiss: () -> Unit,
) {
    val customersNow by customersViewModel.customers.collectAsStateWithLifecycle()
    val liveCustomer = customersNow.firstOrNull { it.id == customer.id } ?: customer
    val allPayments by customersViewModel.payments.collectAsStateWithLifecycle()
    val customerPayments =
        remember(allPayments, customer.id) {
            allPayments.filter { it.customerId == customer.id }.sortedByDescending { it.createdAt }
        }
    val uiState = remember { CustomerProfileState() }
    val paymentsViewModel: PaymentsViewModel = koinViewModel()
    val remaining by paymentsViewModel.remaining.collectAsStateWithLifecycle()
    val debtContext = LocalContext.current
    val ordersFlow = remember(customer.id) { customersViewModel.ordersForCustomer(customer.id) }
    val customerOrders by ordersFlow.collectAsStateWithLifecycle(initialValue = emptyList<Order>())
    val totalSpent = remember(customerOrders) { customerOrders.sumOf { it.totalAmount } }

    val extraPhones by customersViewModel.observePhones(liveCustomer.id).collectAsStateWithLifecycle(initialValue = emptyList())
    val extraAddresses by customersViewModel.observeAddresses(liveCustomer.id).collectAsStateWithLifecycle(initialValue = emptyList())

    CustomerProfileSubDialogs(
        liveCustomer = liveCustomer,
        currencySymbol = currencySymbol,
        debtContext = debtContext,
        uiState = uiState,
    )

    val invoicePreview = rememberInvoicePreviewState()
    val returnsViewModel: ReturnsViewModel = koinViewModel()

    ProfilePageScaffold(title = stringResource(R.string.customers_customer_profile_31), onBack = onDismiss) {
        customerProfileContent(
            liveCustomer = liveCustomer,
            customerPayments = customerPayments,
            customerOrders = customerOrders,
            totalSpent = totalSpent,
            extraPhones = extraPhones,
            extraAddresses = extraAddresses,
            currencySymbol = currencySymbol,
            uiState = uiState,
            onOrderClick = { invoicePreview.showOrder(returnsViewModel, it) },
            remaining = remaining,
        )
    }

    InvoicePreviewHost(state = invoicePreview, viewModel = viewModel)
}
