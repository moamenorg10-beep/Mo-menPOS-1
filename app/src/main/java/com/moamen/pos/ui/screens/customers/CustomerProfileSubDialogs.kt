package com.moamen.pos.ui.screens.customers

import android.content.Context
import android.widget.Toast
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.moamen.pos.data.model.Customer
import com.moamen.pos.ui.viewmodel.PartiesViewModel
import com.moamen.pos.ui.viewmodel.PaymentsViewModel
import org.koin.androidx.compose.koinViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomerProfileSubDialogs(
    liveCustomer: Customer,
    currencySymbol: String,
    debtContext: Context,
    uiState: CustomerProfileState,
) {
    val partiesViewModel: PartiesViewModel = koinViewModel()
    CustomerProfilePhoneDialogs(
        liveCustomer = liveCustomer,
        uiState = uiState,
    )
    CustomerProfileAddressDialogs(
        liveCustomer = liveCustomer,
        uiState = uiState,
    )

    if (uiState.showDebtPaymentDialog) {
        val paymentsViewModel: PaymentsViewModel = koinViewModel()
        val ledgers by paymentsViewModel.ledgers.collectAsStateWithLifecycle()
        val openInvoices: List<OpenDebtInvoice>? =
            ledgers[liveCustomer.id]?.let { ledger ->
                ledger.invoices
                    .sortedBy { it.createdAt }
                    .map { OpenDebtInvoice(it.orderId, it.orderNumber, ledger.state.remaining[it.orderId] ?: 0L) }
                    .filter { it.remaining > 0L }
            }
        CustomerDebtPaymentDialog(
            openInvoices = openInvoices.orEmpty(),
            customer = liveCustomer,
            currencySymbol = currencySymbol,
            onDismiss = { uiState.showDebtPaymentDialog = false },
            onConfirm = { amount, method, invoices ->
                uiState.showDebtPaymentDialog = false
                partiesViewModel.payCustomerDebt(liveCustomer.id, amount, method, invoices = invoices) { _, message ->
                    Toast.makeText(debtContext, message, Toast.LENGTH_LONG).show()
                }
            },
        )
    }
}
