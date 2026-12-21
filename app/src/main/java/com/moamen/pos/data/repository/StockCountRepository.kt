package com.moamen.pos.data.repository

import com.moamen.pos.data.Barcodes
import com.moamen.pos.data.dao.PosDao
import com.moamen.pos.data.model.CountApproval
import com.moamen.pos.data.model.StockCount
import com.moamen.pos.data.model.StockCountLine
import com.moamen.pos.data.model.StockCountStatus
import com.moamen.pos.data.model.StockItem
import com.moamen.pos.data.model.Supplier
import kotlinx.coroutines.flow.Flow

/** نتيجة مسح باركود داخل مستند جرد. */
sealed class CountScan {
    /** أُضيفت [added] (ميلي-وحدة) إلى [item]، والمجموع المعدود الآن [total]. */
    data class Added(
        val item: StockItem,
        val added: Long,
        val total: Long,
    ) : CountScan()

    data object NotFound : CountScan()

    data object NotDraft : CountScan()
}

/** صنف في تقرير إعادة الطلب: المطلوب بالميلي-وحدة، ومعه ما يلزم للطباعة. */
data class ReorderEntry(
    val item: StockItem,
    val required: Long,
)

/** طلب لمورد واحد ([supplier] null = بلا مورد محدد). */
data class ReorderGroup(
    val supplier: Supplier?,
    val entries: List<ReorderEntry>,
)

/** مستندات الجرد وتقرير إعادة الطلب (خطة Aronium 5أ/5ب). تُحقن في الـViewModels بدل PosRepository المكتمل الحجم. */
class StockCountRepository(
    private val dao: PosDao,
) {
    val counts: Flow<List<StockCount>> = dao.observeStockCounts()

    fun lines(countId: Long): Flow<List<StockCountLine>> = dao.observeStockCountLines(countId)

    suspend fun getCount(id: Long): StockCount? = dao.getStockCount(id)

    suspend fun getLines(id: Long): List<StockCountLine> = dao.getStockCountLines(id)

    suspend fun create(
        countDate: Long,
        note: String,
        userId: Long?,
    ): Long = dao.createStockCount(countDate, note, userId)

    suspend fun updateNote(
        id: Long,
        note: String,
    ) {
        val count = dao.getStockCount(id)?.takeIf { it.status == StockCountStatus.DRAFT } ?: return
        dao.updateStockCount(count.copy(note = note.trim()))
    }

    suspend fun deleteDraft(id: Long): Boolean = dao.deleteDraftStockCount(id) > 0

    suspend fun setCounted(
        countId: Long,
        itemId: Long,
        actual: Long?,
    ): Boolean = dao.setCountedQty(countId, itemId, actual)

    suspend fun removeLine(
        countId: Long,
        itemId: Long,
    ) {
        if (dao.getStockCount(countId)?.status == StockCountStatus.DRAFT) dao.deleteStockCountLine(countId, itemId)
    }

    /** يحل الباركود (مادة، أو وحدة تحويل بعامل كميتها، أو منتج بسيط مرتبط بمادة) ويزيد كمية السطر. */
    suspend fun scan(
        countId: Long,
        rawBarcode: String,
    ): CountScan {
        val status = dao.getStockCount(countId)?.status
        val code = Barcodes.normalize(rawBarcode)
        val scanState =
            if (status != StockCountStatus.DRAFT) {
                StockCountScanState.NotDraft
            } else if (code == null) {
                StockCountScanState.NotFound
            } else {
                resolvedStockCountScanTarget(dao, code)
            }
        return when (scanState) {
            StockCountScanState.NotDraft -> {
                CountScan.NotDraft
            }

            StockCountScanState.NotFound -> {
                CountScan.NotFound
            }

            is StockCountScanState.Found -> {
                val found = scanState.item
                if (dao.addCountedQty(countId, found.id, scanState.step)) {
                    CountScan.Added(found, scanState.step, dao.getStockCountLine(countId, found.id)?.actualQty ?: scanState.step)
                } else {
                    CountScan.NotFound
                }
            }
        }
    }

    suspend fun approve(
        countId: Long,
        userId: Long?,
    ): CountApproval = dao.approveStockCount(countId, userId)

    /** الموردون غير المحذوفين بترتيب الاسم (لاختيار مورد الصنف). */
}
