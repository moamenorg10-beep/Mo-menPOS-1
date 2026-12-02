package com.moamen.pos.ui.screens.appsettings

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.moamen.pos.R
import com.moamen.pos.sync.CycleOutcome
import com.moamen.pos.sync.SkipReason
import com.moamen.pos.sync.SyncMode
import com.moamen.pos.sync.ToggleResult
import com.moamen.pos.ui.icons.Sync
import com.moamen.pos.ui.screens.sync.formatSyncTime
import com.moamen.pos.ui.screens.sync.syncModeLabel
import com.moamen.pos.ui.screens.sync.syncToggleMessage
import com.moamen.pos.ui.theme.Sky600
import com.moamen.pos.ui.viewmodel.SessionViewModel
import com.moamen.pos.ui.viewmodel.SyncBackupViewModel

/**
 * قسم «المزامنة بين الأجهزة» في الإعدادات العامة (المرحلة 8، «تفعيل المزامنة وتعطيلها»):
 * مفتاح واحد لكل جهاز، للمدير صاحب صلاحية الإعدادات فقط. هو **إيقاف مؤقت وليس مغادرة**؛ المغادرة في شاشة
 * إعدادات المزامنة. أثناء الإيقاف لا شبكة إطلاقاً، وتستمر التغييرات المحلية بالتراكم في الطابور.
 */
fun LazyListScope.AppSettingsSyncSection(
    uiState: AppSettingsScreenState,
    context: Context,
    syncBackupViewModel: SyncBackupViewModel,
    sessionViewModel: SessionViewModel,
    onOpenSyncSettings: () -> Unit,
) {
    val searchQuery by uiState.searchQuery
    if (searchQuery.isBlank() || matchesSettingsSearch(searchQuery, AppSettingsKeywords.SYNC)) {
        item {
            CategoryHeader(
                title = stringResource(R.string.appsettings_app_settings_sync_8),
                subtitle = stringResource(R.string.appsettings_app_settings_sync_11),
                icon = Icons.Default.Sync,
                iconColor = Sky600,
            )
        }
        item {
            val state by syncBackupViewModel.sync.state.collectAsStateWithLifecycle()
            val user by sessionViewModel.currentUser.collectAsStateWithLifecycle()
            val canChange = remember(user) { syncBackupViewModel.sync.canChangeSwitch() }

            SettingsCard {
                Column(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(stringResource(R.string.appsettings_app_settings_sync_10), fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Text(
                                stringResource(R.string.appsettings_app_settings_sync_7, syncModeLabel(state.mode).toString()),
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = state.mode == SyncMode.ENABLED,
                            enabled = canChange && !state.running,
                            onCheckedChange = { wanted ->
                                syncBackupViewModel.sync.setEnabled(wanted) { result ->
                                    syncToggleMessage(result)?.let {
                                        Toast.makeText(context, it, Toast.LENGTH_LONG).show()
                                    }
                                    if (result is ToggleResult.NeedsStep) onOpenSyncSettings()
                                }
                            },
                            modifier = Modifier.testTag("sync_enable_switch"),
                        )
                    }

                    if (!canChange) {
                        Text(
                            stringResource(R.string.appsettings_app_settings_sync_9),
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (state.mode != SyncMode.UNLINKED) {
                        Text(
                            stringResource(
                                R.string.appsettings_app_settings_sync_4,
                                formatSyncTime(state.lastSyncAt).toString(),
                                state.unsentOperations.toString(),
                            ),
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (state.mode == SyncMode.PAUSED) {
                        Text(
                            stringResource(R.string.appsettings_app_settings_sync_5) +
                                stringResource(R.string.appsettings_app_settings_sync_6),
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = onOpenSyncSettings, modifier = Modifier.testTag("sync_open_settings")) {
                            Text(stringResource(R.string.appsettings_app_settings_sync_1), fontSize = 12.sp)
                        }
                        if (state.mode == SyncMode.ENABLED) {
                            Button(
                                enabled = !state.running,
                                onClick = {
                                    syncBackupViewModel.sync.syncNow { outcome ->
                                        // كانت الرسالة «انتهت دورة المزامنة» تظهر حتى لو تُخطيت الدورة بلا أي مزامنة فعلية.
                                        val message =
                                            when (outcome) {
                                                is CycleOutcome.Done -> {
                                                    "انتهت دورة المزامنة"
                                                }

                                                is CycleOutcome.Skipped -> {
                                                    when (outcome.reason) {
                                                        SkipReason.NOT_ENABLED -> "المزامنة غير مفعّلة على هذا الجهاز"
                                                        SkipReason.NEEDS_RELINK -> "يلزم ربط مجلد Drive من جديد من إعدادات المزامنة"
                                                        SkipReason.NO_SESSION -> "تعذّر الاتصال الآن، حاول لاحقاً"
                                                        SkipReason.IN_PROGRESS -> "هناك دورة مزامنة جارية بالفعل"
                                                        SkipReason.PLAN_EXCLUDED -> context.getString(R.string.sync_skipped_plan_excluded)
                                                    }
                                                }
                                            }
                                        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                                    }
                                },
                            ) {
                                Text(
                                    if (state.running) {
                                        stringResource(
                                            R.string.appsettings_app_settings_sync_2,
                                        )
                                    } else {
                                        stringResource(R.string.appsettings_app_settings_sync_3)
                                    },
                                    fontSize = 12.sp,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
