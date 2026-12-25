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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moamen.pos.R
import com.moamen.pos.data.CategoryNames
import com.moamen.pos.data.model.Category
import com.moamen.pos.data.model.ProductAddon
import com.moamen.pos.data.model.StockItem
import com.moamen.pos.ui.components.FullScreenAlert
import com.moamen.pos.ui.components.SearchableStringDropdown
import com.moamen.pos.ui.icons.Extension
import com.moamen.pos.ui.isInvalidNumber
import com.moamen.pos.ui.theme.PosPrimary
import com.moamen.pos.ui.theme.PosSuccess
import com.moamen.pos.ui.toInputDouble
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
    var name by rememberSaveable { mutableStateOf(addon?.name ?: "") }
    var category by rememberSaveable { mutableStateOf(addon?.categoryName ?: "") }
    var priceInput by rememberSaveable {
        mutableStateOf(addon?.let { if (it.price > 0L) Money.toPounds(it.price).toString() else "" } ?: "")
    }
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

    var linkToStock by rememberSaveable { mutableStateOf(addon?.linkedStockItemId != null) }
    var selectedStockItemId by remember { mutableStateOf<Long?>(addon?.linkedStockItemId) }
    var stockQtyInput by rememberSaveable { mutableStateOf(addon?.let { Qty.toDouble(it.linkedStockItemQty).toString() } ?: "1.0") }

    val categoryNames =
        remember(categoriesList) {
            val names = categoriesList.map { it.name }.filter { it != CategoryNames.ALL && it != CategoryNames.NONE_LABEL }.toMutableList()
            names.add(0, CategoryNames.NONE_LABEL)
            names
        }

    FullScreenAlert(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Extension, contentDescription = null, tint = PosPrimary)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text =
                        if (addon == null) {
                            stringResource(
                                R.string.products_add_edit_addon_dialog_1,
                            )
                        } else {
                            stringResource(R.string.products_add_edit_addon_dialog_10)
                        },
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
                        label = { Text(stringResource(R.string.products_add_edit_addon_dialog_6)) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                    )
                }

                item {
                    val catObj = categoriesList.firstOrNull { it.name == category }
                    SearchableStringDropdown(
                        label = stringResource(R.string.products_add_edit_addon_dialog_7),
                        options = categoryNames,
                        selectedOption = category.ifBlank { CategoryNames.NONE_LABEL },
                        onOptionSelected = { category = if (it == CategoryNames.NONE_LABEL) "" else it },
                        placeholder = stringResource(R.string.products_add_edit_addon_dialog_2),
                        searchPlaceholder = stringResource(R.string.products_add_edit_addon_dialog_3),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (catObj?.hasAddons == true) {
                        Text(
                            text = stringResource(R.string.products_add_edit_addon_dialog_14),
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
                            label = { Text(stringResource(R.string.products_add_edit_addon_dialog_4, currencySymbol.toString())) },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        )
                        OutlinedTextField(
                            value = costInput,
                            onValueChange = { costInput = it },
                            label = { Text(stringResource(R.string.products_add_edit_addon_dialog_13, currencySymbol.toString())) },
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
                                    Text(
                                        stringResource(R.string.products_add_edit_addon_dialog_12),
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                    )
                                    Text(
                                        stringResource(R.string.products_add_edit_addon_dialog_11),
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
                                    label = stringResource(R.string.products_add_edit_addon_dialog_9),
                                    options = stockOptions,
                                    selectedOption = selectedStockName,
                                    onOptionSelected = { chosen ->
                                        val item = stockItems.firstOrNull { "${it.name} (${it.unit})" == chosen }
                                        selectedStockItemId = item?.id
                                    },
                                    placeholder = stringResource(R.string.products_add_edit_addon_dialog_5),
                                    searchPlaceholder = stringResource(R.string.variant_editor_dialog_1),
                                    modifier = Modifier.fillMaxWidth(),
                                )

                                OutlinedTextField(
                                    value = stockQtyInput,
                                    onValueChange = { stockQtyInput = it },
                                    label = { Text(stringResource(R.string.products_add_edit_addon_dialog_8)) },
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
                    if (listOf(priceInput, costInput, stockQtyInput).any { it.isInvalidNumber() }) {
                        Toast.makeText(context, R.string.input_invalid_number, Toast.LENGTH_LONG).show()
                        return@Button
                    }
                    val price = priceInput.toInputDouble() ?: 0.0
                    val cost = costInput.toInputDouble() ?: 0.0
                    val linkedQty = stockQtyInput.toInputDouble() ?: 1.0
                    onSave(n, category, price, cost, if (linkToStock) selectedStockItemId else null, linkedQty)
                },
            ) {
                Text(stringResource(R.string.common_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.common_cancel))
            }
        },
    )
}
