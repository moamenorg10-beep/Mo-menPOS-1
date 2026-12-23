package com.moamen.pos.ui.screens.sync

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.moamen.pos.R
import com.moamen.pos.data.model.Shift
import com.moamen.pos.sync.DriveFolder
import com.moamen.pos.sync.DriveTokenResult
import com.moamen.pos.sync.GuardedResult
import com.moamen.pos.sync.StoreCompatibility
import com.moamen.pos.sync.StorePeek
import com.moamen.pos.sync.SyncMode
import com.moamen.pos.ui.components.activitySyncBackupViewModel
import com.moamen.pos.ui.icons.ArrowBack
import com.moamen.pos.ui.screens.appsettings.SettingsCard
import com.moamen.pos.ui.theme.PosDanger
import com.moamen.pos.ui.viewmodel.SessionViewModel
import com.moamen.pos.ui.viewmodel.SyncBackupViewModel
import com.moamen.pos.util.AppDispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.androidx.compose.koinViewModel

/**
 * شاشة إعدادات المزامنة (المرحلة 8): الحالة، ربط مجلد Drive والانضمام إلى المتجر، الأجهزة، التنبيهات،
 * «زامن الآن»، إغلاق وردية جهاز ضائع، ومغادرة المتجر. كلها للمدير صاحب صلاحية الإعدادات؛ غيره يرى الحالة فقط.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SyncSettingsScreen(
    onBack: () -> Unit,
) {
    val syncBackupViewModel: SyncBackupViewModel = activitySyncBackupViewModel()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sessionViewModel: SessionViewModel = koinViewModel()
    val state by syncBackupViewModel.sync.state.collectAsStateWithLifecycle()
    val user by sessionViewModel.currentUser.collectAsStateWithLifecycle()
    val remoteShifts by syncBackupViewModel.sync.remoteOpenShifts.collectAsStateWithLifecycle(initialValue = emptyList())
    val canChange = remember(user) { syncBackupViewModel.sync.canChangeSwitch() }

    var joinUi by remember { mutableStateOf<JoinUi?>(null) }
    var busy by rememberSaveable { mutableStateOf(false) }
    var showLeaveConfirm by rememberSaveable { mutableStateOf(false) }
    var shiftToClose by remember { mutableStateOf<Shift?>(null) }

    fun toast(text: String) = Toast.makeText(context, text, Toast.LENGTH_LONG).show()

    fun startPeek() {
        joinUi = JoinUi.Checking
        syncBackupViewModel.sync.peekStore { result ->
            joinUi =
                result.fold(
                    onSuccess = { peek ->
                        when (peek) {
                            StorePeek.NoStore -> {
                                JoinUi.ConfirmCreate
                            }

                            is StorePeek.Exists -> {
                                if (peek.compatibility is StoreCompatibility.Compatible) {
                                    JoinUi.ConfirmJoin(peek.store.storeId)
                                } else {
                                    JoinUi.Message("صيغة المتجر على Drive أحدث من هذا التطبيق أو يتطلب إصداراً أحدث. حدّث التطبيق ثم أعد المحاولة.")
                                }
                            }
                        }
                    },
                    onFailure = { JoinUi.Message("تعذّر الوصول إلى Drive: ${it.message ?: "تحقق من الإنترنت"}") },
                )
        }
    }

    /** ربط مجلد Drive المختار. الصلاحية الدائمة تؤخذ قبل الاستدعاء. */
    fun onFolderChosen(
        folder: Uri,
        thenPeek: Boolean,
    ) {
        val auth = syncBackupViewModel.sync.authManager
        if (auth == null) {
            toast("الربط غير متاح على هذا الجهاز")
            return
        }
        scope.launch {
            busy = true
            val label = withContext(AppDispatchers.io) { DriveFolder.displayName(context, folder) }
            val result = auth.linkFolder(folder.toString(), label)
            busy = false
            when (result) {
                is DriveTokenResult.Token -> {
                    syncBackupViewModel.sync.onAuthChanged()
                    if (thenPeek) startPeek() else toast("تم ربط المجلد")
                }

                is DriveTokenResult.NeedsConsent -> {
                    toast("تعذّر ربط المجلد")
                }

                is DriveTokenResult.Invalid -> {
                    toast("تعذّر ربط المجلد: ${result.message}")
                }

                is DriveTokenResult.Transient -> {
                    toast("تعذّر الوصول إلى المجلد. تأكد أن تطبيق Drive مثبّت ومسجَّل الدخول بحساب المتجر وأن الإنترنت يعمل.")
                }
            }
        }
    }

    val folderLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { folder ->
            if (folder == null) {
                toast(context.getString(R.string.sync_settings_screen_43))
            } else {
                val granted =
                    try {
                        context.contentResolver.takePersistableUriPermission(
                            folder,
                            Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                        )
                        true
                    } catch (_: SecurityException) {
                        false
                    }
                if (granted) {
                    onFolderChosen(folder, thenPeek = state.mode == SyncMode.UNLINKED)
                } else {
                    toast(context.getString(R.string.sync_settings_screen_27))
                }
            }
        }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        stringResource(R.string.appsettings_app_settings_sync_1),
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.common_back))
                    }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // ------------------------------------------------ الحالة
            item {
                SettingsCard {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(stringResource(R.string.sync_settings_screen_21), fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Text(stringResource(R.string.sync_settings_screen_24, syncModeLabel(state.mode).toString()), fontSize = 13.sp)
                        Text("مجلد Drive: ${state.linkedLabel ?: if (state.linkedEmail != null) "مربوط" else "غير مربوط"}", fontSize = 13.sp)
                        if (state.storeId.isNotBlank()) {
                            Text(stringResource(R.string.sync_settings_screen_34, state.storeId.takeLast(8).toString()), fontSize = 13.sp)
                        }
                        Text(
                            stringResource(R.string.sync_settings_screen_10, formatSyncTime(state.lastSyncAt).toString()),
                            fontSize = 13.sp,
                        )
                        Text(stringResource(R.string.sync_settings_screen_38, state.unsentOperations.toString()), fontSize = 13.sp)
                        if (state.running) Text(stringResource(R.string.sync_settings_screen_33), fontSize = 13.sp)
                        state.lastError?.let {
                            Text(stringResource(R.string.sync_settings_screen_9, it.toString()), fontSize = 12.sp, color = PosDanger)
                        }
                        if (state.clockSkewed) {
                            Text(
                                stringResource(R.string.sync_settings_screen_35),
                                fontSize = 12.sp,
                                color = PosDanger,
                            )
                        }
                        if (!canChange) {
                            Text(
                                stringResource(R.string.sync_settings_screen_22),
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            // ------------------------------------------------ الربط والانضمام والمزامنة اليدوية
            item {
                SettingsCard {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(stringResource(R.string.sync_settings_screen_44), fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Text(
                            stringResource(R.string.sync_settings_screen_5) +
                                stringResource(R.string.sync_settings_screen_1) +
                                stringResource(R.string.sync_settings_screen_40),
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (state.needsRelink && state.linkedEmail != null) {
                            Text(stringResource(R.string.sync_settings_screen_54), fontSize = 12.sp, color = PosDanger)
                            Button(
                                enabled = canChange && !busy,
                                onClick = { folderLauncher.launch(null) },
                            ) { Text(stringResource(R.string.sync_settings_screen_11)) }
                        }
                        OutlinedButton(
                            enabled = canChange && !busy,
                            onClick = { folderLauncher.launch(null) },
                        ) { Text(if (state.linkedEmail == null) "اختيار مجلد Drive" else "تغيير المجلد") }

                        if (state.mode == SyncMode.UNLINKED && state.linkedEmail != null && !state.needsRelink) {
                            Button(enabled = canChange && !busy, onClick = { startPeek() }) {
                                Text(stringResource(R.string.sync_settings_screen_18))
                            }
                        }
                        if (state.mode == SyncMode.ENABLED) {
                            Button(
                                enabled = !state.running,
                                onClick = {
                                    syncBackupViewModel.sync.syncNow { toast("انتهت دورة المزامنة") }
                                },
                            ) { Text(if (state.running) "جارية..." else "زامن الآن") }
                        }
                    }
                }
            }

            // ------------------------------------------------ التنبيهات
            if (state.alerts.isNotEmpty()) {
                item {
                    SettingsCard {
                        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("تنبيهات المزامنة", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = PosDanger)
                            state.alerts.forEach { alert ->
                                Column {
                                    Text(
                                        buildString {
                                            append(syncAlertLabel(alert.type))
                                            if (alert.deviceId.isNotBlank()) append(" — جهاز ${alert.deviceId.take(8)}")
                                            alert.batchNo?.let { append(" — دفعة $it") }
                                        },
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                    )
                                    Text(alert.message, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                HorizontalDivider()
                            }
                        }
                    }
                }
            }

            // ------------------------------------------------ الأجهزة
            if (state.mode != SyncMode.UNLINKED) {
                item {
                    SettingsCard {
                        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(stringResource(R.string.sync_settings_screen_17), fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            if (state.peers.isEmpty()) {
                                Text("لم يظهر جهاز آخر بعد.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            state.peers.forEach { peer ->
                                Text(
                                    "الجهاز ${peer.deviceCode.ifBlank { peer.deviceId.take(4) }}  •  آخر دفعة مطبّقة ${peer.lastBatchApplied}  •  آخر ظهور ${formatSyncTime(peer.lastSeenAt)}",
                                    fontSize = 12.sp,
                                )
                            }
                        }
                    }
                }
            }
            // ------------------------------------------------ ورديات أجهزة أخرى
            if (remoteShifts.isNotEmpty()) {
                item {
                    SettingsCard {
                        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(stringResource(R.string.sync_settings_screen_52), fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            Text(
                                stringResource(R.string.sync_settings_screen_2) +
                                    stringResource(R.string.sync_settings_screen_26),
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                items(remoteShifts, key = { it.id }) { shift ->
                    SettingsCard {
                        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("وردية ${shift.shiftNumber} — ${shift.cashierName}", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            Text("بدأت: ${formatSyncTime(shift.startTime)}  •  فواتير: ${shift.orderCount}", fontSize = 12.sp)
                            OutlinedButton(enabled = canChange, onClick = { shiftToClose = shift }) {
                                Text(stringResource(R.string.sync_settings_screen_13), fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
            // ------------------------------------------------ مغادرة المتجر
            if (state.mode != SyncMode.UNLINKED) {
                item {
                    SettingsCard {
                        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("مغادرة المتجر", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = PosDanger)
                            Text(
                                stringResource(R.string.sync_settings_screen_8) +
                                    stringResource(R.string.sync_settings_screen_30),
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Button(
                                enabled = canChange,
                                colors = ButtonDefaults.buttonColors(containerColor = PosDanger),
                                onClick = { showLeaveConfirm = true },
                            ) { Text(stringResource(R.string.sync_settings_screen_47)) }
                        }
                    }
                }
            }
        }
    }

    // ---------------------------------------------------------------- نوافذ الحوار

    when (val ui = joinUi) {
        null -> {
            Unit
        }
        JoinUi.Checking, JoinUi.Working -> {
            AlertDialog(
                onDismissRequest = {},
                title = { Text(if (ui == JoinUi.Checking) "جاري فحص Drive..." else "جاري الانضمام...") },
                text = { Text(stringResource(R.string.sync_settings_screen_41), fontSize = 13.sp) },
                confirmButton = {},
            )
        }
        JoinUi.ConfirmCreate -> {
            AlertDialog(
                onDismissRequest = { joinUi = null },
                title = { Text(stringResource(R.string.sync_settings_screen_51), fontWeight = FontWeight.Bold) },
                text = {
                    Text(
                        stringResource(R.string.sync_settings_screen_6, (state.linkedLabel ?: "").toString()) +
                            stringResource(R.string.sync_settings_screen_15),
                        fontSize = 13.sp,
                    )
                },
                confirmButton = {
                    Button(onClick = {
                        joinUi = JoinUi.Working
                        syncBackupViewModel.sync.joinOrCreate { result -> joinUi = joinResultUi(result) }
                    }) { Text(stringResource(R.string.sync_settings_screen_50)) }
                },
                dismissButton = { OutlinedButton(onClick = { joinUi = null }) { Text(stringResource(R.string.common_cancel)) } },
            )
        }
        is JoinUi.ConfirmJoin -> {
            AlertDialog(
                onDismissRequest = { joinUi = null },
                title = { Text(stringResource(R.string.sync_settings_screen_19), fontWeight = FontWeight.Bold) },
                text = {
                    Text(
                        stringResource(
                            R.string.sync_settings_screen_7,
                            (state.linkedLabel ?: "").toString(),
                            ui.storeId.takeLast(8).toString(),
                        ) +
                            stringResource(R.string.sync_settings_screen_20),
                        fontSize = 13.sp,
                    )
                },
                confirmButton = {
                    Button(onClick = {
                        joinUi = JoinUi.Working
                        syncBackupViewModel.sync.joinOrCreate { result -> joinUi = joinResultUi(result) }
                    }) { Text(stringResource(R.string.sync_settings_screen_25)) }
                },
                dismissButton = { OutlinedButton(onClick = { joinUi = null }) { Text(stringResource(R.string.common_cancel)) } },
            )
        }
        is JoinUi.Message -> {
            AlertDialog(
                onDismissRequest = { joinUi = null },
                title = { Text(stringResource(R.string.sync_settings_screen_23)) },
                text = { Text(ui.text, fontSize = 13.sp) },
                confirmButton = { Button(onClick = { joinUi = null }) { Text(stringResource(R.string.common_28)) } },
            )
        }
    }

    if (showLeaveConfirm) {
        AlertDialog(
            onDismissRequest = { showLeaveConfirm = false },
            title = { Text(stringResource(R.string.sync_settings_screen_48), fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    stringResource(R.string.sync_settings_screen_37),
                    fontSize = 13.sp,
                )
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = PosDanger),
                    onClick = {
                        showLeaveConfirm = false
                        syncBackupViewModel.sync.leaveStore { result ->
                            when (result) {
                                is GuardedResult.Done -> {
                                    toast("غادر هذا الجهاز المتجر")
                                }
                                is GuardedResult.Blocked -> {
                                    if (result.unsentOperations > 0) {
                                        toast("تعذّر رفع ${result.unsentOperations} عملية. أكّد المتابعة من النافذة التالية أو أعد المحاولة.")
                                    } else {
                                        toast("لا تملك صلاحية المغادرة")
                                    }
                                }
                            }
                        }
                    },
                ) { Text(stringResource(R.string.sync_settings_screen_49)) }
            },
            dismissButton = { OutlinedButton(onClick = { showLeaveConfirm = false }) { Text(stringResource(R.string.common_cancel)) } },
        )
    }

    shiftToClose?.let { shift ->
        AlertDialog(
            onDismissRequest = { shiftToClose = null },
            title = { Text(stringResource(R.string.sync_settings_screen_14), fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    stringResource(R.string.sync_settings_screen_36, shift.shiftNumber.toString(), shift.cashierName.toString()),
                    fontSize = 13.sp,
                )
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = PosDanger),
                    onClick = {
                        shiftToClose = null
                        syncBackupViewModel.sync.closeRemoteShift(shift.id) { closed ->
                            toast(if (closed) "أُغلقت الوردية" else "تعذّر إغلاق الوردية")
                        }
                    },
                ) { Text(stringResource(R.string.sync_settings_screen_12)) }
            },
            dismissButton = { OutlinedButton(onClick = { shiftToClose = null }) { Text(stringResource(R.string.common_cancel)) } },
        )
    }
}
