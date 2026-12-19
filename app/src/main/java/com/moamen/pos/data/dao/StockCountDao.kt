package com.moamen.pos.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.moamen.pos.data.model.StockCount
import com.moamen.pos.data.model.StockCountExpectedRow
import com.moamen.pos.data.model.StockCountLine
import com.moamen.pos.data.model.StockCountRow
import kotlinx.coroutines.flow.Flow

/** استعلامات مستندات الجرد (المرحلة 5أ)؛ العمليات المركبة في [StockCountTransactions]. */
@Dao
interface StockCountDao {
    @Insert
    suspend fun insertStockCount(count: StockCount): Long

    @Insert
    suspend fun insertStockCountLines(lines: List<StockCountLine>)

    @Query("SELECT * FROM stock_counts ORDER BY createdAt DESC, id DESC")
    fun observeStockCounts(): Flow<List<StockCount>>

    @Query("SELECT * FROM stock_counts WHERE id = :id")
    suspend fun getStockCount(id: Long): StockCount?

    @Query("SELECT * FROM stock_count_lines WHERE countId = :countId ORDER BY id")
    suspend fun getStockCountLines(countId: Long): List<StockCountLine>

    @Query(
        "SELECT l.id AS lineId, l.itemId AS itemId, s.name AS itemName, s.unit AS unit, " +
            "l.expectedQty AS expectedQty, l.countedQty AS countedQty " +
            "FROM stock_count_lines l INNER JOIN stock_items s ON s.id = l.itemId " +
            "WHERE l.countId = :countId ORDER BY s.name, l.id",
    )
    fun observeStockCountRows(countId: Long): Flow<List<StockCountRow>>

    /** يسجّل المعدود لسطر في مستند ما زال مسودة فقط؛ يعيد عدد الأسطر المحدَّثة (0 = مستند معتمد أو ملغى أو سطر غير موجود). */
    @Query(
        "UPDATE stock_count_lines SET countedQty = :qty WHERE id = :lineId " +
            "AND countId IN (SELECT id FROM stock_counts WHERE status = 'DRAFT')",
    )
    suspend fun setCountedQty(
        lineId: Long,
        qty: Long?,
    ): Int

    /** ينقل المستند من مسودة إلى [status]؛ يعيد 1 عند النجاح و0 إن لم يكن مسودة. */
    @Query("UPDATE stock_counts SET status = :status, approvedAt = :at WHERE id = :id AND status = 'DRAFT'")
    suspend fun finishStockCount(
        id: Long,
        status: String,
        at: Long?,
    ): Int

    /**
     * المتوقع لكل صنف غير محذوف عند [asOf]: آخر رصيد في دفتر الحركات حتى هذه اللحظة (والأعلى رقماً عند تساوي الوقت)،
     * وصنف لا حركات له إطلاقاً (رصيد ابتدائي بلا دفتر) يُؤخذ رصيده الحالي، وصنف أنشئ بعد التاريخ يُحسب صفراً.
     */
    @Query(
        "SELECT s.id AS itemId, COALESCE(" +
            "(SELECT m.balanceAfter FROM stock_movements m WHERE m.itemId = s.id AND m.createdAt <= :asOf " +
            "ORDER BY m.createdAt DESC, m.id DESC LIMIT 1), " +
            "CASE WHEN EXISTS (SELECT 1 FROM stock_movements m2 WHERE m2.itemId = s.id) THEN 0 ELSE s.stockQuantity END" +
            ") AS expected " +
            "FROM stock_items s WHERE s.deletedAt IS NULL ORDER BY s.id",
    )
    suspend fun expectedSnapshotAt(asOf: Long): List<StockCountExpectedRow>
}
