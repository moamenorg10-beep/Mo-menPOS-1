package com.moamen.pos.ui.screens.dashboard

import androidx.compose.runtime.Composable
import com.moamen.pos.data.model.ProductView
import com.moamen.pos.data.model.StockItem
import com.moamen.pos.ui.screens.AboutAppDialog
import com.moamen.pos.ui.screens.CancelInvoiceDialog
import com.moamen.pos.ui.screens.EditInvoiceDialog
import com.moamen.pos.ui.screens.HelpSupportDialog
import com.moamen.pos.ui.screens.LicenseActivationDialog
import com.moamen.pos.ui.screens.TaxSettingsDialog
import com.moamen.pos.ui.viewmodel.PosViewModel
import com.moamen.pos.util.AppSettings

@Composable
fun DashboardDialogsHost(
    viewModel: PosViewModel,
    uiState: DashboardScreenState,
    appSettings: AppSettings,
    lowStockItems: List<StockItem>,
    lowStockProducts: List<ProductView>,
    nearExpiryProducts: List<ProductView>,
    onNavigate: (String) -> Unit,
    navigateWithPermission: (String) -> Unit,
) {
    // مركز التنبيهات الذكي
    if (uiState.showAlertsDialog) {
        DashboardAlertsDialog(
            lowStockIngredients = lowStockItems,
            lowStockProducts = lowStockProducts,
            nearExpiryProducts = nearExpiryProducts,
            currencySymbol = appSettings.currencySymbol,
            onNavigate = { route ->
                uiState.showAlertsDialog = false
                navigateWithPermission(route)
            },
            onDismiss = { uiState.showAlertsDialog = false },
        )
    }

    // MPOS Drawer Dialogs
    if (uiState.showCancelInvoiceDialog) {
        CancelInvoiceDialog(
            viewModel = viewModel,
            onDismiss = { uiState.showCancelInvoiceDialog = false },
        )
    }

    if (uiState.showEditInvoiceDialog) {
        EditInvoiceDialog(
            viewModel = viewModel,
            onNavigateToPos = { onNavigate("sales_pos") },
            onNavigateToPurchases = { onNavigate("purchases") },
            onDismiss = { uiState.showEditInvoiceDialog = false },
        )
    }

    if (uiState.showTaxSettingsDialog) {
        TaxSettingsDialog(
            viewModel = viewModel,
            onDismiss = { uiState.showTaxSettingsDialog = false },
        )
    }

    if (uiState.showLicenseDialog) {
        LicenseActivationDialog(onDismiss = { uiState.showLicenseDialog = false })
    }

    if (uiState.showHelpDialog) {
        HelpSupportDialog(onDismiss = { uiState.showHelpDialog = false })
    }

    if (uiState.showAboutDialog) {
        AboutAppDialog(onDismiss = { uiState.showAboutDialog = false })
    }
}
