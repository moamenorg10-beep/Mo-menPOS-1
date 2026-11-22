package com.moamen.pos.ui.screens.appsettings

import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material.icons.Icons
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.moamen.pos.R
import com.moamen.pos.ui.icons.AccessTime
import com.moamen.pos.ui.icons.AccountBalanceWallet
import com.moamen.pos.ui.icons.Assessment
import com.moamen.pos.ui.icons.Calculate
import com.moamen.pos.ui.icons.Inventory
import com.moamen.pos.ui.icons.LocalAtm
import com.moamen.pos.ui.icons.MenuBook
import com.moamen.pos.ui.icons.NotificationsActive
import com.moamen.pos.ui.icons.Print
import com.moamen.pos.ui.icons.ReceiptLong
import com.moamen.pos.ui.icons.Warning
import com.moamen.pos.ui.theme.Amber500
import com.moamen.pos.ui.theme.Amber600
import com.moamen.pos.ui.theme.Emerald600
import com.moamen.pos.ui.theme.Indigo500
import com.moamen.pos.ui.theme.Red500
import com.moamen.pos.ui.theme.Red600
import com.moamen.pos.ui.theme.Sky600
import com.moamen.pos.ui.theme.Slate100
import com.moamen.pos.ui.theme.Teal600
import com.moamen.pos.ui.theme.Violet500
import com.moamen.pos.util.AppSettings

@OptIn(ExperimentalMaterial3Api::class)
fun LazyListScope.AppSettingsRecipesSection(
    uiState: AppSettingsScreenState,
    applyAndSave: (AppSettings) -> Boolean,
) {
    var settings by uiState.settings
    var searchQuery by uiState.searchQuery
    // =========================================================================
    // 4. محرك الوصفات والتكلفة والمخزون
    // =========================================================================
    if (searchQuery.isBlank() || matchesSettingsSearch(searchQuery, AppSettingsKeywords.RECIPES)) {
        item {
            CategoryHeader(
                title = stringResource(R.string.appsettings_app_settings_ops_27),
                subtitle = stringResource(R.string.appsettings_app_settings_ops_3),
                icon = Icons.AutoMirrored.Filled.MenuBook,
                iconColor = Violet500,
            )
        }

        item {
            SettingsCard {
                FeatureToggleItem(
                    title = stringResource(R.string.appsettings_app_settings_ops_21),
                    description = stringResource(R.string.appsettings_app_settings_ops_8),
                    icon = Icons.AutoMirrored.Filled.MenuBook,
                    iconColor = Indigo500,
                    checked = settings.enableRecipes,
                    onCheckedChange = { applyAndSave(settings.copy(enableRecipes = it, showRecipeBomCard = it, showRecipeBomDrawer = it)) },
                    testTag = "toggle_enable_recipes",
                )
                HorizontalDivider(color = Slate100)

                FeatureToggleItem(
                    title = stringResource(R.string.appsettings_app_settings_ops_19),
                    description = stringResource(R.string.appsettings_app_settings_ops_2),
                    icon = Icons.Default.AccessTime,
                    iconColor = Amber500,
                    checked = settings.enableBatchTracking,
                    onCheckedChange = { applyAndSave(settings.copy(enableBatchTracking = it)) },
                    testTag = "toggle_enable_batch",
                )
                HorizontalDivider(color = Slate100)

                FeatureToggleItem(
                    title = stringResource(R.string.appsettings_app_settings_ops_23),
                    description = stringResource(R.string.appsettings_app_settings_ops_16),
                    icon = Icons.Default.Calculate,
                    iconColor = Teal600,
                    checked = settings.enableWeightSales,
                    onCheckedChange = { applyAndSave(settings.copy(enableWeightSales = it)) },
                    testTag = "toggle_enable_weight",
                )
                HorizontalDivider(color = Slate100)

                FeatureToggleItem(
                    title = stringResource(R.string.appsettings_app_settings_ops_28),
                    description = stringResource(R.string.appsettings_app_settings_ops_24),
                    icon = Icons.Default.Warning,
                    iconColor = Amber600,
                    checked = settings.blockExpiredSales,
                    onCheckedChange = { applyAndSave(settings.copy(blockExpiredSales = it)) },
                    testTag = "toggle_block_expired",
                )
                HorizontalDivider(color = Slate100)

                FeatureToggleItem(
                    title = stringResource(R.string.appsettings_app_settings_ops_20),
                    description = stringResource(R.string.appsettings_app_settings_ops_1),
                    icon = Icons.Default.Calculate,
                    iconColor = Teal600,
                    checked = settings.enableUnitConversion,
                    onCheckedChange = { applyAndSave(settings.copy(enableUnitConversion = it)) },
                    testTag = "toggle_unit_conversion",
                )
                HorizontalDivider(color = Slate100)

                FeatureToggleItem(
                    title = stringResource(R.string.appsettings_app_settings_ops_12),
                    description = stringResource(R.string.appsettings_app_settings_ops_4),
                    icon = Icons.Default.Calculate,
                    iconColor = Teal600,
                    checked = settings.enablePurchaseUnitConversion && settings.enableUnitConversion,
                    onCheckedChange = { applyAndSave(settings.copy(enablePurchaseUnitConversion = it)) },
                    testTag = "toggle_purchase_unit_conversion",
                    enabled = settings.enableUnitConversion,
                )
                HorizontalDivider(color = Slate100)

                FeatureToggleItem(
                    title = stringResource(R.string.appsettings_app_settings_ops_15),
                    description = stringResource(R.string.appsettings_app_settings_ops_11),
                    icon = Icons.Default.Inventory,
                    iconColor = Violet500,
                    checked = settings.enableAutoBomDeduction,
                    onCheckedChange = { applyAndSave(settings.copy(enableAutoBomDeduction = it)) },
                    testTag = "toggle_auto_bom",
                )
                HorizontalDivider(color = Slate100)

                FeatureToggleItem(
                    title = stringResource(R.string.appsettings_app_settings_ops_5),
                    description = stringResource(R.string.appsettings_app_settings_ops_26),
                    icon = Icons.Default.Assessment,
                    iconColor = Emerald600,
                    checked = settings.showFoodCostAndMargins,
                    onCheckedChange = { applyAndSave(settings.copy(showFoodCostAndMargins = it)) },
                    testTag = "toggle_food_cost_margins",
                )
                HorizontalDivider(color = Slate100)

                FeatureToggleItem(
                    title = stringResource(R.string.appsettings_app_settings_ops_25),
                    description = stringResource(R.string.appsettings_app_settings_ops_6),
                    icon = Icons.Default.NotificationsActive,
                    iconColor = Red500,
                    checked = settings.enableLowStockBadge,
                    onCheckedChange = { applyAndSave(settings.copy(enableLowStockBadge = it)) },
                    testTag = "toggle_low_stock_badge",
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
fun LazyListScope.AppSettingsTreasurySection(
    uiState: AppSettingsScreenState,
    applyAndSave: (AppSettings) -> Boolean,
) {
    var settings by uiState.settings
    var searchQuery by uiState.searchQuery
    // =========================================================================
    // 5. الخزينة والرقابة المالية
    // =========================================================================
    if (searchQuery.isBlank() || matchesSettingsSearch(searchQuery, AppSettingsKeywords.TREASURY)) {
        item {
            CategoryHeader(
                title = stringResource(R.string.appsettings_app_settings_ops_14),
                subtitle = stringResource(R.string.appsettings_app_settings_ops_13),
                icon = Icons.Default.LocalAtm,
                iconColor = Amber500,
            )
        }

        item {
            SettingsCard {
                FeatureToggleItem(
                    title = stringResource(R.string.appsettings_app_settings_ops_9),
                    description = stringResource(R.string.appsettings_app_settings_ops_30),
                    icon = Icons.Default.LocalAtm,
                    iconColor = Amber500,
                    checked = settings.requireOpeningCash,
                    onCheckedChange = { applyAndSave(settings.copy(requireOpeningCash = it)) },
                    testTag = "toggle_require_opening_cash",
                )
                HorizontalDivider(color = Slate100)

                FeatureToggleItem(
                    title = stringResource(R.string.appsettings_app_settings_ops_10),
                    description = stringResource(R.string.appsettings_app_settings_ops_29),
                    icon = Icons.Default.AccountBalanceWallet,
                    iconColor = Red600,
                    checked = settings.requireExpenseNotes,
                    onCheckedChange = { applyAndSave(settings.copy(requireExpenseNotes = it)) },
                    testTag = "toggle_require_expense_notes",
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
fun LazyListScope.AppSettingsInvoicesSection(
    uiState: AppSettingsScreenState,
    applyAndSave: (AppSettings) -> Boolean,
) {
    var settings by uiState.settings
    var searchQuery by uiState.searchQuery
    // =========================================================================
    // 6. الفواتير والطباعة والإيصالات
    // =========================================================================
    if (searchQuery.isBlank() || matchesSettingsSearch(searchQuery, AppSettingsKeywords.INVOICES)) {
        item {
            CategoryHeader(
                title = stringResource(R.string.appsettings_app_settings_ops_18),
                subtitle = stringResource(R.string.appsettings_app_settings_ops_22),
                icon = Icons.AutoMirrored.Filled.ReceiptLong,
                iconColor = Sky600,
            )
        }

        item {
            SettingsCard {
                FeatureToggleItem(
                    title = stringResource(R.string.appsettings_app_settings_ops_17),
                    description = stringResource(R.string.appsettings_app_settings_ops_7),
                    icon = Icons.AutoMirrored.Filled.ReceiptLong,
                    iconColor = Sky600,
                    checked = settings.autoShowReceiptDialog,
                    onCheckedChange = { applyAndSave(settings.copy(autoShowReceiptDialog = it)) },
                    testTag = "toggle_auto_receipt_dialog",
                )
                HorizontalDivider(color = Slate100)

                FeatureToggleItem(
                    title = stringResource(R.string.settings_multi_print_stations_title),
                    description = stringResource(R.string.settings_multi_print_stations_desc),
                    icon = Icons.Default.Print,
                    iconColor = Indigo500,
                    checked = settings.enableMultiPrintStations,
                    onCheckedChange = { applyAndSave(settings.copy(enableMultiPrintStations = it)) },
                    testTag = "toggle_multi_print_stations",
                )
                HorizontalDivider(color = Slate100)

                FeatureToggleItem(
                    title = stringResource(R.string.settings_a4_printing_title),
                    description = stringResource(R.string.settings_a4_printing_desc),
                    icon = Icons.Default.Print,
                    iconColor = Indigo500,
                    checked = settings.enableA4Printing,
                    onCheckedChange = { applyAndSave(settings.copy(enableA4Printing = it)) },
                    testTag = "toggle_a4_printing",
                )
                HorizontalDivider(color = Slate100)

                FeatureToggleItem(
                    title = stringResource(R.string.settings_warehouse_printing_title),
                    description = stringResource(R.string.settings_warehouse_printing_desc),
                    icon = Icons.Default.Print,
                    iconColor = Indigo500,
                    checked = settings.enableWarehousePrinting,
                    onCheckedChange = { applyAndSave(settings.copy(enableWarehousePrinting = it)) },
                    testTag = "toggle_warehouse_printing",
                )
                HorizontalDivider(color = Slate100)

                FeatureToggleItem(
                    title = stringResource(R.string.settings_auto_discovery_title),
                    description = stringResource(R.string.settings_auto_discovery_desc),
                    icon = Icons.Default.Print,
                    iconColor = Indigo500,
                    checked = settings.enableAutoDiscovery,
                    onCheckedChange = { applyAndSave(settings.copy(enableAutoDiscovery = it)) },
                    testTag = "toggle_auto_discovery",
                )
            }
        }
    }
}
