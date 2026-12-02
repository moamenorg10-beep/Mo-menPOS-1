package com.moamen.pos.ui.screens.inventory

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.moamen.pos.R
import com.moamen.pos.data.CategoryNames
import com.moamen.pos.data.StockCategories
import com.moamen.pos.ui.icons.Add
import com.moamen.pos.ui.theme.PosPrimary
import com.moamen.pos.ui.viewmodel.DataTransferViewModel
import com.moamen.pos.ui.viewmodel.InventoryViewModel
import com.moamen.pos.ui.viewmodel.PosViewModel
import com.moamen.pos.util.BackupHelper
import org.koin.androidx.compose.koinViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InventoryScreen(
    viewModel: PosViewModel,
    onBack: () -> Unit,
) {
    val dataTransferViewModel: DataTransferViewModel = koinViewModel()
    val context = LocalContext.current
    val inventoryViewModel: InventoryViewModel = koinViewModel()
    val ingredients by inventoryViewModel.stockItems.collectAsStateWithLifecycle()
    val lowStockItems by inventoryViewModel.lowStockItems.collectAsStateWithLifecycle()
    val appSettings by viewModel.appSettings.collectAsStateWithLifecycle()

    val uiState = remember { InventoryScreenState() }

    val createCsvLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.CreateDocument("text/csv"),
        ) { uri: Uri? ->
            val csvContent = uiState.pendingCsvContent
            if (uri != null && csvContent != null) {
                val success = BackupHelper.writeTextToUri(context, uri, csvContent)
                if (success) {
                    Toast.makeText(context, context.getString(R.string.inventory_screen_2), Toast.LENGTH_SHORT).show()
                }
            }
            uiState.pendingCsvContent = null
        }

    val importCsvLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.OpenDocument(),
        ) { uri: Uri? ->
            if (uri != null) {
                val content = BackupHelper.readTextFromUri(context, uri)
                if (!content.isNullOrBlank()) {
                    dataTransferViewModel.importInventoryExcel(content) { success, msg ->
                        Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                    }
                }
            }
        }

    // التصنيفات القائمة (بلا تكرار لاختلاف الحالة) لقوائم الاختيار وفلتر التصنيف
    val categories =
        remember(ingredients) {
            ingredients
                .map { it.category }
                .filter { it.isNotBlank() }
                .distinctBy { CategoryNames.key(it) }
                .sorted()
        }

    // فلتر لم يعد له وجود (حُذف آخر صنف بهذا التصنيف أو لا تصنيفات) لا يبقى عالقاً
    val activeCategory =
        uiState.selectedCategory?.takeIf { sel ->
            sel.isEmpty() && categories.isNotEmpty() || categories.any { StockCategories.matches(it, sel) }
        }

    val filteredIngredients =
        ingredients.filter { ing ->
            val matchesCategory = activeCategory?.let { StockCategories.matches(ing.category, it) } ?: true
            val matchesSearch =
                uiState.searchQuery.isBlank() ||
                    ing.name.contains(uiState.searchQuery, ignoreCase = true) ||
                    ing.barcode.orEmpty().contains(uiState.searchQuery.trim())
            val isLow = ing.stockQuantity <= ing.minStockAlert
            val matchesFilter =
                when (uiState.selectedFilter) {
                    "LOW_STOCK" -> isLow
                    "IN_STOCK" -> !isLow
                    else -> true
                }
            matchesCategory && matchesSearch && matchesFilter
        }

    Scaffold(
        topBar = {
            InventoryTopBar(
                inventoryViewModel = inventoryViewModel,
                uiState = uiState,
                appSettings = appSettings,
                features = viewModel.features,
                onBack = onBack,
                createCsvLauncher = createCsvLauncher,
                importCsvLauncher = importCsvLauncher,
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { uiState.showAddDialog = true },
                containerColor = PosPrimary,
                contentColor = Color.White,
                modifier = Modifier.testTag("add_ingredient_fab"),
            ) {
                Icon(Icons.Default.Add, contentDescription = stringResource(R.string.inventory_screen_1))
            }
        },
    ) { innerPadding ->
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .background(MaterialTheme.colorScheme.background),
        ) {
            // نظام التنبيه البصري الآلي للنقص الحرج
            InventoryLowStockBanner(
                lowStockItems = lowStockItems,
                uiState = uiState,
            )

            // شريط البحث والفلترة
            InventorySearchFilters(
                ingredients = ingredients,
                lowStockItems = lowStockItems,
                uiState = uiState,
                categories = categories,
            )

            Spacer(modifier = Modifier.height(10.dp))

            // قائمة المواد الخام
            InventoryIngredientList(
                filteredIngredients = filteredIngredients,
                appSettings = appSettings,
                viewModel = inventoryViewModel,
                uiState = uiState,
            )
        }
    }

    uiState.unitsDialogIngredient?.let { ing ->
        UnitConversionsDialog(
            ingredient = ing,
            viewModel = inventoryViewModel,
            currencySymbol = appSettings.currencySymbol,
            onDismiss = { uiState.unitsDialogIngredient = null },
        )
    }

    // نافذة تعديل تصنيف المادة
    uiState.categoryEditIngredient?.let { ing ->
        InventoryCategoryDialog(
            ing = ing,
            uiState = uiState,
            viewModel = inventoryViewModel,
            existingCategories = categories,
        )
    }

    // نافذة تعيين باركود المادة (مسح / كتابة / توليد)
    uiState.barcodeEditIngredient?.let { ing ->
        InventoryBarcodeDialog(
            ing = ing,
            uiState = uiState,
            viewModel = inventoryViewModel,
        )
    }

    // نافذة تعديل حد التنبيه والحد الأدنى المخصص للمستخدم
    uiState.thresholdEditIngredient?.let { ing ->
        InventoryThresholdDialog(
            ing = ing,
            uiState = uiState,
            viewModel = inventoryViewModel,
        )
    }

    // --- Delete Ingredient Dialog ---
    uiState.ingredientToDelete?.let { ing ->
        InventoryDeleteDialog(
            ing = ing,
            uiState = uiState,
            viewModel = inventoryViewModel,
        )
    }

    // نافذة تزويد المخزون
    uiState.restockIngredient?.let { ing ->
        InventoryRestockDialog(
            ing = ing,
            uiState = uiState,
            viewModel = inventoryViewModel,
            appSettings = appSettings,
        )
    }

    // نافذة تسجيل هالك
    uiState.wasteIngredient?.let { ing ->
        InventoryWasteDialog(
            ing = ing,
            uiState = uiState,
            viewModel = inventoryViewModel,
        )
    }

    // نافذة سجل الهالك (آخر 30 يوماً)
    if (uiState.showWasteLog) {
        InventoryWasteLogDialog(
            uiState = uiState,
            appSettings = appSettings,
            features = viewModel.features,
        )
    }

    // نافذة جرد وتسوية المخزون
    uiState.reconcileIngredient?.let { ing ->
        InventoryReconcileDialog(
            ing = ing,
            uiState = uiState,
            viewModel = inventoryViewModel,
        )
    }

    // نافذة سجل حركات الصنف
    uiState.historyIngredient?.let { ing ->
        InventoryHistoryDialog(
            ing = ing,
            uiState = uiState,
            appSettings = appSettings,
            features = viewModel.features,
        )
    }

    // نافذة إضافة مادة خام جديدة
    if (uiState.showAddDialog) {
        InventoryAddDialog(
            uiState = uiState,
            viewModel = inventoryViewModel,
            appSettings = appSettings,
            existingCategories = categories,
        )
    }

    // حوار فحص سلامة المخزون (D3.4 - إجراء للقراءة فقط)
    if (uiState.showIntegrityAuditDialog) {
        InventoryIntegrityDialog(
            uiState = uiState,
        )
    }
}
