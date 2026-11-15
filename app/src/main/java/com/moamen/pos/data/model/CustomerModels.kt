// نماذج العملاء: الهواتف والعناوين ودفعات الآجل. (مفصولة من Entities.kt، خطة التقسيم المرحلة 3.2)
package com.moamen.pos.data.model

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Customers registered in the POS.
 */
@Entity(
    tableName = "customers",
    // المرحلة 4: بحث العميل بالهاتف (CustomerContactsDao.findCustomerByPrimaryPhone). ليس فريداً عمداً: القرار غير وارد في الخطة.
    indices = [Index("phone"), Index(value = ["uuid"], unique = true)],
)
data class Customer(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val name: String,
    val phone: String = "",
    val points: Int = 0,
    val totalOrders: Int = 0,
    val address: String = "",
    val notes: String = "",
    val creditBalance: Long = 0L, // In Qirsh (الرصيد الآجل / المديونية)
    /** false = موقوف: يُخفى من قوائم الاختيار ويبقى في سجل طلباته (المرحلة 5-ج). */
    @ColumnInfo(defaultValue = "1") val isActive: Boolean = true,
    /** حذف منطقي (tombstone) للمزامنة. null = غير محذوف. */
    val deletedAt: Long? = null,
    val updatedAt: Long = System.currentTimeMillis(),
    val uuid: String = newRowUuid(),
    val hlc: Long = 0L,
)

/** رقم هاتف إضافي للعميل (الرقم الرئيسي يبقى في customers.phone). */
@Entity(
    tableName = "customer_phones",
    foreignKeys = [
        ForeignKey(
            entity = Customer::class,
            parentColumns = ["id"],
            childColumns = ["customerId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["customerId"]),
        Index(value = ["phone"]),
        Index(value = ["uuid"], unique = true),
    ],
)
data class CustomerPhone(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val customerId: Long,
    val phone: String,
    val uuid: String = newRowUuid(),
    val deletedAt: Long? = null,
    val updatedAt: Long = System.currentTimeMillis(),
)

/** عنوان إضافي للعميل (العنوان الرئيسي يبقى في customers.address). */
@Entity(
    tableName = "customer_addresses",
    foreignKeys = [
        ForeignKey(
            entity = Customer::class,
            parentColumns = ["id"],
            childColumns = ["customerId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["customerId"]),
        Index(value = ["uuid"], unique = true),
    ],
)
data class CustomerAddress(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val customerId: Long,
    val address: String,
    val uuid: String = newRowUuid(),
    val deletedAt: Long? = null,
    val updatedAt: Long = System.currentTimeMillis(),
)

/**
 * سداد دين عميل آجل (دفتر تحصيل مستقل). كل صف = دفعة واحدة تُنقِص [Customer.creditBalance].

 * المبلغ بالقرش. method: نقدي / بطاقة / QR.
 */
@Entity(
    tableName = "customer_payments",
    foreignKeys = [
        ForeignKey(
            entity = Customer::class,
            parentColumns = ["id"],
            childColumns = ["customerId"],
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
        Index("customerId"), Index("shiftId"), Index("userId"), Index("createdAt"),
        Index(value = ["uuid"], unique = true),
    ],
)
data class CustomerPayment(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val customerId: Long,
    val amount: Long, // In Qirsh (> 0)
    val method: String,
    val note: String,
    val createdAt: Long,
    val shiftId: Long?,
    val userId: Long?,
    val deviceId: String? = null,
    val branchId: String? = null,
    val uuid: String = newRowUuid(),
    val deletedAt: Long? = null,
)
