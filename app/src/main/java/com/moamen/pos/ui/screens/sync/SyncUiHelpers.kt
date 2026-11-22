package com.moamen.pos.ui.screens.sync

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.moamen.pos.R
import com.moamen.pos.sync.PauseSeverity
import com.moamen.pos.sync.SyncAlertType
import com.moamen.pos.sync.SyncMode
import com.moamen.pos.sync.SyncSwitchPolicy
import com.moamen.pos.sync.ToggleResult
import com.moamen.pos.ui.components.activitySyncBackupViewModel
import com.moamen.pos.ui.theme.PosDanger
import com.moamen.pos.ui.viewmodel.PosViewModel
import com.moamen.pos.ui.viewmodel.SyncBackupViewModel
import com.moamen.pos.util.AppDateFormatter
import java.util.Date
import java.util.Locale

/** نص يُعرض بعد تشغيل المفتاح أو إطفائه، أو null إن لم يتغير شيء. */
internal fun syncToggleMessage(result: ToggleResult): String? =
    when (result) {
        ToggleResult.Enabled -> "تم تفعيل المزامنة"
        ToggleResult.Disabled -> "أُوقفت المزامنة مؤقتاً. تبقى التغييرات محفوظة وتُرسل عند التفعيل."
        ToggleResult.AlreadyInState -> null
        is ToggleResult.NeedsStep -> "اختر مجلد Drive وانضم إلى المتجر أولاً من شاشة إعدادات المزامنة."
        is ToggleResult.StoreRefused -> "صيغة المتجر على Drive أحدث من هذا التطبيق. حدّث التطبيق ثم أعد المحاولة."
        is ToggleResult.Failed -> result.message
    }

internal fun syncModeLabel(mode: SyncMode): String =
    when (mode) {
        SyncMode.UNLINKED -> "غير مرتبط بمتجر"
        SyncMode.ENABLED -> "مفعّلة"
        SyncMode.PAUSED -> "متوقفة مؤقتاً"
    }

internal fun syncAlertLabel(type: SyncAlertType): String =
    when (type) {
        SyncAlertType.MISSING_BATCH -> "دفعة ناقصة"
        SyncAlertType.PEER_STOPPED -> "توقف سحب جهاز"
        SyncAlertType.DUPLICATE_MISMATCH -> "ملفان متعارضان"
        SyncAlertType.UPLOAD_CONFLICT -> "تعارض في الرفع"
        SyncAlertType.PENDING_STALE -> "صفوف معلّقة منذ زمن"
    }

internal fun formatSyncTime(ms: Long?): String {
    if (ms == null || ms <= 0L) return "لم تتم بعد"
    return AppDateFormatter("yyyy-MM-dd HH:mm", Locale.ENGLISH).format(Date(ms))
}

/**
 * لافتة دائمة أعلى التطبيق: إيقاف المزامنة (مع تصعيد بعد 24 ساعة و7 أيام)، أو انتهاء جلسة Drive، أو ساعة غير مضبوطة.
 * لا تظهر شيئاً إن كانت المزامنة سليمة. البيع لا يتأثر بأي منها.
 */
@Composable
fun SyncStatusBanner(
    viewModel: PosViewModel,
    modifier: Modifier = Modifier,
) {
    val syncBackupViewModel: SyncBackupViewModel = activitySyncBackupViewModel()
    val state by syncBackupViewModel.sync.state.collectAsStateWithLifecycle()
    val severity = SyncSwitchPolicy.pauseSeverity(state.mode, state.pausedSinceMs, System.currentTimeMillis())

    val lines = mutableListOf<Pair<String, Color>>()
    SyncSwitchPolicy.pausedBannerText(state.mode, state.unsentOperations)?.let {
        lines.add(Pair(it, Color(0xFFB45309)))
    }
    SyncSwitchPolicy.pauseAlertText(severity, state.unsentOperations)?.let {
        lines.add(Pair(it, if (severity == PauseSeverity.ALERT_7D) PosDanger else Color(0xFFB45309)))
    }
    if (state.mode != SyncMode.UNLINKED && state.needsRelink) {
        lines.add(Pair(stringResource(R.string.sync_ui_helpers_9), PosDanger))
    }
    if (state.mode == SyncMode.ENABLED && state.clockSkewed) {
        lines.add(Pair(stringResource(R.string.sync_ui_helpers_4), Color(0xFFB45309)))
    }
    if (lines.isEmpty()) return

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(1.dp)) {
        for ((text, color) in lines) {
            Text(
                text = text,
                color = Color.White,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .background(color)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
            )
        }
    }
}

/**
 * حوار «استعادة على أي حال» بتأكيد مزدوج: يظهر حين مُنعت استعادة أو إعادة تهيئة أو مغادرة لوجود عمليات لم تُرفع.
 * تضع العملية نفسها (في الـViewModel) طلبها هنا، والتأكيد الثاني يعيد تنفيذها بقبول فقد تلك العمليات.
 */
@Composable
fun SyncDestructiveDialog() {
    val syncBackupViewModel: SyncBackupViewModel = activitySyncBackupViewModel()
    val pending by syncBackupViewModel.sync.pendingDestructive.collectAsStateWithLifecycle()
    val current = pending ?: return
    var step by remember(current) { mutableIntStateOf(1) }

    AlertDialog(
        onDismissRequest = { syncBackupViewModel.sync.dismissPendingDestructive() },
        title = {
            Text(
                if (step == 1) stringResource(R.string.sync_ui_helpers_6) else stringResource(R.string.sync_ui_helpers_3),
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
            )
        },
        text = {
            Text(
                if (step == 1) {
                    stringResource(R.string.sync_ui_helpers_1, current.reason.toString(), current.unsentOperations.toString()) +
                        stringResource(R.string.sync_ui_helpers_2)
                } else {
                    stringResource(R.string.sync_ui_helpers_5, current.unsentOperations.toString())
                },
                fontSize = 13.sp,
            )
        },
        confirmButton = {
            Button(
                onClick = {
                    if (step == 1) step = 2 else syncBackupViewModel.sync.confirmPendingDestructive()
                },
                colors = ButtonDefaults.buttonColors(containerColor = PosDanger),
            ) {
                Text(
                    if (step == 1) stringResource(R.string.sync_ui_helpers_7) else stringResource(R.string.sync_ui_helpers_8),
                    fontWeight = FontWeight.Bold,
                )
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = { syncBackupViewModel.sync.dismissPendingDestructive() },
            ) { Text(stringResource(R.string.common_cancel)) }
        },
    )
}
