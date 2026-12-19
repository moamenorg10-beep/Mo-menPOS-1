package com.moamen.pos.data.dao

import androidx.room.Transaction
import com.moamen.pos.data.model.StockCount
import com.moamen.pos.data.model.StockCountApproval
import com.moamen.pos.data.model.StockCountLine
import com.moamen.pos.data.model.StockCountStatus
import com.moamen.pos.domain.stock.CountLine
import com.moamen.pos.domain.stock.StockCountMath

/**
 * عمليات الجرد المركبة (معاملة واحدة لكل عملية). ليست `@Dao` بنفسها بل جزء من `PosDao`، على نمط `TaxRateTransactions`.
 */
interface StockCountTransactions :
    StockCountDao,
    StockDao {
    /** ينشئ مستنداً ويأخذ لقطة المتوقع لكل صنف عند [countDate]؛ يعيد رقم المستند. */
    @Transaction
    suspend fun createStockCount(
        countDate: Long,
        note: String,
        userId: Long?,
    ): Long {
        val countId = insertStockCount(StockCount(countDate = countDate, note = note.trim(), userId = userId))
        val lines = expectedSnapshotAt(countDate).map { StockCountLine(countId = countId, itemId = it.itemId, expectedQty = it.expected) }
        insertStockCountLines(lines)
        return countId
    }

    /**
     * يعتمد مستنداً: لكل سطر معدود بفرق (المعدود − المتوقع عند تاريخ الجرد) تُسجَّل حركة `ADJUSTMENT` على الرصيد **الحالي**
     * (دخول للزيادة وخروج للنقص مع السماح بالسالب، فالجرد هو الحقيقة). الأسطر غير المعدودة لا تُسوّى.
     * يعيد null إن كان المستند غير موجود أو غير مسودة (اعتماد مكرر لا يضاعف التسويات).
     */
    @Transaction
    suspend fun approveStockCount(
        countId: Long,
        userId: Long?,
        now: Long,
    ): StockCountApproval? {
        val count = getStockCount(countId)
        if (count == null || count.status != StockCountStatus.DRAFT) return null
        val lines = getStockCountLines(countId)
        val counted = lines.mapNotNull { line -> line.countedQty?.let { CountLine(line.itemId, line.expectedQty, it) } }
        var adjusted = 0
        var failed = 0
        for (adjustment in StockCountMath.adjustments(counted)) {
            val ok =
                if (adjustment.delta > 0L) {
                    stockIn(
                        itemId = adjustment.itemId,
                        qty = adjustment.delta,
                        unitCost = null,
                        type = ADJUSTMENT,
                        refType = STOCK_COUNT_REF,
                        refId = countId,
                        userId = userId,
                    )
                } else {
                    stockOut(
                        itemId = adjustment.itemId,
                        qty = -adjustment.delta,
                        type = ADJUSTMENT,
                        refType = STOCK_COUNT_REF,
                        refId = countId,
                        allowNegative = true,
                        userId = userId,
                    )
                }
            if (ok) adjusted++ else failed++
        }
        finishStockCount(countId, StockCountStatus.APPROVED, now)
        return StockCountApproval(adjusted, failed, lines.size - counted.size)
    }

    private companion object {
        const val ADJUSTMENT = "ADJUSTMENT"
        const val STOCK_COUNT_REF = "STOCK_COUNT"
    }
}
