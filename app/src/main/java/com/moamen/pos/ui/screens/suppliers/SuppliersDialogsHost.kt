package com.moamen.pos.ui.screens.suppliers

import android.widget.Toast
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.moamen.pos.R
import com.moamen.pos.ui.viewmodel.PartiesViewModel
import com.moamen.pos.ui.viewmodel.PosViewModel
import com.moamen.pos.ui.viewmodel.SuppliersViewModel
import com.moamen.pos.util.AppSettings
import org.koin.androidx.compose.koinViewModel

/** مضيف حوارات شاشة الموردين بالترتيب الأصلي نفسه: الحذف وملف المورد والتعديل والسداد والإضافة. */
@Composable
fun SuppliersDialogsHost(
    viewModel: PosViewModel,
    uiState: SuppliersScreenState,
    appSettings: AppSettings,
) {
    val partiesViewModel: PartiesViewModel = koinViewModel()
    val suppliersViewModel: SuppliersViewModel = koinViewModel()
    val context = LocalContext.current

    uiState.supplierToDelete?.let { supplier ->
        AlertDialog(
            onDismissRequest = { uiState.supplierToDelete = null },
            title = { Text(stringResource(R.string.suppliers_dialogs_host_1)) },
            text = {
                Text(stringResource(R.string.suppliers_dialogs_host_3, supplier.name.toString()))
            },
            confirmButton = {
                Button(
                    onClick = {
                        partiesViewModel.deleteSupplier(supplier.id) { deleted, message ->
                            Toast.makeText(context, message, Toast.LENGTH_LONG).show()
                            if (deleted) uiState.supplierToDelete = null
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) { Text(stringResource(R.string.suppliers_dialogs_host_2)) }
            },
            dismissButton = {
                TextButton(onClick = { uiState.supplierToDelete = null }) { Text(stringResource(R.string.common_cancel)) }
            },
        )
    }

    // Modal: Supplier Profile & Ledger
    uiState.selectedSupplierForDetails?.let { supplier ->
        SupplierProfileDialog(
            supplier = supplier,
            viewModel = viewModel,
            currencySymbol = appSettings.currencySymbol,
            // الصفحة تبقى مفتوحة ليظهر سند الدفع الجديد مباشرة بعد السداد
            onPayDebt = { liveSupplier ->
                uiState.supplierToPayDebt = liveSupplier
            },
            onDismiss = { uiState.selectedSupplierForDetails = null },
        )
    }

    SupplierEditDialog(viewModel = viewModel, uiState = uiState)

    // Modal: Pay Supplier Balance / Debt
    val supplierForPayment = uiState.supplierToPayDebt
    if (supplierForPayment != null) {
        PaySupplierDebtDialog(
            supplier = supplierForPayment,
            currencySymbol = appSettings.currencySymbol,
            onConfirmPay = { amount, notes ->
                suppliersViewModel.paySupplierBalance(supplierForPayment.id, amount, notes) { success, msg ->
                    Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                }
                uiState.supplierToPayDebt = null
            },
            onDismiss = { uiState.supplierToPayDebt = null },
        )
    }

    SupplierAddDialog(viewModel = viewModel, uiState = uiState)
}
