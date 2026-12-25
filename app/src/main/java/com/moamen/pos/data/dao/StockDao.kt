package com.moamen.pos.data.dao

import androidx.room.Transaction
import com.moamen.pos.data.StockCategories
import com.moamen.pos.data.StockMath
import com.moamen.pos.data.model.CashCategory
import com.moamen.pos.data.model.CashTransaction
import com.moamen.pos.data.model.CashTxType
import com.moamen.pos.data.model.StockBatch
import com.moamen.pos.data.model.StockItem
import com.moamen.pos.data.model.StockMovement
import com.moamen.pos.util.Money

/** المخزون والمكونات والحركات والدفعات والهدر والجرد. جزء من PosDao (خطة التقسيم، المرحلة 3.1). */
interface StockDao : StockQueriesDao {
    /** المدخل منظَّفاً وبتهجئة التصنيف القائم إن وُجد (توحيد الحالة). */
    suspend fun canonicalStockCategory(raw: String): String {
        val clean = StockCategories.clean(raw)
        if (clean.isEmpty()) return ""
        return findStockCategorySpelling(clean) ?: clean
    }

    @Transaction
    suspend fun createStockItemWithOpening(
        item: StockItem,
        openingQty: Long,
        batchNumber: String = "",
        expiryDate: String = "",
    ): Long {
        val id =
            insertStockItemNew(
                item.copy(id = 0L, stockQuantity = 0L, category = canonicalStockCategory(item.category)),
            )
        if (openingQty > 0L) {
            val ok = stockIn(id, openingQty, item.costPerUnitMilli, "OPENING", "MANUAL", 0L, batchNumber, expiryDate)
            check(ok) { "opening_stock_failed" }
        }
        return id
    }

    @Transaction
    suspend fun forceDeleteIngredient(id: Long): Boolean {
        if (countHistoricalOrderItemsForIngredient(id) > 0 || countPurchaseItemsForIngredient(id) > 0 ||
            countProductsUsingStockItem(id) > 0 || countAddonsUsingStockItem(id) > 0 ||
            countVariantsUsingStockItem(id) > 0 || countVariantRecipesForIngredient(id) > 0
        ) {
            return false
        }
        deleteRecipesForIngredient(id)
        deleteIngredientRow(id)
        return true
    }

    @Transaction
    suspend fun receiveStockItem(
        id: Long,
        quantity: Long,
        totalCost: Long,
        isCashPaid: Boolean = true,
    ): Boolean {
        if (quantity <= 0L || totalCost < 0L) return false
        val item = getStockItemById(id) ?: return false
        val unitCost = Money.unitCostFromTotal(totalCost, quantity)
        if (!stockIn(id, quantity, unitCost, "PURCHASE", "MANUAL", 0L)) return false
        if (totalCost > 0L && isCashPaid) {
            insertCashTransaction(
                CashTransaction(
                    type = CashTxType.OUT,
                    amount = totalCost,
                    reason = "توريد وإعادة تموين: ${item.name}",
                    timestamp = System.currentTimeMillis(),
                    category = CashCategory.MANUAL,
                    refId = 0L,
                ),
            )
        }
        return true
    }

    /** يضبط الرصيد على القيمة الفعلية عبر البوابة. */
    @Transaction
    suspend fun reconcileStock(
        itemId: Long,
        actualQty: Long,
        type: String = "ADJUSTMENT",
        note: String = "",
        userId: Long? = null,
    ): Boolean {
        if (actualQty < 0L) return false
        val item = getStockItemById(itemId) ?: return false
        val diff = actualQty - item.stockQuantity
        return when {
            diff == 0L -> true
            diff > 0L -> stockIn(itemId, diff, null, type, "MANUAL", 0L, note = note, userId = userId)
            else -> stockOut(itemId, -diff, type, "MANUAL", 0L, allowNegative = true, note = note, userId = userId)
        }
    }

    @Transaction
    suspend fun recordWaste(
        itemId: Long,
        qty: Long,
        note: String = "",
        userId: Long? = null,
    ): Boolean {
        if (qty <= 0L) return false
        return stockOut(itemId, qty, "WASTE", "MANUAL", 0L, allowNegative = false, note = note, userId = userId)
    }

    @Transaction
    suspend fun deleteStockItemIfUnused(id: Long): Boolean {
        getStockItemById(id) ?: return false
        if (countRecipesForIngredient(id) > 0 || countPurchaseItemsForIngredient(id) > 0 ||
            countHistoricalOrderItemsForIngredient(id) > 0 || countNonOpeningMovements(id) > 0 ||
            countVariantRecipesForIngredient(id) > 0 || countVariantsUsingStockItem(id) > 0 ||
            countProductsUsingStockItem(id) > 0 || countAddonsUsingStockItem(id) > 0
        ) {
            return false
        }
        deleteMovementsForItem(id)
        deleteBatchesForItem(id)
        deleteIngredientRow(id)
        return true
    }

    /** كل حركة مخزون تُختم بهوية الجهاز والفرع (المرحلة 5-د) ما لم تحملها أصلاً. */
    @Transaction
    suspend fun insertStockMovement(movement: StockMovement): Long {
        val origin = currentOrigin()
        return insertStockMovementRow(
            movement.copy(
                deviceId = movement.deviceId ?: origin.deviceId,
                branchId = movement.branchId ?: origin.branchId,
            ),
        )
    }

    @Transaction
    suspend fun restockToStock(
        itemId: Long,
        qty: Long,
        type: String,
        refType: String,
        refId: Long,
        orderId: Long,
    ): Boolean {
        val item = getStockItemById(itemId) ?: return false
        if (item.trackingMode != "BATCH") return stockIn(itemId, qty, null, type, refType, refId)

        // المتاح للإرجاع لكل دفعة = اللي اتباع منها - اللي اترجع قبل كده في مرتجعات نفس الفاتورة
        val room = LinkedHashMap<Long, Long>()
        for (m in getSaleMovementsForOrderItem(orderId, itemId)) {
            val b = m.batchId ?: continue
            room[b] = (room[b] ?: 0L) + (-m.qtyDelta)
        }
        for (m in getReturnMovementsForOrderItem(orderId, itemId)) {
            val b = m.batchId ?: continue
            room[b] = (room[b] ?: 0L) - m.qtyDelta
        }
        var left = qty
        for ((batchId, avail) in room) {
            if (left <= 0L) break
            val give = minOf(left, avail)
            if (give <= 0L) continue
            if (!stockIn(itemId, give, null, type, refType, refId, targetBatchId = batchId)) return false
            left -= give
        }
        // الباقي (بيع كان بدون دفعة): بيدخل كدفعة جديدة عبر stockIn — سلوك مقبول ومقصود
        return left <= 0L || stockIn(itemId, left, null, type, refType, refId)
    }

    /** يعكس أثر كمية مشتراة على متوسط التكلفة. يُستدعى قبل خصم الكمية، ويتركه كما هو إن تعذر حسابه. */
    @Transaction
    suspend fun reverseAverageCost(
        itemId: Long,
        qty: Long,
        unitCost: Long,
    ) {
        val item = getIngredientById(itemId) ?: return
        val cost = Money.reversedAverageUnitCost(item.stockQuantity, item.costPerUnitMilli, qty, unitCost) ?: return
        writeStockItemFromGateway(item.copy(costPerUnitMilli = cost))
    }

    @Transaction
    suspend fun stockIn(
        itemId: Long,
        qty: Long,
        unitCost: Long?,
        type: String,
        refType: String,
        refId: Long,
        batchNumber: String = "",
        expiryDate: String = "",
        targetBatchId: Long? = null,
        note: String = "",
        userId: Long? = null,
    ): Boolean {
        if (qty == 0L) return true
        val ingredient = getIngredientById(itemId) ?: return false
        val currentStock = ingredient.stockQuantity
        val currentCost = ingredient.costPerUnitMilli

        val newUnitCost =
            if (unitCost != null && unitCost >= 0L) {
                Money.weightedAverageUnitCost(
                    currentStockMilli = currentStock,
                    currentCostMilliQirsh = currentCost,
                    receivedQtyMilli = qty,
                    newCostMilliQirsh = unitCost,
                )
            } else {
                currentCost
            }

        val newStock = StockMath.applyDelta(currentStock, qty, true) ?: return false
        writeStockItemFromGateway(ingredient.copy(stockQuantity = newStock, costPerUnitMilli = newUnitCost))

        var batchId: Long? = targetBatchId
        if (targetBatchId != null) {
            addToBatch(targetBatchId, qty)
        } else if (ingredient.trackingMode == "BATCH" || batchNumber.isNotBlank() || expiryDate.isNotBlank()) {
            val batch =
                StockBatch(
                    itemId = itemId,
                    batchNumber = batchNumber,
                    expiryDate = expiryDate,
                    qtyRemaining = qty,
                    unitCostMilli = unitCost ?: currentCost,
                    receivedAt = System.currentTimeMillis(),
                )
            batchId = insertStockBatch(batch)
        }

        val movement =
            StockMovement(
                itemId = itemId,
                type = type,
                qtyDelta = qty,
                unitCostMilli = newUnitCost,
                balanceAfter = newStock,
                refType = refType,
                refId = refId,
                batchId = batchId,
                note = note,
                userId = userId,
                createdAt = System.currentTimeMillis(),
            )
        insertStockMovement(movement)
        return true
    }

    @Transaction
    suspend fun stockOut(
        itemId: Long,
        qty: Long,
        type: String,
        refType: String,
        refId: Long,
        allowNegative: Boolean,
        note: String = "",
        userId: Long? = null,
        skipExpiredBefore: String? = null,
    ): Boolean {
        if (qty == 0L) return true
        val ingredient = getIngredientById(itemId) ?: return false
        val currentStock = ingredient.stockQuantity

        val newStock = StockMath.applyDelta(currentStock, -qty, allowNegative) ?: return false

        if (ingredient.trackingMode == "BATCH") {
            var remainingQtyToDeduct = qty
            val batches =
                getBatchesForItem(itemId).filter {
                    skipExpiredBefore == null || it.expiryDate.isEmpty() || it.expiryDate >= skipExpiredBefore
                }
            for (batch in batches) {
                if (remainingQtyToDeduct <= 0L) break
                val deductFromBatch = minOf(batch.qtyRemaining, remainingQtyToDeduct)
                val newBatchQty = batch.qtyRemaining - deductFromBatch
                updateBatchQuantity(batch.id, newBatchQty)
                remainingQtyToDeduct -= deductFromBatch

                val movement =
                    StockMovement(
                        itemId = itemId,
                        type = type,
                        qtyDelta = -deductFromBatch,
                        unitCostMilli = batch.unitCostMilli,
                        balanceAfter = currentStock - (qty - remainingQtyToDeduct),
                        refType = refType,
                        refId = refId,
                        batchId = batch.id,
                        note = if (note.isNotBlank()) note else "Deducted from batch ${batch.batchNumber}",
                        userId = userId,
                        createdAt = System.currentTimeMillis(),
                    )
                insertStockMovement(movement)
            }
            if (remainingQtyToDeduct > 0L) {
                val movement =
                    StockMovement(
                        itemId = itemId,
                        type = type,
                        qtyDelta = -remainingQtyToDeduct,
                        unitCostMilli = ingredient.costPerUnitMilli,
                        balanceAfter = newStock,
                        refType = refType,
                        refId = refId,
                        batchId = null,
                        note = if (note.isNotBlank()) note else "Unbatched deduction",
                        userId = userId,
                        createdAt = System.currentTimeMillis(),
                    )
                insertStockMovement(movement)
            }
        } else {
            val movement =
                StockMovement(
                    itemId = itemId,
                    type = type,
                    qtyDelta = -qty,
                    unitCostMilli = ingredient.costPerUnitMilli,
                    balanceAfter = newStock,
                    refType = refType,
                    refId = refId,
                    batchId = null,
                    note = note,
                    userId = userId,
                    createdAt = System.currentTimeMillis(),
                )
            insertStockMovement(movement)
        }

        writeStockItemFromGateway(ingredient.copy(stockQuantity = newStock))
        return true
    }
}
