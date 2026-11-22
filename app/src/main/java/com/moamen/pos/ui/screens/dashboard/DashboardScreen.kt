package com.moamen.pos.ui.screens.dashboard

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.moamen.pos.R
import com.moamen.pos.data.model.CashTxType
import com.moamen.pos.data.model.ProductView
import com.moamen.pos.data.model.StockItem
import com.moamen.pos.ui.components.activitySyncBackupViewModel
import com.moamen.pos.ui.viewmodel.InventoryViewModel
import com.moamen.pos.ui.viewmodel.PosViewModel
import com.moamen.pos.ui.viewmodel.ProductsViewModel
import com.moamen.pos.ui.viewmodel.SessionViewModel
import com.moamen.pos.ui.viewmodel.ShiftsViewModel
import com.moamen.pos.util.BackupHelper
import org.koin.androidx.compose.koinViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    viewModel: PosViewModel,
    onNavigate: (String) -> Unit,
) {
    val syncBackupViewModel = activitySyncBackupViewModel()
    val context = LocalContext.current
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    val inventoryViewModel: InventoryViewModel = koinViewModel()
    val productsViewModel: ProductsViewModel = koinViewModel()
    val sessionViewModel: SessionViewModel = koinViewModel()
    val shiftsViewModel: ShiftsViewModel = koinViewModel()
    val appSettings by viewModel.appSettings.collectAsStateWithLifecycle()
    val currentUser by sessionViewModel.currentUser.collectAsStateWithLifecycle()
    val activeShift by shiftsViewModel.activeShift.collectAsStateWithLifecycle()
    val lowStockItems by inventoryViewModel.lowStockItems.collectAsStateWithLifecycle()
    val ingredients by inventoryViewModel.stockItems.collectAsStateWithLifecycle()
    val products by productsViewModel.products.collectAsStateWithLifecycle()
    val productViews by productsViewModel.productViews.collectAsStateWithLifecycle()
    val expenses by shiftsViewModel.expenses.collectAsStateWithLifecycle()
    val cashTx by shiftsViewModel.cashTransactions.collectAsStateWithLifecycle()
    val returnTransactions by shiftsViewModel.returnTransactions.collectAsStateWithLifecycle()

    fun navigateWithPermission(route: String) {
        val user = currentUser
        if (user == null) {
            Toast.makeText(context, "يرجى تسجيل الدخول أولاً", Toast.LENGTH_SHORT).show()
            onNavigate("login")
            return
        }
        val allowed =
            when (route) {
                "sales_pos", "kitchen_display" -> user.canAccessPos
                "inventory", "products" -> user.canAccessInventory
                "reports" -> user.canAccessReports
                "purchases" -> user.canAccessPurchases
                "expenses" -> user.canAccessExpenses
                "cash_safe" -> user.canAccessCashSafe
                "returns" -> user.canAccessReturns
                "recipe_bom" -> user.canAccessRecipes
                "shifts" -> user.canAccessShifts
                "app_settings" -> user.canAccessSettings
                "user_permissions" -> user.canManageUsers
                else -> true
            }
        if (!allowed) {
            Toast.makeText(context, "عفواً، حسابك لا يملك صلاحية الوصول إلى هذا القسم!", Toast.LENGTH_SHORT).show()
            return
        }
        onNavigate(route)
    }

    val cashBalance =
        cashTx.fold(0.0) { acc, tx ->
            if (tx.type == CashTxType.OUT) acc - tx.amount else acc + tx.amount
        }

    // حالة الشاشة: نوافذ الحوارات وملف النسخة الاحتياطية المؤقت
    val uiState = remember { DashboardScreenState() }

    // تنبيهات النقص تقتصر على المخزن فقط (StockItem) ولا تُجلب من صفحة المنتجات
    val lowStockProducts = emptyList<ProductView>()

    val nearExpiryAll by viewModel.nearExpiryProducts.collectAsStateWithLifecycle(initialValue = emptyList())
    // تنبيهات قرب الانتهاء تتبع إعداد «تتبع الصلاحية والتشغيلات»
    val nearExpiryProducts = if (appSettings.enableBatchTracking) nearExpiryAll else emptyList()

    val totalAlertsCount = (if (appSettings.enableLowStockBadge) lowStockItems.size else 0) + nearExpiryProducts.size

    val createBackupLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.CreateDocument("application/json"),
        ) { uri: Uri? ->
            val backupJson = uiState.pendingBackupJson
            if (uri != null && backupJson != null) {
                val success = BackupHelper.writeTextToUri(context, uri, backupJson)
                if (success) {
                    Toast.makeText(context, context.getString(R.string.dashboard_screen_1), Toast.LENGTH_LONG).show()
                }
            }
            uiState.pendingBackupJson = null
        }

    val restoreBackupLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.OpenDocument(),
        ) { uri: Uri? ->
            if (uri != null) {
                val content = BackupHelper.readTextFromUri(context, uri)
                if (!content.isNullOrBlank()) {
                    syncBackupViewModel.restoreFullBackup(content) { success, msg ->
                        Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                    }
                }
            }
        }

    // بطاقات التطبيق الرئيسية بتصميم أيقونات iOS الكبيرة والفاخرة مع دعم التفعيل والتعطيل
    val allDashboardItems =
        buildDashboardItems(
            appSettings = appSettings,
            cashBalance = cashBalance,
            expenses = expenses,
            ingredients = ingredients,
            lowStockItems = lowStockItems,
        )
    val dashboardItems =
        remember(allDashboardItems, appSettings) {
            filterDashboardItems(allDashboardItems, appSettings)
        }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            DashboardDrawerContent(
                drawerState = drawerState,
                scope = scope,
                viewModel = viewModel,
                appSettings = appSettings,
                currentUser = currentUser,
                activeShift = activeShift,
                products = products,
                uiState = uiState,
                context = context,
                onNavigate = onNavigate,
                navigateWithPermission = ::navigateWithPermission,
            )
        },
    ) {
        Scaffold(
            topBar = {
                DashboardTopBar(
                    appSettings = appSettings,
                    activeShift = activeShift,
                    totalAlertsCount = totalAlertsCount,
                    drawerState = drawerState,
                    scope = scope,
                    uiState = uiState,
                    onNavigate = onNavigate,
                )
            },
            containerColor = MaterialTheme.colorScheme.background,
        ) { innerPadding ->
            // شبكة البطاقات الرئيسية بتصميم أيقونات متجاوب للهواتف والأجهزة اللوحية
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 145.dp),
                contentPadding = PaddingValues(start = 12.dp, top = 12.dp, end = 12.dp, bottom = 96.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier =
                    Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .testTag("dashboard_grid"),
            ) {
                items(dashboardItems) { item ->
                    ArabicDashboardCard(
                        item = item,
                        onClick = { navigateWithPermission(item.id) },
                    )
                }
            }
        }

        DashboardDialogsHost(
            viewModel = viewModel,
            uiState = uiState,
            appSettings = appSettings,
            lowStockItems = lowStockItems,
            lowStockProducts = lowStockProducts,
            nearExpiryProducts = nearExpiryProducts,
            onNavigate = onNavigate,
            navigateWithPermission = ::navigateWithPermission,
        )
    }
}
