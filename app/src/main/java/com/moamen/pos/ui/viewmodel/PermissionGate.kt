package com.moamen.pos.ui.viewmodel

import com.moamen.pos.data.model.User
import com.moamen.pos.data.model.UserRole

/** صلاحيات المستخدم الحالي المعروفة للنظام. */
internal enum class Permission {
    POS,
    INVENTORY,
    REPORTS,
    PURCHASES,
    EXPENSES,
    CASH_SAFE,
    RETURNS,
    RECIPES,
    SHIFTS,
    SETTINGS,
    MANAGE_USERS,
    CREDIT_SALES,
}

private const val ROLE_ADMIN = UserRole.ADMIN

/**
 * بوابة الصلاحيات: تقرأ المستخدم الحالي وقت كل استدعاء ولا تحتفظ بنتيجة سابقة.
 *
 * @param currentUser تُستدعى عند كل فحص لقراءة المستخدم الحالي.
 */
internal class PermissionGate(
    private val currentUser: () -> User?,
) {
    /** true إذا كان المستخدم نشطاً ويملك أي صلاحية من [anyOf]. */
    fun has(vararg anyOf: Permission): Boolean {
        val user = currentUser() ?: return false
        if (!user.isActive) return false
        return anyOf.any { permission ->
            when (permission) {
                Permission.POS -> user.canAccessPos
                Permission.INVENTORY -> user.canAccessInventory
                Permission.REPORTS -> user.canAccessReports
                Permission.PURCHASES -> user.canAccessPurchases
                Permission.EXPENSES -> user.canAccessExpenses
                Permission.CASH_SAFE -> user.canAccessCashSafe
                Permission.RETURNS -> user.canAccessReturns
                Permission.RECIPES -> user.canAccessRecipes
                Permission.SHIFTS -> user.canAccessShifts
                Permission.SETTINGS -> user.canAccessSettings
                Permission.MANAGE_USERS -> user.canManageUsers
                Permission.CREDIT_SALES -> user.canSellOnCredit
            }
        }
    }

    /** true إذا كان المستخدم الحالي نشطاً ودوره مدير. */
    fun isAdmin(): Boolean {
        val user = currentUser() ?: return false
        return user.isActive && user.role == ROLE_ADMIN
    }
}
