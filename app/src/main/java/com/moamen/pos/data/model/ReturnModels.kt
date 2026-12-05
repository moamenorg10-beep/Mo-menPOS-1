// نماذج المرتجعات. (مفصولة من Entities.kt، خطة التقسيم المرحلة 3.2)
package com.moamen.pos.data.model

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Returns & Refunds transaction header.
 */
@Entity(
    tableName = "return_transactions",
    foreignKeys = [
        ForeignKey(
            entity = Order::class,
            parentColumns = ["id"],
            childColumns = ["orderId"],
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
        Index("orderId"),
        Index("shiftId"),
        Index("userId"),
        Index(value = ["returnNumber"], unique = true),
        Index(value = ["deviceId", "seq"], unique = true),
        // المرحلة 4
        Index("createdAt"),
        Index(value = ["uuid"], unique = true),
    ],
)
data class ReturnTransaction(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    /** الرقم الظاهر (مثل `A-310`). تُسنده المعاملة وتتجاهل أي قيمة يمررها المستدعي. */
    val returnNumber: String,
    val orderId: Long,
    val orderNumber: String,
    val customerName: String = "عميل نقدي عام",
    val totalRefundAmount: Long, // In Qirsh (قيمة المرتجع الكاملة: تُلغى إيراداً)
    /**
     * الجزء الفعلي الذي يعود للعميل (نقداً أو رصيداً على حسابه) = المرتجع − الدين الملغي فيه (انظر `ReturnSettlement`).
     * تحسبه `executeReturnTransaction` داخل المعاملة وتتجاهل أي قيمة يمررها المستدعي.
     * الافتراضي = المرتجع كاملاً، أي لا دين ملغي فيه (وهو ما تفترضه الصفوف المُدخلة مباشرة في الاختبارات).
     */
    val settledAmount: Long = totalRefundAmount, // In Qirsh
    val reason: String = "طلب العميل",
    val refundMethod: String = "نقدي",
    val restockedToInventory: Boolean = true,
    val createdAt: Long = System.currentTimeMillis(),
    val shiftId: Long? = null,
    val userId: Long? = null,
    val deviceId: String? = null, // انظر Order.deviceId
    val seq: Long? = null, // انظر Order.seq
    val branchId: String? = null,
    val uuid: String = newRowUuid(),
    val deletedAt: Long? = null,
)

/**
 * Individual line items returned within a ReturnTransaction.
 */
@Entity(
    tableName = "return_items",
    foreignKeys = [
        ForeignKey(
            entity = ReturnTransaction::class,
            parentColumns = ["id"],
            childColumns = ["returnTransactionId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = Product::class,
            parentColumns = ["id"],
            childColumns = ["productId"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [
        Index("returnTransactionId"),
        Index("productId"),
        Index("orderItemId"),
        Index(value = ["uuid"], unique = true),
    ],
)
data class ReturnItem(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val returnTransactionId: Long,
    val productId: Long,
    val productName: String,
    val quantityReturned: Long, // In milli-units (x1000)
    val unitPrice: Long, // In Qirsh
    val refundSubtotal: Long, // In Qirsh
    val orderItemId: Long? = null,
    val variantId: Long? = null,
    @ColumnInfo(defaultValue = "") val variantName: String = "",
    @ColumnInfo(defaultValue = "") val addonsText: String = "",
    val uuid: String = newRowUuid(),
    val deletedAt: Long? = null,
    /**
     * لقطة ضريبة المرتجع منسوخة من بند الفاتورة الأصلي (docs/TAX_MODEL.md): الضريبة المستردة [refundTaxAmount]
     * جزء من [refundSubtotal] (الإجمالي بالضريبة). [taxKind] فارغ = مرتجع قديم أو بند فاتورة قديمة.
     */
    @ColumnInfo(defaultValue = "0") val refundTaxAmount: Long = 0L,
    @ColumnInfo(defaultValue = "") val taxKind: String = "",
    @ColumnInfo(defaultValue = "0") val taxValue: Long = 0L,
    @ColumnInfo(defaultValue = "") val taxName: String = "",
)
