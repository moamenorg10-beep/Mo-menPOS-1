// نماذج الخزينة: المصروفات وحركات الصندوق. (مفصولة من Entities.kt، خطة التقسيم المرحلة 3.2)
package com.moamen.pos.data.model

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Operational expenses.
 */
// المرحلة 4: فهرس التاريخ (الترتيب والنطاق) والفئة (تقارير المصروفات).
// المرحلة 5-أ: ربط المصروف بالوردية والمستخدم والمورد (اختياري) بمفاتيح أجنبية.
@Entity(
    tableName = "expenses",
    foreignKeys = [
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
        // مورد له مصروف لا يُحذف (RESTRICT): المصروف حركة مالية مرتبطة به.
        ForeignKey(
            entity = Supplier::class,
            parentColumns = ["id"],
            childColumns = ["supplierId"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [
        Index("date"),
        Index("category"),
        Index("shiftId"),
        Index("userId"),
        Index("supplierId"),
        Index(value = ["uuid"], unique = true),
    ],
)
data class Expense(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val title: String,
    val amount: Long, // In Qirsh
    val category: String, // Rent, Utilities, Supplies, Wages, Misc
    val date: Long = System.currentTimeMillis(),
    val notes: String = "",
    /** الوردية المفتوحة وقت تسجيل المصروف (تُختم في insertExpenseWithCashTransaction إن لم تُمرَّر). */
    val shiftId: Long? = null,
    val userId: Long? = null,
    /** مورد مرتبط بالمصروف (اختياري). */
    val supplierId: Long? = null,
    val deviceId: String? = null,
    val branchId: String? = null,
    val uuid: String = newRowUuid(),
    val deletedAt: Long? = null,
)

/**
 * Cash drawer movements.
 *
 * [refId] رابط متعدد الأنواع يُفسَّر حسب [category] (طلب، فاتورة شراء، وردية، دفعة عميل...)،
 * فلا يصلح كمفتاح أجنبي. حمايته بالكود (إنشاء الحركة داخل نفس الـ Transaction التي تنشئ مرجعها)
 * ويغطيه اختبار ForeignKeyIntegrityTest.cashSaleTransaction_refIdPointsToExistingOrder.
 *
 * المرحلة 5-أ: [shiftId] هي **الوردية المفتوحة وقت الحركة** (تُختم تلقائياً في `insertCashTransaction`
 * إن لم تُمرَّر)، فيُطابَق درج كل وردية من القاعدة مباشرة بدل التخمين بالتوقيت.
 */
// المرحلة 4: timestamp للترتيب والنطاق، و(category, refId) لإيجاد حركة الكاش لمرجعها.
@Entity(
    tableName = "cash_transactions",
    foreignKeys = [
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
        Index("timestamp"),
        Index("category", "refId"),
        Index("shiftId"),
        Index("userId"),
        Index(value = ["uuid"], unique = true),
    ],
)
data class CashTransaction(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val type: String, // IN, OUT, SALE
    val amount: Long, // In Qirsh
    val reason: String,
    val timestamp: Long = System.currentTimeMillis(),
    @ColumnInfo(defaultValue = CashCategory.MANUAL)
    val category: String = CashCategory.MANUAL,
    @ColumnInfo(defaultValue = "0")
    val refId: Long = 0L,
    val shiftId: Long? = null,
    /** المستخدم المنفِّذ، إن عُرف عند الإدراج. */
    val userId: Long? = null,
    val deviceId: String? = null,
    val branchId: String? = null,
    val uuid: String = newRowUuid(),
    val deletedAt: Long? = null,
    val refUuid: String? = null,
)
