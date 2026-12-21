package com.moamen.pos.ui.viewmodel

import com.moamen.pos.data.model.User
import com.moamen.pos.data.model.UserRole
import com.moamen.pos.domain.permission.ActionPermission
import com.moamen.pos.domain.permission.ActionPermissions
import com.moamen.pos.domain.permission.OverrideGrants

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
 * @param grants أذونات تجاوز المدير المعلّقة (مشتركة عبر [SessionState])؛ null = لا تجاوز.
 * @param actionsEnforced هل نظام صلاحيات العمليات مفعّل (`AppSettings.enableActionPermissions`)؛ مطفأ = السلوك القديم.
 * @param currentUser تُستدعى عند كل فحص لقراءة المستخدم الحالي. **آخر معامل عمداً**: كل `PermissionGate { user }` القائمة
 * (lambda لاحقة) تربط به، فلا تلتقطها المعاملات الجديدة.
 */
internal class PermissionGate(
    private val grants: OverrideGrants? = null,
    private val actionsEnforced: () -> Boolean = { false },
    private val currentUser: () -> User?,
) {
    /** هل نظام صلاحيات العمليات مفعّل الآن. */
    fun actionsEnforced(): Boolean = actionsEnforced.invoke()

    /** true إذا كان المستخدم نشطاً ويملك صلاحية العملية [action] (وفق النظام الجديد إن فُعّل وإلا السلوك القديم). */
    fun can(action: ActionPermission): Boolean = missing(setOf(action)).isEmpty()

    /** ما ينقص المستخدم من [required] (فارغة = مسموح). بلا مستخدم نشط يُعدّ كل شيء ناقصاً. */
    fun missing(required: Set<ActionPermission>): Set<ActionPermission> {
        val user = currentUser()
        if (user == null || !user.isActive) return required
        return ActionPermissions.missing(user.role, user.actionPermissions, required, actionsEnforced())
    }

    /**
     * يأذن بالعملية إن كان المستخدم يملك كل [required]، أو استُهلك له إذن تجاوز مدير يغطي الناقص ([scope] نطاق الإذن).
     * الإذن يُستهلك مرة واحدة، فاستدعاء ثانٍ بلا موافقة جديدة يُرفض.
     */
    @Suppress("ReturnCount") // فحوص مبكرة: كل فحص يخرج بنتيجته
    fun authorize(
        required: Set<ActionPermission>,
        scope: Long? = null,
    ): Boolean {
        val needed = missing(required)
        if (needed.isEmpty()) return true
        val user = currentUser()
        if (user == null || !user.isActive) return false
        return grants?.consume(needed, user.id, scope) == true
    }

    /** كـ[authorize] لكن بلا استهلاك: هل العملية مأذونة الآن (صلاحية أو إذن حيّ)؟ للقرار قبل أن تنجح العملية فعلاً. */
    @Suppress("ReturnCount") // فحوص مبكرة: كل فحص يخرج بنتيجته
    fun isAuthorized(
        required: Set<ActionPermission>,
        scope: Long? = null,
    ): Boolean {
        val needed = missing(required)
        if (needed.isEmpty()) return true
        val user = currentUser()
        if (user == null || !user.isActive) return false
        return grants?.has(needed, user.id, scope) == true
    }

    fun authorize(
        action: ActionPermission,
        scope: Long? = null,
    ): Boolean = authorize(setOf(action), scope)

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
