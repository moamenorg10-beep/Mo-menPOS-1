package com.moamen.pos.data.repository

import com.moamen.pos.data.dao.PosDao
import com.moamen.pos.data.model.StockCount
import com.moamen.pos.data.model.StockCountApproval
import com.moamen.pos.data.model.StockCountRow
import com.moamen.pos.data.model.StockCountStatus
import kotlinx.coroutines.flow.Flow

/** مستودع مستندات الجرد (المرحلة 5أ): إنشاء بلقطة المتوقع، وتسجيل المعدود، والاعتماد (تسويات) أو الإلغاء. */
class StockCountRepository(
    private val dao: PosDao,
) {
    val counts: Flow<List<StockCount>> = dao.observeStockCounts()

    fun rows(countId: Long): Flow<List<StockCountRow>> = dao.observeStockCountRows(countId)

    suspend fun get(countId: Long): StockCount? = dao.getStockCount(countId)

    suspend fun create(
        countDate: Long,
        note: String,
        userId: Long?,
    ): Long = dao.createStockCount(countDate, note, userId)

    /** false = السطر غير موجود أو مستنده لم يعد مسودة. */
    suspend fun setCounted(
        lineId: Long,
        qtyMilli: Long?,
    ): Boolean = dao.setCountedQty(lineId, qtyMilli) > 0

    /** null = المستند غير موجود أو معتمد/ملغى سابقاً. */
    suspend fun approve(
        countId: Long,
        userId: Long?,
    ): StockCountApproval? = dao.approveStockCount(countId, userId, System.currentTimeMillis())

    suspend fun cancel(countId: Long): Boolean = dao.finishStockCount(countId, StockCountStatus.CANCELLED, null) > 0
}
