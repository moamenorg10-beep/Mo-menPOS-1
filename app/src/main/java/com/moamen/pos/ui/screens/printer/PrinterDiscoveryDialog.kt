package com.moamen.pos.ui.screens.printer

import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import com.moamen.pos.R
import com.moamen.pos.domain.printing.BluetoothScanPlan
import com.moamen.pos.domain.printing.DiscoveryEntry
import com.moamen.pos.domain.printing.DiscoveryMerge
import com.moamen.pos.domain.printing.DiscoveryPermissions
import com.moamen.pos.ui.theme.PosPrimary
import com.moamen.pos.util.PrintStation
import com.moamen.pos.util.PrinterSettings
import com.moamen.pos.util.discovery.NetworkPrinterScanner
import com.moamen.pos.util.discovery.PrinterDiscovery
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * نافذة اكتشاف الطابعات (المرحلة 9، بتظهر لما زر «اكتشاف الطابعات تلقائياً» مفعّل): بتطلب أذونات البلوتوث الناقصة وتفحص
 * البلوتوث وUSB والشبكة وتعرض النتايج، وبعد اختيار طابعة بتفتح خطوة التأكيد ([DiscoveryConfirmStep]).
 * [stations] المحطات الحالية (لتعليم المضاف بالفعل)، و[onUse] بيستلم المحطة المقترحة علشان نافذة المحطة تتفتح بيها.
 * قفل النافذة بيلغي الفحص ويفك مستقبِلات البلوتوث.
 */
@Composable
fun PrinterDiscoveryDialog(
    stations: List<PrintStation>,
    printerSettings: PrinterSettings,
    a4Enabled: Boolean,
    onUse: (PrintStation) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val state = remember { PrinterDiscoveryState() }
    val scope = rememberCoroutineScope()
    var job by remember { mutableStateOf<Job?>(null) }

    fun scan(granted: Set<String>) {
        job?.cancel()
        val plan = DiscoveryPermissions.plan(Build.VERSION.SDK_INT, granted)
        val batch = state.begin(plan, NetworkPrinterScanner(context).isOnLocalNetwork())
        job =
            scope.launch {
                try {
                    PrinterDiscovery(context).run(
                        bluetooth = plan,
                        onFound = { state.add(batch, it) },
                        onProgress = { state.progress(batch, it) },
                    )
                } finally {
                    state.end(batch)
                }
            }
    }

    val permissionLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            scan(grantedDiscoveryPermissions(context))
        }

    fun begin() {
        val granted = grantedDiscoveryPermissions(context)
        val missing = DiscoveryPermissions.missing(Build.VERSION.SDK_INT, granted)
        if (missing.isEmpty()) scan(granted) else permissionLauncher.launch(missing.toTypedArray())
    }

    LaunchedEffect(Unit) { begin() }

    val selected = state.selected
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        AlertDialog(
            onDismissRequest = onDismiss,
            properties = DialogProperties(usePlatformDefaultWidth = false),
            modifier = Modifier.fillMaxWidth(0.95f).widthIn(max = 480.dp),
            title = {
                val title = if (selected == null) R.string.printer_discovery_title else R.string.printer_discovery_confirm_title
                Text(
                    text = stringResource(title),
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                )
            },
            text = {
                if (selected == null) {
                    DiscoveryResults(state, DiscoveryMerge.merge(state.found.toList(), stations))
                } else {
                    DiscoveryConfirmStep(
                        entry = selected,
                        printerSettings = printerSettings,
                        a4Enabled = a4Enabled,
                        onUse = onUse,
                        onBack = { state.selected = null },
                    )
                }
            },
            confirmButton = {
                if (selected == null) {
                    Button(
                        onClick = { begin() },
                        enabled = !state.scanning,
                        colors = ButtonDefaults.buttonColors(containerColor = PosPrimary),
                        modifier = Modifier.testTag("discovery_rescan_button"),
                    ) {
                        Text(stringResource(R.string.printer_discovery_rescan))
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.printer_discovery_close)) }
            },
        )
    }
}

@Composable
private fun DiscoveryResults(
    state: PrinterDiscoveryState,
    entries: List<DiscoveryEntry>,
) {
    val defaultLabel = stringResource(R.string.printer_station_default_short)
    Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        DiscoveryStatus(state, entries.size)
        entries.forEach { entry -> DiscoveryRow(entry, defaultLabel) { state.selected = entry } }
    }
}

@Composable
private fun DiscoveryStatus(
    state: PrinterDiscoveryState,
    count: Int,
) {
    if (state.scanning) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
            Text(stringResource(R.string.printer_discovery_scanning), fontSize = 12.sp)
        }
        if (state.onLocalNetwork) {
            LinearProgressIndicator(progress = { state.networkProgress }, modifier = Modifier.fillMaxWidth())
            Text(
                text = stringResource(R.string.printer_discovery_network_progress, (state.networkProgress * PERCENT).toInt().toString()),
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    val notes =
        listOfNotNull(
            when {
                state.bluetoothPlan == BluetoothScanPlan.UNAVAILABLE -> {
                    R.string.printer_discovery_note_bt_denied
                }

                state.bluetoothPlan == BluetoothScanPlan.PAIRED_ONLY && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
                    R.string.printer_discovery_note_bt_nearby
                }

                state.bluetoothPlan == BluetoothScanPlan.PAIRED_ONLY -> {
                    R.string.printer_discovery_note_bt_location
                }

                else -> {
                    null
                }
            },
            R.string.printer_discovery_note_no_network.takeIf { !state.onLocalNetwork },
        )
    notes.forEach { Text(stringResource(it), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    if (state.finished) {
        Text(
            text =
                if (count == 0) {
                    stringResource(R.string.printer_discovery_done_none)
                } else {
                    stringResource(R.string.printer_discovery_done, count.toString())
                },
            fontWeight = FontWeight.SemiBold,
            fontSize = 12.sp,
            modifier = Modifier.testTag("discovery_done_text"),
        )
        if (count == 0) {
            Text(
                text = stringResource(R.string.printer_discovery_empty_hint),
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private const val PERCENT = 100
