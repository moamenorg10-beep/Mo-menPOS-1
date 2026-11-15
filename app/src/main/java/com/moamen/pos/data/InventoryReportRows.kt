package com.moamen.pos.data
import com.moamen.pos.data.dao.ReportDao

/*
 * خطة صفحة الاستعلامات — المرحلة 5 (المخازن): صفوف القراءة التي تُرجعها استعلامات [ReportDao].
 * كلها قراءة فقط ولا تغيّر المخطط. الكميات ×1000 (Qty)، وتكلفة الوحدة بالملّي-قرش، والمبالغ المحسوبة بالقرش.
 */

/** مادة مخزون واحدة بأرصدتها الحالية (الجرد المخزني بأنواعه الثلاثة). */
data class StocktakeRow(
    val itemId: Long,
    val name: String,
    val unit: String,
    /** التصنيف المخزَّن؛ الفارغ = «بدون تصنيف». */
    val category: String,
    val quantity: Long,
    val unitCostMilli: Long,
    val minStockAlert: Long,
)

/** دفعة مخزون ذات رصيد متبقٍّ (للمواد ذات تتبع الدفعات). [expiryDate] بصيغة yyyy-MM-dd أو فارغ. */
data class ExpiryBatchRow(
    val batchId: Long,
    val itemId: Long,
    val itemName: String,
    val unit: String,
    val batchNumber: String,
    val expiryDate: String,
    val quantity: Long,
    val unitCostMilli: Long,
)

/** بيانات مادة واحدة لتقرير «حركة منتج»: الرصيد المخزَّن الحالي في `stock_items.stockQuantity`. */
data class StockItemInfoRow(
    val itemId: Long,
    val name: String,
    val unit: String,
    val category: String,
    val quantity: Long,
    val unitCostMilli: Long,
)

/** حركة مخزون واحدة لمادة (من دفتر `stock_movements`). [qtyDelta] موجب = وارد، سالب = صادر. */
data class StockMovementReportRow(
    val movementId: Long,
    val createdAt: Long,
    val type: String,
    val qtyDelta: Long,
    val unitCostMilli: Long,
    val balanceAfter: Long,
    val note: String,
    val userName: String?,
)

/** كل ما يحتاجه «تقرير حركة منتج»: المادة + الرصيد قبل الفترة (مجموع الحركات السابقة) + حركات الفترة. */
data class ProductMovementRaw(
    val item: StockItemInfoRow?,
    val openingQty: Long,
    val movements: List<StockMovementReportRow>,
)

/** حركة تالف (`WASTE`) مع اسم المادة ووحدتها ومن سجّلها. [qtyDelta] سالب دائمًا. */
data class DamagedReportRow(
    val movementId: Long,
    val createdAt: Long,
    val itemName: String,
    val unit: String,
    val qtyDelta: Long,
    val unitCostMilli: Long,
    val note: String,
    val userName: String?,
)
