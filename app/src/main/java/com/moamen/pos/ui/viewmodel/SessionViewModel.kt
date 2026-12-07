package com.moamen.pos.ui.viewmodel

import android.app.Application
import android.content.Context
import androidx.core.content.edit
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.moamen.pos.R
import com.moamen.pos.data.model.User
import com.moamen.pos.data.repository.PosRepository
import com.moamen.pos.util.AppSettingsManager
import com.moamen.pos.util.PrinterConfigManager
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn

private const val WHILE_SUBSCRIBED_TIMEOUT_MILLIS = 5_000L
private const val SESSION_CACHE_PREFS = "session_cache"
private const val KEY_HAD_USERS = "had_users"

/** الجلسة: المستخدم الحالي، الدخول والخروج، وإدارة المستخدمين. المنطق في [AuthOperations]. */
class SessionViewModel(
    application: Application,
    repository: PosRepository,
    private val sessionState: SessionState,
    settingsState: SettingsState =
        SettingsState(
            AppSettingsManager.getSettings(application),
            PrinterConfigManager.getSettings(application),
        ),
) : AndroidViewModel(application) {
    val currentUser: StateFlow<User?> = sessionState.currentUser.asStateFlow()

    val users: StateFlow<List<User>> =
        repository.allUsers.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(WHILE_SUBSCRIBED_TIMEOUT_MILLIS),
            emptyList(),
        )

    private val sessionCache = application.getSharedPreferences(SESSION_CACHE_PREFS, Context.MODE_PRIVATE)

    /**
     * هل كان في قاعدة البيانات مستخدمون آخر مرة اتفتح فيها التطبيق؟ قراءة فورية (بدون انتظار Room)،
     * عشان شاشة الدخول تظهر صح من أول إطار بدل ما تظهر نافذة إنشاء المستخدم الأول للحظة.
     */
    val hadUsersLastTime: Boolean = sessionCache.getBoolean(KEY_HAD_USERS, false)

    /** نفس [users] لكن `null` = لسه قاعدة البيانات ما ردّتش، و`emptyList()` = فعلاً مفيش مستخدمين. */
    val usersOrNull: StateFlow<List<User>?> =
        repository.allUsers
            .onEach { list -> sessionCache.edit { putBoolean(KEY_HAD_USERS, list.isNotEmpty()) } }
            .map<List<User>, List<User>?> { it }
            .stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(WHILE_SUBSCRIBED_TIMEOUT_MILLIS),
                null,
            )

    val activeUsers: StateFlow<List<User>> =
        repository.activeUsers.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(WHILE_SUBSCRIBED_TIMEOUT_MILLIS),
            emptyList(),
        )

    private val permissions = sessionState.gate { settingsState.appSettings.value.enableActionPermissions }

    private val settingsStore =
        AppSettingsStore(viewModelScope, application, settingsState, permissions) { sessionState.currentUser.value }

    private val auth =
        AuthOperations(
            scope = viewModelScope,
            repository = repository,
            permissions = permissions,
            currentUser = sessionState.currentUser,
            loginAttempts = sessionState.loginAttempts,
            onCashierChanged = { name -> settingsStore.setCurrentCashierName(name) },
            grants = sessionState.overrideGrants,
            grantDeniedMessage = { application.getString(R.string.user_action_grant_denied) },
        )

    /** الثواني المتبقية لقفل الدخول لهذا المستخدم (0 = غير مقفل). */
    fun loginLockSecondsLeft(username: String): Int = auth.loginLockSecondsLeft(username)

    fun login(
        username: String,
        password: String,
        onResult: (LoginResult) -> Unit,
    ) = auth.login(username, password, onResult)

    fun createInitialAdmin(
        username: String,
        displayName: String,
        password: String,
        onResult: (Boolean, String) -> Unit,
    ) = auth.createInitialAdmin(username, displayName, password, onResult)

    fun logout() = auth.logout()

    fun switchUser(user: User) = auth.switchUser(user)

    @Suppress("LongParameterList") // حقول نموذج المستخدم نفسها؛ الجديدة لها قيمة افتراضية
    fun addUser(
        username: String,
        displayName: String,
        password: String,
        role: String,
        canAccessPos: Boolean = true,
        canAccessInventory: Boolean = true,
        canAccessReports: Boolean = true,
        canAccessPurchases: Boolean = true,
        canAccessExpenses: Boolean = true,
        canAccessCashSafe: Boolean = true,
        canAccessReturns: Boolean = true,
        canAccessRecipes: Boolean = true,
        canAccessShifts: Boolean = true,
        canAccessSettings: Boolean = true,
        canManageUsers: Boolean = true,
        canSellOnCredit: Boolean = true,
        actionPermissions: String? = null,
        onComplete: (Boolean, String) -> Unit = { _, _ -> },
    ) = auth.addUser(
        username,
        displayName,
        password,
        role,
        canAccessPos,
        canAccessInventory,
        canAccessReports,
        canAccessPurchases,
        canAccessExpenses,
        canAccessCashSafe,
        canAccessReturns,
        canAccessRecipes,
        canAccessShifts,
        canAccessSettings,
        canManageUsers,
        canSellOnCredit,
        actionPermissions,
        onComplete,
    )

    fun updateUser(
        user: User,
        onComplete: (Boolean, String) -> Unit = { _, _ -> },
    ) = auth.updateUser(user, onComplete)

    fun deleteUser(
        userId: Long,
        onComplete: (Boolean, String) -> Unit = { _, _ -> },
    ) = auth.deleteUser(userId, onComplete)
}
