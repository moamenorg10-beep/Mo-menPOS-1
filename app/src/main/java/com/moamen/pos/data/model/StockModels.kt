// نماذج المخزون: الأصناف والمكونات والحركات والدفعات والهدر ووحدات التحويل. (مفصولة من Entities.kt، خطة التقسيم المرحلة 3.2)
package com.moamen.pos.data.model

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.moamen.pos.data.StockCategories
import com.moamen.pos.util.Money

/**
 * Single source of truth for stock and cost.
 * Can be raw material (RAW), resale item (RESALE), or prepared (PREPARED).
 */
const val DEFAULT_ITEM_TYPE_RAW = "RAW"

const val DEFAULT_TRACKING_MODE_SIMPLE = "SIMPLE"

@Entity(tableName = "stock_items", indices = [Index(value = ["uuid"], unique = true), Index(value = ["barcode"], unique = true)])
data class StockItem(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val unit: String, // kg, g, l, pcs, box ...
    val costPerUnitMilli: Long, // Weighted average cost in Milli-Qirsh (جزء من ألف من القرش)
    val stockQuantity: Long, // In milli-units (x1000)
    val minStockAlert: Long, // In milli-units (x1000)
    @ColumnInfo(defaultValue = DEFAULT_ITEM_TYPE_RAW) val itemType: String = DEFAULT_ITEM_TYPE_RAW, // RAW, RESALE, PREPARED
    @ColumnInfo(defaultValue = DEFAULT_TRACKING_MODE_SIMPLE) val trackingMode: String = DEFAULT_TRACKING_MODE_SIMPLE, // SIMPLE, BATCH
    val updatedAt: Long = System.currentTimeMillis(),
    val uuid: String = newRowUuid(),
    val deletedAt: Long? = null,
    val hlc: Long = 0L,
    /** تصنيف الجرد (نص حر). الفارغ = «بدون تصنيف». يُنظَّف عبر [StockCategories.clean]. */
    @ColumnInfo(defaultValue = "") val category: String = "",
    /** باركود المادة (يُمسح من شاشة المخزن). null = بلا باركود؛ فريد عبر المنتجات والمتغيرات والوحدات (BarcodeDao). */
    val barcode: String? = null,
    /** الكمية المفضّلة بعد إعادة الطلب (ملّي وحدة). 0 = لم تُحدَّد فلا يدخل تقرير إعادة الطلب. (الخطة 5ب) */
    @ColumnInfo(defaultValue = "0") val preferredQty: Long = 0L,
    /** المورد المعتاد (اختياري). بلا مفتاح أجنبي: حذف المورد لا يمنع ولا يحذف شيئاً، والمزامنة تحوّله بـ uuid. */
    val supplierId: Long? = null,
)

typealias Ingredient = StockItem

/** نتيجة مسح باركود في المخزن: المادة، ومعها الوحدة (كرتونة مثلاً) إن كان المسح لباركود وحدة تحويل. */
data class StockBarcodeMatch(
    val item: StockItem,
    val unit: UnitConversion? = null,
)

/**
 * Ledger for every stock change.
 */
@Entity(
    tableName = "stock_movements",
    indices = [
        Index("itemId"), Index("refType", "refId"), Index("createdAt"),
        Index(value = ["uuid"], unique = true),
    ],
)
data class StockMovement(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val itemId: Long,
    val type: String, // OPENING, PURCHASE, SALE, RETURN, CANCEL, ADJUSTMENT, WASTE
    val qtyDelta: Long, // Positive for in, negative for out, in milli-units (x1000)
    val unitCostMilli: Long, // In Milli-Qirsh
    val balanceAfter: Long, // In milli-units (x1000)
    val refType: String, // ORDER, PURCHASE, RETURN, MANUAL
    val refId: Long,
    val batchId: Long? = null,
    val note: String = "",
    val userId: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val deviceId: String? = null,
    val branchId: String? = null,
    val uuid: String = newRowUuid(),
    val deletedAt: Long? = null,
    val refUuid: String? = null,
)

/**
 * Batches for items with trackingMode = BATCH (FEFO).
 */
@Entity(tableName = "stock_batches", indices = [Index("itemId"), Index("expiryDate"), Index(value = ["uuid"], unique = true)])
data class StockBatch(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val itemId: Long,
    @ColumnInfo(defaultValue = "") val batchNumber: String = "",
    @ColumnInfo(defaultValue = "") val expiryDate: String = "", // yyyy-MM-dd
    val qtyRemaining: Long, // In milli-units (x1000)
    val unitCostMilli: Long, // In Milli-Qirsh
    val receivedAt: Long = System.currentTimeMillis(),
    val uuid: String = newRowUuid(),
    val deletedAt: Long? = null,
)

data class WasteRow(
    val id: Long,
    val itemId: Long,
    val itemName: String,
    val unit: String,
    val qtyDelta: Long,
    val unitCostMilli: Long,
    val note: String,
    val userId: Long?,
    val createdAt: Long,
) {
    val qty: Long get() = -qtyDelta
    val costQirsh: Long get() = Money.costForQty(-qtyDelta, unitCostMilli)
}

/**
 * وحدة قياس/تحويل إضافية مرتبطة بصنف المخزون الأساسي (WP-E).
 * [conversionFactor] هو عدد الوحدات الأساسية بالميلي-وحدة (x1000).
 * مثال: كرتونة 24 قطعة -> conversionFactor = 24_000L.
 */
@Entity(
    tableName = "unit_conversions",
    foreignKeys = [
        ForeignKey(
            entity = StockItem::class,
            parentColumns = ["id"],
            childColumns = ["stockItemId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index("stockItemId"),
        Index(value = ["barcode"], unique = true),
        Index(value = ["uuid"], unique = true),
    ],
)
data class UnitConversion(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val stockItemId: Long,
    val unitName: String,
    val conversionFactor: Long,
    /** null = بلا باركود (لا تخزّن نصاً فارغاً). التنظيف عبر [Barcodes.normalize]. */
    val barcode: String? = null,
    val defaultSalePrice: Long = 0L,
    val defaultPurchaseCost: Long = 0L,
    @ColumnInfo(defaultValue = "1") val isActive: Boolean = true,
    val uuid: String = newRowUuid(),
    val deletedAt: Long? = null,
    val updatedAt: Long = System.currentTimeMillis(),
)
