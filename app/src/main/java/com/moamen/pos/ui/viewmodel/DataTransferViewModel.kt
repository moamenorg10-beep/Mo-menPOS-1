package com.moamen.pos.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.moamen.pos.data.model.Customer
import com.moamen.pos.data.repository.ExportRepository
import com.moamen.pos.data.repository.PosRepository

/** استيراد وتصدير CSV وExcel (عملاء ومنتجات ومخزون وموردون وطلبات ومصروفات). المنطق في [DataTransferOperations]. */
class DataTransferViewModel(
    application: Application,
    private val repository: PosRepository,
    private val exports: ExportRepository,
    sessionState: SessionState,
    settingsState: SettingsState? = null,
) : AndroidViewModel(application) {
    private val permissions = sessionState.gate { settingsState?.appSettings?.value?.enableActionPermissions == true }

    fun exportProductsCsv(onReady: (String) -> Unit) = dataTransfer.exportProductsCsv(onReady)

    fun importProductsCsv(
        csvContent: String,
        onResult: (Boolean, String) -> Unit,
    ) = dataTransfer.importProductsCsv(csvContent, onResult)

    private val dataTransfer =
        DataTransferOperations(
            scope = viewModelScope,
            repository = repository,
            exports = exports,
            permissions = permissions,
            allCustomers = { emptyList() },
            allProducts = { emptyList() },
            allIngredients = { emptyList() },
            allSuppliers = { emptyList() },
            allExpenses = { emptyList() },
        )

    // --- Customer Excel Export / Import ---
    fun exportCustomersExcel(onReady: (String) -> Unit) = dataTransfer.exportCustomersExcel(onReady)

    fun importCustomersExcel(
        csvText: String,
        onResult: (Boolean, String) -> Unit,
    ) = dataTransfer.importCustomersExcel(csvText, onResult)

    // --- Products Excel Export / Import ---
    fun exportProductsExcel(onReady: (String) -> Unit) = dataTransfer.exportProductsExcel(onReady)

    fun importProductsExcel(
        csvText: String,
        onResult: (Boolean, String) -> Unit,
    ) = dataTransfer.importProductsExcel(csvText, onResult)

    // --- Inventory Excel Export / Import ---
    fun exportInventoryExcel(onReady: (String) -> Unit) = dataTransfer.exportInventoryExcel(onReady)

    fun importInventoryExcel(
        csvText: String,
        onResult: (Boolean, String) -> Unit,
    ) = dataTransfer.importInventoryExcel(csvText, onResult)

    // --- Suppliers Excel Export / Import ---
    fun exportSuppliersExcel(onReady: (String) -> Unit) = dataTransfer.exportSuppliersExcel(onReady)

    fun importSuppliersExcel(
        csvText: String,
        onResult: (Boolean, String) -> Unit,
    ) = dataTransfer.importSuppliersExcel(csvText, onResult)

    // --- Orders History Excel Export ---
    fun exportOrdersExcel(onReady: (String) -> Unit) = dataTransfer.exportOrdersExcel(onReady)

    // --- Expenses Excel Export ---
    fun exportExpensesExcel(onReady: (String) -> Unit) = dataTransfer.exportExpensesExcel(onReady)
}
