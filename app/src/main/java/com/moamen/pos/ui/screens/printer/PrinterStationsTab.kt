package com.moamen.pos.ui.screens.printer

import android.widget.Toast
import androidx.activity.compose.ManagedActivityResultLauncher
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moamen.pos.R
import com.moamen.pos.data.model.Category
import com.moamen.pos.ui.icons.Add
import com.moamen.pos.ui.icons.Delete
import com.moamen.pos.ui.icons.Edit
import com.moamen.pos.ui.icons.Print
import com.moamen.pos.ui.icons.Search
import com.moamen.pos.ui.theme.PosDanger
import com.moamen.pos.ui.theme.PosPrimary
import com.moamen.pos.util.PrintDispatcher
import com.moamen.pos.util.PrintQueueStore
import com.moamen.pos.util.PrintRoutingStore
import com.moamen.pos.util.PrintStation
import com.moamen.pos.util.PrintStationRules
import com.moamen.pos.util.PrintStationStore
import com.moamen.pos.util.PrinterSettings
import kotlinx.coroutines.launch

/**
 * تبويب «المحطات» (بيظهر لما زر «محطات الطباعة المتعددة» مفعّل): المحطة الافتراضية للعرض بس،
 * والمحطات الإضافية بتتضاف وتتعدّل وتتحذف وتتحفظ فوراً في [PrintStationStore] (إعدادات الجهاز)،
 * وتحتها جدول التوجيه ([PrintRoutingStore]) وطابور الطباعة ([PrintQueueStore]).
 */
@Suppress("LongParameterList")
@Composable
fun PrinterStationsTab(
    defaultStation: PrintStation,
    printerSettings: PrinterSettings,
    categories: List<Category>,
    a4Enabled: Boolean,
    warehouseEnabled: Boolean,
    discoveryEnabled: Boolean,
    btPermissionLauncher: ManagedActivityResultLauncher<String, Boolean>,
    bluetoothPrintersState: MutableState<List<Pair<String, String>>>,
) {
    val context = LocalContext.current
    var extras by remember { mutableStateOf(PrintStationStore.loadExtras(context)) }
    var showEditor by rememberSaveable { mutableStateOf(false) }
    var editing by remember { mutableStateOf<PrintStation?>(null) }
    var showDiscovery by rememberSaveable { mutableStateOf(false) }
    var suggested by remember { mutableStateOf<PrintStation?>(null) }
    var pendingDelete by remember { mutableStateOf<PrintStation?>(null) }
    var table by remember { mutableStateOf(PrintRoutingStore.load(context).pruned(extras.map { it.id }.toSet())) }
    var jobs by remember { mutableStateOf(PrintQueueStore.load(context)) }
    var retryingId by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val retryOkMessage = stringResource(R.string.printer_queue_retry_ok)
    val limitReached = extras.size >= PrintStationRules.MAX_EXTRA_STATIONS

    val defaultLabel = stringResource(R.string.printer_station_default_short)
    val followKitchenLabel = stringResource(R.string.printer_routing_follow_kitchen)

    fun persist(updated: List<PrintStation>) {
        PrintStationStore.saveExtras(context, updated)
        extras = PrintStationStore.loadExtras(context)
    }

    LazyColumn(
        modifier =
            Modifier
                .fillMaxSize()
                .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            StationCard(
                title = stringResource(R.string.printer_stations_default_title),
                summary = stationSummary(defaultStation),
                paperWidth = defaultStation.paperWidth,
                note = stringResource(R.string.printer_stations_default_hint),
            )
        }
        item {
            Text(
                text = stringResource(R.string.printer_stations_routing_note),
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        item {
            Text(
                text = stringResource(R.string.printer_stations_extra_header),
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        if (extras.isEmpty()) {
            item {
                Text(
                    text = stringResource(R.string.printer_stations_empty),
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("stations_empty_text"),
                )
            }
        }
        items(extras, key = { it.id }) { station ->
            StationCard(
                title = station.name.ifBlank { station.id },
                summary = stationSummary(station),
                paperWidth = station.paperWidth,
                note = if (station.isA4 && !a4Enabled) stringResource(R.string.printer_station_a4_disabled_note) else null,
                onEdit = {
                    editing = station
                    showEditor = true
                },
                onDelete = { pendingDelete = station },
            )
        }
        item {
            Button(
                onClick = {
                    editing = null
                    showEditor = true
                },
                enabled = !limitReached,
                colors = ButtonDefaults.buttonColors(containerColor = PosPrimary),
                modifier = Modifier.fillMaxWidth().testTag("add_station_button"),
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.printer_stations_add))
            }
            if (discoveryEnabled) {
                OutlinedButton(
                    onClick = { showDiscovery = true },
                    enabled = !limitReached,
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp).testTag("discover_stations_button"),
                ) {
                    Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.printer_discovery_button))
                }
            }
            if (limitReached) {
                Text(
                    text = stringResource(R.string.printer_stations_limit, PrintStationRules.MAX_EXTRA_STATIONS.toString()),
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
        }
        printRoutingItems(
            // محطة A4 بتتوجّه ليها التقارير بس وبس لو زر «الطباعة على A4» مفعّل (المرحلة 7)
            stations = (listOf(defaultStation) + extras).filter { a4Enabled || !it.isA4 },
            defaultLabel = defaultLabel,
            followKitchenLabel = followKitchenLabel,
            table = table,
            categories = categories,
            warehouseEnabled = warehouseEnabled,
            onTableChange = { updated ->
                PrintRoutingStore.save(context, updated)
                table = updated
            },
        )
        printQueueItems(
            jobs = jobs,
            defaultLabel = defaultLabel,
            retryingId = retryingId,
            onRetry = { job ->
                retryingId = job.id
                scope.launch {
                    val result = PrintDispatcher.retry(context, printerSettings, job.id)
                    Toast
                        .makeText(context, result.fold(onSuccess = { retryOkMessage }, onFailure = { it.localizedMessage.orEmpty() }), Toast.LENGTH_LONG)
                        .show()
                    jobs = PrintQueueStore.load(context)
                    retryingId = null
                }
            },
            onDiscard = { job ->
                PrintQueueStore.remove(context, job.id)
                jobs = PrintQueueStore.load(context)
            },
        )
    }

    if (showDiscovery) {
        PrinterDiscoveryDialog(
            stations = listOf(defaultStation) + extras,
            printerSettings = printerSettings,
            a4Enabled = a4Enabled,
            onUse = { station ->
                suggested = station
                editing = null
                showDiscovery = false
                showEditor = true
            },
            onDismiss = { showDiscovery = false },
        )
    }

    if (showEditor) {
        val target = editing
        PrinterStationDialog(
            initial = target,
            suggested = suggested,
            others = (listOf(defaultStation) + extras).filter { it.id != target?.id },
            a4Enabled = a4Enabled,
            btPermissionLauncher = btPermissionLauncher,
            bluetoothPrintersState = bluetoothPrintersState,
            onDismiss = {
                showEditor = false
                suggested = null
            },
            onSave = { saved ->
                val updated =
                    if (target == null) {
                        extras + saved
                    } else {
                        extras.map { if (it.id == saved.id) saved else it }
                    }
                persist(updated)
                showEditor = false
                suggested = null
            },
        )
    }

    pendingDelete?.let { station ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text(stringResource(R.string.printer_stations_delete_title), fontWeight = FontWeight.Bold) },
            text = { Text(stringResource(R.string.printer_stations_delete_message, station.name.ifBlank { station.id })) },
            confirmButton = {
                TextButton(
                    onClick = {
                        persist(extras.filter { it.id != station.id })
                        table = table.withoutStation(station.id).also { PrintRoutingStore.save(context, it) }
                        pendingDelete = null
                    },
                    modifier = Modifier.testTag("confirm_delete_station"),
                ) {
                    Text(stringResource(R.string.printer_stations_delete), color = PosDanger)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text(stringResource(R.string.printer_station_cancel)) }
            },
        )
    }
}

@Composable
private fun stationSummary(station: PrintStation): String {
    val bluetoothName = station.bluetoothDeviceName.ifBlank { station.bluetoothMacAddress }
    return when (station.connectionType) {
        "BLUETOOTH" -> stringResource(R.string.printer_station_summary_bluetooth, bluetoothName)
        "NETWORK" -> stringResource(R.string.printer_station_summary_network, station.networkIpAddress, station.networkPort.toString())
        "USB" -> stringResource(R.string.printer_station_summary_usb)
        PrintStation.CONNECTION_SYSTEM -> stringResource(R.string.printer_station_summary_system)
        else -> stringResource(R.string.printer_station_summary_none)
    }
}

@Composable
private fun paperLabel(paperWidth: Int): String =
    if (paperWidth == PrintStation.PAPER_A4) {
        stringResource(R.string.printer_station_paper_a4)
    } else {
        stringResource(R.string.printer_station_paper_mm, paperWidth.toString())
    }

@Composable
private fun StationCard(
    title: String,
    summary: String,
    paperWidth: Int,
    note: String? = null,
    onEdit: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Default.Print, contentDescription = null, tint = PosPrimary)
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = summary + " • " + paperLabel(paperWidth),
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (note != null) {
                    Text(text = note, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (onEdit != null) {
                IconButton(onClick = onEdit) {
                    Icon(Icons.Default.Edit, contentDescription = stringResource(R.string.printer_stations_edit), tint = PosPrimary)
                }
            }
            if (onDelete != null) {
                IconButton(onClick = onDelete) {
                    Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.printer_stations_delete), tint = PosDanger)
                }
            }
        }
    }
}
