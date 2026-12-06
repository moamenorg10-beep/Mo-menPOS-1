package com.moamen.pos.ui.viewmodel

import com.moamen.pos.data.Barcodes
import com.moamen.pos.data.ProductStockLinkValidator
import com.moamen.pos.data.ProductStockViolation
import com.moamen.pos.data.model.StockBarcodeMatch
import com.moamen.pos.data.model.StockItem
import com.moamen.pos.data.model.StockMovement
import com.moamen.pos.data.model.UnitConversion
import com.moamen.pos.data.model.WasteRow
import com.moamen.pos.data.repository.PosRepository
import com.moamen.pos.domain.permission.ActionPermission
import com.moamen.pos.util.AppDispatchers
import com.moamen.pos.util.AppLog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * منطق المخزون: أصناف المخزون (إضافة وتعديل وتوريد وحذف)، تحويلات الوحدات، الهدر، الجرد،
 * سجل الحركات، وتصحيح مخزون المنتجات.
 *
 * لا يعرف شيئاً عن الـViewModel: كل ما يحتاجه يصله عبر الـconstructor، ولا يحمل قيماً افتراضية
 * للمعاملات (القيم الافتراضية تبقى في الواجهة العامة لـ[PosViewModel]).
 *
 * @param currentUserId تُستدعى وقت الهدر والجرد لمعرفة المستخدم الحالي (لا تُحفظ نتيجتها).
 */
private const val MSG_BARCODE_TAKEN = "الباركود مستخدم بالفعل في منتج أو متغير أو وحدة أو مادة أخرى"

internal class StockOperations(
    private val scope: CoroutineScope,
    private val repository: PosRepository,
    private val permissions: PermissionGate,
    private val currentUserId: () -> Long?,
) {
    fun addStockItem(
        name: String,
        unit: String,
        costPerUnit: Long,
        stockQuantity: Long,
        minStockAlert: Long,
        itemType: String,
        trackingMode: String,
        category: String = "",
        barcode: String? = null,
        onComplete: (StockBarcodeResult) -> Unit = {},
    ) {
        if (!permissions.has(Permission.INVENTORY)) {
            onComplete(StockBarcodeResult.NO_PERMISSION)
            return
        }
        scope.launch {
            // "" يصير NULL (القيد الفريد)، والتفرد يُفحص عبر المنتجات والمتغيرات والوحدات والمواد
            val cleanBarcode = Barcodes.normalize(barcode)
            if (repository.isBarcodeTaken(cleanBarcode)) {
                onComplete(StockBarcodeResult.TAKEN)
                return@launch
            }
            try {
                repository.createStockItemWithOpening(
                    StockItem(
                        name = name,
                        unit = unit,
                        costPerUnitMilli = costPerUnit,
                        stockQuantity = 0L,
                        minStockAlert = minStockAlert,
                        itemType = itemType,
                        trackingMode = trackingMode,
                        category = category,
                        barcode = cleanBarcode,
                    ),
                    stockQuantity,
                )
            } catch (e: android.database.sqlite.SQLiteConstraintException) {
                onComplete(StockBarcodeResult.TAKEN)
                return@launch
            }
            onComplete(StockBarcodeResult.SAVED)
        }
    }

    /** تعيين أو مسح باركود مادة قائمة (فارغ = إزالة الباركود). التفرد عبر المنتجات والمتغيرات والوحدات والمواد. */
    fun setStockItemBarcode(
        id: Long,
        rawBarcode: String?,
        onComplete: (StockBarcodeResult) -> Unit,
    ) {
        if (!permissions.has(Permission.INVENTORY)) {
            onComplete(StockBarcodeResult.NO_PERMISSION)
            return
        }
        scope.launch {
            val item = repository.getStockItemById(id)
            if (item == null) {
                onComplete(StockBarcodeResult.NOT_FOUND)
                return@launch
            }
            val cleanBarcode = Barcodes.normalize(rawBarcode)
            // المنتجات البسيطة المرتبطة بالمادة نفس الصنف فيجوز أن تحمل باركودها
            if (repository.isBarcodeTaken(cleanBarcode, exceptStockItemId = id, exceptProductsOfStockItemId = id)) {
                onComplete(StockBarcodeResult.TAKEN)
                return@launch
            }
            try {
                repository.updateStockItem(item.copy(barcode = cleanBarcode))
            } catch (e: android.database.sqlite.SQLiteConstraintException) {
                onComplete(StockBarcodeResult.TAKEN)
                return@launch
            }
            onComplete(if (cleanBarcode == null) StockBarcodeResult.REMOVED else StockBarcodeResult.SAVED)
        }
    }

    /**
     * يحلّ باركوداً ممسوحاً إلى مادة مخزن: باركود المادة نفسها، وإلا باركود إحدى وحدات تحويلها،
     * وإلا باركود منتج بسيط مرتبط بالمادة.
     * يرجّع null إن لم يكن الباركود لمادة (فيجرّب المستدعي مطابقة المنتجات).
     */
    fun resolveBarcode(
        rawBarcode: String,
        onResult: (StockBarcodeMatch?) -> Unit,
    ) {
        scope.launch {
            val code = Barcodes.normalize(rawBarcode)
            if (code == null) {
                onResult(null)
                return@launch
            }
            val direct = repository.getStockItemByBarcode(code)
            if (direct != null) {
                onResult(StockBarcodeMatch(direct))
                return@launch
            }
            val conversion = repository.getUnitConversionByBarcode(code)
            val item = conversion?.let { repository.getStockItemById(it.stockItemId) }
            if (conversion != null && item != null && item.deletedAt == null) {
                onResult(StockBarcodeMatch(item, conversion))
                return@launch
            }
            // منتج بسيط ومادته نفس الصنف: باركود المنتج يصل لمادته حتى لو لم يُنسخ إليها (بيانات أُنشئت قبل مشاركة الباركود)
            val linked = repository.getProductByBarcode(code)?.stockItemId?.let { repository.getStockItemById(it) }
            onResult(linked?.takeIf { it.deletedAt == null }?.let { StockBarcodeMatch(it) })
        }
    }

    /** باركود داخلي جديد غير مستعمل في أي جدول. */
    fun generateBarcode(onGenerated: (String) -> Unit) {
        scope.launch { onGenerated(repository.generateUniqueBarcode()) }
    }

    fun updateStockItem(item: StockItem) {
        if (!permissions.has(Permission.INVENTORY)) return
        scope.launch {
            repository.updateStockItem(item)
        }
    }

    fun restockStockItem(
        id: Long,
        addedStock: Long,
        totalCost: Long,
        onComplete: (Boolean) -> Unit,
    ) {
        if (!permissions.has(Permission.INVENTORY) || !permissions.authorize(ActionPermission.STOCK_ADJUST)) {
            onComplete(false)
            return
        }
        scope.launch {
            val res = repository.receiveStockItem(id, addedStock, totalCost, true)
            onComplete(res)
        }
    }

    fun deleteStockItem(
        id: Long,
        onComplete: (Boolean) -> Unit,
    ) {
        if (!permissions.has(Permission.INVENTORY)) {
            onComplete(false)
            return
        }
        scope.launch {
            onComplete(repository.deleteStockItem(id))
        }
    }

    fun getUnitConversions(stockItemId: Long): kotlinx.coroutines.flow.Flow<List<UnitConversion>> = repository.getUnitConversionsForStockItem(stockItemId)

    fun saveUnitConversion(
        conversion: UnitConversion,
        onComplete: (Boolean, String) -> Unit,
    ) {
        if (!permissions.has(Permission.INVENTORY)) {
            onComplete(false, "ليس لديك صلاحية إدارة المخزون")
            return
        }
        val cleanName = conversion.unitName.trim()
        if (cleanName.isEmpty()) {
            onComplete(false, "اسم الوحدة مطلوب")
            return
        }
        if (conversion.conversionFactor <= 0L) {
            onComplete(false, "معامل التحويل يجب أن يكون أكبر من صفر")
            return
        }
        scope.launch {
            // "" يصير NULL (القيد الفريد)، والتفرد يُفحص عبر المنتجات والمتغيرات والوحدات (المعطَّلة أيضاً)
            val cleanBarcode = Barcodes.normalize(conversion.barcode)
            if (repository.isBarcodeTaken(cleanBarcode, exceptUnitConversionId = conversion.id)) {
                onComplete(false, MSG_BARCODE_TAKEN)
                return@launch
            }
            val toSave = conversion.copy(unitName = cleanName, barcode = cleanBarcode)
            try {
                if (toSave.id == 0L) {
                    repository.insertUnitConversion(toSave)
                } else {
                    repository.updateUnitConversion(toSave)
                }
            } catch (e: android.database.sqlite.SQLiteConstraintException) {
                onComplete(false, MSG_BARCODE_TAKEN)
                return@launch
            }
            onComplete(true, "تم حفظ الوحدة")
        }
    }

    fun deleteUnitConversion(
        id: Long,
        onComplete: (Boolean) -> Unit,
    ) {
        if (!permissions.has(Permission.INVENTORY)) {
            onComplete(false)
            return
        }
        scope.launch {
            repository.deleteUnitConversion(id)
            onComplete(true)
        }
    }

    fun forceDeleteIngredient(
        id: Long,
        onComplete: (Boolean) -> Unit,
    ) {
        if (!permissions.has(Permission.INVENTORY)) {
            onComplete(false)
            return
        }
        scope.launch {
            onComplete(repository.forceDeleteIngredient(id))
        }
    }

    fun auditProductStockIntegrity(onResult: (List<ProductStockViolation>) -> Unit) {
        if (!permissions.has(Permission.INVENTORY)) {
            onResult(emptyList())
            return
        }
        scope.launch(AppDispatchers.io) {
            val products = repository.getAllProductsSync()
            val stockItems = repository.getAllStockItemsSync().associateBy { it.id }
            val recipesByProduct = repository.getAllRecipesSync().groupBy { it.productId }
            val violations = ProductStockLinkValidator.validateAll(products, stockItems, recipesByProduct)
            withContext(Dispatchers.Main) {
                onResult(violations)
            }
        }
    }

    fun updateProductStock(
        productId: Long,
        newStock: Long,
    ) {
        if (!permissions.has(Permission.INVENTORY) || !permissions.authorize(ActionPermission.STOCK_ADJUST)) return
        scope.launch {
            repository.reconcileProductStock(productId, newStock)
        }
    }

    fun adjustProductStock(
        productId: Long,
        delta: Long,
    ) {
        if (!permissions.has(Permission.INVENTORY) || !permissions.authorize(ActionPermission.STOCK_ADJUST)) return
        scope.launch {
            repository.adjustProductStock(productId, delta)
        }
    }

    fun recordWaste(
        itemId: Long,
        qty: Long,
        reason: String,
        onComplete: (Boolean) -> Unit,
    ) {
        val invalid = qty <= 0L || reason.isBlank()
        if (!permissions.has(Permission.INVENTORY) || invalid || !permissions.authorize(ActionPermission.STOCK_ADJUST)) {
            onComplete(false)
            return
        }
        scope.launch {
            val ok =
                try {
                    repository.recordWaste(itemId, qty, reason.trim(), currentUserId() ?: 0L)
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (e: android.database.sqlite.SQLiteException) {
                    AppLog.w("PosViewModel", "Stock waste operation failed: ${e.javaClass.simpleName}")
                    false
                }
            onComplete(ok)
        }
    }

    fun loadWasteRows(
        fromMs: Long,
        toMs: Long,
        onResult: (List<WasteRow>) -> Unit,
    ) {
        scope.launch {
            val rows =
                try {
                    repository.getWasteRows(fromMs, toMs)
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (e: android.database.sqlite.SQLiteException) {
                    AppLog.w("PosViewModel", "Waste history load failed: ${e.javaClass.simpleName}")
                    emptyList()
                }
            onResult(rows)
        }
    }

    fun reconcileStock(
        itemId: Long,
        actualQty: Long,
        reason: String,
        onComplete: (Boolean) -> Unit,
    ) {
        if (!permissions.has(Permission.INVENTORY) || actualQty < 0L || !permissions.authorize(ActionPermission.STOCK_ADJUST)) {
            onComplete(false)
            return
        }
        scope.launch {
            val ok =
                try {
                    repository.reconcileStock(itemId, actualQty, reason.trim(), currentUserId() ?: 0L)
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (e: android.database.sqlite.SQLiteException) {
                    AppLog.w("PosViewModel", "Stock reconciliation failed: ${e.javaClass.simpleName}")
                    false
                }
            onComplete(ok)
        }
    }

    fun loadMovementsForItem(
        itemId: Long,
        onResult: (List<StockMovement>) -> Unit,
    ) {
        scope.launch {
            val movements =
                try {
                    repository.getMovementsForItem(itemId)
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (e: android.database.sqlite.SQLiteException) {
                    AppLog.w("PosViewModel", "Stock movements load failed: ${e.javaClass.simpleName}")
                    emptyList()
                }
            onResult(movements)
        }
    }
}
