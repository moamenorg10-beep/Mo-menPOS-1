package com.moamen.pos.data.repository

import com.moamen.pos.data.dao.PosDao
import com.moamen.pos.data.model.StockItem

private const val SEARCH_LIMIT = 20

class StockCountItemsRepository(
    private val dao: PosDao,
) {
    suspend fun addAllItems(countId: Long): Int {
        val existing = dao.getStockCountLines(countId).map { it.itemId }.toSet()
        var added = 0
        for (item in dao.getAllIngredientsSync()) {
            if (item.deletedAt == null && item.id !in existing && dao.ensureCountLine(countId, item.id) != null) added++
        }
        return added
    }

    suspend fun searchItems(query: String): List<StockItem> {
        val normalized = query.trim().lowercase()
        if (normalized.isEmpty()) return emptyList()
        return dao
            .getAllIngredientsSync()
            .filter { it.deletedAt == null && it.name.lowercase().contains(normalized) }
            .take(SEARCH_LIMIT)
    }

    suspend fun addItem(
        countId: Long,
        itemId: Long,
    ): Boolean = dao.ensureCountLine(countId, itemId) != null
}
