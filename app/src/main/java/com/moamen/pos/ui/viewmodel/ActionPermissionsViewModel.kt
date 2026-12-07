package com.moamen.pos.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.moamen.pos.data.model.CartItem
import com.moamen.pos.data.model.User
import com.moamen.pos.data.repository.PosRepository
import com.moamen.pos.domain.permission.ActionPermission
import com.moamen.pos.domain.permission.ActionPermissions
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val WHILE_SUBSCRIBED_TIMEOUT_MILLIS = 5_000L

/**
 * واجهة الشاشات لصلاحيات العمليات وتجاوز المدير: ما يملكه المستخدم الحالي، وما ينقصه لعملية قبل تنفيذها، وطلب موافقة مدير.
 *
 * **الفرض الحقيقي في عمليات الـViewModels** ([PermissionGate.authorize])، وهذا الـViewModel للعرض والطلب فقط: الشاشة تسأل
 * [missing] قبل الإرسال، فإن نقص شيء طلبت موافقة عبر [requestOverride] ثم أعادت العملية فتستهلك الإذن. لا يُحمَّل في
 * الاختبارات إلا حين يُختبر التجاوز نفسه.
 */
class ActionPermissionsViewModel(
    application: Application,
    repository: PosRepository,
    private val sessionState: SessionState,
    private val settingsState: SettingsState,
) : AndroidViewModel(application) {
    private val enforcedNow: () -> Boolean = { settingsState.appSettings.value.enableActionPermissions }
    private val gate = sessionState.gate(enforcedNow)
    private val guard = DiscountGuard(gate) { settingsState.appSettings.value }
    private val override = ManagerOverrideOperations(repository, sessionState, enforcedNow)

    /** هل نظام صلاحيات العمليات مفعّل (وإلا فالسلوك القديم والتجاوز غير مطلوب). */
    val enforced: StateFlow<Boolean> =
        settingsState.appSettings
            .map { it.enableActionPermissions }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(WHILE_SUBSCRIBED_TIMEOUT_MILLIS), enforcedNow())

    /** العمليات التي يملكها المستخدم الحالي الآن (فارغة بلا مستخدم). للشاشات التي تخفي ما لا يحق له (مثل التكلفة). */
    val allowed: StateFlow<Set<ActionPermission>> =
        combine(sessionState.currentUser, settingsState.appSettings) { user, settings ->
            allowedFor(user, settings.enableActionPermissions)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(WHILE_SUBSCRIBED_TIMEOUT_MILLIS), emptySet())

    private fun allowedFor(
        user: User?,
        enforced: Boolean,
    ): Set<ActionPermission> {
        if (user == null || !user.isActive) return emptySet()
        return ActionPermissions.ALL.filterTo(linkedSetOf<ActionPermission>()) {
            ActionPermissions.allows(user.role, user.actionPermissions, it, enforced)
        }
    }

    fun can(action: ActionPermission): Boolean = gate.can(action)

    /** ما ينقص المستخدم من [required] (فارغة = يُنفَّذ بلا موافقة). */
    fun missing(required: Set<ActionPermission>): Set<ActionPermission> = gate.missing(required)

    fun missingForOrderDiscount(
        cart: List<CartItem>,
        type: String,
        value: Double,
    ): Set<ActionPermission> = guard.requiredForOrder(cart, type, value)

    fun missingForItemDiscount(
        item: CartItem,
        type: String,
        value: Double,
    ): Set<ActionPermission> = guard.requiredForItem(item, type, value)

    /** الثواني المتبقية لقفل التجاوز لاسم المدير (0 = غير مقفل). */
    fun lockSecondsLeft(managerUsername: String): Int = override.lockSecondsLeft(managerUsername)

    /** يطلب موافقة مدير على [actions] (للنطاق [scope] إن وُجد). عند النجاح يُمنح إذن تستهلكه أول عملية مطابقة. */
    @Suppress("LongParameterList") // وسائط طلب الموافقة كما هي في ManagerOverrideOperations.request؛ دمجها في حامل لا يضيف معنى
    fun requestOverride(
        actions: Set<ActionPermission>,
        scope: Long?,
        managerUsername: String,
        password: String,
        reason: String,
        onResult: (OverrideOutcome) -> Unit,
    ) {
        viewModelScope.launch { onResult(override.request(actions, scope, managerUsername, password, reason)) }
    }
}
