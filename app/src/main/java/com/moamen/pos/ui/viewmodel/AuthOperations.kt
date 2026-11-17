package com.moamen.pos.ui.viewmodel

import com.moamen.pos.data.model.User
import com.moamen.pos.data.model.UserRole
import com.moamen.pos.data.repository.PosRepository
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

// حماية الدخول من التخمين: بعد 5 محاولات فاشلة لنفس المستخدم يُقفل 30 ثانية، ويتضاعف القفل حتى 5 دقائق.
private const val LOGIN_MAX_FAILURES = 5
private const val LOGIN_BASE_LOCK_MS = 30_000L
private const val LOGIN_MAX_LOCK_MS = 300_000L

/**
 * عدّاد محاولات الدخول الفاشلة لمستخدم واحد. في الذاكرة فقط: يُصفَّر عند إعادة تشغيل العملية. يعتمد على
 * SystemClock.elapsedRealtime فلا يتأثر بتغيير ساعة الجهاز. تملكه [SessionState] كي يبقى واحداً مهما تعددت الـViewModels.
 */
internal class LoginAttemptState(
    val failures: Int,
    val lockedUntilElapsedMs: Long,
)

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
internal class AuthOperations(
    private val scope: CoroutineScope,
    private val repository: PosRepository,
    private val permissions: PermissionGate,
    private val currentUser: MutableStateFlow<User?>,
    private val loginAttempts: ConcurrentHashMap<String, LoginAttemptState>,
    private val onCashierChanged: (String) -> Unit,
) {
    /** الثواني المتبقية لقفل الدخول لهذا المستخدم (0 = غير مقفل). */
    fun loginLockSecondsLeft(username: String): Int {
        val state = loginAttempts[username.trim().lowercase()] ?: return 0
        val leftMs = state.lockedUntilElapsedMs - android.os.SystemClock.elapsedRealtime()
        return if (leftMs > 0L) ((leftMs + 999L) / 1000L).toInt() else 0
    }

    private fun registerLoginFailure(key: String) {
        val failures = (loginAttempts[key]?.failures ?: 0) + 1
        val lockMs =
            if (failures >= LOGIN_MAX_FAILURES) {
                minOf(LOGIN_BASE_LOCK_MS shl minOf(failures - LOGIN_MAX_FAILURES, 4), LOGIN_MAX_LOCK_MS)
            } else {
                0L
            }
        val lockedUntil = if (lockMs > 0L) android.os.SystemClock.elapsedRealtime() + lockMs else 0L
        loginAttempts[key] = LoginAttemptState(failures, lockedUntil)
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
                loginAttempts.remove(attemptKey)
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
        currentUser.value = null
    }

    fun switchUser(user: User) {
        if (currentUser.value == null || !permissions.isAdmin()) {
            return
        }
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
            val passwordChanged = user.passwordHash != existing.passwordHash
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
