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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.moamen.pos.ui.components.StockCategoryField
import com.moamen.pos.ui.theme.PosPrimary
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
                        text = "إضافة مادة خام جديدة",
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp,
                        color = PosPrimary,
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = uiState.nameInput,
                        onValueChange = { uiState.nameInput = it },
                        label = { Text("اسم المادة الخام (مثال: بن أرابيكا)") },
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
                            label = { Text("الوحدة (جرام/مل/قطعة)") },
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
                            label = { Text("سعر الوحدة (${appSettings.currencySymbol})") },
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
                            label = { Text("الكمية المبدئية") },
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
                            label = { Text("حد التنبيه الأدنى") },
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

                    Spacer(modifier = Modifier.height(16.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        TextButton(onClick = { uiState.showAddDialog = false }) {
                            Text("إلغاء", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                if (uiState.nameInput.isNotBlank()) {
                                    viewModel.addIngredient(
                                        name = uiState.nameInput.trim(),
                                        unit = uiState.unitInput.trim().ifBlank { "وحدة" },
                                        costPerUnit = uiState.costInput.toDoubleOrNull() ?: 0.05,
                                        stockQuantity = uiState.stockInput.toDoubleOrNull() ?: 100.0,
                                        minStockAlert = uiState.alertInput.toDoubleOrNull() ?: 20.0,
                                        category = uiState.categoryInput,
                                    )
                                    uiState.showAddDialog = false
                                    uiState.nameInput = ""
                                    uiState.costInput = ""
                                    uiState.stockInput = ""
                                    uiState.alertInput = ""
                                    uiState.categoryInput = ""
                                    Toast.makeText(context, "تم حفظ المادة الخام بنجاح!", Toast.LENGTH_SHORT).show()
                                }
                            },
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = PosPrimary),
                            modifier = Modifier.testTag("save_ingredient_button"),
                        ) {
                            Text("حفظ المادة", color = Color.White)
                        }
                    }
                }
            }
        }
    }
}
