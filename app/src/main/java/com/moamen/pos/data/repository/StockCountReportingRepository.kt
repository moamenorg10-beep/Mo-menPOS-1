package com.moamen.pos.data.repository

import com.moamen.pos.data.dao.PosDao
import com.moamen.pos.data.model.Supplier
import com.moamen.pos.domain.stock.ReorderCandidate
import com.moamen.pos.domain.stock.ReorderPlanner

class StockCountReportingRepository(
    private val dao: PosDao,
) {
    suspend fun expectedFor(countId: Long): Map<Long, Long> {
        val count = dao.getStockCount(countId) ?: return emptyMap()
        val lines = dao.getStockCountLines(countId)
        return lines.associate { line ->
            line.itemId to
                if (count.status == com.moamen.pos.data.model.StockCountStatus.APPROVED) {
                    line.expectedQty
                } else {
                    dao.getStockItemById(line.itemId)?.let { dao.expectedStockAt(it, count.countDate) } ?: line.expectedQty
                }
        }
    }

    suspend fun activeSuppliers(): List<Supplier> =
        dao.getAllSuppliersSync().filter { it.deletedAt == null }.sortedBy { it.name }

    suspend fun reorderGroups(): List<ReorderGroup> {
        val items = dao.getAllIngredientsSync().filter { it.deletedAt == null }.associateBy { it.id }
        val suppliers = dao.getAllSuppliersSync().filter { it.deletedAt == null }.associateBy { it.id }
        val candidates =
            items.values.map {
                ReorderCandidate(it.id, it.supplierId?.takeIf { id -> id in suppliers }, it.preferredQty, it.stockQuantity)
            }
        return ReorderPlanner.plan(candidates).map { order ->
            ReorderGroup(
                supplier = order.supplierId?.let { suppliers[it] },
                entries = order.lines.mapNotNull { line -> items[line.itemId]?.let { ReorderEntry(it, line.required) } },
            )
        }
    }
}
