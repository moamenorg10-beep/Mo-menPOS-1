package com.moamen.pos.ui.screens.customers

import android.content.Context
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import com.moamen.pos.ui.viewmodel.CustomersViewModel
import com.moamen.pos.ui.viewmodel.PartiesViewModel
import com.moamen.pos.ui.viewmodel.PosViewModel
import com.moamen.pos.util.AppSettings
import org.koin.androidx.compose.koinViewModel

@Composable
fun CustomersDialogsHost(
    viewModel: PosViewModel,
    customersViewModel: CustomersViewModel,
    uiState: CustomersScreenState,
    appSettings: AppSettings,
    context: Context,
) {
    val partiesViewModel: PartiesViewModel = koinViewModel()
    uiState.customerToDelete?.let { customer ->
        AlertDialog(
            onDismissRequest = { uiState.customerToDelete = null },
            title = { Text("تأكيد حذف العميل") },
            text = { Text("هل تريد حذف العميل «${customer.name}»؟") },
            confirmButton = {
                Button(
                    onClick = {
                        partiesViewModel.deleteCustomer(customer.id) { deleted, message ->
                            if (!deleted) {
                                android.widget.Toast
                                    .makeText(context, message, android.widget.Toast.LENGTH_LONG)
                                    .show()
                            }
                        }
                        uiState.customerToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) { Text("حذف العميل") }
            },
            dismissButton = {
                TextButton(onClick = { uiState.customerToDelete = null }) { Text("إلغاء") }
            },
        )
    }

    uiState.selectedCustomerForDetails?.let { customer ->
        CustomerProfileDialog(
            customer = customer,
            viewModel = viewModel,
            customersViewModel = customersViewModel,
            currencySymbol = appSettings.currencySymbol,
            onDismiss = { uiState.selectedCustomerForDetails = null },
        )
    }

    val customerForEdit = uiState.customerToEdit
    if (customerForEdit != null) {
        CustomerEditDialog(
            customerForEdit = customerForEdit,
            uiState = uiState,
            viewModel = viewModel,
            customersViewModel = customersViewModel,
            context = context,
        )
    }

    if (uiState.showAddDialog) {
        CustomerAddDialog(
            uiState = uiState,
            viewModel = viewModel,
            context = context,
        )
    }
}
