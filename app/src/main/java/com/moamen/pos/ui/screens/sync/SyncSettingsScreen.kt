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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.moamen.pos.data.model.Shift
import com.moamen.pos.sync.DriveFolder
import com.moamen.pos.sync.DriveTokenResult
import com.moamen.pos.sync.GuardedResult
import com.moamen.pos.sync.JoinResult
import com.moamen.pos.sync.StoreCompatibility
import com.moamen.pos.sync.StorePeek
import com.moamen.pos.sync.SyncMode
import com.moamen.pos.ui.icons.ArrowBack
import com.moamen.pos.ui.screens.appsettings.SettingsCard
import com.moamen.pos.ui.theme.PosDanger
import com.moamen.pos.ui.viewmodel.PosViewModel
import com.moamen.pos.ui.viewmodel.SessionViewModel
import com.moamen.pos.util.AppDispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.androidx.compose.koinViewModel

/** مراحل نافذة الانضمام إلى المتجر. */
private sealed class JoinUi {
    object Checking : JoinUi()

    object ConfirmCreate : JoinUi()

    data class ConfirmJoin(
        val storeId: String,
    ) : JoinUi()

    object Working : JoinUi()

    data class Message(
        val text: String,
    ) : JoinUi()
}

/**
 * شاشة إعدادات المزامنة (المرحلة 8): الحالة، ربط مجلد Drive والانضمام إلى المتجر، الأجهزة، التنبيهات،
 * «زامن الآن»، إغلاق وردية جهاز ضائع، ومغادرة المتجر. كلها للمدير صاحب صلاحية الإعدادات؛ غيره يرى الحالة فقط.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SyncSettingsScreen(
    viewModel: PosViewModel,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sessionViewModel: SessionViewModel = koinViewModel()
    val state by viewModel.sync.state.collectAsStateWithLifecycle()
    val user by sessionViewModel.currentUser.collectAsStateWithLifecycle()
    val remoteShifts by viewModel.sync.remoteOpenShifts.collectAsStateWithLifecycle(initialValue = emptyList())
    val canChange = remember(user) { viewModel.sync.canChangeSwitch() }

    var joinUi by remember { mutableStateOf<JoinUi?>(null) }
    var busy by remember { mutableStateOf(false) }
    var showLeaveConfirm by remember { mutableStateOf(false) }
    var shiftToClose by remember { mutableStateOf<Shift?>(null) }

    fun toast(text: String) = Toast.makeText(context, text, Toast.LENGTH_LONG).show()

    fun startPeek() {
        joinUi = JoinUi.Checking
        viewModel.sync.peekStore { result ->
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
        val auth = viewModel.sync.authManager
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
                    viewModel.sync.onAuthChanged()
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
                toast("لم يُختر مجلد")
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
                    toast("تعذّر الحصول على صلاحية دائمة على المجلد. اختر مجلداً آخر.")
                }
            }
        }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("إعدادات المزامنة", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع")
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
                        Text("الحالة", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Text("المزامنة: ${syncModeLabel(state.mode)}", fontSize = 13.sp)
                        Text("مجلد Drive: ${state.linkedLabel ?: if (state.linkedEmail != null) "مربوط" else "غير مربوط"}", fontSize = 13.sp)
                        if (state.storeId.isNotBlank()) {
                            Text("رقم المتجر: ${state.storeId.takeLast(8)}", fontSize = 13.sp)
                        }
                        Text("آخر مزامنة: ${formatSyncTime(state.lastSyncAt)}", fontSize = 13.sp)
                        Text("عمليات لم تُرسل: ${state.unsentOperations}", fontSize = 13.sp)
                        if (state.running) Text("جارٍ تنفيذ دورة مزامنة...", fontSize = 13.sp)
                        state.lastError?.let {
                            Text("آخر خطأ: $it", fontSize = 12.sp, color = PosDanger)
                        }
                        if (state.clockSkewed) {
                            Text(
                                "ساعة هذا الجهاز تختلف عن وقت Drive بأكثر من دقيقتين. اضبط التاريخ والوقت.",
                                fontSize = 12.sp,
                                color = PosDanger,
                            )
                        }
                        if (!canChange) {
                            Text(
                                "الربط والانضمام والمغادرة للمدير صاحب صلاحية الإعدادات فقط.",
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
                        Text("مجلد Drive والمتجر", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Text(
                            "سجّل الدخول في تطبيق Drive بحساب Google نفسه على كل أجهزة المتجر، ثم أنشئ مجلداً واحداً " +
                                "(مثلاً «مزامنة المتجر») واختره من هنا على كل جهاز. تُحفظ فيه ملفات المزامنة؛ لا تعدّل ما بداخله ولا تحذفه. " +
                                "قد يتأخر وصول تغييرات جهاز إلى آخر حتى يحدّث Drive المجلد.",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (state.needsRelink && state.linkedEmail != null) {
                            Text("يلزم ربط المجلد من جديد (سُحبت الصلاحية أو حُذف المجلد).", fontSize = 12.sp, color = PosDanger)
                            Button(
                                enabled = canChange && !busy,
                                onClick = { folderLauncher.launch(null) },
                            ) { Text("إعادة الربط") }
                        }
                        OutlinedButton(
                            enabled = canChange && !busy,
                            onClick = { folderLauncher.launch(null) },
                        ) { Text(if (state.linkedEmail == null) "اختيار مجلد Drive" else "تغيير المجلد") }

                        if (state.mode == SyncMode.UNLINKED && state.linkedEmail != null && !state.needsRelink) {
                            Button(enabled = canChange && !busy, onClick = { startPeek() }) {
                                Text("الانضمام إلى المتجر أو إنشاؤه")
                            }
                        }
                        if (state.mode == SyncMode.ENABLED) {
                            Button(
                                enabled = !state.running,
                                onClick = {
                                    viewModel.sync.syncNow { toast("انتهت دورة المزامنة") }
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
                            Text("الأجهزة الأخرى في المتجر", fontWeight = FontWeight.Bold, fontSize = 15.sp)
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
                            Text("ورديات مفتوحة على أجهزة أخرى", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            Text(
                                "إن ضاع جهاز أو تعطل وفي ورديته مبيعات، يمكن للمدير إغلاق ورديته من هنا. " +
                                    "تبقى مطابقة الدرج فارغة وتظهر الوردية «غير مطابَقة» في التقارير، والإغلاق نهائي.",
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
                                Text("إغلاق وردية الجهاز الغائب", fontSize = 12.sp)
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
                                "يتوقف هذا الجهاز عن المزامنة نهائياً ويبقى بياناته المحلية كما هي. تختلف عن «إيقاف المزامنة مؤقتاً». " +
                                    "تُرفع عملياتك غير المرسلة أولاً، وإن تعذّر ذلك تُمنع المغادرة إلا بتأكيد مزدوج.",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Button(
                                enabled = canChange,
                                colors = ButtonDefaults.buttonColors(containerColor = PosDanger),
                                onClick = { showLeaveConfirm = true },
                            ) { Text("مغادرة المتجر") }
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
                text = { Text("لا تغلق الشاشة. قد يستغرق الأمر دقيقة إن كان في المتجر بيانات كثيرة.", fontSize = 13.sp) },
                confirmButton = {},
            )
        }

        JoinUi.ConfirmCreate -> {
            AlertDialog(
                onDismissRequest = { joinUi = null },
                title = { Text("هل هذا أول جهاز للمتجر؟", fontWeight = FontWeight.Bold) },
                text = {
                    Text(
                        "لا يوجد متجر في المجلد ${state.linkedLabel ?: ""}. إن أكّدت يُنشأ متجر جديد وتُرفع بيانات هذا الجهاز كلقطة أولى. " +
                            "إن كان لمتجرك جهاز آخر مربوط فتأكد أنك اخترت الحساب نفسه بدل إنشاء متجر ثانٍ.",
                        fontSize = 13.sp,
                    )
                },
                confirmButton = {
                    Button(onClick = {
                        joinUi = JoinUi.Working
                        viewModel.sync.joinOrCreate { result -> joinUi = joinResultUi(result) }
                    }) { Text("نعم، هذا أول جهاز") }
                },
                dismissButton = { OutlinedButton(onClick = { joinUi = null }) { Text("إلغاء") } },
            )
        }

        is JoinUi.ConfirmJoin -> {
            AlertDialog(
                onDismissRequest = { joinUi = null },
                title = { Text("الانضمام إلى متجر موجود", fontWeight = FontWeight.Bold) },
                text = {
                    Text(
                        "وُجد متجر في المجلد ${state.linkedLabel ?: ""} (رقم ${ui.storeId.takeLast(8)}). " +
                            "الانضمام ينزّل بيانات المتجر ويدمجها مع بيانات هذا الجهاز بلا حذف، ويحتاج إنترنت مرة واحدة.",
                        fontSize = 13.sp,
                    )
                },
                confirmButton = {
                    Button(onClick = {
                        joinUi = JoinUi.Working
                        viewModel.sync.joinOrCreate { result -> joinUi = joinResultUi(result) }
                    }) { Text("انضمام") }
                },
                dismissButton = { OutlinedButton(onClick = { joinUi = null }) { Text("إلغاء") } },
            )
        }

        is JoinUi.Message -> {
            AlertDialog(
                onDismissRequest = { joinUi = null },
                title = { Text("المزامنة") },
                text = { Text(ui.text, fontSize = 13.sp) },
                confirmButton = { Button(onClick = { joinUi = null }) { Text("حسناً") } },
            )
        }
    }

    if (showLeaveConfirm) {
        AlertDialog(
            onDismissRequest = { showLeaveConfirm = false },
            title = { Text("مغادرة المتجر؟", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "سيتوقف هذا الجهاز عن المزامنة وتبقى بياناته المحلية. للعودة تنضم إلى المتجر من جديد.",
                    fontSize = 13.sp,
                )
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = PosDanger),
                    onClick = {
                        showLeaveConfirm = false
                        viewModel.sync.leaveStore { result ->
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
                ) { Text("نعم، غادر") }
            },
            dismissButton = { OutlinedButton(onClick = { showLeaveConfirm = false }) { Text("إلغاء") } },
        )
    }

    shiftToClose?.let { shift ->
        AlertDialog(
            onDismissRequest = { shiftToClose = null },
            title = { Text("إغلاق وردية جهاز آخر؟", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "ستُغلق الوردية ${shift.shiftNumber} (${shift.cashierName}) نهائياً، ولن يُحسب فرق الدرج لها. لا يمكن التراجع.",
                    fontSize = 13.sp,
                )
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = PosDanger),
                    onClick = {
                        shiftToClose = null
                        viewModel.sync.closeRemoteShift(shift.id) { closed ->
                            toast(if (closed) "أُغلقت الوردية" else "تعذّر إغلاق الوردية")
                        }
                    },
                ) { Text("إغلاق الوردية") }
            },
            dismissButton = { OutlinedButton(onClick = { shiftToClose = null }) { Text("إلغاء") } },
        )
    }
}

private fun joinResultUi(result: JoinResult): JoinUi? =
    when (result) {
        is JoinResult.Joined -> {
            JoinUi.Message(
                if (result.createdStore) {
                    "أُنشئ المتجر وصار هذا الجهاز الأول فيه (رمز الجهاز ${result.deviceCode}). المزامنة مفعّلة."
                } else {
                    "انضم هذا الجهاز إلى المتجر (رمز الجهاز ${result.deviceCode}). المزامنة مفعّلة."
                },
            )
        }

        is JoinResult.Refused -> {
            JoinUi.Message("صيغة المتجر على Drive أحدث من هذا التطبيق أو يتطلب إصداراً أحدث. حدّث التطبيق.")
        }

        JoinResult.SnapshotNotYetVisible -> {
            JoinUi.Message("لقطة المتجر لم تظهر بعد على Drive. أعد المحاولة بعد قليل.")
        }

        is JoinResult.AlreadyInAnotherStore -> {
            JoinUi.Message("هذا الجهاز مرتبط بمتجر آخر. غادر متجره الحالي أولاً أو اختر حسابه.")
        }

        is JoinResult.Failed -> {
            JoinUi.Message(result.message)
        }
    }
