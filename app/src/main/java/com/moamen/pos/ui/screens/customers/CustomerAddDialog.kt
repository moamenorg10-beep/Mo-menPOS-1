package com.moamen.pos.ui.screens.customers

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.moamen.pos.R
import com.moamen.pos.ui.theme.PosPrimary
import com.moamen.pos.ui.viewmodel.PartiesViewModel
import com.moamen.pos.ui.viewmodel.PosViewModel
import org.koin.androidx.compose.koinViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomerAddDialog(
    uiState: CustomersScreenState,
    viewModel: PosViewModel,
    context: Context,
) {
    val partiesViewModel: PartiesViewModel = koinViewModel()
    Dialog(
        onDismissRequest = { uiState.showAddDialog = false },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier =
                    Modifier
                        .fillMaxWidth(0.95f)
                        .widthIn(max = 520.dp)
                        .windowInsetsPadding(WindowInsets.systemBars)
                        .padding(horizontal = 16.dp, vertical = 24.dp)
                        .imePadding(),
            ) {
                Column(
                    modifier =
                        Modifier
                            .padding(16.dp)
                            .verticalScroll(rememberScrollState()),
                ) {
                    Text(
                        text = stringResource(R.string.caller_id_components_2),
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp,
                        color = PosPrimary,
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedTextField(
                        value = uiState.nameInput,
                        onValueChange = { uiState.nameInput = it },
                        label = {
                            Text(stringResource(R.string.common_7), maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false)
                        },
                        singleLine = true,
                        maxLines = 1,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                        colors =
                            OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = PosPrimary,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                                focusedTextColor = MaterialTheme.colorScheme.onSurface,
                                unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                            ),
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    MultiValueField(
                        label = stringResource(R.string.customers_customer_add_dialog_1),
                        addButtonText = stringResource(R.string.common_17),
                        primary = uiState.phoneInput,
                        onPrimaryChange = { uiState.phoneInput = it },
                        extras = uiState.extraPhonesInput,
                        onExtrasChange = { uiState.extraPhonesInput = it },
                        keyboardType = KeyboardType.Phone,
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    MultiValueField(
                        label = stringResource(R.string.common_23),
                        addButtonText = stringResource(R.string.common_18),
                        primary = uiState.addressInput,
                        onPrimaryChange = { uiState.addressInput = it },
                        extras = uiState.extraAddressesInput,
                        onExtrasChange = { uiState.extraAddressesInput = it },
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = uiState.notesInput,
                        onValueChange = { uiState.notesInput = it },
                        label = { Text(stringResource(R.string.customers_customer_add_dialog_2)) },
                        minLines = 2,
                        maxLines = 3,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                        colors =
                            OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = PosPrimary,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                                focusedTextColor = MaterialTheme.colorScheme.onSurface,
                                unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                            ),
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        TextButton(onClick = { uiState.showAddDialog = false }) {
                            Text(
                                stringResource(R.string.common_cancel),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                softWrap = false,
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                if (uiState.nameInput.isNotBlank()) {
                                    partiesViewModel.addCustomer(
                                        name = uiState.nameInput,
                                        phone = uiState.phoneInput,
                                        address = uiState.addressInput,
                                        notes = uiState.notesInput,
                                        extraPhones = uiState.extraPhonesInput,
                                        extraAddresses = uiState.extraAddressesInput,
                                    ) {
                                        uiState.showAddDialog = false
                                        uiState.nameInput = ""
                                        uiState.phoneInput = ""
                                        uiState.addressInput = ""
                                        uiState.notesInput = ""
                                        uiState.extraPhonesInput = emptyList()
                                        uiState.extraAddressesInput = emptyList()
                                        Toast.makeText(context, "تم حفظ العميل بنجاح!", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            },
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = PosPrimary),
                        ) {
                            Text(
                                stringResource(R.string.common_save),
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                softWrap = false,
                            )
                        }
                    }
                }
            }
        }
    }
}
