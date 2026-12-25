package com.moamen.pos.ui.screens.inventory

import android.widget.Toast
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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moamen.pos.R
import com.moamen.pos.ui.components.FullScreenWindow
import com.moamen.pos.ui.components.StockCategoryField
import com.moamen.pos.ui.isInvalidNumber
import com.moamen.pos.ui.screens.barcode.BarcodeInputField
import com.moamen.pos.ui.theme.PosPrimary
import com.moamen.pos.ui.toInputDouble
import com.moamen.pos.ui.viewmodel.InventoryViewModel
import com.moamen.pos.util.AppSettings

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InventoryAddDialog(
    uiState: InventoryScreenState,
    viewModel: InventoryViewModel,
    appSettings: AppSettings,
    existingCategories: List<String> = emptyList(),
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    var saving by remember { mutableStateOf(false) }

    FullScreenWindow(
        onDismissRequest = { uiState.showAddDialog = false },
    ) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier =
                    Modifier
                        .fillMaxWidth(0.95f)
                        .widthIn(max = 520.dp)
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
                        text = stringResource(R.string.inventory_add_dialog_1),
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp,
                        color = PosPrimary,
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = uiState.nameInput,
                        onValueChange = { uiState.nameInput = it },
                        label = { Text(stringResource(R.string.inventory_add_dialog_2)) },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .testTag("ingredient_name_input"),
                        colors =
                            OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = PosPrimary,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                                focusedTextColor = MaterialTheme.colorScheme.onSurface,
                                unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                            ),
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = uiState.unitInput,
                            onValueChange = { uiState.unitInput = it },
                            label = { Text(stringResource(R.string.inventory_add_dialog_4)) },
                            singleLine = true,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f),
                            colors =
                                OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = PosPrimary,
                                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                                    focusedTextColor = MaterialTheme.colorScheme.onSurface,
                                    unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                                ),
                        )

                        OutlinedTextField(
                            value = uiState.costInput,
                            onValueChange = { uiState.costInput = it },
                            label = { Text(stringResource(R.string.inventory_add_dialog_7, appSettings.currencySymbol.toString())) },
                            singleLine = true,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f),
                            colors =
                                OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = PosPrimary,
                                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                                    focusedTextColor = MaterialTheme.colorScheme.onSurface,
                                    unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                                ),
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = uiState.stockInput,
                            onValueChange = { uiState.stockInput = it },
                            label = { Text(stringResource(R.string.inventory_add_dialog_3)) },
                            singleLine = true,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f),
                            colors =
                                OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = PosPrimary,
                                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                                    focusedTextColor = MaterialTheme.colorScheme.onSurface,
                                    unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                                ),
                        )

                        OutlinedTextField(
                            value = uiState.alertInput,
                            onValueChange = { uiState.alertInput = it },
                            label = { Text(stringResource(R.string.inventory_add_dialog_5)) },
                            singleLine = true,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f),
                            colors =
                                OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = PosPrimary,
                                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                                    focusedTextColor = MaterialTheme.colorScheme.onSurface,
                                    unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                                ),
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    StockCategoryField(
                        value = uiState.categoryInput,
                        onValueChange = { uiState.categoryInput = it },
                        existingCategories = existingCategories,
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    BarcodeInputField(
                        value = uiState.barcodeInput,
                        onValueChange = { uiState.barcodeInput = it },
                        label = stringResource(R.string.inventory_barcode_dialog_field),
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "inventory_add_barcode_input",
                        onGenerate = { viewModel.generateStockBarcode { uiState.barcodeInput = it } },
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        TextButton(onClick = { uiState.showAddDialog = false }) {
                            Text(stringResource(R.string.common_cancel), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                if (listOf(uiState.costInput, uiState.stockInput, uiState.alertInput).any { it.isInvalidNumber() }) {
                                    Toast.makeText(context, R.string.input_invalid_number, Toast.LENGTH_LONG).show()
                                    return@Button
                                }
                                if (uiState.nameInput.isNotBlank() && !saving) {
                                    saving = true
                                    viewModel.addIngredient(
                                        name = uiState.nameInput.trim(),
                                        unit = uiState.unitInput.trim().ifBlank { "وحدة" },
                                        costPerUnit = uiState.costInput.toInputDouble() ?: 0.0,
                                        stockQuantity = uiState.stockInput.toInputDouble() ?: 0.0,
                                        minStockAlert = uiState.alertInput.toInputDouble() ?: 0.0,
                                        category = uiState.categoryInput,
                                        barcode = uiState.barcodeInput,
                                    ) { result ->
                                        saving = false
                                        if (result.isSuccess) {
                                            uiState.showAddDialog = false
                                            uiState.nameInput = ""
                                            uiState.costInput = ""
                                            uiState.stockInput = ""
                                            uiState.alertInput = ""
                                            uiState.categoryInput = ""
                                            uiState.barcodeInput = ""
                                            Toast.makeText(context, "تم حفظ المادة الخام بنجاح!", Toast.LENGTH_SHORT).show()
                                        } else {
                                            Toast.makeText(context, resources.getString(result.messageRes()), Toast.LENGTH_LONG).show()
                                        }
                                    }
                                }
                            },
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = PosPrimary),
                            modifier = Modifier.testTag("save_ingredient_button"),
                        ) {
                            Text(stringResource(R.string.inventory_add_dialog_6), color = Color.White)
                        }
                    }
                }
            }
        }
    }
}
