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
import com.moamen.pos.domain.feature.FeatureId
import com.moamen.pos.ui.icons.AccountBalanceWallet
import com.moamen.pos.ui.icons.Assessment
import com.moamen.pos.ui.icons.AssignmentReturn
import com.moamen.pos.ui.icons.Inventory
import com.moamen.pos.ui.icons.LocalAtm
import com.moamen.pos.ui.icons.LocalShipping
import com.moamen.pos.ui.icons.MenuBook
import com.moamen.pos.ui.icons.People
import com.moamen.pos.ui.icons.PointOfSale
import com.moamen.pos.ui.icons.Print
import com.moamen.pos.ui.icons.SettingsBackupRestore
import com.moamen.pos.ui.icons.Storefront
import com.moamen.pos.ui.theme.Indigo500
import com.moamen.pos.ui.theme.Rose600
import com.moamen.pos.ui.theme.Sky600
import com.moamen.pos.ui.theme.Slate100
import com.moamen.pos.ui.theme.SystemBlue
import com.moamen.pos.ui.theme.SystemCyan
import com.moamen.pos.ui.theme.SystemGreen
import com.moamen.pos.ui.theme.SystemIndigo
import com.moamen.pos.ui.theme.SystemOrange
import com.moamen.pos.ui.theme.SystemPurple
import com.moamen.pos.ui.theme.SystemRed
import com.moamen.pos.ui.theme.SystemYellow
import com.moamen.pos.ui.theme.Teal600
import com.moamen.pos.util.AppSettings

@OptIn(ExperimentalMaterial3Api::class)
fun LazyListScope.AppSettingsMainCardsSection(
    uiState: AppSettingsScreenState,
    applyAndSave: (AppSettings) -> Boolean,
) {
    var settings by uiState.settings
    var searchQuery by uiState.searchQuery
    val recipesVisible = uiState.features.isVisible(FeatureId.RECIPES, settings)
    // =========================================================================
    // 1. أقسام وبطاقات الواجهة الرئيسية
    // =========================================================================
    if (searchQuery.isBlank() || matchesSettingsSearch(searchQuery, AppSettingsKeywords.MAIN_CARDS)) {
        item {
            CategoryHeader(
                title = stringResource(R.string.appsettings_app_settings_main_22),
                subtitle = stringResource(R.string.appsettings_app_settings_main_2),
                icon = Icons.Default.PointOfSale,
                iconColor = SystemBlue,
            )
        }

        item {
            SettingsCard {
                FeatureToggleItem(
                    title = stringResource(R.string.appsettings_app_settings_main_32),
                    description = stringResource(R.string.appsettings_app_settings_main_13),
                    icon = Icons.Default.Storefront,
                    iconColor = Sky600,
                    checked = settings.showProductsCard,
                    onCheckedChange = { applyAndSave(settings.copy(showProductsCard = it)) },
                    testTag = "toggle_products_card",
                )
                HorizontalDivider(color = Slate100)

                FeatureToggleItem(
                    title = stringResource(R.string.appsettings_app_settings_main_29),
                    description = stringResource(R.string.appsettings_app_settings_main_16),
                    icon = Icons.Default.Inventory,
                    iconColor = SystemOrange,
                    checked = settings.showPurchasesCard,
                    onCheckedChange = { applyAndSave(settings.copy(showPurchasesCard = it)) },
                    testTag = "toggle_purchases_card",
                )
                HorizontalDivider(color = Slate100)

                FeatureToggleItem(
                    title = stringResource(R.string.appsettings_app_settings_main_26),
                    description = stringResource(R.string.appsettings_app_settings_main_17),
                    icon = Icons.Default.People,
                    iconColor = SystemCyan,
                    checked = settings.showCustomersCard,
                    onCheckedChange = { applyAndSave(settings.copy(showCustomersCard = it)) },
                    testTag = "toggle_customers_card",
                )
                HorizontalDivider(color = Slate100)

                FeatureToggleItem(
                    title = stringResource(R.string.appsettings_app_settings_main_31),
                    description = stringResource(R.string.appsettings_app_settings_main_18),
                    icon = Icons.Default.LocalShipping,
                    iconColor = SystemGreen,
                    checked = settings.showSuppliersCard,
                    onCheckedChange = { applyAndSave(settings.copy(showSuppliersCard = it)) },
                    testTag = "toggle_suppliers_card",
                )
                HorizontalDivider(color = Slate100)

                FeatureToggleItem(
                    title = stringResource(R.string.appsettings_app_settings_main_25),
                    description = stringResource(R.string.appsettings_app_settings_main_9),
                    icon = Icons.Default.LocalAtm,
                    iconColor = SystemYellow,
                    checked = settings.showCashDrawerCard,
                    onCheckedChange = { applyAndSave(settings.copy(showCashDrawerCard = it)) },
                    testTag = "toggle_cash_safe_card",
                )
                HorizontalDivider(color = Slate100)

                FeatureToggleItem(
                    title = stringResource(R.string.appsettings_app_settings_main_30),
                    description = stringResource(R.string.appsettings_app_settings_main_15),
                    icon = Icons.Default.AccountBalanceWallet,
                    iconColor = SystemRed,
                    checked = settings.showExpensesCard,
                    onCheckedChange = { applyAndSave(settings.copy(showExpensesCard = it)) },
                    testTag = "toggle_expenses_card",
                )
                HorizontalDivider(color = Slate100)

                FeatureToggleItem(
                    title = stringResource(R.string.appsettings_app_settings_main_27),
                    description = stringResource(R.string.appsettings_app_settings_main_12),
                    icon = Icons.Default.Inventory,
                    iconColor = SystemIndigo,
                    checked = settings.showInventoryCard,
                    onCheckedChange = { applyAndSave(settings.copy(showInventoryCard = it)) },
                    testTag = "toggle_inventory_card",
                )
                HorizontalDivider(color = Slate100)

                FeatureToggleItem(
                    title = stringResource(R.string.appsettings_app_settings_main_23),
                    description = stringResource(R.string.appsettings_app_settings_main_7),
                    icon = Icons.Default.Assessment,
                    iconColor = SystemPurple,
                    checked = settings.showReportsCard,
                    onCheckedChange = { applyAndSave(settings.copy(showReportsCard = it)) },
                    testTag = "toggle_reports_card",
                )
                HorizontalDivider(color = Slate100)

                FeatureToggleItem(
                    title = stringResource(R.string.appsettings_app_settings_main_28),
                    description = stringResource(R.string.appsettings_app_settings_main_3),
                    icon = Icons.AutoMirrored.Filled.AssignmentReturn,
                    iconColor = Rose600,
                    checked = settings.showReturnsCard,
                    onCheckedChange = { applyAndSave(settings.copy(showReturnsCard = it)) },
                    testTag = "toggle_returns_card",
                )
                HorizontalDivider(color = Slate100)

                FeatureToggleItem(
                    title = stringResource(R.string.appsettings_app_settings_main_24),
                    description = stringResource(R.string.appsettings_app_settings_main_4),
                    icon = Icons.AutoMirrored.Filled.MenuBook,
                    iconColor = Indigo500,
                    checked = settings.showRecipeBomCard && recipesVisible,
                    onCheckedChange = { applyAndSave(settings.copy(showRecipeBomCard = it)) },
                    testTag = "toggle_recipe_bom_card",
                    enabled = recipesVisible,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
fun LazyListScope.AppSettingsDrawerSection(
    uiState: AppSettingsScreenState,
    applyAndSave: (AppSettings) -> Boolean,
) {
    var settings by uiState.settings
    var searchQuery by uiState.searchQuery
    val recipesVisible = uiState.features.isVisible(FeatureId.RECIPES, settings)
    // =========================================================================
    // 2. أقسام القائمة الجانبية
    // =========================================================================
    if (searchQuery.isBlank() || matchesSettingsSearch(searchQuery, AppSettingsKeywords.DRAWER)) {
        item {
            CategoryHeader(
                title = stringResource(R.string.appsettings_app_settings_main_1),
                subtitle = stringResource(R.string.appsettings_app_settings_main_20),
                icon = Icons.AutoMirrored.Filled.MenuBook,
                iconColor = Indigo500,
            )
        }

        item {
            SettingsCard {
                FeatureToggleItem(
                    title = stringResource(R.string.appsettings_app_settings_main_34),
                    description = stringResource(R.string.appsettings_app_settings_main_11),
                    icon = Icons.Default.Storefront,
                    iconColor = Sky600,
                    checked = settings.showProductsDrawer,
                    onCheckedChange = { applyAndSave(settings.copy(showProductsDrawer = it)) },
                    testTag = "toggle_products_drawer",
                )
                HorizontalDivider(color = Slate100)

                FeatureToggleItem(
                    title = stringResource(R.string.appsettings_app_settings_main_36),
                    description = stringResource(R.string.appsettings_app_settings_main_10),
                    icon = Icons.AutoMirrored.Filled.MenuBook,
                    iconColor = Indigo500,
                    checked = settings.showRecipeBomDrawer && recipesVisible,
                    onCheckedChange = { applyAndSave(settings.copy(showRecipeBomDrawer = it)) },
                    testTag = "toggle_recipe_drawer",
                    enabled = recipesVisible,
                )
                HorizontalDivider(color = Slate100)

                FeatureToggleItem(
                    title = stringResource(R.string.appsettings_app_settings_main_35),
                    description = stringResource(R.string.appsettings_app_settings_main_5),
                    icon = Icons.AutoMirrored.Filled.AssignmentReturn,
                    iconColor = Rose600,
                    checked = settings.showReturnsDrawer,
                    onCheckedChange = { applyAndSave(settings.copy(showReturnsDrawer = it)) },
                    testTag = "toggle_returns_drawer",
                )
                HorizontalDivider(color = Slate100)

                FeatureToggleItem(
                    title = stringResource(R.string.appsettings_app_settings_main_21),
                    description = stringResource(R.string.appsettings_app_settings_main_8),
                    icon = Icons.Default.SettingsBackupRestore,
                    iconColor = Sky600,
                    checked = settings.showBackupRestoreDrawer,
                    onCheckedChange = { applyAndSave(settings.copy(showBackupRestoreDrawer = it)) },
                    testTag = "toggle_backup_drawer",
                )
                HorizontalDivider(color = Slate100)

                FeatureToggleItem(
                    title = stringResource(R.string.appsettings_app_settings_main_19),
                    description = stringResource(R.string.appsettings_app_settings_main_6),
                    icon = Icons.Default.Print,
                    iconColor = Teal600,
                    checked = settings.showPrinterDrawer,
                    onCheckedChange = { applyAndSave(settings.copy(showPrinterDrawer = it)) },
                    testTag = "toggle_printer_drawer",
                )
                HorizontalDivider(color = Slate100)

                FeatureToggleItem(
                    title = stringResource(R.string.appsettings_app_settings_main_33),
                    description = stringResource(R.string.appsettings_app_settings_main_14),
                    icon = Icons.Default.PointOfSale,
                    iconColor = Sky600,
                    checked = settings.showShiftsDrawer,
                    onCheckedChange = { applyAndSave(settings.copy(showShiftsDrawer = it)) },
                    testTag = "toggle_shifts_drawer",
                )
            }
        }
    }
}
