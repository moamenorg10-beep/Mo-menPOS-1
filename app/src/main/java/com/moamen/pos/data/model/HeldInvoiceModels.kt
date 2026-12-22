// نماذج الفواتير المعلّقة. (مفصولة من Entities.kt، خطة التقسيم المرحلة 3.2)
package com.moamen.pos.data.model

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Suspended/Held Invoices.
 */
@Entity(tableName = "held_invoices")
data class HeldInvoice(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val referenceNote: String = "",
    val orderType: String = OrderType.DINE_IN,
    val deliveryFee: Long = 0L, // In Qirsh
    val discountType: String = DiscountType.NONE,
    val discountValue: Double = 0.0,
    val customerId: Long? = null,
    val customerName: String = "عميل نقدي عام",
    val customerPhone: String = "",
    val customerAddress: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    /** رقم الطاولة (انظر [Order.tableNumber]). null = من غير طاولة. */
    val tableNumber: String? = null,
    /** وقت تحضير الطلب بالثواني لو الشيف عدّله يدوياً (انظر [Order.prepSecondsOverride]). */
    val prepSecondsOverride: Int? = null,
    /** عُلِّقت كبيع بالجملة. */
    @ColumnInfo(defaultValue = "0") val isWholesale: Boolean = false,
)

@Entity(
    tableName = "held_invoice_items",
    foreignKeys = [
        ForeignKey(
            entity = HeldInvoice::class,
            parentColumns = ["id"],
            childColumns = ["heldInvoiceId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = Product::class,
            parentColumns = ["id"],
            childColumns = ["productId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index("heldInvoiceId"),
        Index("productId"),
    ],
)
data class HeldInvoiceItem(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val heldInvoiceId: Long,
    val productId: Long,
    val quantity: Long = 1000L, // In milli-units (x1000)
    val itemDiscountType: String = DiscountType.NONE,
    val itemDiscountValue: Double = 0.0,
    @ColumnInfo(defaultValue = "")
    val itemNote: String = "",
    /** معرّفات إضافات البند مفصولة بفاصلة، لاسترجاعها بدقة (كانت تُفقد عند التعليق). */
    @ColumnInfo(defaultValue = "")
    val addonIds: String = "",
    val variantId: Long? = null,
    @ColumnInfo(defaultValue = "") val variantName: String = "",
    /** حقول المطبخ (انظر [OrderItem]): الطلب المفتوح هو اللي بيتبعت منه للمطبخ قبل الدفع. */
    @ColumnInfo(defaultValue = "0")
    val kitchenBatch: Int = 0,
    @ColumnInfo(defaultValue = KitchenItemStatus.NEW)
    val kitchenStatus: String = KitchenItemStatus.NEW,
    val kitchenSentAt: Long? = null,
    val kitchenReadyAt: Long? = null,
    val kitchenCancelledAt: Long? = null,
    /** سعر الوحدة المعدّل يدوياً بالقرش. null = بلا تعديل. */
    val manualUnitPrice: Long? = null,
)

data class HeldInvoiceWithDetails(
    val heldInvoice: HeldInvoice,
    val cartItems: List<CartItem>,
) {
    val totalAmount: Long get() = cartItems.sumOf { it.subtotal }
    val totalItemsCount: Long get() = cartItems.filterNot { it.isCancelled }.sumOf { it.quantity }
}
