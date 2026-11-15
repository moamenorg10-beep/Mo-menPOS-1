package com.moamen.pos.ui.screens.purchases

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moamen.pos.data.model.PurchaseInvoice
import com.moamen.pos.data.model.StockItem
import com.moamen.pos.data.model.Supplier
import com.moamen.pos.data.model.UnitConversion
import com.moamen.pos.ui.viewmodel.PosViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewPurchaseTab(
    uiState: PurchasesScreenState,
    suppliers: List<Supplier>,
    stockItems: List<StockItem>,
    addItemConversions: List<UnitConversion>,
    purchaseUnitConversionsEnabled: Boolean,
    context: android.content.Context,
    viewModel: PosViewModel,
    editingPurchaseInvoice: PurchaseInvoice?,
    invoiceSubtotal: Double,
) {
    LazyColumn(
        modifier =
            Modifier
                .fillMaxSize()
                .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        val appSettings = viewModel.appSettings.value
        // 1. Supplier Selection Card
        item {
            PurchaseSupplierCard(uiState = uiState, suppliers = suppliers, appSettings = appSettings)
        }

        // 2. Add Raw Material Item Form
        item {
            PurchaseAddItemCard(uiState = uiState, stockItems = stockItems, addItemConversions = addItemConversions, purchaseUnitConversionsEnabled = purchaseUnitConversionsEnabled, context = context, appSettings = appSettings)
        }

        // 3. Draft Items Table
        if (uiState.draftItems.isNotEmpty()) {
            item {
                PurchaseDraftItemsCard(uiState = uiState, appSettings = appSettings)
            }
        }

        // 4. Payment Terms & Settlement Card
        item {
            PurchaseSummaryCard(uiState = uiState, viewModel = viewModel, editingPurchaseInvoice = editingPurchaseInvoice, invoiceSubtotal = invoiceSubtotal, context = context)
        }
    }
}
