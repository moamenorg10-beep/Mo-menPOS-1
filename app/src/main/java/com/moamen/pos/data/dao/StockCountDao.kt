package com.moamen.pos.data.dao

import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.moamen.pos.data.model.AuditAction
import com.moamen.pos.data.model.AuditEntity
import com.moamen.pos.data.model.CountApproval
import com.moamen.pos.data.model.DocType
import com.moamen.pos.data.model.StockCount
import com.moamen.pos.data.model.StockCountLine
import com.moamen.pos.data.model.StockCountStatus
import com.moamen.pos.data.model.StockItem
import com.moamen.pos.domain.stock.StockCountMath
import kotlinx.coroutines.flow.Flow

/** نوع مرجع حركة التسوية الناتجة من اعتماد الجرد. */
const val REF_STOCK_COUNT = "STOCK_COUNT"

private const val MOVEMENT_ADJUSTMENT = "ADJUSTMENT"

/** مستندات الجرد. جزء من PosDao. */
@Suppress("TooManyFunctions") // استعلامات صغيرة لجدولين ومعها معاملة الاعتماد
interface StockCountDao :
    StockDao,
    AuditDao {
    @Query("SELECT * FROM stock_counts ORDER BY createdAt DESC, id DESC")
    fun observeStockCounts(): Flow<List<StockCount>>

    @Query("SELECT * FROM stock_counts WHERE id = :id")
    suspend fun getStockCount(id: Long): StockCount?

    @Query("SELECT * FROM stock_counts ORDER BY id")
    suspend fun getAllStockCountsSync(): List<StockCount>

    @Query("SELECT * FROM stock_count_lines ORDER BY id")
    suspend fun getAllStockCountLinesSync(): List<StockCountLine>

    @Query("SELECT * FROM stock_count_lines WHERE countId = :countId ORDER BY itemName COLLATE NOCASE, id")
    fun observeStockCountLines(countId: Long): Flow<List<StockCountLine>>

    @Query("SELECT * FROM stock_count_lines WHERE countId = :countId ORDER BY itemName COLLATE NOCASE, id")
    suspend fun getStockCountLines(countId: Long): List<StockCountLine>

    @Query("SELECT * FROM stock_count_lines WHERE countId = :countId AND itemId = :itemId")
    suspend fun getStockCountLine(
        countId: Long,
        itemId: Long,
    ): StockCountLine?

    @Insert
    suspend fun insertStockCountRow(count: StockCount): Long

    @Insert
    suspend fun insertStockCounts(counts: List<StockCount>)

    @Update
    suspend fun updateStockCount(count: StockCount)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertStockCountLine(line: StockCountLine): Long

    @Insert
    suspend fun insertStockCountLines(lines: List<StockCountLine>)

    @Update
    suspend fun updateStockCountLine(line: StockCountLine)

    @Query("DELETE FROM stock_count_lines WHERE countId = :countId AND itemId = :itemId")
    suspend fun deleteStockCountLine(
        countId: Long,
        itemId: Long,
    )

    @Query("DELETE FROM stock_counts WHERE id = :id AND status = 'DRAFT'")
    suspend fun deleteDraftStockCount(id: Long): Int

    @Query("DELETE FROM stock_count_lines")
    suspend fun deleteAllStockCountLines()

    @Query("DELETE FROM stock_counts")
    suspend fun deleteAllStockCounts()

    /**
     * صافي حركة الصنف بعد [asOf]. تسويات الجرد المعتمد تُحسب بتاريخ **جردها** لا بوقت اعتمادها، فجرد قديم
     * اعتُمد متأخراً لا يُعدّ حركة لاحقة لجرد أحدث منه.
     */
    @Query(
        "SELECT COALESCE(SUM(m.qtyDelta), 0) FROM stock_movements m WHERE m.itemId = :itemId AND m.deletedAt IS NULL " +
            "AND (CASE WHEN m.refType = 'STOCK_COUNT' " +
            "THEN COALESCE((SELECT c.countDate FROM stock_counts c WHERE c.id = m.refId), m.createdAt) " +
            "ELSE m.createdAt END) > :asOf",
    )
    suspend fun netStockDeltaAfter(
        itemId: Long,
        asOf: Long,
    ): Long

    @Query(
        "SELECT COUNT(*) FROM stock_count_lines l JOIN stock_counts c ON c.id = l.countId " +
            "WHERE l.itemId = :itemId AND l.actualQty IS NOT NULL AND c.status = 'APPROVED' " +
            "AND c.id != :countId AND c.countDate >= :asOf",
    )
    suspend fun countApprovedCountsSince(
        itemId: Long,
        asOf: Long,
        countId: Long,
    ): Int

    /** المتوقع من الصنف عند تاريخ الجرد. */
    @Transaction
    suspend fun expectedStockAt(
        item: StockItem,
        asOf: Long,
    ): Long = StockCountMath.expectedAt(item.stockQuantity, netStockDeltaAfter(item.id, asOf))

    /** ينشئ مسودة جرد برقم متسلسل لهذا الجهاز. */
    @Transaction
    suspend fun createStockCount(
        countDate: Long,
        note: String,
        userId: Long?,
    ): Long {
        val issued = nextNumber(DocType.STOCK_COUNT)
        return insertStockCountRow(
            StockCount(
                countNumber = issued.number,
                deviceId = issued.deviceId,
                seq = issued.seq,
                branchId = issued.branchId,
                countDate = countDate,
                userId = userId,
                userName = userId?.let { getUserDisplayNameForAudit(it) }.orEmpty(),
                note = note.trim(),
            ),
        )
    }

    /** يضيف [delta] للكمية المعدودة (مسح متكرر)، وينشئ السطر إن لم يوجد. false لمستند غير مسودة أو صنف غير موجود. */
    @Transaction
    suspend fun addCountedQty(
        countId: Long,
        itemId: Long,
        delta: Long,
    ): Boolean {
        val line = ensureCountLine(countId, itemId)
        val total = line?.let { (it.actualQty ?: 0L) + delta }
        val success = line != null && total != null && total >= 0L
        if (success) {
            line?.let { current -> total?.let { updateStockCountLine(current.copy(actualQty = it)) } }
        }
        return success
    }

    /** يضبط الكمية المعدودة؛ null = لم تُعدّ. */
    @Transaction
    suspend fun setCountedQty(
        countId: Long,
        itemId: Long,
        actual: Long?,
    ): Boolean {
        val valid = actual == null || actual >= 0L
        val line = if (valid) ensureCountLine(countId, itemId) else null
        if (line != null) updateStockCountLine(line.copy(actualQty = actual))
        return line != null
    }

    /** سطر الصنف في مسودة، يُنشأ بلا كمية معدودة إن غاب. */
    @Transaction
    suspend fun ensureCountLine(
        countId: Long,
        itemId: Long,
    ): StockCountLine? {
        val count = getStockCount(countId)?.takeIf { it.status == StockCountStatus.DRAFT }
        val existing = count?.let { getStockCountLine(it.id, itemId) }
        val item = if (existing == null) getStockItemById(itemId)?.takeIf { it.deletedAt == null } else null
        if (count != null && existing == null && item != null) {
            insertStockCountLine(
                StockCountLine(
                    countId = count.id,
                    itemId = item.id,
                    itemName = item.name,
                    unit = item.unit,
                    unitCostMilli = item.costPerUnitMilli,
                ),
            )
        }
        return if (count == null) null else existing ?: getStockCountLine(count.id, itemId)
    }

    /**
     * يعتمد المسودة: يثبّت المتوقع والتكلفة لكل سطر معدود، ويطبّق الفرق (الفعلي − المتوقع) على الرصيد الحالي
     * كحركة `ADJUSTMENT`، ويسجّل التدقيق. كله في معاملة واحدة، وأي فشل يتراجع عنه بالكامل.
     */
    @Transaction
    suspend fun approveStockCount(
        countId: Long,
        userId: Long?,
    ): CountApproval {
        val count = getStockCount(countId)?.takeIf { it.status == StockCountStatus.DRAFT }
        val counted = count?.let { getStockCountLines(it.id).filter { line -> line.actualQty != null } }.orEmpty()
        val items = counted.associate { it.itemId to getStockItemById(it.itemId)?.takeIf { item -> item.deletedAt == null } }
        val missing = counted.filter { items[it.itemId] == null }.map { it.itemName }
        val conflicting =
            counted
                .filter { countApprovedCountsSince(it.itemId, count?.countDate ?: 0L, countId) > 0 }
                .map { it.itemName }
        return when {
            count == null -> {
                CountApproval.NotDraft
            }

            counted.isEmpty() -> {
                CountApproval.NothingCounted
            }

            missing.isNotEmpty() -> {
                CountApproval.ItemsMissing(missing)
            }

            conflicting.isNotEmpty() -> {
                CountApproval.NewerCountExists(conflicting)
            }

            else -> {
                var adjusted = 0
                for (line in counted) {
                    val item = checkNotNull(items[line.itemId])
                    val expected = expectedStockAt(item, count.countDate)
                    updateStockCountLine(line.copy(expectedQty = expected, unitCostMilli = item.costPerUnitMilli))
                    val delta = checkNotNull(line.actualQty) - expected
                    if (delta != 0L) {
                        check(applyCountAdjustment(count, item.id, delta, userId)) { "stock_count_adjustment_failed" }
                        adjusted++
                    }
                }
                updateStockCount(
                    count.copy(status = StockCountStatus.APPROVED, approvedAt = System.currentTimeMillis(), approvedBy = userId),
                )
                logAudit(
                    action = AuditAction.STOCK_COUNT_APPROVE,
                    entityType = AuditEntity.STOCK_COUNT,
                    entityId = count.id,
                    userId = userId,
                    after = adjusted.toString(),
                    details = count.countNumber,
                )
                CountApproval.Approved(adjusted)
            }
        }
    }

    private suspend fun applyCountAdjustment(
        count: StockCount,
        itemId: Long,
        delta: Long,
        userId: Long?,
    ): Boolean =
        if (delta > 0L) {
            stockIn(itemId, delta, null, MOVEMENT_ADJUSTMENT, REF_STOCK_COUNT, count.id, note = count.countNumber, userId = userId)
        } else {
            stockOut(
                itemId,
                -delta,
                MOVEMENT_ADJUSTMENT,
                REF_STOCK_COUNT,
                count.id,
                allowNegative = true,
                note = count.countNumber,
                userId = userId,
            )
        }
}
