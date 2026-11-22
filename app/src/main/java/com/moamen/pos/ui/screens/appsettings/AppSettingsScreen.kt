package com.moamen.pos.ui.screens.appsettings

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.moamen.pos.R
import com.moamen.pos.ui.viewmodel.PosViewModel
import com.moamen.pos.ui.viewmodel.SettingsViewModel
import com.moamen.pos.util.AppLog
import com.moamen.pos.util.AppSettings
import com.moamen.pos.util.ImageStorage
import com.moamen.pos.util.withFeatureDefaults
import org.koin.androidx.compose.koinViewModel

private const val BACKUP_PATH_SAVE_FAILED = "تعذر حفظ مسار النسخ الاحتياطي"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppSettingsScreen(
    viewModel: PosViewModel,
    onBack: () -> Unit,
    onOpenSyncSettings: () -> Unit = {},
) {
    val settingsViewModel: SettingsViewModel = koinViewModel()
    val context = LocalContext.current
    val currentSettings by viewModel.appSettings.collectAsStateWithLifecycle()

    // حالة الشاشة: الإعدادات المعروضة وحقول الإدخال والبحث، بنفس مفاتيح الإعادة الأصلية
    val settingsState = remember(currentSettings) { mutableStateOf(currentSettings) }
    val searchQueryState = remember { mutableStateOf("") }
    // حقول الإدخال مستقلة عن القيمة المحفوظة؛ تُزامَن فقط عند تغيّر القيمة من خارج الحقل (استعادة الافتراضي مثلاً).
    // كانت حقول الاسم والعملة مربوطة بـ remember(القيمة المحفوظة) فتُعاد كتابتها أثناء الكتابة، ولا يصح أن تُحفظ فارغة.
    val taxRateInputState = remember { mutableStateOf(currentSettings.vatRatePercent.toString()) }
    LaunchedEffect(currentSettings.vatRatePercent) {
        val typed = parseVatPercentInput(taxRateInputState.value)
        if (typed == null || typed != currentSettings.vatRatePercent) {
            taxRateInputState.value = currentSettings.vatRatePercent.toString()
        }
    }
    val storeNameInputState = remember { mutableStateOf(currentSettings.storeName) }
    LaunchedEffect(currentSettings.storeName) {
        if (storeNameInputState.value.trim() != currentSettings.storeName) {
            storeNameInputState.value = currentSettings.storeName
        }
    }
    val currencyInputState = remember { mutableStateOf(currentSettings.currencySymbol) }
    LaunchedEffect(currentSettings.currencySymbol) {
        if (currencyInputState.value.trim() != currentSettings.currencySymbol) {
            currencyInputState.value = currentSettings.currencySymbol
        }
    }
    val resetConfirmState = remember { mutableStateOf(false) }
    val uiState =
        remember(settingsState, searchQueryState, taxRateInputState, storeNameInputState, currencyInputState, resetConfirmState) {
            AppSettingsScreenState(
                settings = settingsState,
                searchQuery = searchQueryState,
                taxRateInput = taxRateInputState,
                storeNameInput = storeNameInputState,
                currencyInput = currencyInputState,
                showResetConfirm = resetConfirmState,
            )
        }
    var settings by uiState.settings

    /** يحفظ التعديل ويعيد true إن قُبل. عند الرفض (غير مدير) يُعرض تنبيه ولا يجوز للمستدعي إظهار رسالة نجاح. */
    fun applyAndSave(newSettings: AppSettings): Boolean =
        if (settingsViewModel.updateAppSettings(newSettings)) {
            settings = newSettings
            true
        } else {
            Toast.makeText(context, stringResource(R.string.appsettings_app_settings_41), Toast.LENGTH_SHORT).show()
            false
        }

    val pickLogoLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.PickVisualMedia(),
        ) { uri: Uri? ->
            if (uri != null) {
                val localPath = ImageStorage.saveImageToInternalStorage(context, uri, "store_logo_${System.currentTimeMillis()}")
                if (localPath != null) {
                    if (applyAndSave(settings.copy(storeLogoUri = localPath))) {
                        Toast.makeText(context, context.getString(R.string.appsettings_app_settings_27), Toast.LENGTH_SHORT).show()
                    }
                } else {
                    Toast.makeText(context, context.getString(R.string.appsettings_app_settings_2), Toast.LENGTH_SHORT).show()
                }
            }
        }

    val pickBackupDirLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.OpenDocumentTree(),
        ) { uri: Uri? ->
            if (uri == null) return@rememberLauncherForActivityResult
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                )
                if (applyAndSave(settings.copy(backupDirectoryUri = uri.toString()))) {
                    Toast.makeText(context, "تم حفظ مسار النسخ الاحتياطي", Toast.LENGTH_SHORT).show()
                }
            } catch (e: SecurityException) {
                AppLog.w("AppSettingsScreen", "Backup folder permission failed: ${e.javaClass.simpleName}")
                Toast.makeText(context, BACKUP_PATH_SAVE_FAILED, Toast.LENGTH_SHORT).show()
            } catch (e: IllegalArgumentException) {
                AppLog.w("AppSettingsScreen", "Backup folder selection failed: ${e.javaClass.simpleName}")
                Toast.makeText(context, BACKUP_PATH_SAVE_FAILED, Toast.LENGTH_SHORT).show()
            } catch (e: IllegalStateException) {
                AppLog.w("AppSettingsScreen", "Backup folder persistence failed: ${e.javaClass.simpleName}")
                Toast.makeText(context, BACKUP_PATH_SAVE_FAILED, Toast.LENGTH_SHORT).show()
            }
        }

    Scaffold(
        topBar = {
            AppSettingsTopBar(
                uiState = uiState,
                context = context,
                onBack = onBack,
                applyAndSave = ::applyAndSave,
            )
        },
    ) { paddingValues ->
        AppSettingsContent(
            paddingValues = paddingValues,
            uiState = uiState,
            context = context,
            viewModel = viewModel,
            onBack = onBack,
            applyAndSave = ::applyAndSave,
            pickLogoLauncher = pickLogoLauncher,
            pickBackupDirLauncher = pickBackupDirLauncher,
            onOpenSyncSettings = onOpenSyncSettings,
        )
    }
    if (uiState.showResetConfirm.value) {
        AlertDialog(
            onDismissRequest = { uiState.showResetConfirm.value = false },
            title = { Text(stringResource(R.string.appsettings_app_settings_10)) },
            text = {
                Text(
                    stringResource(R.string.appsettings_app_settings_3) +
                        stringResource(R.string.appsettings_app_settings_39),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        uiState.showResetConfirm.value = false
                        val defaults = settings.withFeatureDefaults()
                        if (applyAndSave(defaults)) {
                            uiState.taxRateInput.value = defaults.vatRatePercent.toString()
                            Toast.makeText(context, "تمت استعادة الإعدادات الافتراضية", Toast.LENGTH_SHORT).show()
                        }
                    },
                ) { Text(stringResource(R.string.appsettings_app_settings_9)) }
            },
            dismissButton = {
                TextButton(onClick = { uiState.showResetConfirm.value = false }) { Text(stringResource(R.string.common_cancel)) }
            },
        )
    }
}
