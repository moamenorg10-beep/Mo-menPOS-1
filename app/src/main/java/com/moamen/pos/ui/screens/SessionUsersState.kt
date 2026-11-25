package com.moamen.pos.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.moamen.pos.data.model.User
import com.moamen.pos.ui.viewmodel.SessionViewModel
import org.koin.androidx.compose.koinViewModel

data class SessionUsersState(
    val users: List<User>,
    val activeUsers: List<User>,
    val currentUser: User?,
)

@Composable
fun rememberSessionUsersState(): SessionUsersState {
    val viewModel: SessionViewModel = koinViewModel()
    val users by viewModel.users.collectAsStateWithLifecycle()
    val activeUsers by viewModel.activeUsers.collectAsStateWithLifecycle()
    val currentUser by viewModel.currentUser.collectAsStateWithLifecycle()
    return SessionUsersState(users, activeUsers, currentUser)
}
