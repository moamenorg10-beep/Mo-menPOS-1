package com.moamen.pos.ui.screens.purchases

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.moamen.pos.data.model.PurchaseInvoice
import com.moamen.pos.data.model.PurchasePaymentType
import com.moamen.pos.data.model.StockItem
import com.moamen.pos.data.model.Supplier
import com.moamen.pos.data.model.UnitConversion

data class DraftPurchaseItem(
    val stockItem: StockItem,
    val quantity: Double,
    val unitCost: Double,
    val batchNumber: String = "",
    val expiryDate: String = "",
) {
    val totalCost: Double get() = quantity * unitCost
}

class PurchasesScreenState {
    var selectedTabIndex by mutableIntStateOf(0)
    var showBarcodeScannerForPurchase by mutableStateOf(false)
    var selectedSupplier by mutableStateOf<Supplier?>(null)
    val draftItems = mutableStateListOf<DraftPurchaseItem>()
    var selectedPaymentType by mutableStateOf(PurchasePaymentType.CASH) // CASH, CREDIT, BANK
    var paidAmountInput by mutableStateOf("")
    var notesInput by mutableStateOf("")
    var purchaseSaveInProgress by mutableStateOf(false)
    var selectedStockItemForAdd by mutableStateOf<StockItem?>(null)
    var itemQuantityInput by mutableStateOf("")
    var itemCostInput by mutableStateOf("")
    var selectedPurchaseUnit by mutableStateOf<UnitConversion?>(null)
    var showQuickAddSupplierDialog by mutableStateOf(false)
    var showQuickAddIngredientDialog by mutableStateOf(false)
    var selectedInvoiceForDetails by mutableStateOf<PurchaseInvoice?>(null)
    var invoicePendingDelete by mutableStateOf<PurchaseInvoice?>(null)
    var receiptToView by mutableStateOf<String?>(null)
    var supplierDropdownExpanded by mutableStateOf(false)
    var ingredientDropdownExpanded by mutableStateOf(false)
}
