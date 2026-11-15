package com.moamen.pos.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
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
import com.moamen.pos.data.model.Product
import com.moamen.pos.data.model.ProductVariantView
import com.moamen.pos.data.model.StockItem
import com.moamen.pos.data.model.VariantStockMode
import com.moamen.pos.ui.components.SearchableDropdown
import com.moamen.pos.ui.icons.Delete
import com.moamen.pos.ui.icons.Edit
import com.moamen.pos.ui.icons.Info
import com.moamen.pos.ui.theme.PosDanger
import com.moamen.pos.ui.theme.PosPrimary
import com.moamen.pos.ui.viewmodel.PosViewModel
import com.moamen.pos.util.Money
import com.moamen.pos.util.Qty
import com.moamen.pos.util.formatQty

private data class VariantRecipeLineUi(
    val stockItemId: Long,
    val qtyText: String,
)

private fun variantModeLabel(mode: String): String =
    when (mode) {
        VariantStockMode.PRODUCT_RECIPE -> "يستخدم وصفة المنتج"
        VariantStockMode.OWN_RECIPE -> "وصفة خاصة بالمتغير"
        else -> "مخزون مستقل (مقاس/لون)"
    }

/**
 * إدارة متغيرات منتج: كل متغير إما يستخدم وصفة المنتج أو له وصفة خاصة،
 * ويمكن أن يخصم صنفاً من المخزون بنفسه مثل الإضافات (كريب بانيه: جبنة موتزاريلا / رومي / شيدر / خضروات).
 */
@Composable
fun ProductVariantsDialog(
    viewModel: PosViewModel,
    product: Product,
    stockItems: List<StockItem>,
    currencySymbol: String,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var variants by remember { mutableStateOf<List<ProductVariantView>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var reloadTick by remember { mutableIntStateOf(0) }
    var showEditor by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<ProductVariantView?>(null) }
    var variantToDelete by remember { mutableStateOf<ProductVariantView?>(null) }

    LaunchedEffect(product.id, reloadTick) {
        viewModel.loadProductVariantsForManagement(product.id) { loaded ->
            variants = loaded
            loading = false
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("متغيرات: ${product.name}", fontWeight = FontWeight.Bold, fontSize = 17.sp) },
        text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = PosPrimary.copy(alpha = 0.08f)),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, PosPrimary.copy(alpha = 0.2f)),
                    ) {
                        Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.Top) {
                            Icon(Icons.Default.Info, contentDescription = null, tint = PosPrimary, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                "عند البيع يختار الكاشير أحد المتغيرات. يُخصم من المخزون: وصفة المنتج أو الوصفة الخاصة بالمتغير، " +
                                    "إضافة إلى الصنف المرتبط بالمتغير نفسه (مثل الإضافات).",
                                fontSize = 11.5.sp,
                                lineHeight = 16.sp,
                            )
                        }
                    }
                }
                if (!loading && variants.isEmpty()) {
                    item { Text("لا توجد متغيرات لهذا المنتج بعد.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
                items(variants, key = { it.variant.id }) { view ->
                    VariantManagementCard(
                        view = view,
                        product = product,
                        stockItems = stockItems,
                        currencySymbol = currencySymbol,
                        onEdit = {
                            editing = view
                            showEditor = true
                        },
                        onToggleActive = { active ->
                            viewModel.setProductVariantActive(view.variant.id, active) { ok ->
                                if (!ok) Toast.makeText(context, "تعذر تغيير حالة المتغير", Toast.LENGTH_SHORT).show()
                                reloadTick++
                            }
                        },
                        onDelete = { variantToDelete = view },
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                editing = null
                showEditor = true
            }) { Text("إضافة متغير") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إغلاق") } },
    )

    if (showEditor) {
        VariantEditorDialog(
            viewModel = viewModel,
            product = product,
            existing = editing,
            stockItems = stockItems,
            currencySymbol = currencySymbol,
            onDismiss = { showEditor = false },
            onSaved = {
                showEditor = false
                reloadTick++
            },
        )
    }

    variantToDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { variantToDelete = null },
            title = { Text("حذف المتغير") },
            text = { Text("هل تريد حذف المتغير «${target.variant.name}»؟ لو سبق بيعه فسيُرفض الحذف ويمكنك تعطيله.") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteRecipeVariant(target.variant.id) { ok, message ->
                            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                            if (ok) reloadTick++
                        }
                        variantToDelete = null
                    },
                    colors =
                        androidx.compose.material3.ButtonDefaults
                            .buttonColors(containerColor = PosDanger),
                ) { Text("حذف") }
            },
            dismissButton = { TextButton(onClick = { variantToDelete = null }) { Text("إلغاء") } },
        )
    }
}

@Composable
private fun VariantManagementCard(
    view: ProductVariantView,
    product: Product,
    stockItems: List<StockItem>,
    currencySymbol: String,
    onEdit: () -> Unit,
    onToggleActive: (Boolean) -> Unit,
    onDelete: () -> Unit,
) {
    val variant = view.variant
    val editable = variant.stockMode != VariantStockMode.OWN_ITEM
    val linkedItem = stockItems.firstOrNull { it.id == variant.linkedStockItemId }
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(variant.name, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Text(
                        "${Money.format(variant.price ?: product.price)} $currencySymbol" +
                            if (variant.price == null) " (سعر المنتج)" else "",
                        fontSize = 12.sp,
                        color = PosPrimary,
                    )
                }
                Switch(checked = variant.isActive, onCheckedChange = onToggleActive)
            }
            Text(variantModeLabel(variant.stockMode), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (linkedItem != null) {
                Text(
                    "يخصم: ${linkedItem.name} × ${Qty.format(variant.linkedStockItemQty, linkedItem.unit)}",
                    fontSize = 12.sp,
                )
            }
            Text(
                if (view.tracksStock) "المتاح: ${view.stockQuantity.formatQty(view.stockUnit)}" else "بدون تتبع مخزون",
                fontSize = 12.sp,
                color = if (view.isAvailable) MaterialTheme.colorScheme.onSurfaceVariant else PosDanger,
            )
            if (editable) {
                Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                    TextButton(onClick = onEdit) {
                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("تعديل")
                    }
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Default.Delete, contentDescription = "حذف المتغير", tint = PosDanger)
                    }
                }
            }
        }
    }
}

@Composable
private fun VariantEditorDialog(
    viewModel: PosViewModel,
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
    var pickQty by remember { mutableStateOf("") }

    var linkToStock by remember { mutableStateOf(old?.linkedStockItemId != null) }
    var linkedItemId by remember { mutableStateOf(old?.linkedStockItemId) }
    var linkedQtyText by remember {
        mutableStateOf(old?.let { Qty.toDouble(it.linkedStockItemQty).toString() } ?: "1.0")
    }
    var saving by remember { mutableStateOf(false) }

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
