package com.moamen.pos.ui.screens.suppliers

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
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

/** حوار تعديل بيانات المورد. */
@Composable
fun SupplierEditDialog(
    viewModel: PosViewModel,
    uiState: SuppliersScreenState,
) {
    val partiesViewModel: PartiesViewModel = koinViewModel()
    val context = LocalContext.current

    val supplierForEdit = uiState.supplierToEdit
    if (supplierForEdit != null) {
        Dialog(
            onDismissRequest = { uiState.supplierToEdit = null },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .widthIn(max = 520.dp)
                            .padding(16.dp)
                            .imePadding(),
                ) {
                    Column(
                        modifier =
                            Modifier
                                .padding(16.dp)
                                .verticalScroll(rememberScrollState()),
                    ) {
                        Text(
                            text = stringResource(R.string.suppliers_supplier_edit_dialog_2),
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp,
                            color = PosPrimary,
                        )
                        Spacer(modifier = Modifier.height(12.dp))

                        OutlinedTextField(
                            value = uiState.editSupplierNameInput,
                            onValueChange = { uiState.editSupplierNameInput = it },
                            label = {
                                Text(stringResource(R.string.common_21), maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false)
                            },
                            singleLine = true,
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

                        OutlinedTextField(
                            value = uiState.editSupplierCategoryInput,
                            onValueChange = { uiState.editSupplierCategoryInput = it },
                            label = {
                                Text(stringResource(R.string.common_8), maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false)
                            },
                            singleLine = true,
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

                        OutlinedTextField(
                            value = uiState.editSupplierPhoneInput,
                            onValueChange = { uiState.editSupplierPhoneInput = it },
                            label = {
                                Text(stringResource(R.string.common_3), maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false)
                            },
                            singleLine = true,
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

                        OutlinedTextField(
                            value = uiState.editSupplierAddressInput,
                            onValueChange = { uiState.editSupplierAddressInput = it },
                            label = {
                                Text(
                                    stringResource(R.string.suppliers_supplier_add_dialog_1),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    softWrap = false,
                                )
                            },
                            singleLine = true,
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

                        OutlinedTextField(
                            value = uiState.editSupplierEmailInput,
                            onValueChange = { uiState.editSupplierEmailInput = it },
                            label = {
                                Text(
                                    stringResource(R.string.suppliers_supplier_edit_dialog_1),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    softWrap = false,
                                )
                            },
                            singleLine = true,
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
                            TextButton(onClick = { uiState.supplierToEdit = null }) {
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
                                    if (uiState.editSupplierNameInput.isNotBlank()) {
                                        val updated =
                                            supplierForEdit.copy(
                                                name = uiState.editSupplierNameInput.trim(),
                                                category = uiState.editSupplierCategoryInput.trim(),
                                                phone = uiState.editSupplierPhoneInput.trim(),
                                                address = uiState.editSupplierAddressInput.trim(),
                                                email = uiState.editSupplierEmailInput.trim(),
                                            )
                                        partiesViewModel.updateSupplier(updated)
                                        uiState.supplierToEdit = null
                                        Toast.makeText(context, "تم تعديل بيانات المورد بنجاح!", Toast.LENGTH_SHORT).show()
                                    } else {
                                        Toast.makeText(context, "يرجى إدخال اسم المورد أولاً", Toast.LENGTH_SHORT).show()
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = PosPrimary),
                                shape = RoundedCornerShape(8.dp),
                            ) {
                                Text(
                                    stringResource(R.string.common_save),
                                    color = Color.White,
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
}
