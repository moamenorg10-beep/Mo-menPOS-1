package com.moamen.pos.ui.screens.products

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moamen.pos.data.CategoryNames
import com.moamen.pos.data.model.Category
import com.moamen.pos.data.model.ProductAddon
import com.moamen.pos.data.model.StockItem
import com.moamen.pos.ui.components.SearchableStringDropdown
import com.moamen.pos.ui.icons.Extension
import com.moamen.pos.ui.theme.PosPrimary
import com.moamen.pos.ui.theme.PosSuccess
import com.moamen.pos.util.Money
import com.moamen.pos.util.Qty

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddEditAddonDialog(
    addon: ProductAddon?,
    categoriesList: List<Category>,
    stockItems: List<StockItem>,
    currencySymbol: String,
    onDismiss: () -> Unit,
    onSave: (name: String, category: String, price: Double, cost: Double, linkedStockItemId: Long?, linkedQty: Double) -> Unit,
) {
    val context = LocalContext.current
    var name by remember { mutableStateOf(addon?.name ?: "") }
    var category by remember { mutableStateOf(addon?.categoryName ?: "") }
    var priceInput by remember { mutableStateOf(addon?.let { if (it.price > 0L) Money.toPounds(it.price).toString() else "" } ?: "") }
    var costInput by remember {
        mutableStateOf(
            addon?.let {
                if (it.costPrice >
                    0L
                ) {
                    Money.toPounds(it.costPrice).toString()
                } else {
                    ""
                }
            } ?: "",
        )
    }

    var linkToStock by remember { mutableStateOf(addon?.linkedStockItemId != null) }
    var selectedStockItemId by remember { mutableStateOf<Long?>(addon?.linkedStockItemId) }
    var stockQtyInput by remember { mutableStateOf(addon?.let { Qty.toDouble(it.linkedStockItemQty).toString() } ?: "1.0") }

    val categoryNames =
        remember(categoriesList) {
            val names = categoriesList.map { it.name }.filter { it != CategoryNames.ALL && it != CategoryNames.NONE_LABEL }.toMutableList()
            names.add(0, CategoryNames.NONE_LABEL)
            names
        }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Extension, contentDescription = null, tint = PosPrimary)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (addon == null) "إضافة خيار أو مكوّن إضافي" else "تعديل الإضافة",
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp,
                )
            }
        },
        text = {
            LazyColumn(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("اسم الإضافة (مثال: جبن إضافي، صوص خاص...)") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                    )
                }

                item {
                    val catObj = categoriesList.firstOrNull { it.name == category }
                    SearchableStringDropdown(
                        label = "الفئة المرتبطة",
                        options = categoryNames,
                        selectedOption = category.ifBlank { CategoryNames.NONE_LABEL },
                        onOptionSelected = { category = if (it == CategoryNames.NONE_LABEL) "" else it },
                        placeholder = "اختر الفئة...",
                        searchPlaceholder = "بحث عن فئة...",
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (catObj?.hasAddons == true) {
                        Text(
                            text = "✓ هذه الفئة تدعم الإضافات في شاشة المبيعات",
                            fontSize = 11.sp,
                            color = PosSuccess,
                            modifier = Modifier.padding(top = 2.dp, start = 4.dp),
                        )
                    }
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedTextField(
                            value = priceInput,
                            onValueChange = { priceInput = it },
                            label = { Text("سعر البيع ($currencySymbol)") },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        )
                        OutlinedTextField(
                            value = costInput,
                            onValueChange = { costInput = it },
                            label = { Text("سعر التكلفة ($currencySymbol)") },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        )
                    }
                }

                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(8.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("ربط بمادة خام من المخزون", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    Text(
                                        "خصم الكمية آلياً عند بيع هذه الإضافة",
                                        fontSize = 10.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Switch(
                                    checked = linkToStock,
                                    onCheckedChange = {
                                        linkToStock = it
                                        if (!it) selectedStockItemId = null
                                    },
                                )
                            }

                            if (linkToStock) {
                                val stockOptions = stockItems.map { "${it.name} (${it.unit})" }
                                val selectedStockName =
                                    stockItems.firstOrNull { it.id == selectedStockItemId }?.let { "${it.name} (${it.unit})" } ?: ""
                                SearchableStringDropdown(
                                    label = "المادة الخام من المخزون",
                                    options = stockOptions,
                                    selectedOption = selectedStockName,
                                    onOptionSelected = { chosen ->
                                        val item = stockItems.firstOrNull { "${it.name} (${it.unit})" == chosen }
                                        selectedStockItemId = item?.id
                                    },
                                    placeholder = "اختر المادة الخام...",
                                    searchPlaceholder = "ابحث بالمخزون...",
                                    modifier = Modifier.fillMaxWidth(),
                                )

                                OutlinedTextField(
                                    value = stockQtyInput,
                                    onValueChange = { stockQtyInput = it },
                                    label = { Text("الكمية المخصومة لكل طلب") },
                                    modifier = Modifier.fillMaxWidth(),
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val n = name.trim()
                    if (n.isBlank()) {
                        Toast.makeText(context, "الرجاء إدخال اسم الإضافة", Toast.LENGTH_SHORT).show()
                        return@Button
                    }
                    val price = priceInput.toDoubleOrNull() ?: 0.0
                    val cost = costInput.toDoubleOrNull() ?: 0.0
                    val linkedQty = stockQtyInput.toDoubleOrNull() ?: 1.0
                    onSave(n, category, price, cost, if (linkToStock) selectedStockItemId else null, linkedQty)
                },
            ) {
                Text("حفظ")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("إلغاء")
            }
        },
    )
}
