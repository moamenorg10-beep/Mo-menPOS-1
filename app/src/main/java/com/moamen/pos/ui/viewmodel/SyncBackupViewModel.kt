package com.moamen.pos.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.moamen.pos.data.DatabaseMaintenance
import com.moamen.pos.data.repository.PosRepository
import com.moamen.pos.sync.SyncManager
import com.moamen.pos.sync.SyncMode
import kotlinx.coroutines.launch

/** المزامنة بين أجهزة المتجر والنسخ الاحتياطي والاسترجاع وإعادة الضبط. المنطق في [SyncOperations] و[BackupOperations]. */
class SyncBackupViewModel(
    application: Application,
    private val repository: PosRepository,
    private val maintenance: DatabaseMaintenance,
    private val sessionState: SessionState,
    private val settingsState: SettingsState,
) : AndroidViewModel(application) {
    private val permissions = PermissionGate { sessionState.currentUser.value }

    fun exportEncryptedBackup(
        password: String,
        onResult: (String?, String) -> Unit,
    ) = backup.exportEncryptedBackup(password, onResult)

    fun restoreEncryptedBackup(
        encryptedData: String,
        password: String,
        onResult: (Boolean, String) -> Unit,
    ) = backup.restoreEncryptedBackup(encryptedData, password, onResult)

    // المزامنة بين أجهزة المتجر (المرحلة 8): مدير واحد في العملية، وطبقة صلاحيات وتشغيل تلقائي هنا.
    val sync: SyncOperations =
        SyncOperations(
            scope = viewModelScope,
            manager = SyncManager.get(application),
            permissions = permissions,
            currentUserId = { sessionState.currentUser.value?.id },
        )

    init {
        // ربط المتجر بالمزامنة (مفعّلة أو موقوفة مؤقتاً) هو ما تعتمد عليه بوابة الوحدات للحكم بأن وحدة المزامنة قائمة
        viewModelScope.launch {
            sync.state.collect { settingsState.syncLinked.value = it.mode != SyncMode.UNLINKED }
        }
    }

    private val backup =
        BackupOperations(
            scope = viewModelScope,
            repository = repository,
            permissions = permissions,
            context = application,
            clearAllTables = { maintenance.clearAllTables() },
            integrityProblems = { maintenance.integrityProblems() },
            clearCurrentUser = { sessionState.currentUser.value = null },
            setAppSettings = { settingsState.appSettings.value = it },
            logFailure = { logFailure(it) },
            syncGuard = sync,
        )

    fun exportFullBackup(onReady: (String) -> Unit) = backup.exportFullBackup(onReady)

    fun restoreFullBackup(
        jsonString: String,
        onResult: (Boolean, String) -> Unit,
    ) = backup.restoreFullBackup(jsonString, onResult)

    fun factoryReset(onResult: (Boolean) -> Unit) = backup.factoryReset(onResult)

    // =========================================================================
    // Reset
    // =========================================================================

    fun factoryResetApp(onComplete: (Boolean) -> Unit) = backup.factoryResetApp(onComplete)
}
