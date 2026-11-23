package com.moamen.pos.ui.screens.customers

import android.widget.Toast
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import com.moamen.pos.R
import com.moamen.pos.data.model.Customer
import com.moamen.pos.ui.viewmodel.PartiesViewModel
import com.moamen.pos.ui.viewmodel.PosViewModel
import org.koin.androidx.compose.koinViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomerProfilePhoneDialogs(
    viewModel: PosViewModel,
    liveCustomer: Customer,
    uiState: CustomerProfileState,
) {
    val partiesViewModel: PartiesViewModel = koinViewModel()
    val context = LocalContext.current

    if (uiState.showEditPrimaryPhoneDialog) {
        var text by remember(liveCustomer.phone) {
            mutableStateOf(if (liveCustomer.phone == "غير مسجل") "" else liveCustomer.phone)
        }
        AlertDialog(
            onDismissRequest = { uiState.showEditPrimaryPhoneDialog = false },
            title = { Text(stringResource(R.string.customers_customer_profile_3)) },
            text = {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text(stringResource(R.string.customers_customer_profile_21)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(onClick = {
                    if (text.isNotBlank()) {
                        partiesViewModel.updatePrimaryPhone(liveCustomer.id, text) { ok, message ->
                            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                            if (ok) uiState.showEditPrimaryPhoneDialog = false
                        }
                    }
                }) { Text(stringResource(R.string.common_save)) }
            },
            dismissButton = {
                TextButton(onClick = { uiState.showEditPrimaryPhoneDialog = false }) { Text(stringResource(R.string.common_cancel)) }
            },
        )
    }

    if (uiState.showAddPhoneDialog) {
        var text by rememberSaveable { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { uiState.showAddPhoneDialog = false },
            title = { Text(stringResource(R.string.common_17)) },
            text = {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text(stringResource(R.string.common_3)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(onClick = {
                    if (text.isNotBlank()) {
                        partiesViewModel.addExtraPhone(liveCustomer.id, text)
                        uiState.showAddPhoneDialog = false
                    }
                }) { Text(stringResource(R.string.common_add)) }
            },
            dismissButton = {
                TextButton(onClick = { uiState.showAddPhoneDialog = false }) { Text(stringResource(R.string.common_cancel)) }
            },
        )
    }

    uiState.phoneToEdit?.let { phoneToEdit ->
        var text by remember(phoneToEdit) { mutableStateOf(phoneToEdit.phone) }
        AlertDialog(
            onDismissRequest = { uiState.phoneToEdit = null },
            title = { Text(stringResource(R.string.customers_customer_profile_17)) },
            text = {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text(stringResource(R.string.common_3)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(onClick = {
                    if (text.isNotBlank()) {
                        partiesViewModel.updateExtraPhone(phoneToEdit.id, text)
                        uiState.phoneToEdit = null
                    }
                }) { Text(stringResource(R.string.common_save)) }
            },
            dismissButton = {
                TextButton(onClick = { uiState.phoneToEdit = null }) { Text(stringResource(R.string.common_cancel)) }
            },
        )
    }

    uiState.phoneToDelete?.let { p ->
        AlertDialog(
            onDismissRequest = { uiState.phoneToDelete = null },
            title = { Text(stringResource(R.string.customers_customer_profile_1)) },
            text = { Text(stringResource(R.string.customers_customer_profile_34, p.phone.toString())) },
            confirmButton = {
                Button(
                    onClick = {
                        partiesViewModel.deleteExtraPhone(p.id)
                        uiState.phoneToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) { Text(stringResource(R.string.common_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { uiState.phoneToDelete = null }) { Text(stringResource(R.string.common_cancel)) }
            },
        )
    }
}
