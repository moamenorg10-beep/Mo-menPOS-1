package com.moamen.pos.ui.screens.appsettings

import android.net.Uri
import androidx.activity.compose.ManagedActivityResultLauncher
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moamen.pos.R
import com.moamen.pos.domain.feature.FeatureId
import com.moamen.pos.ui.icons.Refresh
import com.moamen.pos.ui.icons.RestartAlt
import com.moamen.pos.ui.icons.SettingsBackupRestore
import com.moamen.pos.ui.theme.Amber500
import com.moamen.pos.ui.theme.Emerald500
import com.moamen.pos.ui.theme.Emerald600
import com.moamen.pos.ui.theme.PosPrimary
import com.moamen.pos.ui.theme.Sky600
import com.moamen.pos.ui.theme.Slate100
import com.moamen.pos.util.AppSettings

@OptIn(ExperimentalMaterial3Api::class)
fun LazyListScope.AppSettingsBackupSection(
    uiState: AppSettingsScreenState,
    applyAndSave: (AppSettings) -> Boolean,
    pickBackupDirLauncher: ManagedActivityResultLauncher<Uri?, Uri?>,
) {
    var settings by uiState.settings
    var searchQuery by uiState.searchQuery
    // =========================================================================
    // 7. النسخ الاحتياطي التلقائي
    // =========================================================================
    if (searchQuery.isBlank() || matchesSettingsSearch(searchQuery, AppSettingsKeywords.BACKUP)) {
        item {
            CategoryHeader(
                title = stringResource(R.string.appsettings_app_settings_14),
                subtitle = stringResource(R.string.appsettings_app_settings_30),
                icon = Icons.Default.SettingsBackupRestore,
                iconColor = Emerald500,
            )
        }

        item {
            SettingsCard {
                // النسخ التلقائي وحدة في الخطة المتقدمة؛ اليدوي متاح دائماً في قسم الاستعادة
                val autoBackupIncluded = uiState.features.isIncludedInPlan(FeatureId.AUTO_BACKUP)
                val autoBackupOn = uiState.features.isVisible(FeatureId.AUTO_BACKUP, settings)
                val autoBackupDescription = stringResource(R.string.appsettings_app_settings_20)
                FeatureToggleItem(
                    title = stringResource(R.string.appsettings_app_settings_24),
                    description =
                        if (autoBackupIncluded) {
                            autoBackupDescription
                        } else {
                            autoBackupDescription + "\n" + stringResource(R.string.modules_plan_required)
                        },
                    icon = Icons.Default.SettingsBackupRestore,
                    iconColor = Emerald500,
                    checked = autoBackupOn,
                    onCheckedChange = { applyAndSave(settings.copy(autoBackupEnabled = it)) },
                    testTag = "toggle_auto_backup_enabled",
                    enabled = autoBackupIncluded || autoBackupOn,
                )
                HorizontalDivider(color = Slate100)

                FeatureToggleItem(
                    title = stringResource(R.string.appsettings_app_settings_47),
                    description = stringResource(R.string.appsettings_app_settings_5),
                    icon = Icons.Default.Refresh,
                    iconColor = Sky600,
                    checked = settings.autoBackupOnLaunch,
                    onCheckedChange = { applyAndSave(settings.copy(autoBackupOnLaunch = it)) },
                    testTag = "toggle_auto_backup_launch",
                )
                HorizontalDivider(color = Slate100)

                FeatureToggleItem(
                    title = stringResource(R.string.appsettings_app_settings_46),
                    description = stringResource(R.string.appsettings_app_settings_6),
                    icon = Icons.Default.RestartAlt,
                    iconColor = Amber500,
                    checked = settings.autoBackupOnExit,
                    onCheckedChange = { applyAndSave(settings.copy(autoBackupOnExit = it)) },
                    testTag = "toggle_auto_backup_exit",
                )
                HorizontalDivider(color = Slate100)

                Column(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    // نص الحقل مستقل عن القيمة المحفوظة: الفراغ أو القيمة خارج 1–168 لا يُحفظ
                    // (كان مسح الحقل يحفظ ساعة واحدة فوراً، ولم تكن لوحة المفاتيح رقمية).
                    var intervalText by remember(settings.autoBackupIntervalHours) {
                        mutableStateOf(settings.autoBackupIntervalHours.toString())
                    }
                    val intervalInvalid = (intervalText.toIntOrNull() ?: 0) !in 1..168
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedTextField(
                            value = intervalText,
                            onValueChange = { raw ->
                                val digits = sanitizeDigitsInput(raw, 3)
                                intervalText = digits
                                val hours = digits.toIntOrNull()
                                if (hours != null && hours in 1..168 && hours != settings.autoBackupIntervalHours) {
                                    applyAndSave(settings.copy(autoBackupIntervalHours = hours))
                                }
                            },
                            label = {
                                Text(
                                    stringResource(R.string.appsettings_app_settings_13),
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    softWrap = false,
                                )
                            },
                            isError = intervalInvalid,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.width(150.dp).testTag("backup_interval_input"),
                            shape = RoundedCornerShape(10.dp),
                        )
                        Text(
                            text = stringResource(R.string.appsettings_app_settings_38, settings.autoBackupIntervalHours.toString()),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Emerald600,
                        )
                    }

                    AutoBackupPasswordField()

                    Button(
                        onClick = { pickBackupDirLauncher.launch(null) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PosPrimary),
                    ) {
                        Text(
                            text =
                                if (settings.backupDirectoryUri.isBlank()) {
                                    stringResource(
                                        R.string.appsettings_app_settings_8,
                                    )
                                } else {
                                    stringResource(R.string.appsettings_app_settings_21)
                                },
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }

                    if (settings.backupDirectoryUri.isNotBlank()) {
                        Text(
                            text = settings.backupDirectoryUri,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}
