package com.moamen.pos.ui.screens.inventory

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moamen.pos.R
import com.moamen.pos.data.model.Ingredient
import com.moamen.pos.ui.components.LazyKeys
import com.moamen.pos.ui.viewmodel.InventoryViewModel
import com.moamen.pos.util.AppSettings
import com.moamen.pos.util.Qty

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InventoryIngredientList(
    filteredIngredients: List<Ingredient>,
    appSettings: AppSettings,
    viewModel: InventoryViewModel,
    uiState: InventoryScreenState,
) {
    // قائمة المواد الخام
    if (filteredIngredients.isEmpty()) {
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(16.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text =
                    if (uiState.searchQuery.isNotBlank() || uiState.selectedFilter != "ALL") {
                        stringResource(
                            R.string.inventory_ingredient_list_1,
                        )
                    } else {
                        stringResource(R.string.inventory_ingredient_list_2)
                    },
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 14.sp,
            )
        }
    } else {
        LazyColumn(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(filteredIngredients, key = { LazyKeys.stockItem(it.id) }) { ing ->
                val isLowStock = ing.stockQuantity <= ing.minStockAlert
                ArabicIngredientCard(
                    ingredient = ing,
                    isLowStock = isLowStock,
                    currencySymbol = appSettings.currencySymbol,
                    onRestock = {
                        uiState.restockIngredient = ing
                        uiState.restockAmountText = ""
                        uiState.restockCostText = ""
                    },
                    onWaste = {
                        uiState.wasteIngredient = ing
                        uiState.wasteAmountText = ""
                        uiState.wasteReasonText = ""
                    },
                    onReconcile = {
                        uiState.reconcileIngredient = ing
                        uiState.reconcileActualQtyText = Qty.format(ing.stockQuantity)
                        uiState.reconcileReasonText = ""
                    },
                    onViewHistory = {
                        uiState.historyIngredient = ing
                        viewModel.loadMovementsForItem(ing.id) { moves ->
                            uiState.itemMovements = moves
                        }
                    },
                    onEditThreshold = {
                        uiState.thresholdEditIngredient = ing
                        uiState.customThresholdText = Qty.format(ing.minStockAlert)
                    },
                    onDelete = {
                        uiState.ingredientToDelete = ing
                        uiState.showForceDeleteOption = false
                    },
                    onManageUnits = if (appSettings.enableUnitConversion) ({ uiState.unitsDialogIngredient = ing }) else null,
                    onEditCategory = {
                        uiState.categoryEditIngredient = ing
                        uiState.categoryEditText = ing.category
                    },
                    onEditBarcode = {
                        uiState.barcodeEditIngredient = ing
                        uiState.barcodeEditText = ing.barcode.orEmpty()
                    },
                )
            }
            item {
                Spacer(modifier = Modifier.height(72.dp))
            }
        }
    }
}
