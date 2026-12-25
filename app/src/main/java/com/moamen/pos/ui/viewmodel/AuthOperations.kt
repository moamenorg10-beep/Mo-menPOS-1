package com.moamen.pos.ui.viewmodel

import com.moamen.pos.data.model.User
import com.moamen.pos.data.model.UserRole
import com.moamen.pos.data.repository.PosRepository
import com.moamen.pos.domain.permission.ActionPermissions
import com.moamen.pos.domain.permission.OverrideGrants
import com.moamen.pos.util.AppDispatchers
import com.moamen.pos.util.PasswordHasher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

enum class LoginResult {
    SUCCESS,
    INVALID_CREDENTIALS,

    /** قُفل الدخول مؤقتاً بعد محاولات فاشلة متكررة؛ استخدم loginLockSecondsLeft لمعرفة المتبقي. */
    TOO_MANY_ATTEMPTS,
}

/**
 * منطق الدخول والخروج وقفل المحاولات وإدارة المستخدمين وكلمات المرور.
 *
 * لا يعرف شيئاً عن الـViewModel: كل ما يحتاجه يصله عبر الـconstructor.
 * [PosViewModel] يحتفظ بنفس الدوال العامة ويفوّض إليه، فلا تتغير أي شاشة.
 *
 * @param currentUser حالة المستخدم الحالي؛ يملكها الـViewModel ويكتب فيها هذا الكلاس عند الدخول والخروج.
 * @param loginAttempts عدّاد محاولات الدخول؛ تملكه [SessionState] وتشاركه كل نسخ هذا الكلاس.
 * @param onCashierChanged تُستدعى باسم الكاشير الجديد ليُحفظ في إعدادات التطبيق.
 */
@Suppress("LongParameterList", "TooManyFunctions") // تبعيات التفويض وعمليات المستخدم في كلاس واحد
internal class AuthOperations(
    private val scope: CoroutineScope,
    private val repository: PosRepository,
    private val permissions: PermissionGate,
    private val currentUser: MutableStateFlow<User?>,
    private val loginAttempts: ConcurrentHashMap<String, LoginAttemptState>,
    private val onCashierChanged: (String) -> Unit,
    private val grants: OverrideGrants? = null,
    private val grantDeniedMessage: () -> String = { "" },
) {
    /** لا يمنح أحد ما لا يملكه: غير المدير لا يعطي مستخدماً (نفسه أو غيره) صلاحية عملية فوق صلاحياته. */
    @Suppress("ReturnCount") // فحوص مبكرة: كل فحص يخرج بنتيجته
    private fun grantAllowed(
        existing: User?,
        role: String,
        proposedRaw: String?,
    ): Boolean {
        val actor = currentUser.value ?: return false
        if (actor.role == UserRole.ADMIN) return true
        val existingSet = existing?.let { ActionPermissions.effective(it.role, it.actionPermissions) } ?: emptySet()
        return ActionPermissions.isGrantAllowed(
            ActionPermissions.effective(actor.role, actor.actionPermissions),
            existingSet,
            ActionPermissions.effective(role, proposedRaw),
        )
    }

    private fun User.screenFlags(): List<Boolean> =
        listOf(
            canAccessPos, canAccessInventory, canAccessReports, canAccessPurchases, canAccessExpenses, canAccessCashSafe,
            canAccessReturns, canAccessRecipes, canAccessShifts, canAccessSettings, canManageUsers, canSellOnCredit,
        )

    /** لا تُفتح لمستخدم شاشة جديدة لا يملكها المنفِّذ. */
    private fun screensAllowed(
        existing: User?,
        proposed: List<Boolean>,
    ): Boolean {
        val actor = currentUser.value ?: return false
        if (actor.role == UserRole.ADMIN) return true
        val mine = actor.screenFlags()
        val before = existing?.screenFlags()
        return proposed.indices.all { !proposed[it] || mine[it] || before?.get(it) == true }
    }

    /** تغيير كلمة مرور غيرك مسموح فقط إن كانت صلاحياته كلها ضمن صلاحياتك. */
    private fun outranksOrIsSelf(target: User): Boolean {
        val actor = currentUser.value ?: return false
        if (actor.role == UserRole.ADMIN || actor.id == target.id) return true
        val mine = actor.screenFlags()
        val theirs = target.screenFlags()
        return theirs.indices.all { !theirs[it] || mine[it] } &&
            ActionPermissions.effective(actor.role, actor.actionPermissions)
                .containsAll(ActionPermissions.effective(target.role, target.actionPermissions))
    }

    /** الثواني المتبقية لقفل الدخول لهذا المستخدم (0 = غير مقفل). */
    fun loginLockSecondsLeft(username: String): Int =
        LoginLockout.secondsLeft(
            loginAttempts,
            username.trim().lowercase(),
            android.os.SystemClock.elapsedRealtime(),
        )

    private fun registerLoginFailure(key: String) {
        LoginLockout.registerFailure(loginAttempts, key, android.os.SystemClock.elapsedRealtime())
    }

    fun login(
        username: String,
        password: String,
        onResult: (LoginResult) -> Unit,
    ) {
        scope.launch {
            val attemptKey = username.trim().lowercase()
            if (loginLockSecondsLeft(username) > 0) {
                onResult(LoginResult.TOO_MANY_ATTEMPTS)
                return@launch
            }
            val user =
                withContext(AppDispatchers.io) {
                    repository.getUserByUsername(username.trim())
                }
            val valid =
                user != null && user.isActive &&
                    withContext(AppDispatchers.io) {
                        PasswordHasher.verify(password.trim(), user.passwordHash)
                    }
            // نحتسب الفشل للمستخدمين الموجودين فقط (لا نملأ الذاكرة بأسماء عشوائية).
            if (user != null && !valid) registerLoginFailure(attemptKey)
            if (valid) {
                LoginLockout.clear(loginAttempts, attemptKey)
                currentUser.value = user
                onCashierChanged(user.displayName)
            }
            onResult(if (valid) LoginResult.SUCCESS else LoginResult.INVALID_CREDENTIALS)
        }
    }

    fun createInitialAdmin(
        username: String,
        displayName: String,
        password: String,
        onResult: (Boolean, String) -> Unit,
    ) {
        scope.launch {
            if (repository.getUsersCount() != 0) {
                onResult(false, "تم إعداد حساب المدير بالفعل. سجّل الدخول للمتابعة.")
                return@launch
            }
            if (username.isBlank() || displayName.isBlank() || password.trim().length < 8) {
                onResult(false, "أدخل الاسم واسم المستخدم وكلمة مرور من 8 أحرف على الأقل.")
                return@launch
            }
            val existing = repository.getUserByUsername(username.trim())
            if (existing != null) {
                onResult(false, "اسم المستخدم مستخدم بالفعل.")
                return@launch
            }
            val admin =
                User(
                    username = username.trim(),
                    displayName = displayName.trim(),
                    passwordHash = withContext(AppDispatchers.io) { PasswordHasher.hash(password.trim()) },
                    role = UserRole.ADMIN,
                )
            val adminId =
                try {
                    repository.insertUser(admin)
                } catch (e: android.database.sqlite.SQLiteConstraintException) {
                    // قيد اسم المستخدم الفريد (users.username) رفض الإدراج
                    onResult(false, "اسم المستخدم مستخدم بالفعل.")
                    return@launch
                }
            val savedAdmin = repository.getUserById(adminId) ?: admin.copy(id = adminId)
            currentUser.value = savedAdmin
            onCashierChanged(savedAdmin.displayName)
            onResult(true, "تم إعداد حساب المدير.")
        }
    }

    fun logout() {
        currentUser.value?.let { grants?.clearFor(it.id) }
        currentUser.value = null
    }

    fun switchUser(user: User) {
        if (currentUser.value == null || !permissions.isAdmin()) {
            return
        }
        currentUser.value?.let { grants?.clearFor(it.id) }
        currentUser.value = user
        onCashierChanged(user.displayName)
    }

    fun addUser(
        username: String,
        displayName: String,
        password: String,
        role: String,
        canAccessPos: Boolean,
        canAccessInventory: Boolean,
        canAccessReports: Boolean,
        canAccessPurchases: Boolean,
        canAccessExpenses: Boolean,
        canAccessCashSafe: Boolean,
        canAccessReturns: Boolean,
        canAccessRecipes: Boolean,
        canAccessShifts: Boolean,
        canAccessSettings: Boolean,
        canManageUsers: Boolean,
        canSellOnCredit: Boolean,
        actionPermissions: String? = null,
        onComplete: (Boolean, String) -> Unit,
    ) {
        if (!permissions.has(Permission.MANAGE_USERS)) {
            onComplete(false, PERMISSION_DENIED_MESSAGE)
            return
        }
        scope.launch {
            if (role == UserRole.ADMIN && !permissions.isAdmin()) {
                onComplete(false, "إنشاء حساب مدير يتطلب أن تكون مديراً.")
                return@launch
            }
            val screens =
                listOf(
                    canAccessPos, canAccessInventory, canAccessReports, canAccessPurchases, canAccessExpenses, canAccessCashSafe,
                    canAccessReturns, canAccessRecipes, canAccessShifts, canAccessSettings, canManageUsers, canSellOnCredit,
                )
            if (!grantAllowed(null, role, actionPermissions) || !screensAllowed(null, screens)) {
                onComplete(false, grantDeniedMessage())
                return@launch
            }
            if (username.isBlank() || displayName.isBlank() || password.trim().length < 8) {
                onComplete(false, "يرجى تعبئة الحقول المطلوبة واستخدام كلمة مرور من 8 أحرف على الأقل.")
                return@launch
            }
            val existing = repository.getUserByUsername(username.trim())
            if (existing != null) {
                onComplete(false, "اسم المستخدم مستخدم بالفعل، اختر اسماً آخر!")
                return@launch
            }
            val newUser =
                User(
                    username = username.trim(),
                    displayName = displayName.trim(),
                    passwordHash = withContext(AppDispatchers.io) { PasswordHasher.hash(password.trim()) },
                    role = role,
                    canAccessPos = canAccessPos,
                    canAccessInventory = canAccessInventory,
                    canAccessReports = canAccessReports,
                    canAccessPurchases = canAccessPurchases,
                    canAccessExpenses = canAccessExpenses,
                    canAccessCashSafe = canAccessCashSafe,
                    canAccessReturns = canAccessReturns,
                    canAccessRecipes = canAccessRecipes,
                    canAccessShifts = canAccessShifts,
                    canAccessSettings = canAccessSettings,
                    canManageUsers = canManageUsers,
                    canSellOnCredit = canSellOnCredit,
                    actionPermissions = actionPermissions,
                    isActive = true,
                )
            try {
                repository.insertUser(newUser)
            } catch (e: android.database.sqlite.SQLiteConstraintException) {
                // قيد اسم المستخدم الفريد (users.username) رفض الإدراج
                onComplete(false, "اسم المستخدم مستخدم بالفعل، اختر اسماً آخر!")
                return@launch
            }
            onComplete(true, "تم إضافة المستخدم $displayName بنجاح!")
        }
    }

    @Suppress("LongMethod", "CyclomaticComplexMethod") // سلسلة فحوص الصلاحية ثم التحديث؛ تفكيكها يبعثر ترتيب الفحوص
    fun updateUser(
        user: User,
        onComplete: (Boolean, String) -> Unit,
    ) {
        if (!permissions.has(Permission.MANAGE_USERS)) {
            onComplete(false, PERMISSION_DENIED_MESSAGE)
            return
        }
        scope.launch {
            val existing = repository.getUserById(user.id)
            if (existing == null) {
                onComplete(false, "المستخدم غير موجود.")
                return@launch
            }
            if ((existing.role == UserRole.ADMIN || user.role == UserRole.ADMIN) && !permissions.isAdmin()) {
                onComplete(false, "تعديل حساب مدير أو منح دور مدير يتطلب أن تكون مديراً.")
                return@launch
            }
            if (existing.role == UserRole.ADMIN && existing.isActive &&
                (user.role != UserRole.ADMIN || !user.isActive) && hasNoOtherActiveAdmin(user.id)
            ) {
                onComplete(false, "لا يمكن تعطيل أو خفض صلاحية آخر مدير نشط.")
                return@launch
            }
            // يُقارن الفعلي (الدور + الشاشات + العمليات)، لا نص الصلاحيات وحده
            if (!grantAllowed(existing, user.role, user.actionPermissions) || !screensAllowed(existing, user.screenFlags())) {
                onComplete(false, grantDeniedMessage())
                return@launch
            }
            val passwordChanged = user.passwordHash != existing.passwordHash
            if (passwordChanged && !outranksOrIsSelf(existing)) {
                onComplete(false, grantDeniedMessage())
                return@launch
            }
            if (passwordChanged && !PasswordHasher.isHashed(user.passwordHash) && user.passwordHash.trim().length < 8) {
                onComplete(false, "يجب أن تتكون كلمة المرور من 8 أحرف على الأقل.")
                return@launch
            }
            val savedUser =
                if (PasswordHasher.isHashed(user.passwordHash)) {
                    user
                } else {
                    user.copy(passwordHash = withContext(AppDispatchers.io) { PasswordHasher.hash(user.passwordHash.trim()) })
                }
            val sameName = repository.getUserByUsername(savedUser.username.trim())
            if (sameName != null && sameName.id != savedUser.id) {
                onComplete(false, "اسم المستخدم مستخدم بالفعل، اختر اسماً آخر!")
                return@launch
            }
            try {
                repository.updateUser(savedUser)
            } catch (e: android.database.sqlite.SQLiteConstraintException) {
                onComplete(false, "اسم المستخدم مستخدم بالفعل، اختر اسماً آخر!")
                return@launch
            }
            if (savedUser.actionPermissions != existing.actionPermissions) {
                val actorId = currentUser.value?.id
                repository.logUserPermissionsChange(actorId, savedUser.id, existing.actionPermissions, savedUser.actionPermissions)
            }
            if (currentUser.value?.id == savedUser.id) {
                if (savedUser.isActive) {
                    currentUser.value = savedUser
                    onCashierChanged(savedUser.displayName)
                } else {
                    logout()
                }
            }
            onComplete(true, "تم تحديث بيانات وصلاحيات المستخدم بنجاح!")
        }
    }

    fun deleteUser(
        userId: Long,
        onComplete: (Boolean, String) -> Unit,
    ) {
        if (!permissions.has(Permission.MANAGE_USERS)) {
            onComplete(false, PERMISSION_DENIED_MESSAGE)
            return
        }
        scope.launch {
            val user = repository.getUserById(userId)
            if (user?.role == UserRole.ADMIN && !permissions.isAdmin()) {
                onComplete(false, "حذف حساب مدير يتطلب أن تكون مديراً.")
                return@launch
            }
            if (user?.role == UserRole.ADMIN && user.isActive && hasNoOtherActiveAdmin(userId)) {
                onComplete(false, "لا يمكن حذف آخر مدير نشط.")
                return@launch
            }
            repository.deleteUser(userId)
            if (currentUser.value?.id == userId) {
                logout()
            }
            onComplete(true, "تم حذف المستخدم بنجاح!")
        }
    }

    private suspend fun hasNoOtherActiveAdmin(excludedUserId: Long): Boolean =
        repository.getAllUsersSync().none {
            it.id != excludedUserId && it.role == UserRole.ADMIN && it.isActive
        }
}
