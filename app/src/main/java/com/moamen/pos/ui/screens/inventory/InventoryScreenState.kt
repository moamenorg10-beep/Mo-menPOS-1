package com.moamen.pos.ui.screens.inventory

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.moamen.pos.data.ProductStockViolation
import com.moamen.pos.data.model.Ingredient
import com.moamen.pos.data.model.StockMovement
import com.moamen.pos.data.model.WasteRow

/**
 * حالة شاشة المخزون: حقول الحوارات والنماذج ومؤشرات ظهورها.
 * تُنشأ مرة في InventoryScreen وتُمرَّر إلى الأجزاء كما هي، فتبقى القراءة والكتابة على الحقول نفسها.
 */
class InventoryScreenState {
    var searchQuery by mutableStateOf("")

    // ALL, LOW_STOCK, IN_STOCK
    var selectedFilter by mutableStateOf("ALL")
    var pendingCsvContent by mutableStateOf<String?>(null)
    var showAddDialog by mutableStateOf(false)
    var showStockCount by mutableStateOf(false)
    var showReorder by mutableStateOf(false)
    var showImportWizard by mutableStateOf(false)
    var restockIngredient by mutableStateOf<Ingredient?>(null)
    var restockAmountText by mutableStateOf("")
    var restockCostText by mutableStateOf("")
    var wasteIngredient by mutableStateOf<Ingredient?>(null)
    var wasteAmountText by mutableStateOf("")
    var wasteReasonText by mutableStateOf("")
    var showWasteLog by mutableStateOf(false)
    var wasteRows by mutableStateOf<List<WasteRow>>(emptyList())
    var reconcileIngredient by mutableStateOf<Ingredient?>(null)
    var reconcileActualQtyText by mutableStateOf("")
    var reconcileReasonText by mutableStateOf("")
    var historyIngredient by mutableStateOf<Ingredient?>(null)
    var itemMovements by mutableStateOf<List<StockMovement>>(emptyList())
    var showIntegrityAuditDialog by mutableStateOf(false)
    var integrityViolations by mutableStateOf<List<ProductStockViolation>?>(null)
    var thresholdEditIngredient by mutableStateOf<Ingredient?>(null)
    var customThresholdText by mutableStateOf("")
    var ingredientToDelete by mutableStateOf<Ingredient?>(null)
    var unitsDialogIngredient by mutableStateOf<Ingredient?>(null)
    var showForceDeleteOption by mutableStateOf(false)
    var nameInput by mutableStateOf("")
    var unitInput by mutableStateOf("جرام")
    var costInput by mutableStateOf("")
    var stockInput by mutableStateOf("")
    var alertInput by mutableStateOf("")
    var categoryInput by mutableStateOf("")

    /** فلتر التصنيف في القائمة: null = كل التصنيفات، "" = «بدون تصنيف»، غير ذلك = اسم التصنيف. */
    var selectedCategory by mutableStateOf<String?>(null)
    var categoryEditIngredient by mutableStateOf<Ingredient?>(null)
    var categoryEditText by mutableStateOf("")

    /** باركود المادة الجديدة في نافذة الإضافة. */
    var barcodeInput by mutableStateOf("")

    /** مادة قائمة يُعدَّل باركودها (نافذة الباركود) ونصه الحالي. */
    var barcodeEditIngredient by mutableStateOf<Ingredient?>(null)
    var barcodeEditText by mutableStateOf("")
}
