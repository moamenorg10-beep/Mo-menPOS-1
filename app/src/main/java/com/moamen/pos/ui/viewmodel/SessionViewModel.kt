package com.moamen.pos.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.moamen.pos.data.model.User
import com.moamen.pos.data.repository.PosRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn

private const val WHILE_SUBSCRIBED_TIMEOUT_MILLIS = 5_000L

class SessionViewModel(
    repository: PosRepository,
    sessionState: SessionState,
) : ViewModel() {
    val currentUser: StateFlow<User?> = sessionState.currentUser.asStateFlow()

    val users: StateFlow<List<User>> =
        repository.allUsers.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(WHILE_SUBSCRIBED_TIMEOUT_MILLIS),
            emptyList(),
        )

    val activeUsers: StateFlow<List<User>> =
        repository.activeUsers.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(WHILE_SUBSCRIBED_TIMEOUT_MILLIS),
            emptyList(),
        )
}
