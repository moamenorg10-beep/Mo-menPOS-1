package com.moamen.pos.ui.screens.purchases

import android.widget.Toast
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.moamen.pos.R
import com.moamen.pos.data.model.ProductView
import com.moamen.pos.data.model.StockItem
import com.moamen.pos.ui.screens.ReceiptDialog
import com.moamen.pos.ui.screens.barcode.BarcodeScannerModal
import com.moamen.pos.ui.viewmodel.InventoryViewModel
import com.moamen.pos.ui.viewmodel.PartiesViewModel
import com.moamen.pos.ui.viewmodel.SuppliersViewModel
import com.moamen.pos.util.Money
import com.moamen.pos.util.invoiceNumberLtr
import org.koin.androidx.compose.koinViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PurchasesDialogs(
    uiState: PurchasesScreenState,
    inventoryViewModel: InventoryViewModel,
    suppliersViewModel: SuppliersViewModel,
    stockItems: List<StockItem>,
    productViews: List<ProductView>,
    context: android.content.Context,
    purchaseUnitConversionsEnabled: Boolean = false,
) {
    val partiesViewModel: PartiesViewModel = koinViewModel()
    // Modal: Invoice Details / Thermal Receipt Preview
    uiState.receiptToView?.let { receipt ->
        ReceiptDialog(
            receiptText = receipt,
            onDismiss = { uiState.receiptToView = null },
        )
    }

    uiState.invoicePendingDelete?.let { invoice ->
        AlertDialog(
            onDismissRequest = { uiState.invoicePendingDelete = null },
            title = { Text(stringResource(R.string.purchases_dialogs_1, invoiceNumberLtr(invoice.invoiceNumber).toString())) },
            text = { Text(stringResource(R.string.purchases_dialogs_2)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        suppliersViewModel.deletePurchaseInvoice(invoice.id) { _, msg ->
                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                        }
                        uiState.invoicePendingDelete = null
                    },
                ) { Text(stringResource(R.string.common_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { uiState.invoicePendingDelete = null }) { Text(stringResource(R.string.common_cancel)) }
            },
        )
    }

    // Modal: Quick Add Supplier
    if (uiState.showQuickAddSupplierDialog) {
        QuickAddSupplierDialog(
            onSave = { name, category, phone ->
                partiesViewModel.addSupplier(name, category, phone)
                uiState.showQuickAddSupplierDialog = false
                Toast.makeText(context, "تمت إضافة المورد $name بنجاح!", Toast.LENGTH_SHORT).show()
            },
            onDismiss = { uiState.showQuickAddSupplierDialog = false },
        )
    }

    // Modal: Quick Add Raw StockItem
    if (uiState.showQuickAddIngredientDialog) {
        QuickAddStockItemDialog(
            existingCategories =
                stockItems
                    .map { it.category }
                    .filter { it.isNotBlank() }
                    .distinct()
                    .sorted(),
            onSave = { name, unit, cost, initialStock, alert, category ->
                inventoryViewModel.addStockItem(name, unit, cost, initialStock, alert, category = category)
                uiState.showQuickAddIngredientDialog = false
                Toast.makeText(context, "تمت إضافة مادة $name إلى دليل المواد الخام!", Toast.LENGTH_SHORT).show()
            },
            onDismiss = { uiState.showQuickAddIngredientDialog = false },
        )
    }

    // --- Barcode Scanner for Purchases ---
    if (uiState.showBarcodeScannerForPurchase) {
        BarcodeScannerModal(
            onDismiss = { uiState.showBarcodeScannerForPurchase = false },
            onBarcodeScanned = { barcode, onResult ->
                // 1) باركود مادة المخزن نفسها أو باركود إحدى وحدات تحويلها (كرتونة...)
                inventoryViewModel.resolveStockBarcode(barcode) { match ->
                    if (match != null) {
                        val scannedUnit = match.unit?.takeIf { purchaseUnitConversionsEnabled }
                        uiState.selectedStockItemForAdd = match.item
                        uiState.selectedPurchaseUnit = scannedUnit
                        uiState.itemCostInput =
                            when {
                                scannedUnit != null && scannedUnit.defaultPurchaseCost > 0L -> {
                                    Money.toPounds(scannedUnit.defaultPurchaseCost).toString()
                                }

                                match.item.costPerUnitMilli > 0 -> {
                                    Money.formatCost(match.item.costPerUnitMilli)
                                }

                                else -> {
                                    ""
                                }
                            }
                        if (uiState.itemQuantityInput.isBlank()) uiState.itemQuantityInput = "1"
                        val unitSuffix = scannedUnit?.let { " (${it.unitName})" }.orEmpty()
                        onResult(true, context.getString(R.string.purchases_scan_item_selected, match.item.name, unitSuffix))
                        uiState.showBarcodeScannerForPurchase = false
                        return@resolveStockBarcode
                    }
                    // 2) باركود منتج (السلوك السابق)
                    val matchingPV = productViews.find { it.product.barcode == barcode }
                    val matchingStockItem =
                        if (matchingPV != null) {
                            stockItems.find { it.name.equals(matchingPV.product.name, ignoreCase = true) }
                        } else {
                            stockItems.find { it.name.contains(barcode, ignoreCase = true) }
                        }

                    if (matchingStockItem != null) {
                        uiState.selectedStockItemForAdd = matchingStockItem
                        uiState.itemCostInput =
                            if (matchingStockItem.costPerUnitMilli > 0) Money.formatCost(matchingStockItem.costPerUnitMilli) else ""
                        if (uiState.itemQuantityInput.isBlank()) uiState.itemQuantityInput = "1"
                        onResult(true, "تم اختيار المادة: ${matchingStockItem.name}")
                        uiState.showBarcodeScannerForPurchase = false
                    } else if (matchingPV != null) {
                        val existingItem = stockItems.find { it.name == matchingPV.product.name }
                        if (existingItem != null) {
                            uiState.selectedStockItemForAdd = existingItem
                            uiState.itemCostInput = if (matchingPV.costPrice > 0L) Money.format(matchingPV.costPrice) else ""
                            if (uiState.itemQuantityInput.isBlank()) uiState.itemQuantityInput = "1"
                            onResult(true, "تم اختيار الصنف: ${matchingPV.product.name}")
                        } else {
                            inventoryViewModel.addStockItem(
                                name = matchingPV.product.name,
                                unit = matchingPV.product.unit,
                                costPerUnit = matchingPV.costPrice,
                                stockQuantity = 0L,
                                minStockAlert = matchingPV.minStockAlert,
                            )
                            onResult(true, "تم تسجيل الصنف ${matchingPV.product.name} كبند توريد جديد!")
                        }
                        uiState.showBarcodeScannerForPurchase = false
                    } else {
                        onResult(false, "باركود $barcode غير مسجل، يمكنك إضافة مادة جديدة")
                    }
                }
            },
        )
    }
}
