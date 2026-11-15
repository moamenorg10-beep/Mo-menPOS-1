package com.moamen.pos.data.dao

import androidx.room.Query
import androidx.room.Transaction
import com.moamen.pos.data.DamagedReportRow
import com.moamen.pos.data.ExpiryBatchRow
import com.moamen.pos.data.ProductMovementRaw
import com.moamen.pos.data.StockItemInfoRow
import com.moamen.pos.data.StockMovementReportRow
import com.moamen.pos.data.StocktakeRow

interface InventoryReportQueries {
    // المخازن (المرحلة 5): كله قراءة فقط. الجرد بالأرصدة الحالية، والصفوف المحذوفة منطقيًا مستبعدة.
    // ------------------------------------------------------------------

    /** كل مواد المخزون غير المحذوفة بأرصدتها الحالية (أساس الجرد بأنواعه). */
    @Query(
        "SELECT id AS itemId, name, unit, category, stockQuantity AS quantity, costPerUnitMilli AS unitCostMilli, " +
            "minStockAlert FROM stock_items WHERE deletedAt IS NULL ORDER BY name COLLATE NOCASE, id",
    )
    suspend fun getStocktakeRows(): List<StocktakeRow>

    /**
     * دفعات المواد ذات تتبع الدفعات (`trackingMode = 'BATCH'`) التي بقي منها رصيد، الأقرب انتهاءً أولًا؛
     * وبلا تاريخ انتهاء في الآخر (يعدّها المُنشئ ولا يعرضها).
     */
    @Query(
        "SELECT b.id AS batchId, b.itemId AS itemId, i.name AS itemName, i.unit AS unit, b.batchNumber AS batchNumber, " +
            "b.expiryDate AS expiryDate, b.qtyRemaining AS quantity, b.unitCostMilli AS unitCostMilli " +
            "FROM stock_batches b INNER JOIN stock_items i ON i.id = b.itemId " +
            "WHERE b.deletedAt IS NULL AND i.deletedAt IS NULL AND i.trackingMode = 'BATCH' AND b.qtyRemaining > 0 " +
            "ORDER BY CASE WHEN b.expiryDate = '' THEN 1 ELSE 0 END, b.expiryDate, i.name COLLATE NOCASE, b.id",
    )
    suspend fun getExpiryBatchRows(): List<ExpiryBatchRow>

    @Query(
        "SELECT id AS itemId, name, unit, category, stockQuantity AS quantity, costPerUnitMilli AS unitCostMilli " +
            "FROM stock_items WHERE id = :itemId AND deletedAt IS NULL LIMIT 1",
    )
    suspend fun getStockItemInfoRow(itemId: Long): StockItemInfoRow?

    /** رصيد المادة قبل [before] = مجموع كل حركاتها السابقة (لا رصيد افتتاحي مخزَّن غير حركة OPENING). */
    @Query(
        "SELECT COALESCE(SUM(qtyDelta), 0) FROM stock_movements " +
            "WHERE itemId = :itemId AND deletedAt IS NULL AND createdAt < :before",
    )
    suspend fun getStockQuantityBefore(
        itemId: Long,
        before: Long,
    ): Long

    @Query(
        "SELECT m.id AS movementId, m.createdAt AS createdAt, m.type AS type, m.qtyDelta AS qtyDelta, " +
            "m.unitCostMilli AS unitCostMilli, m.balanceAfter AS balanceAfter, m.note AS note, u.displayName AS userName " +
            "FROM stock_movements m LEFT JOIN users u ON u.id = m.userId " +
            "WHERE m.itemId = :itemId AND m.deletedAt IS NULL AND m.createdAt BETWEEN :from AND :to " +
            "ORDER BY m.createdAt, m.id",
    )
    suspend fun getStockMovementRows(
        itemId: Long,
        from: Long,
        to: Long,
    ): List<StockMovementReportRow>

    /** لقطة قراءة واحدة متسقة لتقرير «حركة منتج». */
    @Transaction
    suspend fun loadProductMovement(
        itemId: Long,
        from: Long,
        to: Long,
    ): ProductMovementRaw =
        ProductMovementRaw(
            item = getStockItemInfoRow(itemId),
            openingQty = getStockQuantityBefore(itemId, from),
            movements = getStockMovementRows(itemId, from, to),
        )

    /** حركات التالف (`WASTE`) في الفترة، من الأقدم إلى الأحدث. */
    @Query(
        "SELECT m.id AS movementId, m.createdAt AS createdAt, i.name AS itemName, i.unit AS unit, " +
            "m.qtyDelta AS qtyDelta, m.unitCostMilli AS unitCostMilli, m.note AS note, u.displayName AS userName " +
            "FROM stock_movements m INNER JOIN stock_items i ON i.id = m.itemId LEFT JOIN users u ON u.id = m.userId " +
            "WHERE m.type = 'WASTE' AND m.deletedAt IS NULL AND m.createdAt BETWEEN :from AND :to " +
            "ORDER BY m.createdAt, m.id",
    )
    suspend fun getDamagedRows(
        from: Long,
        to: Long,
    ): List<DamagedReportRow>

    // ------------------------------------------------------------------
}
