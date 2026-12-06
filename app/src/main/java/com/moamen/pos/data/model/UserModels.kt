// نموذج المستخدم. (مفصولة من Entities.kt، خطة التقسيم المرحلة 3.2)
package com.moamen.pos.data.model

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * System User.
 */
@Entity(
    tableName = "users",
    indices = [Index(value = ["username"], unique = true), Index(value = ["uuid"], unique = true)],
)
data class User(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    /** فريد بلا حساسية لحالة الأحرف (COLLATE NOCASE): `Admin` و`admin` نفس الحساب. */
    @ColumnInfo(collate = ColumnInfo.NOCASE)
    val username: String,
    val displayName: String,
    /** تجزئة PBKDF2 لكلمة المرور (لا نصًا صريحًا). العمود والمفتاح في النسخ الاحتياطي يبقيان `password`. */
    @ColumnInfo(name = "password")
    val passwordHash: String,
    val role: String = UserRole.CASHIER,
    val canAccessPos: Boolean = true,
    val canAccessInventory: Boolean = true,
    val canAccessReports: Boolean = true,
    val canAccessPurchases: Boolean = true,
    val canAccessExpenses: Boolean = true,
    val canAccessCashSafe: Boolean = true,
    val canAccessReturns: Boolean = true,
    val canAccessRecipes: Boolean = true,
    val canAccessShifts: Boolean = true,
    val canAccessSettings: Boolean = true,
    val canManageUsers: Boolean = true,
    val isActive: Boolean = true,
    val createdAt: Long = System.currentTimeMillis(),
    val canSellOnCredit: Boolean = true, // B7: صلاحية البيع الآجل (افتراضي true للمستخدمين الحاليين)
    val uuid: String = newRowUuid(),
    val deletedAt: Long? = null,
    val updatedAt: Long = System.currentTimeMillis(),
    val hlc: Long = 0L,
    /**
     * صلاحيات العمليات (المرحلة 2 من خطة Aronium): مفاتيح `ActionPermission` مفصولة بفاصلة. null = اتبع قالب الدور
     * (المستخدمون القدامى ونسخ احتياطية بلا الحقل)، والنص الفارغ = لا صلاحية عملية. تُقرأ عبر `ActionPermissions.effective`.
     */
    val actionPermissions: String? = null,
)
