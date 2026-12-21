// جداول الدفع (المرحلة 4 من خطة سد فجوات Aronium): أنواع الدفع، دفعات الفاتورة، وتوزيع سداد الآجل.
// مخطط فقط: المنطق في domain/payments وCashRounding. القواعد في docs/SCHEMA_CONTRACT.md.
package com.moamen.pos.data.model

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/** `payment_types.accountingKind`: النوع المحاسبي الذي تقرأه الورديات والتقارير بدل اسم النوع. */
object PaymentAccountingKinds {
    const val CASH = "CASH"
    const val CARD = "CARD"
    const val WALLET = "WALLET"
    const val CREDIT = "CREDIT"
    const val OTHER = "OTHER"

    val ALL: Set<String> = setOf(CASH, CARD, WALLET, CREDIT, OTHER)
}

/**
 * نوع دفع. [systemKey] غير فارغ للأنواع الافتراضية المطابقة للطرق القديمة (نقدي، بطاقة، QR، آجل)؛
 * زرع الافتراضيات يستعمل uuid ثابتاً مشتقاً من [systemKey] حتى لا يتكرر النوع بين جهازين بعد المزامنة.
 * [countsAsPaid]: هل تُعدّ مدفوعة (الآجل لا). [allowsChange]: هل يُعطى الباقي (النقد فقط عادة).
 */
@Entity(
    tableName = "payment_types",
    indices = [Index("systemKey"), Index(value = ["uuid"], unique = true)],
)
data class PaymentType(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    @ColumnInfo(defaultValue = "") val iconKey: String = "",
    @ColumnInfo(defaultValue = PaymentAccountingKinds.OTHER) val accountingKind: String = PaymentAccountingKinds.OTHER,
    @ColumnInfo(defaultValue = "1") val countsAsPaid: Boolean = true,
    @ColumnInfo(defaultValue = "0") val allowsChange: Boolean = false,
    @ColumnInfo(defaultValue = "0") val sortOrder: Int = 0,
    @ColumnInfo(defaultValue = "1") val isActive: Boolean = true,
    val systemKey: String? = null,
    val deletedAt: Long? = null,
    val updatedAt: Long = System.currentTimeMillis(),
    val uuid: String = newRowUuid(),
)

/**
 * دفعة على فاتورة. مجموعها = إجمالي الفاتورة ناقص الآجل. اسم النوع ونوعه المحاسبي وهل يُعدّ مدفوعاً **لقطة**
 * وقت البيع فلا يتغير تقرير قديم بتعديل النوع. [paymentTypeId] قد يصير NULL إن حُذف النوع نهائياً واللقطة تكفي.
 * لا تُعدَّل بعد الإنشاء (حركة مالية).
 */
@Entity(
    tableName = "order_payments",
    foreignKeys = [
        ForeignKey(entity = Order::class, parentColumns = ["id"], childColumns = ["orderId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = PaymentType::class, parentColumns = ["id"], childColumns = ["paymentTypeId"], onDelete = ForeignKey.SET_NULL),
    ],
    indices = [Index("orderId"), Index("paymentTypeId"), Index(value = ["uuid"], unique = true)],
)
data class OrderPayment(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val orderId: Long,
    val paymentTypeId: Long? = null,
    @ColumnInfo(defaultValue = "0") val amount: Long = 0L,
    @ColumnInfo(defaultValue = "") val typeName: String = "",
    @ColumnInfo(defaultValue = PaymentAccountingKinds.OTHER) val accountingKind: String = PaymentAccountingKinds.OTHER,
    @ColumnInfo(defaultValue = "1") val countsAsPaid: Boolean = true,
    val createdAt: Long = System.currentTimeMillis(),
    val uuid: String = newRowUuid(),
    val deletedAt: Long? = null,
)

/**
 * حصة من دفعة سداد عميل على فاتورة آجلة. الرصيد الإجمالي `customers.creditBalance` يبقى مصدر الحساب،
 * وهذا التوزيع يُبنى فوقه ويُطابَق معه في `ReconciliationDao`. لا يُعدَّل بعد الإنشاء (حركة مالية):
 * عكسه عند مرتجع يكون بصف جديد لا بتعديل.
 */
@Entity(
    tableName = "customer_payment_allocations",
    foreignKeys = [
        ForeignKey(
            entity = CustomerPayment::class,
            parentColumns = ["id"],
            childColumns = ["customerPaymentId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(entity = Order::class, parentColumns = ["id"], childColumns = ["orderId"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index("customerPaymentId"), Index("orderId"), Index(value = ["uuid"], unique = true)],
)
data class CustomerPaymentAllocation(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val customerPaymentId: Long,
    val orderId: Long,
    @ColumnInfo(defaultValue = "0") val amount: Long = 0L,
    val createdAt: Long = System.currentTimeMillis(),
    val uuid: String = newRowUuid(),
    val deletedAt: Long? = null,
)
