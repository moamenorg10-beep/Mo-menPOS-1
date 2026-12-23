package com.moamen.pos.ui.screens.inventory

import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.moamen.pos.R
import com.moamen.pos.ui.icons.CheckCircle
import com.moamen.pos.ui.icons.FileDownload
import com.moamen.pos.ui.icons.FileUpload
import com.moamen.pos.ui.icons.History
import com.moamen.pos.ui.icons.Inventory
import com.moamen.pos.ui.icons.ShoppingCart

internal class InventoryMenuActions(
    val onWasteLog: () -> Unit,
    val onExport: () -> Unit,
    val onImport: () -> Unit,
    val onStockCount: () -> Unit,
    val onReorder: () -> Unit,
    val onAudit: () -> Unit,
)

/** قائمة «المزيد» في شريط المخزون: كل إجراء باسمه بدل صف أيقونات يضغط العنوان. */
@Composable
internal fun InventoryOverflowMenu(
    showStockCount: Boolean,
    showReorder: Boolean,
    actions: InventoryMenuActions,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }

    val close = { expanded = false }

    Box {
        IconButton(onClick = { expanded = true }, modifier = Modifier.testTag("inventory_more_button")) {
            Icon(Icons.Default.MoreVert, contentDescription = stringResource(R.string.inventory_more_actions), tint = Color.White)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            if (showStockCount) {
                OverflowItem(R.string.sc_title, Icons.Default.Inventory, "inventory_stock_count_button", close, actions.onStockCount)
            }
            if (showReorder) {
                OverflowItem(R.string.ro_title, Icons.Default.ShoppingCart, "inventory_reorder_button", close, actions.onReorder)
            }
            OverflowItem(R.string.inventory_top_bar_2, Icons.Default.History, "inventory_waste_log_button", close, actions.onWasteLog)
            OverflowItem(R.string.common_19, Icons.Default.FileDownload, "inventory_import_button", close, actions.onImport)
            OverflowItem(R.string.common_26, Icons.Default.FileUpload, "inventory_export_button", close, actions.onExport)
            OverflowItem(R.string.inventory_top_bar_3, Icons.Default.CheckCircle, "inventory_audit_button", close, actions.onAudit)
        }
    }
}

@Composable
private fun OverflowItem(
    label: Int,
    icon: ImageVector,
    tag: String,
    close: () -> Unit,
    action: () -> Unit,
) {
    DropdownMenuItem(
        text = { Text(stringResource(label)) },
        leadingIcon = { Icon(icon, contentDescription = null) },
        onClick = {
            close()
            action()
        },
        modifier = Modifier.testTag(tag),
    )
}
