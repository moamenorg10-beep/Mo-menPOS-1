package com.moamen.pos.ui.screens.customers

import android.content.Context
import android.widget.Toast
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import com.moamen.pos.data.model.Customer
import com.moamen.pos.ui.viewmodel.PosViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomerProfileSubDialogs(
    viewModel: PosViewModel,
    liveCustomer: Customer,
    currencySymbol: String,
    debtContext: Context,
    uiState: CustomerProfileState,
) {
    CustomerProfilePhoneDialogs(
        viewModel = viewModel,
        liveCustomer = liveCustomer,
        uiState = uiState,
    )
    CustomerProfileAddressDialogs(
        viewModel = viewModel,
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
                viewModel.payCustomerDebt(liveCustomer.id, amount, method) { _, message ->
                    Toast.makeText(debtContext, message, Toast.LENGTH_LONG).show()
                }
            },
        )
    }
}
