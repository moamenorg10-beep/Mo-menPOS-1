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
import com.moamen.pos.domain.permission.ActionPermission
import com.moamen.pos.ui.screens.Host
import com.moamen.pos.ui.screens.rememberOverrideGate
import com.moamen.pos.ui.theme.PosPrimary
import com.moamen.pos.ui.theme.PosSuccess
import com.moamen.pos.ui.viewmodel.InventoryViewModel
import com.moamen.pos.util.AppSettings
import com.moamen.pos.util.Qty

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InventoryRestockDialog(
    ing: Ingredient,
    uiState: InventoryScreenState,
    viewModel: InventoryViewModel,
    appSettings: AppSettings,
) {
    val overrideGate = rememberOverrideGate()
    overrideGate.Host()
    val context = LocalContext.current

    Dialog(
        onDismissRequest = { uiState.restockIngredient = null },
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
                        text = stringResource(R.string.inventory_restock_dialog_5, ing.name.toString()),
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp,
                        color = PosPrimary,
                    )
                    Text(
                        text = stringResource(R.string.inventory_restock_dialog_2, (Qty.format(ing.stockQuantity, ing.unit)).toString()),
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedTextField(
                        value = uiState.restockAmountText,
                        onValueChange = { uiState.restockAmountText = it },
                        label = { Text(stringResource(R.string.inventory_restock_dialog_3, ing.unit.toString())) },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .testTag("restock_quantity_input"),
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
                        value = uiState.restockCostText,
                        onValueChange = { uiState.restockCostText = it },
                        label = { Text(stringResource(R.string.inventory_restock_dialog_1, appSettings.currencySymbol.toString())) },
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
                        TextButton(onClick = { uiState.restockIngredient = null }) {
                            Text(stringResource(R.string.common_cancel), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                val amount = uiState.restockAmountText.toDoubleOrNull() ?: 0.0
                                val cost = uiState.restockCostText.toDoubleOrNull() ?: 0.0
                                if (amount.isFinite() && amount > 0.0 && cost.isFinite() && cost >= 0.0) {
                                    overrideGate.run(setOf(ActionPermission.STOCK_ADJUST)) {
                                        viewModel.restockIngredient(ing.id, amount, cost) { success ->
                                            Toast
                                                .makeText(
                                                    context,
                                                    if (success) "تم تحديث المخزون والتكلفة وحركة الصندوق." else "تعذر تسجيل التوريد؛ تحقق من الكمية والتكلفة.",
                                                    Toast.LENGTH_LONG,
                                                ).show()
                                            if (success) uiState.restockIngredient = null
                                        }
                                    }
                                }
                            },
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = PosSuccess),
                        ) {
                            Text(stringResource(R.string.inventory_restock_dialog_4), color = Color.White)
                        }
                    }
                }
            }
        }
    }
}
