package com.moamen.pos.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.moamen.pos.data.model.Shift
import com.moamen.pos.data.model.User
import com.moamen.pos.ui.viewmodel.SessionViewModel
import com.moamen.pos.ui.viewmodel.ShiftsViewModel
import org.koin.androidx.compose.koinViewModel

data class SessionUsersState(
    val users: List<User>,
    val activeUsers: List<User>,
    val currentUser: User?,
)

data class OrdersShiftState(
    val activeShift: Shift?,
    val shifts: List<Shift>,
)

@Composable
fun rememberSessionUsersState(): SessionUsersState {
    val viewModel: SessionViewModel = koinViewModel()
    val users by viewModel.users.collectAsStateWithLifecycle()
    val activeUsers by viewModel.activeUsers.collectAsStateWithLifecycle()
    val currentUser by viewModel.currentUser.collectAsStateWithLifecycle()
    return SessionUsersState(users, activeUsers, currentUser)
}

@Composable
fun rememberCurrentSessionUser(): User? {
    val viewModel: SessionViewModel = koinViewModel()
    val currentUser by viewModel.currentUser.collectAsStateWithLifecycle()
    return currentUser
}

@Composable
fun rememberOrdersShiftState(): OrdersShiftState {
    val viewModel: ShiftsViewModel = koinViewModel()
    val activeShift by viewModel.activeShift.collectAsStateWithLifecycle()
    val shifts by viewModel.shifts.collectAsStateWithLifecycle()
    return OrdersShiftState(activeShift, shifts)
}
