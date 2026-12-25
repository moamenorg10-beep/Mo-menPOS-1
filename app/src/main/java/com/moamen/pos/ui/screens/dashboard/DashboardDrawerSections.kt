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
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.moamen.pos.R
import com.moamen.pos.data.model.Product
import com.moamen.pos.data.model.Shift
import com.moamen.pos.domain.feature.FeatureGate
import com.moamen.pos.domain.feature.FeatureId
import com.moamen.pos.ui.icons.AccessTime
import com.moamen.pos.ui.icons.Build
import com.moamen.pos.ui.icons.Calculate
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
        MposDrawerSectionHeader(stringResource(R.string.dashboard_drawer_sections_13))

        MposDrawerRow(
            title = stringResource(R.string.orders_screen_3),
            icon = Icons.Default.Receipt,
            testTag = "drawer_inquiries_history",
            onClick = {
                scope.launch { drawerState.close() }
                navigateWithPermission("orders_history")
            },
        )

        if (appSettings.showReturnsDrawer) {
            MposDrawerRow(
                title = stringResource(R.string.dashboard_drawer_sections_4),
                icon = Icons.AutoMirrored.Filled.Undo,
                testTag = "drawer_return_invoice",
                onClick = {
                    scope.launch { drawerState.close() }
                    navigateWithPermission("returns")
                },
            )
        }

        MposDrawerRow(
            title = stringResource(R.string.dashboard_drawer_sections_10),
            icon = Icons.Default.Edit,
            testTag = "drawer_edit_invoice",
            onClick = {
                scope.launch { drawerState.close() }
                uiState.showEditInvoiceDialog = true
            },
        )

        MposDrawerRow(
            title = stringResource(R.string.dashboard_drawer_sections_1),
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
    appSettings: AppSettings,
    features: FeatureGate,
    activeShift: Shift?,
    products: List<Product>,
    navigateWithPermission: (String) -> Unit,
) {
    // ==========================================
    // 2. إدارة المنتجات والعمليات
    // ==========================================
    item {
        MposDrawerSectionHeader(stringResource(R.string.dashboard_drawer_sections_2))

        if (appSettings.showShiftsDrawer) {
            MposDrawerRow(
                title = stringResource(R.string.dashboard_drawer_sections_3),
                icon = Icons.Default.LockClock,
                badge =
                    if (activeShift != null) stringResource(R.string.common_33) else stringResource(R.string.dashboard_drawer_sections_17),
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
                title = stringResource(R.string.dashboard_drawer_sections_12),
                icon = Icons.Default.Storefront,
                badge = "${products.size}",
                testTag = "drawer_products_catalog",
                onClick = {
                    scope.launch { drawerState.close() }
                    navigateWithPermission("products")
                },
            )
        }

        if (appSettings.showRecipeBomDrawer && features.isVisible(FeatureId.RECIPES, appSettings)) {
            MposDrawerRow(
                title = stringResource(R.string.dashboard_drawer_sections_15),
                icon = Icons.AutoMirrored.Filled.MenuBook,
                testTag = "drawer_recipes_bom",
                onClick = {
                    scope.launch { drawerState.close() }
                    navigateWithPermission("recipe_bom")
                },
            )
        }

        if (features.isVisible(FeatureId.KITCHEN_DISPLAY, appSettings)) {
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
        MposDrawerSectionHeader(stringResource(R.string.dashboard_drawer_sections_7))

        if (appSettings.showPrinterDrawer) {
            MposDrawerRow(
                title = stringResource(R.string.dashboard_drawer_sections_5),
                icon = Icons.AutoMirrored.Filled.ReceiptLong,
                testTag = "drawer_printer",
                onClick = {
                    scope.launch { drawerState.close() }
                    navigateWithPermission("printer_settings")
                },
            )
        }

        MposDrawerRow(
            title = stringResource(R.string.dashboard_drawer_sections_6),
            icon = Icons.Default.Build,
            testTag = "drawer_settings",
            onClick = {
                scope.launch { drawerState.close() }
                navigateWithPermission("app_settings")
            },
        )

        MposDrawerRow(
            title = stringResource(R.string.tax_settings_dialog_2),
            icon = Icons.Default.Calculate,
            testTag = "drawer_tax_settings",
            onClick = {
                scope.launch { drawerState.close() }
                uiState.showTaxSettingsDialog = true
            },
        )

        DashboardPricingDrawerRows(scope, drawerState, uiState)

        MposDrawerRow(
            title = stringResource(R.string.dashboard_drawer_sections_11),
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
    context: Context,
) {
    // ==========================================
    // 4. النسخ الاحتياطي والمساعدة
    // ==========================================
    item {
        MposDrawerSectionHeader(stringResource(R.string.dashboard_drawer_sections_9))

        if (appSettings.showBackupRestoreDrawer) {
            MposDrawerRow(
                title = stringResource(R.string.dashboard_drawer_sections_8),
                icon = Icons.Default.History,
                testTag = "drawer_backup",
                onClick = {
                    scope.launch { drawerState.close() }
                    onNavigate("backup_restore")
                },
            )
        }

        MposDrawerRow(
            title = stringResource(R.string.drawer_info_dialogs_1),
            icon = Icons.AutoMirrored.Filled.HelpOutline,
            testTag = "drawer_help",
            onClick = {
                scope.launch { drawerState.close() }
                uiState.showHelpDialog = true
            },
        )

        MposDrawerRow(
            title = stringResource(R.string.dashboard_drawer_sections_16),
            icon = Icons.Default.Share,
            testTag = "drawer_share",
            onClick = {
                scope.launch { drawerState.close() }
                shareApp(context)
            },
        )

        MposDrawerRow(
            title = stringResource(R.string.dashboard_drawer_sections_14),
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DashboardPricingDrawerRows(
    scope: CoroutineScope,
    drawerState: DrawerState,
    uiState: DashboardScreenState,
) {
    MposDrawerRow(
        title = stringResource(R.string.promotions_title),
        icon = Icons.Default.Calculate,
        testTag = "drawer_promotions",
        onClick = {
            scope.launch { drawerState.close() }
            uiState.showPromotionsDialog = true
        },
    )

    MposDrawerRow(
        title = stringResource(R.string.pricing_title),
        icon = Icons.Default.Calculate,
        testTag = "drawer_customer_pricing",
        onClick = {
            scope.launch { drawerState.close() }
            uiState.showCustomerPricingDialog = true
        },
    )
}
