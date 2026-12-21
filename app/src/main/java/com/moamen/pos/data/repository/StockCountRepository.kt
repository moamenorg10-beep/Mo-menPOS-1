package com.moamen.pos.data.repository

import com.moamen.pos.data.Barcodes
import com.moamen.pos.data.dao.PosDao
import com.moamen.pos.data.model.CountApproval
import com.moamen.pos.data.model.StockCount
import com.moamen.pos.data.model.StockCountLine
import com.moamen.pos.data.model.StockCountStatus
import com.moamen.pos.data.model.StockItem
import com.moamen.pos.data.model.Supplier
import com.moamen.pos.domain.stock.ReorderCandidate
import com.moamen.pos.domain.stock.ReorderPlanner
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
    private companion object {
        const val ONE_UNIT = 1000L
    }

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

    /** يضيف كل أصناف المخزن (بلا كمية معدودة) ليمر عليها المستخدم، ويعيد عدد ما أُضيف. */
    suspend fun addAllItems(countId: Long): Int {
        val existing = dao.getStockCountLines(countId).map { it.itemId }.toSet()
        var added = 0
        for (item in dao.getAllIngredientsSync()) {
            if (item.deletedAt == null && item.id !in existing && dao.ensureCountLine(countId, item.id) != null) added++
        }
        return added
    }

    suspend fun searchItems(query: String): List<StockItem> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return emptyList()
        return dao.getAllIngredientsSync().filter { it.deletedAt == null && it.name.lowercase().contains(q) }.take(SEARCH_LIMIT)
    }

    suspend fun addItem(
        countId: Long,
        itemId: Long,
    ): Boolean = dao.ensureCountLine(countId, itemId) != null

    /** يحل الباركود (مادة، أو وحدة تحويل بعامل كميتها، أو منتج بسيط مرتبط بمادة) ويزيد كمية السطر. */
    suspend fun scan(
        countId: Long,
        rawBarcode: String,
    ): CountScan {
        if (dao.getStockCount(countId)?.status != StockCountStatus.DRAFT) return CountScan.NotDraft
        val code = Barcodes.normalize(rawBarcode) ?: return CountScan.NotFound
        var step = ONE_UNIT
        var item = dao.getStockItemByBarcode(code)
        if (item == null) {
            val conversion = dao.getUnitConversionByBarcode(code)
            item = conversion?.let { dao.getStockItemById(it.stockItemId) }
            if (conversion != null) step = conversion.conversionFactor
        }
        if (item == null) item = dao.getProductByBarcode(code)?.stockItemId?.let { dao.getStockItemById(it) }
        val found = item?.takeIf { it.deletedAt == null } ?: return CountScan.NotFound
        if (!dao.addCountedQty(countId, found.id, step)) return CountScan.NotFound
        return CountScan.Added(found, step, dao.getStockCountLine(countId, found.id)?.actualQty ?: step)
    }

    /** المتوقع حالياً لكل صنف في المستند (للعرض قبل الاعتماد). */
    suspend fun expectedFor(countId: Long): Map<Long, Long> {
        val count = dao.getStockCount(countId) ?: return emptyMap()
        val lines = dao.getStockCountLines(countId)
        return lines.associate { line ->
            line.itemId to
                if (count.status == StockCountStatus.APPROVED) {
                    line.expectedQty
                } else {
                    dao.getStockItemById(line.itemId)?.let { dao.expectedStockAt(it, count.countDate) } ?: line.expectedQty
                }
        }
    }

    suspend fun approve(
        countId: Long,
        userId: Long?,
    ): CountApproval = dao.approveStockCount(countId, userId)

    /** الموردون غير المحذوفين بترتيب الاسم (لاختيار مورد الصنف). */
    suspend fun activeSuppliers(): List<Supplier> = dao.getAllSuppliersSync().filter { it.deletedAt == null }.sortedBy { it.name }

    /** إعادة الطلب: الأصناف ذات الكمية المفضلة ورصيدها دونها، مجمّعة حسب المورد (الموردون المحذوفون يصيرون «بلا مورد»). */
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

private const val SEARCH_LIMIT = 20
