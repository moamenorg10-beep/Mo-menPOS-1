package com.moamen.pos.ui.screens.inventory

/** إجراءات قائمة «المزيد» في شريط المخزون. */
internal class InventoryMenuActions(
    val onWasteLog: () -> Unit,
    val onExport: () -> Unit,
    val onImport: () -> Unit,
    val onStockCount: () -> Unit,
    val onReorder: () -> Unit,
    val onAudit: () -> Unit,
)
