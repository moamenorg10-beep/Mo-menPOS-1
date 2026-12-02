package com.moamen.pos.ui.screens.appsettings

import android.content.Context
import android.net.Uri
import androidx.activity.compose.ManagedActivityResultLauncher
import androidx.activity.result.PickVisualMediaRequest
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.moamen.pos.ui.components.activitySyncBackupViewModel
import com.moamen.pos.ui.viewmodel.SessionViewModel
import com.moamen.pos.util.AppSettings
import org.koin.androidx.compose.koinViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppSettingsContent(
    paddingValues: PaddingValues,
    uiState: AppSettingsScreenState,
    context: Context,
    onBack: () -> Unit,
    applyAndSave: (AppSettings) -> Boolean,
    pickLogoLauncher: ManagedActivityResultLauncher<PickVisualMediaRequest, Uri?>,
    pickBackupDirLauncher: ManagedActivityResultLauncher<Uri?, Uri?>,
    onOpenSyncSettings: () -> Unit = {},
) {
    val sessionViewModel: SessionViewModel = koinViewModel()
    val syncBackupViewModel = activitySyncBackupViewModel()
    // التبويب المختار يبقى عند تدوير الشاشة.
    var selectedTabIndex by rememberSaveable { mutableIntStateOf(0) }
    // عند البحث تظهر الأقسام المطابقة من كل التبويبات، ويختفي شريط التبويبات.
    val isSearching = uiState.searchQuery.value.isNotBlank()
    val selectedTab = AppSettingsTab.entries[selectedTabIndex.coerceIn(0, AppSettingsTab.entries.lastIndex)]

    fun showTab(tab: AppSettingsTab): Boolean = isSearching || selectedTab == tab

    LazyColumn(
        modifier =
            Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .background(MaterialTheme.colorScheme.background)
                .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        AppSettingsQuickCardItem(
            uiState = uiState,
            context = context,
            applyAndSave = applyAndSave,
        )
        AppSettingsSearchItem(
            uiState = uiState,
        )
        if (!isSearching) {
            item {
                AppSettingsTabRow(
                    selectedIndex = selectedTabIndex,
                    onSelect = { selectedTabIndex = it },
                )
            }
        }
        if (showTab(AppSettingsTab.INTERFACE)) {
            AppSettingsMainCardsSection(
                uiState = uiState,
                applyAndSave = applyAndSave,
            )
            AppSettingsDrawerSection(
                uiState = uiState,
                applyAndSave = applyAndSave,
            )
        }
        if (showTab(AppSettingsTab.MODULES)) {
            appSettingsModulesSection(
                uiState = uiState,
                context = context,
                applyAndSave = applyAndSave,
            )
        }
        if (showTab(AppSettingsTab.SALES)) {
            AppSettingsPosSection(
                uiState = uiState,
                applyAndSave = applyAndSave,
            )
            AppSettingsInvoicesSection(
                uiState = uiState,
                applyAndSave = applyAndSave,
            )
        }
        if (showTab(AppSettingsTab.INVENTORY_FINANCE)) {
            AppSettingsRecipesSection(
                uiState = uiState,
                applyAndSave = applyAndSave,
            )
            AppSettingsTreasurySection(
                uiState = uiState,
                applyAndSave = applyAndSave,
            )
        }
        if (showTab(AppSettingsTab.STORE)) {
            AppSettingsIdentitySection(
                uiState = uiState,
                context = context,
                applyAndSave = applyAndSave,
                pickLogoLauncher = pickLogoLauncher,
            )
        }
        if (showTab(AppSettingsTab.DATA)) {
            AppSettingsBackupSection(
                uiState = uiState,
                applyAndSave = applyAndSave,
                pickBackupDirLauncher = pickBackupDirLauncher,
            )
            AppSettingsSyncSection(
                uiState = uiState,
                context = context,
                syncBackupViewModel = syncBackupViewModel,
                sessionViewModel = sessionViewModel,
                onOpenSyncSettings = onOpenSyncSettings,
            )
            appSettingsDiagnosticsSection(
                uiState = uiState,
                context = context,
            )
            AppSettingsFactoryResetSection(
                uiState = uiState,
                context = context,
                syncBackupViewModel = syncBackupViewModel,
                onBack = onBack,
            )
        }
        item {
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}
