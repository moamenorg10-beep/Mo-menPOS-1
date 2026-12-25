package com.moamen.pos.ui.screens

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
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
import com.moamen.pos.data.model.Product
import com.moamen.pos.data.model.ProductVariantView
import com.moamen.pos.data.model.StockItem
import com.moamen.pos.data.model.VariantStockMode
import com.moamen.pos.ui.components.FullScreenAlert
import com.moamen.pos.ui.components.SearchableDropdown
import com.moamen.pos.ui.icons.Delete
import com.moamen.pos.ui.screens.barcode.BarcodeInputField
import com.moamen.pos.ui.theme.PosDanger
import com.moamen.pos.ui.toInputDouble
import com.moamen.pos.ui.viewmodel.ProductsViewModel
import com.moamen.pos.util.Money
import com.moamen.pos.util.Qty

@Composable
internal fun VariantEditorDialog(
    viewModel: ProductsViewModel,
    product: Product,
    existing: ProductVariantView?,
    stockItems: List<StockItem>,
    currencySymbol: String,
    onDismiss: () -> Unit,
    onSaved: () -> Unit,
) {
    val context = LocalContext.current
    val old = existing?.variant

    var name by rememberSaveable { mutableStateOf(old?.name ?: "") }
    var priceText by remember {
        mutableStateOf(old?.price?.let { Money.toPounds(it).toString() } ?: "")
    }
    var wholesalePriceText by rememberSaveable {
        mutableStateOf(old?.wholesalePrice?.let { Money.toPounds(it).toString() } ?: "")
    }
    var barcode by rememberSaveable { mutableStateOf(old?.barcode ?: "") }
    var mode by remember { mutableStateOf(old?.stockMode ?: VariantStockMode.PRODUCT_RECIPE) }

    val lines = remember { mutableStateListOf<VariantRecipeLineUi>() }
    var pickItemId by remember { mutableStateOf<Long?>(null) }
    var pickQty by rememberSaveable { mutableStateOf("") }

    var linkToStock by rememberSaveable { mutableStateOf(old?.linkedStockItemId != null) }
    var linkedItemId by remember { mutableStateOf(old?.linkedStockItemId) }
    var linkedQtyText by remember {
        mutableStateOf(old?.let { Qty.toDouble(it.linkedStockItemQty).toString() } ?: "1.0")
    }
    var saving by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(old?.id) {
        if (old != null && old.stockMode == VariantStockMode.OWN_RECIPE) {
            viewModel.loadVariantRecipe(old.id) { rows ->
                lines.clear()
                lines.addAll(rows.map { VariantRecipeLineUi(it.stockItemId, Qty.toDouble(it.quantityRequired).toString()) })
            }
        }
    }

    val priceValid = priceText.isBlank() || (priceText.toInputDouble()?.let { it >= 0.0 } == true)
    val wholesalePriceValid =
        wholesalePriceText.isBlank() || (wholesalePriceText.toInputDouble()?.let { it >= 0.0 } == true)
    val linkValid = !linkToStock || (linkedItemId != null && (linkedQtyText.toInputDouble() ?: 0.0) > 0.0)
    val linesValid = lines.all { (it.qtyText.toInputDouble() ?: 0.0) > 0.0 }
    val hasDeduction = if (mode == VariantStockMode.OWN_RECIPE) lines.isNotEmpty() || linkToStock else true
    val canSave =
        name.isNotBlank() &&
            priceValid &&
            wholesalePriceValid &&
            linkValid &&
            linesValid &&
            hasDeduction &&
            !saving

    FullScreenAlert(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (old == null) stringResource(R.string.product_variants_dialog_1) else stringResource(R.string.variant_editor_dialog_11),
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp,
            )
        },
        text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text(stringResource(R.string.variant_editor_dialog_5)) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                    )
                }
                item {
                    OutlinedTextField(
                        value = priceText,
                        onValueChange = { priceText = it },
                        label = { Text(stringResource(R.string.variant_editor_dialog_15, currencySymbol.toString())) },
                        isError = !priceValid,
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    )
                }
                item {
                    OutlinedTextField(
                        value = wholesalePriceText,
                        onValueChange = { wholesalePriceText = it },
                        label = { Text(stringResource(R.string.variant_editor_dialog_wholesale, currencySymbol)) },
                        isError = !wholesalePriceValid,
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    )
                }
                item {
                    BarcodeInputField(
                        value = barcode,
                        onValueChange = { barcode = it },
                        label = stringResource(R.string.variant_editor_dialog_9),
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "variant_barcode_input",
                        onGenerate = { barcode = viewModel.generateRandomBarcode() },
                    )
                }
                item {
                    Column {
                        Text(stringResource(R.string.variant_editor_dialog_20), fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Row(
                            modifier = Modifier.fillMaxWidth().clickable { mode = VariantStockMode.PRODUCT_RECIPE },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(selected = mode == VariantStockMode.PRODUCT_RECIPE, onClick = { mode = VariantStockMode.PRODUCT_RECIPE })
                            Column(modifier = Modifier.weight(1f)) {
                                Text(stringResource(R.string.variant_editor_dialog_4), fontSize = 13.sp)
                                Text(
                                    if (product.trackingMode == "RECIPE") {
                                        stringResource(R.string.variant_editor_dialog_12, product.name.toString())
                                    } else {
                                        stringResource(R.string.variant_editor_dialog_22)
                                    },
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth().clickable { mode = VariantStockMode.OWN_RECIPE },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(selected = mode == VariantStockMode.OWN_RECIPE, onClick = { mode = VariantStockMode.OWN_RECIPE })
                            Column {
                                Text(stringResource(R.string.variant_editor_dialog_21), fontSize = 13.sp)
                                Text(
                                    stringResource(R.string.variant_editor_dialog_10),
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }

                if (mode == VariantStockMode.OWN_RECIPE) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(stringResource(R.string.variant_editor_dialog_19), fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            if (lines.isEmpty()) {
                                Text(
                                    stringResource(R.string.variant_editor_dialog_17),
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            lines.forEachIndexed { index, line ->
                                val item = stockItems.firstOrNull { it.id == line.stockItemId }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        item?.let { "${it.name} (${it.unit})" } ?: stringResource(R.string.variant_editor_dialog_16),
                                        modifier = Modifier.weight(1f),
                                        fontSize = 13.sp,
                                    )
                                    OutlinedTextField(
                                        value = line.qtyText,
                                        onValueChange = { lines[index] = line.copy(qtyText = it) },
                                        modifier = Modifier.width(96.dp),
                                        singleLine = true,
                                        isError = (line.qtyText.toInputDouble() ?: 0.0) <= 0.0,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    )
                                    IconButton(onClick = { lines.removeAt(index) }) {
                                        Icon(
                                            Icons.Default.Delete,
                                            contentDescription = stringResource(R.string.variant_editor_dialog_13),
                                            tint = PosDanger,
                                        )
                                    }
                                }
                            }
                            HorizontalDivider()
                            val available = stockItems.filter { s -> lines.none { it.stockItemId == s.id } }
                            SearchableDropdown(
                                label = stringResource(R.string.recipe_engine_screen_1),
                                options = available,
                                selectedOption = available.firstOrNull { it.id == pickItemId },
                                onOptionSelected = { pickItemId = it.id },
                                optionToString = { it.name },
                                itemSecondaryText = { it.unit },
                                placeholder = stringResource(R.string.recipe_engine_screen_2),
                                searchPlaceholder = stringResource(R.string.recipe_engine_screen_5),
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = pickQty,
                                    onValueChange = { pickQty = it },
                                    label = { Text(stringResource(R.string.variant_editor_dialog_8)) },
                                    modifier = Modifier.weight(1f),
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                )
                                OutlinedButton(
                                    onClick = {
                                        val id = pickItemId
                                        if (id != null) {
                                            lines.add(VariantRecipeLineUi(id, pickQty))
                                            pickItemId = null
                                            pickQty = ""
                                        }
                                    },
                                    enabled = pickItemId != null && (pickQty.toInputDouble() ?: 0.0) > 0.0,
                                ) { Text(stringResource(R.string.common_add)) }
                            }
                        }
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
                                    Text(stringResource(R.string.variant_editor_dialog_14), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    Text(
                                        stringResource(R.string.variant_editor_dialog_18),
                                        fontSize = 10.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Switch(
                                    checked = linkToStock,
                                    onCheckedChange = {
                                        linkToStock = it
                                        if (!it) linkedItemId = null
                                    },
                                )
                            }
                            if (linkToStock) {
                                SearchableDropdown(
                                    label = stringResource(R.string.variant_editor_dialog_6),
                                    options = stockItems,
                                    selectedOption = stockItems.firstOrNull { it.id == linkedItemId },
                                    onOptionSelected = { linkedItemId = it.id },
                                    optionToString = { "${it.name} (${it.unit})" },
                                    placeholder = stringResource(R.string.variant_editor_dialog_3),
                                    searchPlaceholder = stringResource(R.string.variant_editor_dialog_1),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                OutlinedTextField(
                                    value = linkedQtyText,
                                    onValueChange = { linkedQtyText = it },
                                    label = { Text(stringResource(R.string.variant_editor_dialog_7)) },
                                    isError = (linkedQtyText.toInputDouble() ?: 0.0) <= 0.0,
                                    modifier = Modifier.fillMaxWidth(),
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                )
                            }
                        }
                    }
                }
                if (!hasDeduction) {
                    item {
                        Text(stringResource(R.string.variant_editor_dialog_2), color = PosDanger, fontSize = 12.sp)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = canSave,
                onClick = {
                    saving = true
                    val price = priceText.toInputDouble()?.let { Money.fromPounds(it) }
                    val wholesalePrice = wholesalePriceText.toInputDouble()?.let { Money.fromPounds(it) }
                    val recipeLines =
                        if (mode == VariantStockMode.OWN_RECIPE) {
                            lines.map { it.stockItemId to Qty.fromDouble(it.qtyText.toInputDouble() ?: 0.0) }
                        } else {
                            emptyList()
                        }
                    viewModel.saveRecipeVariant(
                        productId = product.id,
                        variantId = old?.id ?: 0L,
                        name = name,
                        barcode = barcode,
                        price = price,
                        stockMode = mode,
                        linkedStockItemId = if (linkToStock) linkedItemId else null,
                        linkedStockItemQty = Qty.fromDouble(linkedQtyText.toInputDouble() ?: 0.0),
                        recipeLines = recipeLines,
                        wholesalePrice = wholesalePrice,
                    ) { ok, message ->
                        saving = false
                        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                        if (ok) onSaved()
                    }
                },
            ) { Text(stringResource(R.string.common_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) } },
    )
}
