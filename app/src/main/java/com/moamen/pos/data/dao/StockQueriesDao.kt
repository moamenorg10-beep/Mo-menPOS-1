package com.moamen.pos.data.dao

import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.moamen.pos.data.model.StockBatch
import com.moamen.pos.data.model.StockItem
import com.moamen.pos.data.model.StockMovement
import com.moamen.pos.data.model.WasteRow
import kotlinx.coroutines.flow.Flow

/** استعلامات وإدراجات المخزون المجرّدة (مقتطعة من StockDao دون تغيير). */
interface StockQueriesDao : ExpenseCashDao {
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

    @Query("DELETE FROM stock_items")
    suspend fun deleteAllStockItems()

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

    @Query("SELECT * FROM stock_movements WHERE refType = 'PURCHASE_INVOICE' AND refId = :invoiceId AND type = 'PURCHASE_RETURN'")
    suspend fun getPurchaseReturnMovements(invoiceId: Long): List<StockMovement>

    /** كل حركات مرتجع المشتريات (لتقارير الفترة): تحمل وقت التنفيذ الفعلي لكل مرتجع. استعلام قراءة فقط بدون أي تغيير في المخطط. */
    @Query("SELECT * FROM stock_movements WHERE refType = 'PURCHASE_INVOICE' AND type = 'PURCHASE_RETURN' ORDER BY createdAt ASC, id ASC")
    fun observeAllPurchaseReturnMovements(): Flow<List<StockMovement>>

    @Insert
    suspend fun insertStockMovementRow(movement: StockMovement): Long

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
}
