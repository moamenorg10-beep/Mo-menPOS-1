package com.moamen.pos.ui.viewmodel

import com.moamen.pos.data.model.User
import kotlinx.coroutines.flow.MutableStateFlow

class SessionState {
    internal val currentUser = MutableStateFlow<User?>(null)
}
