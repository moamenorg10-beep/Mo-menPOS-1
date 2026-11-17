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
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moamen.pos.data.model.Product
import com.moamen.pos.data.model.ProductVariantView
import com.moamen.pos.data.model.StockItem
import com.moamen.pos.data.model.VariantStockMode
import com.moamen.pos.ui.components.SearchableDropdown
import com.moamen.pos.ui.icons.Delete
import com.moamen.pos.ui.theme.PosDanger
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

    var name by remember { mutableStateOf(old?.name ?: "") }
    var priceText by remember {
        mutableStateOf(old?.price?.let { Money.toPounds(it).toString() } ?: "")
    }
    var barcode by remember { mutableStateOf(old?.barcode ?: "") }
    var mode by remember { mutableStateOf(old?.stockMode ?: VariantStockMode.PRODUCT_RECIPE) }

    val lines = remember { mutableStateListOf<VariantRecipeLineUi>() }
    var pickItemId by remember { mutableStateOf<Long?>(null) }
    var pickQty by rememberSaveable { mutableStateOf("") }

    var linkToStock by remember { mutableStateOf(old?.linkedStockItemId != null) }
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

    val priceValid = priceText.isBlank() || (priceText.toDoubleOrNull()?.let { it >= 0.0 } == true)
    val linkValid = !linkToStock || (linkedItemId != null && (linkedQtyText.toDoubleOrNull() ?: 0.0) > 0.0)
    val linesValid = lines.all { (it.qtyText.toDoubleOrNull() ?: 0.0) > 0.0 }
    val hasDeduction = if (mode == VariantStockMode.OWN_RECIPE) lines.isNotEmpty() || linkToStock else true
    val canSave = name.isNotBlank() && priceValid && linkValid && linesValid && hasDeduction && !saving

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(if (old == null) "إضافة متغير" else "تعديل المتغير", fontWeight = FontWeight.Bold, fontSize = 17.sp)
        },
        text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("اسم المتغير (مثال: جبنة موتزاريلا)") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                    )
                }
                item {
                    OutlinedTextField(
                        value = priceText,
                        onValueChange = { priceText = it },
                        label = { Text("سعر المتغير ($currencySymbol) - فارغ = سعر المنتج") },
                        isError = !priceValid,
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    )
                }
                item {
                    OutlinedTextField(
                        value = barcode,
                        onValueChange = { barcode = it },
                        label = { Text("باركود المتغير (اختياري)") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                    )
                }
                item {
                    Column {
                        Text("وصفة المتغير", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Row(
                            modifier = Modifier.fillMaxWidth().clickable { mode = VariantStockMode.PRODUCT_RECIPE },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(selected = mode == VariantStockMode.PRODUCT_RECIPE, onClick = { mode = VariantStockMode.PRODUCT_RECIPE })
                            Column(modifier = Modifier.weight(1f)) {
                                Text("استخدام وصفة المنتج", fontSize = 13.sp)
                                Text(
                                    if (product.trackingMode == "RECIPE") {
                                        "تُخصم مكونات وصفة «${product.name}» كما هي"
                                    } else {
                                        "يُخصم مخزون المنتج نفسه كما هو"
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
                                Text("وصفة خاصة بهذا المتغير", fontSize = 13.sp)
                                Text(
                                    "تحل محل وصفة المنتج بمكونات وكميات هذا المتغير فقط",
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
                            Text("مكونات وصفة المتغير", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            if (lines.isEmpty()) {
                                Text("لم تُضف مكونات بعد.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            lines.forEachIndexed { index, line ->
                                val item = stockItems.firstOrNull { it.id == line.stockItemId }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        item?.let { "${it.name} (${it.unit})" } ?: "صنف غير موجود",
                                        modifier = Modifier.weight(1f),
                                        fontSize = 13.sp,
                                    )
                                    OutlinedTextField(
                                        value = line.qtyText,
                                        onValueChange = { lines[index] = line.copy(qtyText = it) },
                                        modifier = Modifier.width(96.dp),
                                        singleLine = true,
                                        isError = (line.qtyText.toDoubleOrNull() ?: 0.0) <= 0.0,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    )
                                    IconButton(onClick = { lines.removeAt(index) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "حذف المكون", tint = PosDanger)
                                    }
                                }
                            }
                            HorizontalDivider()
                            val available = stockItems.filter { s -> lines.none { it.stockItemId == s.id } }
                            SearchableDropdown(
                                label = "إضافة مكون",
                                options = available,
                                selectedOption = available.firstOrNull { it.id == pickItemId },
                                onOptionSelected = { pickItemId = it.id },
                                optionToString = { it.name },
                                itemSecondaryText = { it.unit },
                                placeholder = "اختر المكون...",
                                searchPlaceholder = "بحث عن مكون...",
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = pickQty,
                                    onValueChange = { pickQty = it },
                                    label = { Text("الكمية للوحدة") },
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
                                    enabled = pickItemId != null && (pickQty.toDoubleOrNull() ?: 0.0) > 0.0,
                                ) { Text("إضافة") }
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
                                    Text("خصم صنف من المخزون عند بيع المتغير", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    Text(
                                        "مثل الإضافات: تُخصم الكمية فوق الوصفة (مثلاً جبنة موتزاريلا 0.05 كجم)",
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
                                    label = "الصنف من المخزون",
                                    options = stockItems,
                                    selectedOption = stockItems.firstOrNull { it.id == linkedItemId },
                                    onOptionSelected = { linkedItemId = it.id },
                                    optionToString = { "${it.name} (${it.unit})" },
                                    placeholder = "اختر الصنف...",
                                    searchPlaceholder = "ابحث بالمخزون...",
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                OutlinedTextField(
                                    value = linkedQtyText,
                                    onValueChange = { linkedQtyText = it },
                                    label = { Text("الكمية المخصومة لكل وحدة مباعة") },
                                    isError = (linkedQtyText.toDoubleOrNull() ?: 0.0) <= 0.0,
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
                        Text("أضف مكوناً واحداً على الأقل أو اربط صنفاً من المخزون.", color = PosDanger, fontSize = 12.sp)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = canSave,
                onClick = {
                    saving = true
                    val price = priceText.toDoubleOrNull()?.let { Money.fromPounds(it) }
                    val recipeLines =
                        if (mode == VariantStockMode.OWN_RECIPE) {
                            lines.map { it.stockItemId to Qty.fromDouble(it.qtyText.toDoubleOrNull() ?: 0.0) }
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
                        linkedStockItemQty = Qty.fromDouble(linkedQtyText.toDoubleOrNull() ?: 0.0),
                        recipeLines = recipeLines,
                    ) { ok, message ->
                        saving = false
                        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                        if (ok) onSaved()
                    }
                },
            ) { Text("حفظ") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } },
    )
}
