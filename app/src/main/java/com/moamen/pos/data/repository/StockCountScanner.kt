package com.moamen.pos.data.repository

import com.moamen.pos.data.dao.PosDao
import com.moamen.pos.data.model.StockItem

private const val ONE_UNIT = 1000L

internal sealed interface StockCountScanState {
    data object NotDraft : StockCountScanState

    data object NotFound : StockCountScanState

    data class Found(
        val item: StockItem,
        val step: Long,
    ) : StockCountScanState
}

internal suspend fun resolvedStockCountScanTarget(
    dao: PosDao,
    code: String,
): StockCountScanState {
    var step = ONE_UNIT
    var item = dao.getStockItemByBarcode(code)
    if (item == null) {
        val conversion = dao.getUnitConversionByBarcode(code)
        item = conversion?.let { dao.getStockItemById(it.stockItemId) }
        if (conversion != null) step = conversion.conversionFactor
    }
    if (item == null) item = dao.getProductByBarcode(code)?.stockItemId?.let { dao.getStockItemById(it) }
    val found = item?.takeIf { it.deletedAt == null }
    return found?.let { StockCountScanState.Found(it, step) } ?: StockCountScanState.NotFound
}
