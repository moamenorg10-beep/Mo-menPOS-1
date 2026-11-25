package com.moamen.pos.ui.screens.customers

import android.content.Context
import android.widget.Toast
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import com.moamen.pos.data.model.Customer
import com.moamen.pos.ui.viewmodel.PartiesViewModel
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
        CustomerDebtPaymentDialog(
            customer = liveCustomer,
            currencySymbol = currencySymbol,
            onDismiss = { uiState.showDebtPaymentDialog = false },
            onConfirm = { amount, method ->
                uiState.showDebtPaymentDialog = false
                partiesViewModel.payCustomerDebt(liveCustomer.id, amount, method) { _, message ->
                    Toast.makeText(debtContext, message, Toast.LENGTH_LONG).show()
                }
            },
        )
    }
}
