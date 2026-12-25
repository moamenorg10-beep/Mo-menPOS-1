package com.moamen.pos.ui.viewmodel

import com.moamen.pos.data.repository.PosRepository
import com.moamen.pos.domain.permission.ActionPermission
import com.moamen.pos.domain.permission.ActionPermissions
import com.moamen.pos.domain.permission.OverrideAuditRecord
import com.moamen.pos.util.AppDispatchers
import com.moamen.pos.util.AppLog
import com.moamen.pos.util.PasswordHasher
import kotlinx.coroutines.withContext

/** نتيجة طلب تجاوز مدير. */
enum class OverrideOutcome {
    APPROVED,
    REASON_REQUIRED,

    /** مستخدم غير موجود أو موقوف أو كلمة مرور خاطئة (لا نكشف أيّها). */
    INVALID_CREDENTIALS,

    /** بيانات صحيحة لكن صاحبها لا يملك العملية المطلوبة. */
    NOT_AUTHORIZED,
    TOO_MANY_ATTEMPTS,
    NOT_SIGNED_IN,
    ERROR,
}

private const val OVERRIDE_KEY_PREFIX = "override:"

/**
 * تجاوز المدير: يطلب كاشير عملية لا يملكها، فيُدخل مدير (أو مستخدم يملكها) اسمه وكلمة مروره وسبباً. عند النجاح يُكتب أثر في
 * `audit_log` (الطالب والموافق والعمليات والسبب) **قبل** منح إذن واحد الاستعمال في [SessionState.overrideGrants]. لا إذن بلا أثر.
 *
 * المحاولات الخاطئة تُقفل بنفس سياسة تسجيل الدخول ([LoginLockout]) بمفتاح مستقل، فلا يصير التجاوز وسيلة تخمين بلا حد
 * ولا وسيلة لقفل دخول المدير نفسه.
 */
internal class ManagerOverrideOperations(
    private val repository: PosRepository,
    private val sessionState: SessionState,
    private val actionsEnforced: () -> Boolean,
    private val elapsedNowMs: () -> Long = { android.os.SystemClock.elapsedRealtime() },
) {
    /** الثواني المتبقية لقفل التجاوز لهذا الاسم (0 = غير مقفل). */
    fun lockSecondsLeft(managerUsername: String): Int =
        LoginLockout.secondsLeft(
            sessionState.loginAttempts,
            lockKey(managerUsername),
            elapsedNowMs(),
        )

    @Suppress("ReturnCount", "LongParameterList") // تسلسل فحوص مبكرة: كل فحص يخرج بنتيجته
    suspend fun request(
        actions: Set<ActionPermission>,
        scope: Long?,
        managerUsername: String,
        password: String,
        reason: String,
    ): OverrideOutcome {
        val requester = sessionState.currentUser.value
        if (requester == null || !requester.isActive) return OverrideOutcome.NOT_SIGNED_IN
        if (actions.isEmpty()) return OverrideOutcome.APPROVED
        if (reason.isBlank()) return OverrideOutcome.REASON_REQUIRED
        val key = lockKey(managerUsername)
        if (LoginLockout.secondsLeft(sessionState.loginAttempts, key, elapsedNowMs()) > 0) return OverrideOutcome.TOO_MANY_ATTEMPTS

        val approver = repository.getUserByUsername(managerUsername.trim())
        val passwordOk =
            approver != null &&
                withContext(AppDispatchers.io) { PasswordHasher.verify(password.trim(), approver.passwordHash) }
        if (approver == null || !passwordOk || !approver.isActive) {
            // الفشل يُحتسب للمستخدمين الموجودين فقط (لا نملأ الذاكرة بأسماء عشوائية)
            if (approver != null) {
                LoginLockout.registerFailure(sessionState.loginAttempts, key, elapsedNowMs())
                logDenied(requester.id, scope, actions, approver.id, reason, OverrideOutcome.INVALID_CREDENTIALS)
            }
            return OverrideOutcome.INVALID_CREDENTIALS
        }
        LoginLockout.clear(sessionState.loginAttempts, key)
        val approverLacks = ActionPermissions.missing(approver.role, approver.actionPermissions, actions, actionsEnforced())
        if (approverLacks.isNotEmpty()) {
            logDenied(requester.id, scope, actions, approver.id, reason, OverrideOutcome.NOT_AUTHORIZED)
            return OverrideOutcome.NOT_AUTHORIZED
        }
        val record = OverrideAuditRecord(actions, approver.id, scope, reason)
        return try {
            repository.logManagerOverride(requester.id, scope, true, record.encode(), approver.displayName)
            sessionState.overrideGrants.issue(actions, requester.id, approver.id, scope)
            OverrideOutcome.APPROVED
        } catch (e: android.database.sqlite.SQLiteException) {
            AppLog.w("ManagerOverride", "Override audit failed: ${e.javaClass.simpleName}")
            OverrideOutcome.ERROR
        }
    }

    @Suppress("LongParameterList")
    private suspend fun logDenied(
        requesterId: Long,
        scope: Long?,
        actions: Set<ActionPermission>,
        approverId: Long,
        reason: String,
        outcome: OverrideOutcome,
    ) {
        try {
            val record = OverrideAuditRecord(actions, approverId, scope, reason, denial = outcome.name)
            repository.logManagerOverride(requesterId, scope, false, record.encode(), "")
        } catch (e: android.database.sqlite.SQLiteException) {
            AppLog.w("ManagerOverride", "Denied-override audit failed: ${e.javaClass.simpleName}")
        }
    }

    private fun lockKey(username: String): String = OVERRIDE_KEY_PREFIX + username.trim().lowercase()
}
