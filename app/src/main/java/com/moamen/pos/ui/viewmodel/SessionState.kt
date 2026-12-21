package com.moamen.pos.ui.viewmodel

import com.moamen.pos.data.model.User
import com.moamen.pos.domain.permission.OverrideGrants
import kotlinx.coroutines.flow.MutableStateFlow
import java.util.concurrent.ConcurrentHashMap

class SessionState {
    internal val currentUser = MutableStateFlow<User?>(null)

    /** محاولات الدخول الفاشلة لكل اسم مستخدم (انظر [AuthOperations])؛ مشتركة بين كل من يسجّل الدخول. */
    internal val loginAttempts = ConcurrentHashMap<String, LoginAttemptState>()

    /** أذونات تجاوز المدير المعلّقة (في الذاكرة): يمنحها [ManagerOverrideOperations] وتستهلكها [PermissionGate.authorize]. */
    internal val overrideGrants = OverrideGrants()

    /** بوابة صلاحيات تقرأ المستخدم الحالي وأذونات التجاوز المشتركة، ومفتاح النظام الجديد من [actionsEnforced]. */
    internal fun gate(actionsEnforced: () -> Boolean = { false }): PermissionGate =
        PermissionGate(
            overrideGrants,
            actionsEnforced,
        ) { currentUser.value }
}
