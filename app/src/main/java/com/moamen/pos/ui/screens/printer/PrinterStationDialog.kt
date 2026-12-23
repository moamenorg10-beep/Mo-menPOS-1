@file:OptIn(ExperimentalLayoutApi::class)

package com.moamen.pos.ui.screens.printer

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.ManagedActivityResultLauncher
import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.moamen.pos.R
import com.moamen.pos.ui.components.FullScreenAlert
import com.moamen.pos.ui.icons.Refresh
import com.moamen.pos.ui.theme.PosDanger
import com.moamen.pos.ui.theme.PosPrimary
import com.moamen.pos.util.PrintStation
import com.moamen.pos.util.PrintStationRules
import com.moamen.pos.util.PrintStationRules.Problem
import com.moamen.pos.util.PrintStationStore
import com.moamen.pos.util.PrinterConfigManager

/** نص رسالة مشكلة التحقق من المحطة (من `strings.xml`). */
@StringRes
internal fun Problem.messageRes(): Int =
    when (this) {
        Problem.BLANK_NAME -> R.string.printer_station_problem_blank_name
        Problem.DUPLICATE_NAME -> R.string.printer_station_problem_duplicate_name
        Problem.BAD_CONNECTION -> R.string.printer_station_problem_bad_connection
        Problem.MISSING_BLUETOOTH_ADDRESS -> R.string.printer_station_problem_missing_bluetooth
        Problem.BAD_NETWORK_ADDRESS -> R.string.printer_station_problem_bad_network_address
        Problem.BAD_PORT -> R.string.printer_station_problem_bad_port
        Problem.BAD_PAPER_WIDTH -> R.string.printer_station_problem_bad_paper
        Problem.USB_ALREADY_USED -> R.string.printer_station_problem_usb_used
    }

/**
 * نافذة إضافة أو تعديل محطة طباعة إضافية ([initial] = null للإضافة).
 * [others] كل المحطات التانية (الافتراضية والإضافية من غير اللي بتتعدّل) لفحص التكرار وقيد USB.
 * التحقق في [PrintStationRules.validate]، والحفظ الفعلي في المستدعي.
 * [a4Enabled] (زر «الطباعة على A4»): بيظهر اختيار «طابعة النظام (A4)»، وبيخفي خيارات الحراري (العنوان وعرض الورق).
 * [suggested] (المرحلة 9): محطة جاية من اكتشاف الطابعات بتملا الحقول في وضع الإضافة (الاسم فاضي علشان المستخدم يسمّيها).
 */
@Suppress("LongParameterList")
@Composable
fun PrinterStationDialog(
    initial: PrintStation?,
    others: List<PrintStation>,
    a4Enabled: Boolean,
    btPermissionLauncher: ManagedActivityResultLauncher<String, Boolean>,
    bluetoothPrintersState: MutableState<List<Pair<String, String>>>,
    onDismiss: () -> Unit,
    onSave: (PrintStation) -> Unit,
    suggested: PrintStation? = null,
) {
    val seed = initial ?: suggested
    val stationId = rememberSaveable { initial?.id ?: PrintStationStore.newStationId() }
    var name by rememberSaveable { mutableStateOf(seed?.name.orEmpty()) }
    var connection by rememberSaveable { mutableStateOf(seed?.connectionType ?: "NETWORK") }
    var btName by rememberSaveable { mutableStateOf(seed?.bluetoothDeviceName.orEmpty()) }
    var btMac by rememberSaveable { mutableStateOf(seed?.bluetoothMacAddress.orEmpty()) }
    var ip by rememberSaveable { mutableStateOf(seed?.networkIpAddress.orEmpty()) }
    var portText by rememberSaveable { mutableStateOf((seed?.networkPort ?: 9100).toString()) }
    var paper by rememberSaveable { mutableIntStateOf(seed?.paperWidth ?: 80) }
    var showErrors by rememberSaveable { mutableStateOf(false) }

    val candidate =
        PrintStation(
            id = stationId,
            connectionType = connection,
            bluetoothDeviceName = if (connection == "BLUETOOTH") btName.trim() else "",
            bluetoothMacAddress = if (connection == "BLUETOOTH") btMac.trim() else "",
            networkIpAddress = if (connection == "NETWORK") ip.trim() else "",
            networkPort = if (connection == "NETWORK") portText.toIntOrNull() ?: 0 else 9100,
            paperWidth = paper,
            name = name.trim(),
        )
    val problem = PrintStationRules.validate(candidate, others)

    // تغيير نوع الاتصال بيظبط الورق معاه: طابعة النظام = A4 دايماً، والحراري 58 أو 80 (القيمة الحالية لو سليمة)
    fun selectConnection(type: String) {
        connection = type
        paper = PrintStationRules.paperFor(type, paper)
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        FullScreenAlert(
            onDismissRequest = onDismiss,
            modifier =
                Modifier
                    .fillMaxWidth(0.95f)
                    .widthIn(max = 480.dp)
                    .imePadding(),
            title = {
                Text(
                    text =
                        stringResource(
                            if (initial == null) R.string.printer_station_dialog_add_title else R.string.printer_station_dialog_edit_title,
                        ),
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                )
            },
            text = {
                Column(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (initial == null && suggested != null) {
                        Text(
                            stringResource(R.string.printer_station_dialog_from_discovery),
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.testTag("station_from_discovery_note"),
                        )
                    }
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it.take(30) },
                        label = { Text(stringResource(R.string.printer_station_name_label)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("station_name_field"),
                    )

                    Text(stringResource(R.string.printer_station_connection_label), fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        StationChoiceChip(R.string.printer_station_conn_bluetooth, connection == "BLUETOOTH") { selectConnection("BLUETOOTH") }
                        StationChoiceChip(R.string.printer_station_conn_network, connection == "NETWORK") { selectConnection("NETWORK") }
                        StationChoiceChip(R.string.printer_station_conn_usb, connection == "USB") { selectConnection("USB") }
                        if (a4Enabled || connection == PrintStation.CONNECTION_SYSTEM) {
                            StationChoiceChip(
                                R.string.printer_station_conn_system,
                                connection == PrintStation.CONNECTION_SYSTEM,
                            ) { selectConnection(PrintStation.CONNECTION_SYSTEM) }
                        }
                    }

                    when (connection) {
                        "BLUETOOTH" -> {
                            StationBluetoothFields(
                                btName = btName,
                                btMac = btMac,
                                onPick = { pickedName, pickedMac ->
                                    btName = pickedName
                                    btMac = pickedMac
                                },
                                onNameChange = { btName = it },
                                onMacChange = { btMac = it },
                                btPermissionLauncher = btPermissionLauncher,
                                bluetoothPrintersState = bluetoothPrintersState,
                            )
                        }

                        "NETWORK" -> {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = ip,
                                    onValueChange = { ip = it.filterNot(Char::isWhitespace).take(45) },
                                    label = { Text(stringResource(R.string.printer_station_ip_label)) },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                                    modifier = Modifier.weight(2f).testTag("station_ip_field"),
                                )
                                OutlinedTextField(
                                    value = portText,
                                    onValueChange = { portText = it.filter(Char::isDigit).take(5) },
                                    label = { Text(stringResource(R.string.printer_station_port_label)) },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.weight(1f).testTag("station_port_field"),
                                )
                            }
                        }

                        "USB" -> {
                            Text(
                                stringResource(R.string.printer_station_usb_note),
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        PrintStation.CONNECTION_SYSTEM -> {
                            Text(
                                stringResource(R.string.printer_station_system_note),
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.testTag("station_system_note"),
                            )
                        }
                    }

                    // خيارات الورق الحراري بتختفي لمحطة A4 (ورقها A4 دايماً)
                    if (connection != PrintStation.CONNECTION_SYSTEM) {
                        Text(stringResource(R.string.printer_station_paper_label), fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            PrintStationRules.SUPPORTED_PAPER_WIDTHS.sorted().forEach { width ->
                                FilterChip(
                                    selected = paper == width,
                                    onClick = { paper = width },
                                    label = { Text(stringResource(R.string.printer_station_paper_mm, width.toString()), fontSize = 12.sp) },
                                )
                            }
                        }
                    }

                    if (showErrors && problem != null) {
                        Text(
                            text = stringResource(problem.messageRes()),
                            color = PosDanger,
                            fontSize = 12.sp,
                            modifier = Modifier.testTag("station_problem_text"),
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (problem == null) onSave(candidate) else showErrors = true
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PosPrimary),
                    modifier = Modifier.testTag("station_save_button"),
                ) {
                    Text(stringResource(R.string.printer_station_save))
                }
            },
            dismissButton = {
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.printer_station_cancel)) }
            },
        )
    }
}

@Composable
private fun StationChoiceChip(
    @StringRes labelRes: Int,
    selected: Boolean,
    onClick: () -> Unit,
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(stringResource(labelRes), fontSize = 12.sp) },
    )
}

@SuppressLint("InlinedApi")
@Composable
private fun StationBluetoothFields(
    btName: String,
    btMac: String,
    onPick: (String, String) -> Unit,
    onNameChange: (String) -> Unit,
    onMacChange: (String) -> Unit,
    btPermissionLauncher: ManagedActivityResultLauncher<String, Boolean>,
    bluetoothPrintersState: MutableState<List<Pair<String, String>>>,
) {
    val context = LocalContext.current
    val noPrintersMessage = stringResource(R.string.printer_station_bt_none)
    var printers by bluetoothPrintersState

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            stringResource(R.string.printer_station_bt_pick),
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.sp,
            modifier = Modifier.weight(1f, fill = false),
        )
        OutlinedButton(
            onClick = {
                val btGranted =
                    ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) ==
                        PackageManager.PERMISSION_GRANTED
                val needsPermission = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !btGranted
                if (needsPermission) {
                    btPermissionLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
                } else {
                    printers = PrinterConfigManager.getPairedBluetoothPrinters(context)
                    if (printers.isEmpty()) {
                        Toast.makeText(context, noPrintersMessage, Toast.LENGTH_LONG).show()
                    }
                }
            },
            shape = RoundedCornerShape(8.dp),
        ) {
            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
            Text(stringResource(R.string.printer_station_bt_refresh), fontSize = 11.sp, modifier = Modifier.padding(start = 4.dp))
        }
    }

    if (printers.isEmpty()) {
        Text(
            stringResource(R.string.printer_station_bt_none),
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    } else {
        printers.forEach { (printerName, printerMac) ->
            val selected = printerMac.isNotBlank() && printerMac == btMac
            Surface(
                modifier = Modifier.fillMaxWidth().clickable { onPick(printerName, printerMac) },
                shape = RoundedCornerShape(10.dp),
                color = if (selected) PosPrimary.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, if (selected) PosPrimary else MaterialTheme.colorScheme.outlineVariant),
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Text(printerName, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    Text(printerMac, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }

    Spacer(modifier = Modifier.height(2.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = btName,
            onValueChange = onNameChange,
            label = { Text(stringResource(R.string.printer_station_bt_name_label)) },
            singleLine = true,
            modifier = Modifier.weight(1f),
        )
        OutlinedTextField(
            value = btMac,
            onValueChange = onMacChange,
            label = { Text(stringResource(R.string.printer_station_bt_mac_label)) },
            singleLine = true,
            modifier = Modifier.weight(1f).testTag("station_mac_field"),
        )
    }
}
