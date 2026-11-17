package com.moamen.pos.ui.viewmodel

import com.moamen.pos.data.model.User
import kotlinx.coroutines.flow.MutableStateFlow
import java.util.concurrent.ConcurrentHashMap

class SessionState {
    internal val currentUser = MutableStateFlow<User?>(null)

    /** محاولات الدخول الفاشلة لكل اسم مستخدم (انظر [AuthOperations])؛ مشتركة بين كل من يسجّل الدخول. */
    internal val loginAttempts = ConcurrentHashMap<String, LoginAttemptState>()
}
