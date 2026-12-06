package com.moamen.pos.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.moamen.pos.data.ProductStockViolation
import com.moamen.pos.data.model.StockBarcodeMatch
import com.moamen.pos.data.model.StockItem
import com.moamen.pos.data.model.StockMovement
import com.moamen.pos.data.model.UnitConversion
import com.moamen.pos.data.model.WasteRow
import com.moamen.pos.data.repository.PosRepository
import com.moamen.pos.util.Money
import com.moamen.pos.util.Qty
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

private const val WHILE_SUBSCRIBED_TIMEOUT_MILLIS = 5_000L

private const val DEFAULT_ITEM_TYPE = "RAW"
private const val DEFAULT_TRACKING_MODE = "SIMPLE"

/**
 * المخزون: قوائم الأصناف (قراءة) وعمليات الكتابة عليها (خطة 3.2): إضافة وتعديل وحذف وإعادة تخزين الأصناف،
 * تحويلات الوحدات، الهالك، الجرد، وفحص سلامة ربط المنتجات بالمخزون. كانت عمليات الكتابة في [PosViewModel]؛
 * نُقلت حرفياً مع [StockOperations]. المستخدم الحالي يأتي من [SessionState] المشترك مع بقية الـViewModels.
 */
class InventoryViewModel(
    posRepository: PosRepository,
    sessionState: SessionState = SessionState(),
    settingsState: SettingsState? = null,
) : ViewModel() {
    private val permissions = sessionState.gate { settingsState?.appSettings?.value?.enableActionPermissions == true }

    val stockItems: StateFlow<List<StockItem>> =
        posRepository.allStockItems.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(WHILE_SUBSCRIBED_TIMEOUT_MILLIS),
            emptyList(),
        )

    val lowStockItems: StateFlow<List<StockItem>> =
        posRepository.lowStockItems.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(WHILE_SUBSCRIBED_TIMEOUT_MILLIS),
            emptyList(),
        )

    // --- Add / Update Stock Items ---
    // المنطق كله في StockOperations؛ هنا واجهة عامة ثابتة تفوّض إليه.
    private val stock =
        StockOperations(
            scope = viewModelScope,
            repository = posRepository,
            permissions = permissions,
            currentUserId = { sessionState.currentUser.value?.id },
        )

    fun addStockItem(
        name: String,
        unit: String,
        costPerUnit: Long,
        stockQuantity: Long,
        minStockAlert: Long,
        itemType: String = DEFAULT_ITEM_TYPE,
        trackingMode: String = DEFAULT_TRACKING_MODE,
        category: String = "",
        barcode: String? = null,
        onComplete: (StockBarcodeResult) -> Unit = {},
    ) = stock.addStockItem(name, unit, costPerUnit, stockQuantity, minStockAlert, itemType, trackingMode, category, barcode, onComplete)

    fun addStockItem(
        name: String,
        unit: String,
        costPerUnit: Double,
        stockQuantity: Double,
        minStockAlert: Double,
        itemType: String = "RAW",
        trackingMode: String = "SIMPLE",
        category: String = "",
        barcode: String? = null,
        onComplete: (StockBarcodeResult) -> Unit = {},
    ) {
        if (!permissions.has(Permission.INVENTORY)) {
            onComplete(StockBarcodeResult.NO_PERMISSION)
            return
        }
        addStockItem(
            name = name,
            unit = unit,
            costPerUnit = Money.costFromPounds(costPerUnit),
            stockQuantity = Qty.fromDouble(stockQuantity),
            minStockAlert = Qty.fromDouble(minStockAlert),
            itemType = itemType,
            trackingMode = trackingMode,
            category = category,
            barcode = barcode,
            onComplete = onComplete,
        )
    }

    fun updateStockItem(item: StockItem) = stock.updateStockItem(item)

    fun restockStockItem(
        id: Long,
        addedStock: Long,
        totalCost: Long = 0L,
        onComplete: (Boolean) -> Unit = {},
    ) = stock.restockStockItem(id, addedStock, totalCost, onComplete)

    fun restockStockItem(
        id: Long,
        addedStock: Double,
        cost: Double = 0.0,
        onComplete: (Boolean) -> Unit = {},
    ) = restockStockItem(
        id = id,
        addedStock = Qty.fromDouble(addedStock),
        totalCost = Money.fromPounds(cost * addedStock),
        onComplete = onComplete,
    )

    fun deleteStockItem(
        id: Long,
        onComplete: (Boolean) -> Unit = {},
    ) = stock.deleteStockItem(id, onComplete)

    // --- Unit conversions (WP-E) ---

    fun getUnitConversions(stockItemId: Long): Flow<List<UnitConversion>> = stock.getUnitConversions(stockItemId)

    fun saveUnitConversion(
        conversion: UnitConversion,
        onComplete: (Boolean, String) -> Unit = { _, _ -> },
    ) = stock.saveUnitConversion(conversion, onComplete)

    fun deleteUnitConversion(
        id: Long,
        onComplete: (Boolean) -> Unit = {},
    ) = stock.deleteUnitConversion(id, onComplete)

    fun addIngredient(
        name: String,
        unit: String,
        costPerUnit: Double,
        stockQuantity: Double,
        minStockAlert: Double,
        itemType: String = "RAW",
        trackingMode: String = "SIMPLE",
        category: String = "",
        barcode: String? = null,
        onComplete: (StockBarcodeResult) -> Unit = {},
    ) {
        if (!permissions.has(Permission.INVENTORY)) {
            onComplete(StockBarcodeResult.NO_PERMISSION)
            return
        }
        addStockItem(name, unit, costPerUnit, stockQuantity, minStockAlert, itemType, trackingMode, category, barcode, onComplete)
    }

    fun setStockItemBarcode(
        id: Long,
        rawBarcode: String?,
        onComplete: (StockBarcodeResult) -> Unit,
    ) = stock.setStockItemBarcode(id, rawBarcode, onComplete)

    fun generateStockBarcode(onGenerated: (String) -> Unit) = stock.generateBarcode(onGenerated)

    fun resolveStockBarcode(
        barcode: String,
        onResult: (StockBarcodeMatch?) -> Unit,
    ) = stock.resolveBarcode(barcode, onResult)

    fun updateIngredient(item: StockItem) = updateStockItem(item)

    fun restockIngredient(
        id: Long,
        addedStock: Double,
        cost: Double = 0.0,
        onComplete: (Boolean) -> Unit = {},
    ) = restockStockItem(id, addedStock, cost, onComplete)

    fun deleteIngredient(
        id: Long,
        onComplete: (Boolean) -> Unit = {},
    ) = deleteStockItem(id, onComplete)

    fun forceDeleteIngredient(
        id: Long,
        onComplete: (Boolean) -> Unit = {},
    ) = stock.forceDeleteIngredient(id, onComplete)

    fun auditProductStockIntegrity(onResult: (List<ProductStockViolation>) -> Unit) = stock.auditProductStockIntegrity(onResult)

    fun updateProductStock(
        productId: Long,
        newStock: Long,
    ) = stock.updateProductStock(productId, newStock)

    fun updateProductStock(
        productId: Long,
        newStock: Double,
    ) = updateProductStock(productId, Qty.fromDouble(newStock))

    fun adjustProductStock(
        productId: Long,
        delta: Long,
    ) = stock.adjustProductStock(productId, delta)

    fun adjustProductStock(
        productId: Long,
        delta: Double,
    ) = adjustProductStock(productId, Qty.fromDouble(delta))

    fun recordWaste(
        itemId: Long,
        qty: Long,
        reason: String,
        onComplete: (Boolean) -> Unit = {},
    ) = stock.recordWaste(itemId, qty, reason, onComplete)

    fun loadWasteRows(
        fromMs: Long,
        toMs: Long,
        onResult: (List<WasteRow>) -> Unit,
    ) = stock.loadWasteRows(fromMs, toMs, onResult)

    fun reconcileStock(
        itemId: Long,
        actualQty: Long,
        reason: String = "",
        onComplete: (Boolean) -> Unit = {},
    ) = stock.reconcileStock(itemId, actualQty, reason, onComplete)

    fun loadMovementsForItem(
        itemId: Long,
        onResult: (List<StockMovement>) -> Unit,
    ) = stock.loadMovementsForItem(itemId, onResult)
}
