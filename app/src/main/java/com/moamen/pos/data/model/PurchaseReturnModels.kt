// مرتجع المشتريات: جدولان مستقلان. (المرحلة 5-ب من خطة قاعدة البيانات)
package com.moamen.pos.data.model

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.moamen.pos.data.PurchaseReturnReport
import java.util.UUID

/**
 * رأس مرتجع مشتريات (إرجاع بضاعة للمورد). قبل هذه المرحلة كان المرتجع يُسجَّل نصاً في ملاحظات
 * الفاتورة فقط ([PurchaseReturnReport])؛ الآن له صف حقيقي برقم فريد وربط بالوردية والمستخدم.
 *
 * - الرقم الظاهر ([returnNumber]) مثل `A-5` يُسنده `NumberingDao.nextNumber(DocType.PURCHASE_RETURN)`
 *   داخل نفس معاملة المرتجع، وأي قيمة يمررها المستدعي تُتجاهل.
 * - [purchaseInvoiceId] و[supplierId] `RESTRICT`: فاتورة أو مورد له مرتجع لا يُحذف.
 * - المرتجع لا يُعدَّل بعد إنشائه (حركة مالية: لا تعارض في المزامنة).
 */
@Entity(
    tableName = "purchase_return_transactions",
    foreignKeys = [
        ForeignKey(
            entity = PurchaseInvoice::class,
            parentColumns = ["id"],
            childColumns = ["purchaseInvoiceId"],
            onDelete = ForeignKey.RESTRICT,
        ),
        ForeignKey(
            entity = Supplier::class,
            parentColumns = ["id"],
            childColumns = ["supplierId"],
            onDelete = ForeignKey.RESTRICT,
        ),
        ForeignKey(
            entity = Shift::class,
            parentColumns = ["id"],
            childColumns = ["shiftId"],
            onDelete = ForeignKey.SET_NULL,
        ),
        ForeignKey(
            entity = User::class,
            parentColumns = ["id"],
            childColumns = ["userId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [
        Index("purchaseInvoiceId"),
        Index("supplierId"),
        Index("shiftId"),
        Index("userId"),
        Index("createdAt"),
        Index(value = ["returnNumber"], unique = true),
        Index(value = ["deviceId", "seq"], unique = true),
        Index(value = ["uuid"], unique = true),
    ],
)
data class PurchaseReturnTransaction(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** الرقم الظاهر (مثل `A-5`). تُسنده المعاملة. */
    val returnNumber: String,
    val purchaseInvoiceId: Long,
    /** لقطة رقم الفاتورة الأصلية وقت المرتجع (للعرض بلا join). */
    val invoiceNumber: String,
    val supplierId: Long,
    val supplierName: String,
    val totalAmount: Long, // In Qirsh (قيمة المرتجع)
    val reason: String = "",
    /** CASH (استرداد نقدي للخزينة) أو غيره (يُخصم من مديونية المورد). */
    val refundMethod: String = "CASH",
    val shiftId: Long? = null,
    val userId: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val deviceId: String? = null,
    val seq: Long? = null,
    val branchId: String? = null,
    val uuid: String = UUID.randomUUID().toString(),
    val deletedAt: Long? = null,
)

/** بند مرتجع مشتريات: صنف واحد من بنود الفاتورة الأصلية. */
@Entity(
    tableName = "purchase_return_items",
    foreignKeys = [
        ForeignKey(
            entity = PurchaseReturnTransaction::class,
            parentColumns = ["id"],
            childColumns = ["purchaseReturnId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = PurchaseItem::class,
            parentColumns = ["id"],
            childColumns = ["purchaseItemId"],
            onDelete = ForeignKey.RESTRICT,
        ),
        ForeignKey(
            entity = StockItem::class,
            parentColumns = ["id"],
            childColumns = ["stockItemId"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [
        Index("purchaseReturnId"),
        Index("purchaseItemId"),
        Index("stockItemId"),
        Index(value = ["uuid"], unique = true),
    ],
)
data class PurchaseReturnItem(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val purchaseReturnId: Long,
    val purchaseItemId: Long,
    val stockItemId: Long,
    val itemName: String,
    val unit: String,
    val quantity: Long, // In milli-units (x1000)
    val unitCostMilli: Long, // In Milli-Qirsh (نفس وحدة purchase_items.unitCostMilli)
    val totalCost: Long, // In Qirsh
    @ColumnInfo(defaultValue = "") val batchNumber: String = "",
    val uuid: String = UUID.randomUUID().toString(),
    val deletedAt: Long? = null,
)

/** مرتجع مشتريات مع بنوده (للقراءة والطباعة بس، مش جدول). */
data class PurchaseReturnWithItems(
    val header: PurchaseReturnTransaction,
    val items: List<PurchaseReturnItem>,
)
