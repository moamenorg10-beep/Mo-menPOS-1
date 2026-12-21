package com.moamen.pos.ui.screens.inventory

import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.Icons
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.moamen.pos.R
import com.moamen.pos.ui.icons.Print
import com.moamen.pos.ui.screens.reports.ReportPrinting
import com.moamen.pos.ui.screens.reports.StockDocuments
import com.moamen.pos.ui.screens.reports.WarehouseDocText
import com.moamen.pos.ui.screens.reports.WarehouseDocuments
import com.moamen.pos.ui.viewmodel.InventoryViewModel

/**
 * زر طباعة في شريط المخزون (بيظهر لما زر «طباعة مستندات المخزن» مفعّل، المرحلة 8): كشف أرصدة المخزن وكشف النواقص.
 * المستند بيتبني من القوائم الحالية ويتوجّه لمحطة «مستندات المخزن».
 */
@Composable
internal fun InventoryPrintMenu(
    inventoryViewModel: InventoryViewModel,
    currencySymbol: String,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var expanded by rememberSaveable { mutableStateOf(false) }

    fun print(shortagesOnly: Boolean) {
        expanded = false
        val text = WarehouseDocText.of(context)
        val table =
            if (shortagesOnly) {
                StockDocuments.shortages(inventoryViewModel.lowStockItems.value, text)
            } else {
                StockDocuments.stockBalances(inventoryViewModel.stockItems.value, text, currencySymbol)
            }
        val period = text.t(R.string.wh_period_asof, WarehouseDocuments.defaultDate(System.currentTimeMillis()))
        ReportPrinting.launch(context, scope, ReportPrinting.warehouseJob(context, table, period))
    }

    Box {
        IconButton(onClick = { expanded = true }, modifier = Modifier.testTag("inventory_print_menu_button")) {
            Icon(Icons.Default.Print, contentDescription = stringResource(R.string.wh_menu_print), tint = Color.White)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.wh_menu_balances)) },
                onClick = { print(shortagesOnly = false) },
                modifier = Modifier.testTag("inventory_print_balances"),
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.wh_menu_shortages)) },
                onClick = { print(shortagesOnly = true) },
                modifier = Modifier.testTag("inventory_print_shortages"),
            )
        }
    }
}
