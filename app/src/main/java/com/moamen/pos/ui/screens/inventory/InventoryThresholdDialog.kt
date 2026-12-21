package com.moamen.pos.ui.screens.inventory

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
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.moamen.pos.R
import com.moamen.pos.data.model.Ingredient
import com.moamen.pos.domain.imports.ImportNumbers
import com.moamen.pos.ui.icons.EditNotifications
import com.moamen.pos.ui.theme.PosPrimary
import com.moamen.pos.ui.viewmodel.InventoryViewModel
import com.moamen.pos.util.Qty

private const val PREFERRED_QUANTITY_SCALE = 3

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InventoryThresholdDialog(
    ing: Ingredient,
    uiState: InventoryScreenState,
    viewModel: InventoryViewModel,
    showReorder: Boolean = false,
) {
    val context = LocalContext.current
    var preferredText by remember(ing.id) { mutableStateOf(if (ing.preferredQty > 0L) Qty.format(ing.preferredQty) else "") }
    var supplierId by remember(ing.id) { mutableStateOf(ing.supplierId) }

    Dialog(
        onDismissRequest = { uiState.thresholdEditIngredient = null },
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
                        .widthIn(max = 500.dp)
                        .padding(horizontal = 16.dp, vertical = 24.dp)
                        .imePadding(),
            ) {
                Column(
                    modifier =
                        Modifier
                            .padding(16.dp)
                            .verticalScroll(rememberScrollState()),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.EditNotifications, contentDescription = null, tint = PosPrimary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.inventory_threshold_dialog_1, ing.name.toString()),
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.inventory_threshold_dialog_4),
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(14.dp))

                    OutlinedTextField(
                        value = uiState.customThresholdText,
                        onValueChange = { uiState.customThresholdText = it },
                        label = { Text(stringResource(R.string.inventory_threshold_dialog_2, ing.unit.toString())) },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .testTag("custom_threshold_input"),
                        colors =
                            OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = PosPrimary,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                                focusedTextColor = MaterialTheme.colorScheme.onSurface,
                                unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                            ),
                    )

                    if (showReorder) {
                        ReorderSettingsFields(
                            unit = ing.unit,
                            preferredText = preferredText,
                            onPreferredChange = { preferredText = it },
                            supplierId = supplierId,
                            onSupplierChange = { supplierId = it },
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        TextButton(onClick = { uiState.thresholdEditIngredient = null }) {
                            Text(stringResource(R.string.common_cancel), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                val newThreshold =
                                    uiState.customThresholdText.toDoubleOrNull()?.let { Qty.fromDouble(it) } ?: ing.minStockAlert
                                val typedPreferred =
                                    ImportNumbers.scaled(preferredText.ifBlank { "0" }, PREFERRED_QUANTITY_SCALE)
                                val preferred = if (showReorder) typedPreferred ?: ing.preferredQty else ing.preferredQty
                                viewModel.updateIngredient(
                                    ing.copy(
                                        minStockAlert = newThreshold,
                                        preferredQty = preferred,
                                        supplierId = if (showReorder) supplierId else ing.supplierId,
                                    ),
                                )
                                uiState.thresholdEditIngredient = null
                                Toast
                                    .makeText(
                                        context,
                                        "تم تحديث حد الأمان إلى ${Qty.format(newThreshold)} ${ing.unit} بنجاح!",
                                        Toast.LENGTH_SHORT,
                                    ).show()
                            },
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = PosPrimary),
                        ) {
                            Text(stringResource(R.string.inventory_threshold_dialog_3), color = Color.White)
                        }
                    }
                }
            }
        }
    }
}
