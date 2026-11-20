package com.moamen.pos.ui.screens.dashboard

import android.content.Context
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material.icons.Icons
import androidx.compose.material3.DrawerState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.moamen.pos.R
import com.moamen.pos.data.model.Product
import com.moamen.pos.data.model.Shift
import com.moamen.pos.ui.icons.AccessTime
import com.moamen.pos.ui.icons.Build
import com.moamen.pos.ui.icons.Close
import com.moamen.pos.ui.icons.Edit
import com.moamen.pos.ui.icons.HelpOutline
import com.moamen.pos.ui.icons.History
import com.moamen.pos.ui.icons.Info
import com.moamen.pos.ui.icons.LockClock
import com.moamen.pos.ui.icons.MenuBook
import com.moamen.pos.ui.icons.Receipt
import com.moamen.pos.ui.icons.ReceiptLong
import com.moamen.pos.ui.icons.Share
import com.moamen.pos.ui.icons.Storefront
import com.moamen.pos.ui.icons.Undo
import com.moamen.pos.ui.icons.VpnKey
import com.moamen.pos.ui.screens.shareApp
import com.moamen.pos.ui.viewmodel.PosViewModel
import com.moamen.pos.util.AppSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
fun LazyListScope.DashboardDrawerInvoiceSection(
    scope: CoroutineScope,
    drawerState: DrawerState,
    uiState: DashboardScreenState,
    appSettings: AppSettings,
    navigateWithPermission: (String) -> Unit,
) {
    // ==========================================
    // 1. سجل الفواتير والمعالجات
    // ==========================================
    item {
        MposDrawerSectionHeader("سجل الفواتير والمعالجات")

        MposDrawerRow(
            title = "الاستعلامات وسجل الفواتير",
            icon = Icons.Default.Receipt,
            testTag = "drawer_inquiries_history",
            onClick = {
                scope.launch { drawerState.close() }
                navigateWithPermission("orders_history")
            },
        )

        if (appSettings.showReturnsDrawer) {
            MposDrawerRow(
                title = "إرجاع فاتورة",
                icon = Icons.AutoMirrored.Filled.Undo,
                testTag = "drawer_return_invoice",
                onClick = {
                    scope.launch { drawerState.close() }
                    navigateWithPermission("returns")
                },
            )
        }

        MposDrawerRow(
            title = "تعديل فاتورة",
            icon = Icons.Default.Edit,
            testTag = "drawer_edit_invoice",
            onClick = {
                scope.launch { drawerState.close() }
                uiState.showEditInvoiceDialog = true
            },
        )

        MposDrawerRow(
            title = "إلغاء فاتورة",
            icon = Icons.Default.Close,
            testTag = "drawer_cancel_invoice",
            onClick = {
                scope.launch { drawerState.close() }
                uiState.showCancelInvoiceDialog = true
            },
        )

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 1.dp, modifier = Modifier.padding(vertical = 4.dp))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
fun LazyListScope.DashboardDrawerOperationsSection(
    scope: CoroutineScope,
    drawerState: DrawerState,
    viewModel: PosViewModel,
    appSettings: AppSettings,
    activeShift: Shift?,
    products: List<Product>,
    navigateWithPermission: (String) -> Unit,
) {
    // ==========================================
    // 2. إدارة المنتجات والعمليات
    // ==========================================
    item {
        MposDrawerSectionHeader("إدارة المنتجات والعمليات")

        if (appSettings.showShiftsDrawer) {
            MposDrawerRow(
                title = "إدارة الورديات والكاشير",
                icon = Icons.Default.LockClock,
                badge = if (activeShift != null) "نشطة" else "مغلقة",
                badgeColor = if (activeShift != null) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.errorContainer,
                badgeTextColor = if (activeShift != null) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onErrorContainer,
                testTag = "drawer_shifts_management",
                onClick = {
                    scope.launch { drawerState.close() }
                    navigateWithPermission("shifts")
                },
            )
        }

        if (appSettings.showProductsDrawer) {
            MposDrawerRow(
                title = "دليل المنتجات والأصناف التجارية",
                icon = Icons.Default.Storefront,
                badge = "${products.size}",
                testTag = "drawer_products_catalog",
                onClick = {
                    scope.launch { drawerState.close() }
                    navigateWithPermission("products")
                },
            )
        }

        if (appSettings.showRecipeBomDrawer && appSettings.enableRecipes) {
            MposDrawerRow(
                title = "محرك تركيب الوصفات والتكلفة (BOM)",
                icon = Icons.AutoMirrored.Filled.MenuBook,
                testTag = "drawer_recipes_bom",
                onClick = {
                    scope.launch { drawerState.close() }
                    navigateWithPermission("recipe_bom")
                },
            )
        }

        if (appSettings.enableKitchenDisplay) {
            MposDrawerRow(
                title = stringResource(R.string.kitchen_display_title),
                icon = Icons.Default.AccessTime,
                testTag = "drawer_kitchen_display",
                onClick = {
                    scope.launch { drawerState.close() }
                    navigateWithPermission("kitchen_display")
                },
            )
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 1.dp, modifier = Modifier.padding(vertical = 4.dp))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
fun LazyListScope.DashboardDrawerSystemSection(
    scope: CoroutineScope,
    drawerState: DrawerState,
    appSettings: AppSettings,
    uiState: DashboardScreenState,
    onNavigate: (String) -> Unit,
    navigateWithPermission: (String) -> Unit,
) {
    // ==========================================
    // 3. إعدادات النظام والأجهزة
    // ==========================================
    item {
        MposDrawerSectionHeader("إعدادات النظام والأجهزة")

        if (appSettings.showPrinterDrawer) {
            MposDrawerRow(
                title = "إعدادات الطابعة الحرارية (ESC/POS)",
                icon = Icons.AutoMirrored.Filled.ReceiptLong,
                testTag = "drawer_printer",
                onClick = {
                    scope.launch { drawerState.close() }
                    onNavigate("printer_settings")
                },
            )
        }

        MposDrawerRow(
            title = "إعدادات النظام العامة",
            icon = Icons.Default.Build,
            testTag = "drawer_settings",
            onClick = {
                scope.launch { drawerState.close() }
                navigateWithPermission("app_settings")
            },
        )

        MposDrawerRow(
            title = "تفعيل البرنامج والترخيص",
            icon = Icons.Default.VpnKey,
            testTag = "drawer_license",
            onClick = {
                scope.launch { drawerState.close() }
                uiState.showLicenseDialog = true
            },
        )

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 1.dp, modifier = Modifier.padding(vertical = 4.dp))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
fun LazyListScope.DashboardDrawerBackupSection(
    scope: CoroutineScope,
    drawerState: DrawerState,
    appSettings: AppSettings,
    uiState: DashboardScreenState,
    onNavigate: (String) -> Unit,
    navigateWithPermission: (String) -> Unit,
    context: Context,
) {
    // ==========================================
    // 4. النسخ الاحتياطي والمساعدة
    // ==========================================
    item {
        MposDrawerSectionHeader("النسخ الاحتياطي والمساعدة")

        if (appSettings.showBackupRestoreDrawer) {
            MposDrawerRow(
                title = "النسخ الاحتياطي واستعادة البيانات",
                icon = Icons.Default.History,
                testTag = "drawer_backup",
                onClick = {
                    scope.launch { drawerState.close() }
                    onNavigate("backup_restore")
                },
            )
        }

        MposDrawerRow(
            title = "المساعدة والدعم الفني",
            icon = Icons.AutoMirrored.Filled.HelpOutline,
            testTag = "drawer_help",
            onClick = {
                scope.launch { drawerState.close() }
                uiState.showHelpDialog = true
            },
        )

        MposDrawerRow(
            title = "مشاركة البرنامج",
            icon = Icons.Default.Share,
            testTag = "drawer_share",
            onClick = {
                scope.launch { drawerState.close() }
                shareApp(context)
            },
        )

        MposDrawerRow(
            title = "عن البرنامج والنسخة",
            icon = Icons.Default.Info,
            testTag = "drawer_about",
            onClick = {
                scope.launch { drawerState.close() }
                uiState.showAboutDialog = true
            },
        )

        Spacer(modifier = Modifier.height(24.dp))
    }
}
