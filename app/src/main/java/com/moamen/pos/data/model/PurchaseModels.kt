// نماذج الموردين والمشتريات. (مفصولة من Entities.kt، خطة التقسيم المرحلة 3.2)
package com.moamen.pos.data.model

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Suppliers and vendors.
 */
@Entity(tableName = "suppliers", indices = [Index(value = ["uuid"], unique = true)])
data class Supplier(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val name: String,
    val category: String = "توريدات عامة",
    val phone: String = "",
    val balance: Long = 0L, // In Qirsh
    val email: String = "",
    val address: String = "",
    /** false = موقوف: يُخفى من قوائم الاختيار ويبقى في سجل فواتيره (المرحلة 5-ج). */
    @ColumnInfo(defaultValue = "1") val isActive: Boolean = true,
    /** حذف منطقي (tombstone) للمزامنة. null = غير محذوف. */
    val deletedAt: Long? = null,
    val updatedAt: Long = System.currentTimeMillis(),
    val uuid: String = newRowUuid(),
    val hlc: Long = 0L,
)

/**
 * Purchase and Supply Invoice header.
 */
@Entity(
    tableName = "purchase_invoices",
    foreignKeys = [
        ForeignKey(
            entity = Supplier::class,
            parentColumns = ["id"],
            childColumns = ["supplierId"],
            onDelete = ForeignKey.RESTRICT,
        ),
        // المرحلة 5-أ: من ألغى الفاتورة
        ForeignKey(
            entity = User::class,
            parentColumns = ["id"],
            childColumns = ["cancelledBy"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [
        Index("supplierId"),
        Index("cancelledBy"),
        Index(value = ["uuid"], unique = true),
        Index(value = ["invoiceNumber"], unique = true),
        Index(value = ["deviceId", "seq"], unique = true),
        // المرحلة 4
        Index("createdAt"),
        Index("paymentStatus"),
    ],
)
data class PurchaseInvoice(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    /** الرقم الظاهر (مثل `A-7`). تُسنده المعاملة وتتجاهل أي قيمة يمررها المستدعي. */
    val invoiceNumber: String,
    val supplierId: Long,
    val supplierName: String,
    val totalAmount: Long, // In Qirsh
    val paidAmount: Long, // In Qirsh
    val paymentType: String = PurchasePaymentType.CASH,
    val paymentStatus: String = PurchasePaymentStatus.PAID,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val deviceId: String? = null, // انظر Order.deviceId
    val seq: Long? = null, // انظر Order.seq
    val branchId: String? = null,
    // المرحلة 5-أ: الإلغاء (paymentStatus = CANCELLED يبقى كما هو)
    val cancelledAt: Long? = null,
    val cancelledBy: Long? = null,
    val cancelReason: String? = null,
    val updatedAt: Long = System.currentTimeMillis(),
    val uuid: String = newRowUuid(),
    val deletedAt: Long? = null,
)

/**
 * Line items supplied in a Purchase Invoice.
 */
@Entity(
    tableName = "purchase_items",
    foreignKeys = [
        ForeignKey(
            entity = PurchaseInvoice::class,
            parentColumns = ["id"],
            childColumns = ["purchaseInvoiceId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = StockItem::class,
            parentColumns = ["id"],
            childColumns = ["stockItemId"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [
        Index("purchaseInvoiceId"),
        Index("stockItemId"),
        Index(value = ["uuid"], unique = true),
    ],
)
data class PurchaseItem(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val purchaseInvoiceId: Long,
    val stockItemId: Long,
    val itemName: String,
    val unit: String,
    val quantity: Long, // In milli-units (x1000)
    val unitCostMilli: Long, // In Milli-Qirsh
    val totalCost: Long, // In Qirsh
    @ColumnInfo(defaultValue = "") val batchNumber: String = "",
    @ColumnInfo(defaultValue = "") val expiryDate: String = "",
    val uuid: String = newRowUuid(),
    val deletedAt: Long? = null,
) {
    val ingredientId: Long get() = stockItemId
    val ingredientName: String get() = itemName
}
