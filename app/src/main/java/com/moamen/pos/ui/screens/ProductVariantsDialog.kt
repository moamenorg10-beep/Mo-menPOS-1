package com.moamen.pos.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.Icons
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moamen.pos.R
import com.moamen.pos.data.model.Product
import com.moamen.pos.data.model.ProductVariantView
import com.moamen.pos.data.model.StockItem
import com.moamen.pos.data.model.VariantStockMode
import com.moamen.pos.ui.components.FullScreenAlert
import com.moamen.pos.ui.icons.Delete
import com.moamen.pos.ui.icons.Edit
import com.moamen.pos.ui.icons.Info
import com.moamen.pos.ui.theme.PosDanger
import com.moamen.pos.ui.theme.PosPrimary
import com.moamen.pos.ui.viewmodel.ProductsViewModel
import com.moamen.pos.util.Money
import com.moamen.pos.util.Qty
import com.moamen.pos.util.formatQty

internal data class VariantRecipeLineUi(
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
    viewModel: ProductsViewModel,
    product: Product,
    stockItems: List<StockItem>,
    currencySymbol: String,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var variants by remember { mutableStateOf<List<ProductVariantView>>(emptyList()) }
    var loading by rememberSaveable { mutableStateOf(true) }
    var reloadTick by remember { mutableIntStateOf(0) }
    var showEditor by rememberSaveable { mutableStateOf(false) }
    var editing by remember { mutableStateOf<ProductVariantView?>(null) }
    var variantToDelete by remember { mutableStateOf<ProductVariantView?>(null) }

    LaunchedEffect(product.id, reloadTick) {
        viewModel.loadProductVariantsForManagement(product.id) { loaded ->
            variants = loaded
            loading = false
        }
    }

    FullScreenAlert(
        onDismissRequest = onDismiss,
        title = {
            Text(
                stringResource(R.string.product_variants_dialog_9, product.name.toString()),
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp,
            )
        },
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
                                stringResource(R.string.product_variants_dialog_3) +
                                    stringResource(R.string.product_variants_dialog_4),
                                fontSize = 11.5.sp,
                                lineHeight = 16.sp,
                            )
                        }
                    }
                }
                if (!loading && variants.isEmpty()) {
                    item { Text(stringResource(R.string.product_variants_dialog_8), color = MaterialTheme.colorScheme.onSurfaceVariant) }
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
            }) { Text(stringResource(R.string.product_variants_dialog_1)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_close)) } },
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
            title = { Text(stringResource(R.string.product_variants_dialog_7)) },
            text = { Text(stringResource(R.string.product_variants_dialog_10, target.variant.name.toString())) },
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
                ) { Text(stringResource(R.string.common_delete)) }
            },
            dismissButton = { TextButton(onClick = { variantToDelete = null }) { Text(stringResource(R.string.common_cancel)) } },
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
                            if (variant.price == null) stringResource(R.string.product_variants_dialog_2) else "",
                        fontSize = 12.sp,
                        color = PosPrimary,
                    )
                    variant.wholesalePrice?.takeIf { it > 0L }?.let { wholesale ->
                        Text(
                            stringResource(
                                R.string.product_variants_dialog_wholesale,
                                Money.format(wholesale),
                                currencySymbol,
                            ),
                            fontSize = 11.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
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
                        Text(stringResource(R.string.common_edit))
                    }
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Default.Delete, contentDescription = "حذف المتغير", tint = PosDanger)
                    }
                }
            }
        }
    }
}
