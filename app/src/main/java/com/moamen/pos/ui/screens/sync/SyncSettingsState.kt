package com.moamen.pos.ui.screens.sync

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.moamen.pos.data.model.Shift
import com.moamen.pos.data.model.User
import com.moamen.pos.sync.SyncUiState
import com.moamen.pos.ui.components.activitySyncBackupViewModel
import com.moamen.pos.ui.viewmodel.PosViewModel
import com.moamen.pos.ui.viewmodel.SessionViewModel
import com.moamen.pos.ui.viewmodel.SyncBackupViewModel
import org.koin.androidx.compose.koinViewModel

data class SyncSettingsState(
    val sync: SyncUiState,
    val user: User?,
    val remoteShifts: List<Shift>,
)

@Composable
fun rememberSyncSettingsState(viewModel: PosViewModel): SyncSettingsState {
    val syncBackupViewModel: SyncBackupViewModel = activitySyncBackupViewModel()
    val sessionViewModel: SessionViewModel = koinViewModel()
    val sync by syncBackupViewModel.sync.state.collectAsStateWithLifecycle()
    val user by sessionViewModel.currentUser.collectAsStateWithLifecycle()
    val remoteShifts by syncBackupViewModel.sync.remoteOpenShifts.collectAsStateWithLifecycle(initialValue = emptyList())
    return SyncSettingsState(sync, user, remoteShifts)
}
