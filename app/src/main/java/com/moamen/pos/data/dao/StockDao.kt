package com.moamen.pos.data.dao

import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.moamen.pos.data.StockCategories
import com.moamen.pos.data.StockMath
import com.moamen.pos.data.model.CashCategory
import com.moamen.pos.data.model.CashTransaction
import com.moamen.pos.data.model.CashTxType
import com.moamen.pos.data.model.StockBatch
import com.moamen.pos.data.model.StockItem
import com.moamen.pos.data.model.StockMovement
import com.moamen.pos.data.model.WasteRow
import com.moamen.pos.util.Money
import kotlinx.coroutines.flow.Flow

/** المخزون والمكونات والحركات والدفعات والهدر والجرد. جزء من PosDao (خطة التقسيم، المرحلة 3.1). */
interface StockDao : ExpenseCashDao {
    // --- Stock Items / Ingredients ---
    @Query("SELECT * FROM stock_items ORDER BY name ASC")
    fun getAllStockItems(): Flow<List<StockItem>>

    @Query("SELECT * FROM stock_items ORDER BY name ASC")
    fun getAllIngredients(): Flow<List<StockItem>>

    @Query("SELECT * FROM stock_items ORDER BY name ASC")
    suspend fun getAllIngredientsSync(): List<StockItem>

    @Query("SELECT * FROM stock_items WHERE id = :id")
    suspend fun getIngredientById(id: Long): StockItem?

    @Query("SELECT * FROM stock_items WHERE id = :id")
    suspend fun getStockItemById(id: Long): StockItem?

    @Query("SELECT * FROM stock_items WHERE stockQuantity <= minStockAlert ORDER BY stockQuantity ASC")
    fun getLowStockIngredients(): Flow<List<StockItem>>

    // RESTORE ONLY — إدراج خام بعد مسح الجداول. ممنوع استخدامه خارج restoreFullDatabase.
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun restoreStockItemRows(items: List<StockItem>): List<Long>

    // GATEWAY ONLY
    @Update
    suspend fun writeStockItemFromGateway(ingredient: StockItem)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertStockItemNew(item: StockItem): Long

    /** التصنيفات المستعملة فعلاً (غير الفارغة)، لقوائم الاختيار والتقارير. */
    @Query("SELECT DISTINCT category FROM stock_items WHERE category != '' AND deletedAt IS NULL ORDER BY category COLLATE NOCASE ASC")
    fun getStockCategories(): Flow<List<String>>

    @Query("SELECT DISTINCT category FROM stock_items WHERE category != '' AND deletedAt IS NULL ORDER BY category COLLATE NOCASE ASC")
    suspend fun getStockCategoriesSync(): List<String>

    @Query("SELECT category FROM stock_items WHERE category = :clean COLLATE NOCASE AND deletedAt IS NULL LIMIT 1")
    suspend fun findStockCategorySpelling(clean: String): String?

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

    @Query("SELECT COUNT(*) FROM product_variants WHERE stockItemId = :itemId OR linkedStockItemId = :itemId")
    suspend fun countVariantsUsingStockItem(itemId: Long): Int

    @Query("SELECT COUNT(*) FROM products WHERE stockItemId = :itemId")
    suspend fun countProductsUsingStockItem(itemId: Long): Int

    @Query("SELECT COUNT(*) FROM product_addons WHERE linkedStockItemId = :itemId")
    suspend fun countAddonsUsingStockItem(itemId: Long): Int

    @Query("SELECT COUNT(*) FROM variant_recipes WHERE stockItemId = :itemId")
    suspend fun countVariantRecipesForIngredient(itemId: Long): Int

    @Query("SELECT COUNT(*) FROM recipes WHERE stockItemId = :id")
    suspend fun countRecipesForIngredient(id: Long): Int

    @Query("SELECT COUNT(*) FROM purchase_items WHERE stockItemId = :id")
    suspend fun countPurchaseItemsForIngredient(id: Long): Int

    @Query("SELECT COUNT(*) FROM order_item_ingredients WHERE stockItemId = :id")
    suspend fun countHistoricalOrderItemsForIngredient(id: Long): Int

    @Query("DELETE FROM stock_items WHERE id = :id")
    suspend fun deleteIngredientRow(id: Long)

    @Query("DELETE FROM recipes WHERE stockItemId = :ingredientId")
    suspend fun deleteRecipesForIngredient(ingredientId: Long)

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
    suspend fun deleteIngredientIfUnused(id: Long): Boolean {
        val ingredient = getIngredientById(id) ?: return false
        if (ingredient.stockQuantity != 0L ||
            countRecipesForIngredient(id) > 0 || countPurchaseItemsForIngredient(id) > 0 ||
            countHistoricalOrderItemsForIngredient(id) > 0
        ) {
            return false
        }

        deleteIngredientRow(id)
        return true
    }

    @Query("DELETE FROM stock_items")
    suspend fun deleteAllStockItems()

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

    @Query(
        """
        SELECT m.id AS id, m.itemId AS itemId, s.name AS itemName, s.unit AS unit,
               m.qtyDelta AS qtyDelta, m.unitCostMilli AS unitCostMilli, m.note AS note,
               m.userId AS userId, m.createdAt AS createdAt
        FROM stock_movements m
        INNER JOIN stock_items s ON s.id = m.itemId
        WHERE m.type = 'WASTE' AND m.createdAt BETWEEN :fromMs AND :toMs
        ORDER BY m.createdAt DESC, m.id DESC
    """,
    )
    suspend fun getWasteRows(
        fromMs: Long,
        toMs: Long,
    ): List<WasteRow>

    @Query("SELECT COUNT(*) FROM stock_movements WHERE itemId = :id AND type != 'OPENING'")
    suspend fun countNonOpeningMovements(id: Long): Int

    @Query("DELETE FROM stock_movements WHERE itemId = :id")
    suspend fun deleteMovementsForItem(id: Long)

    @Query("DELETE FROM stock_batches WHERE itemId = :id")
    suspend fun deleteBatchesForItem(id: Long)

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

    @Query("SELECT * FROM stock_movements WHERE refType = 'PURCHASE_INVOICE' AND refId = :invoiceId AND type = 'PURCHASE_RETURN'")
    suspend fun getPurchaseReturnMovements(invoiceId: Long): List<StockMovement>

    /** كل حركات مرتجع المشتريات (لتقارير الفترة): تحمل وقت التنفيذ الفعلي لكل مرتجع. استعلام قراءة فقط بدون أي تغيير في المخطط. */
    @Query("SELECT * FROM stock_movements WHERE refType = 'PURCHASE_INVOICE' AND type = 'PURCHASE_RETURN' ORDER BY createdAt ASC, id ASC")
    fun observeAllPurchaseReturnMovements(): Flow<List<StockMovement>>

    @Insert
    suspend fun insertStockMovementRow(movement: StockMovement): Long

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

    @Insert
    suspend fun insertStockBatch(batch: StockBatch): Long

    @Query(
        "SELECT * FROM stock_batches WHERE itemId = :itemId AND qtyRemaining > 0 ORDER BY CASE WHEN expiryDate='' THEN 1 ELSE 0 END, expiryDate ASC, receivedAt ASC",
    )
    suspend fun getBatchesForItem(itemId: Long): List<StockBatch>

    @Query(
        """SELECT COALESCE(SUM(qtyRemaining), 0) FROM stock_batches
              WHERE itemId = :itemId AND (expiryDate = '' OR expiryDate >= :today)""",
    )
    suspend fun getUsableBatchQty(
        itemId: Long,
        today: String,
    ): Long

    @Query(
        """SELECT * FROM stock_batches
              WHERE qtyRemaining > 0 AND expiryDate != '' AND expiryDate <= :untilDate
              ORDER BY expiryDate ASC""",
    )
    fun getBatchesExpiringBefore(untilDate: String): Flow<List<StockBatch>>

    @Query("SELECT * FROM stock_movements ORDER BY id ASC")
    suspend fun getAllStockMovementsSync(): List<StockMovement>

    @Query("SELECT * FROM stock_batches ORDER BY id ASC")
    suspend fun getAllStockBatchesSync(): List<StockBatch>

    @Query("DELETE FROM stock_movements")
    suspend fun deleteAllStockMovements()

    @Query("DELETE FROM stock_batches")
    suspend fun deleteAllStockBatches()

    // RESTORE ONLY
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun restoreStockMovementRows(rows: List<StockMovement>): List<Long>

    // RESTORE ONLY
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun restoreStockBatchRows(rows: List<StockBatch>): List<Long>

    @Query("SELECT * FROM stock_movements WHERE itemId = :itemId ORDER BY id ASC")
    suspend fun getMovementsForItem(itemId: Long): List<StockMovement>

    @Query("SELECT * FROM stock_batches WHERE itemId = :itemId ORDER BY id ASC")
    suspend fun getAllBatchesForItem(itemId: Long): List<StockBatch>

    @Query("SELECT COALESCE(SUM(qtyDelta), 0) FROM stock_movements WHERE itemId = :itemId")
    suspend fun sumMovementDelta(itemId: Long): Long

    @Query("SELECT COALESCE(SUM(qtyRemaining), 0) FROM stock_batches WHERE itemId = :itemId")
    suspend fun sumBatchRemaining(itemId: Long): Long

    @Query("UPDATE stock_batches SET qtyRemaining = :qty WHERE id = :batchId")
    suspend fun updateBatchQuantity(
        batchId: Long,
        qty: Long,
    )

    @Query(
        """
        SELECT * FROM stock_movements 
        WHERE refType = 'ORDER' AND refId = :orderId AND itemId = :itemId 
          AND type = 'SALE' AND batchId IS NOT NULL 
        ORDER BY id ASC
    """,
    )
    suspend fun getSaleMovementsForOrderItem(
        orderId: Long,
        itemId: Long,
    ): List<StockMovement>

    @Query(
        """SELECT * FROM stock_movements
              WHERE refType = 'RETURN' AND itemId = :itemId AND batchId IS NOT NULL
                AND refId IN (SELECT id FROM return_transactions WHERE orderId = :orderId)
              ORDER BY id ASC""",
    )
    suspend fun getReturnMovementsForOrderItem(
        orderId: Long,
        itemId: Long,
    ): List<StockMovement>

    @Query("UPDATE stock_batches SET qtyRemaining = qtyRemaining + :qty WHERE id = :batchId")
    suspend fun addToBatch(
        batchId: Long,
        qty: Long,
    )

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
