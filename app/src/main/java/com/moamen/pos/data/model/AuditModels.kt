// سجل التدقيق: أثر كل عملية مالية حساسة. (المرحلة 5-ج من خطة قاعدة البيانات)
package com.moamen.pos.data.model

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.UUID

/**
 * سجل تدقيق **للإضافة فقط** (append-only): لا يوجد في أي DAO تعديل أو حذف لصفوفه
 * (يضمن ذلك الاختبار `Phase5AuditAndSyncReadinessTest`)، ولا شاشة تعرض له أي إجراء كتابة.
 *
 * لا مفاتيح أجنبية عمداً: السجل يجب أن يبقى كاملاً حتى بعد حذف المستخدم أو الكيان الذي يشير إليه
 * (لذلك يُخزَّن [userName] لقطةً، و[entityId] رقماً محلياً بلا قيد).
 * الصف يُنشأ دائماً من داخل نفس معاملة العملية التي يوثّقها (`AuditDao.logAudit`)، فلا يوجد أثر بلا عملية
 * ولا عملية بلا أثر.
 */
@Entity(
    tableName = "audit_log",
    indices = [
        Index("createdAt"),
        Index("entityType", "entityId"),
        Index("action"),
        Index(value = ["uuid"], unique = true),
    ],
)
data class AuditLog(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val action: String, // انظر [AuditAction]
    val entityType: String, // انظر [AuditEntity]
    val entityId: Long? = null, // المعرّف المحلي للكيان (بلا FK)
    val userId: Long? = null,
    /** اسم المستخدم وقت العملية (لقطة، تبقى بعد حذف الحساب). فارغ إن لم يُعرف المنفّذ. */
    @ColumnInfo(defaultValue = "") val userName: String = "",
    /** القيمة قبل العملية (نص مختصر مقروء)، null إن لم تنطبق. */
    val beforeValue: String? = null,
    /** القيمة بعد العملية (نص مختصر مقروء)، null إن لم تنطبق. */
    val afterValue: String? = null,
    @ColumnInfo(defaultValue = "") val details: String = "",
    val shiftId: Long? = null,
    val deviceId: String? = null,
    val branchId: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val uuid: String = UUID.randomUUID().toString(),
)

/** أنواع الإجراءات الموثَّقة. تُخزَّن كنص في `audit_log.action`. */
object AuditAction {
    const val ORDER_CANCEL = "ORDER_CANCEL"

    /** إلغاء صنف بعد إرساله للمطبخ (الطلب لسه مفتوح، فمفيش رقم طلب). */
    const val KITCHEN_ITEM_CANCEL = "KITCHEN_ITEM_CANCEL"

    /** حذف طلب مفتوح (فاتورة معلّقة) فيه أصناف اتبعتت للمطبخ. */
    const val KITCHEN_ORDER_DISCARD = "KITCHEN_ORDER_DISCARD"
    const val PURCHASE_CANCEL = "PURCHASE_CANCEL"
    const val SALE_RETURN = "SALE_RETURN"
    const val PURCHASE_RETURN = "PURCHASE_RETURN"
    const val PRICE_CHANGE = "PRICE_CHANGE"

    /** فاتورة أُعفيت من الضريبة (السبب في details). */
    const val TAX_EXEMPT = "TAX_EXEMPT"

    /** موافقة مدير على عملية لا يملكها المستخدم الحالي (`userId` الطالب، والموافق والسبب في details بصيغة `OverrideAuditRecord`). */
    const val MANAGER_OVERRIDE = "MANAGER_OVERRIDE"

    /** محاولة تجاوز رُفضت (كلمة مرور خاطئة أو مدير بلا الصلاحية)؛ سبب الرفض في details. */
    const val MANAGER_OVERRIDE_DENIED = "MANAGER_OVERRIDE_DENIED"

    /** تغيير صلاحيات العمليات لمستخدم (before/after = النصان المخزّنان، `userId` من غيّر). */
    const val USER_PERMISSIONS_CHANGE = "USER_PERMISSIONS_CHANGE"
    const val SHIFT_OPEN = "SHIFT_OPEN"
    const val SHIFT_CLOSE = "SHIFT_CLOSE"
    const val SHIFT_DELETE = "SHIFT_DELETE"
    const val EXPENSE_DELETE = "EXPENSE_DELETE"
    const val CUSTOMER_PAYMENT = "CUSTOMER_PAYMENT"
    const val CUSTOMER_BALANCE_ADJUST = "CUSTOMER_BALANCE_ADJUST"
    const val SUPPLIER_PAYMENT = "SUPPLIER_PAYMENT"
    const val DELETE = "DELETE"
    const val DEACTIVATE = "DEACTIVATE"
    const val REACTIVATE = "REACTIVATE"
    const val RESTORE_BACKUP = "RESTORE_BACKUP"
    const val STOCK_COUNT_APPROVE = "STOCK_COUNT_APPROVE"
    const val DATA_IMPORT = "DATA_IMPORT"

    // المزامنة بين أجهزة المتجر (المرحلة 8). محلية لكل جهاز ولا تُزامَن (سجل التدقيق محلي، قرار 5-د).
    const val SYNC_ENABLE = "SYNC_ENABLE"
    const val SYNC_DISABLE = "SYNC_DISABLE"
    const val SYNC_JOIN = "SYNC_JOIN"
    const val SYNC_LEAVE = "SYNC_LEAVE"

    /** ملخص تطبيق دفعات واردة من أجهزة أخرى (سطر واحد لكل دورة، لا سطر لكل صف). */
    const val SYNC_APPLY = "SYNC_APPLY"

    /** إعادة تهيئة من اللقطة بعد حذف دفعات ينقصها الجهاز. */
    const val SYNC_REBUILD = "SYNC_REBUILD"

    /** استعادة أو إعادة تهيئة أكّد المدير تنفيذها مرتين مع عمليات لم تُرفع بعد. */
    const val SYNC_UNSENT_LOSS_CONFIRMED = "SYNC_UNSENT_LOSS_CONFIRMED"
}

/** أنواع الكيانات في `audit_log.entityType` (اسم الجدول). */
object AuditEntity {
    const val ORDER = "orders"

    /** أصناف الطلب المفتوح اللي اتبعتت للمطبخ (قبل ما يبقى ليها صف في جدول). */
    const val KITCHEN_ITEM = "kitchen_items"
    const val PURCHASE_INVOICE = "purchase_invoices"
    const val RETURN = "return_transactions"
    const val PURCHASE_RETURN = "purchase_return_transactions"
    const val PRODUCT = "products"
    const val SHIFT = "shifts"
    const val EXPENSE = "expenses"
    const val CUSTOMER = "customers"
    const val SUPPLIER = "suppliers"
    const val CUSTOMER_PAYMENT = "customer_payments"
    const val DATABASE = "database"
    const val STOCK_COUNT = "stock_counts"
    const val STOCK_ITEM = "stock_items"
    const val SYNC = "sync"

    /** تجاوزات المدير: لا كيان بعينه، و`entityId` رقم العملية المقصودة (فاتورة مثلاً) إن وُجد. */
    const val OVERRIDE = "override"
    const val USER = "users"
}
