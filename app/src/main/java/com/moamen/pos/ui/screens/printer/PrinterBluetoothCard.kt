package com.moamen.pos.ui.screens.printer

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.ManagedActivityResultLauncher
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.moamen.pos.R
import com.moamen.pos.ui.icons.Bluetooth
import com.moamen.pos.ui.icons.BluetoothConnected
import com.moamen.pos.ui.icons.Refresh
import com.moamen.pos.ui.icons.Settings
import com.moamen.pos.ui.theme.PosPrimary
import com.moamen.pos.ui.theme.PosSuccess
import com.moamen.pos.util.AppLog
import com.moamen.pos.util.PrinterConfigManager

private const val PAIR_PRINTER_HINT = "افتح إعدادات البلوتوث من هاتف لإقران الطابعة"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrinterBluetoothCard(
    uiState: PrinterSettingsScreenState,
    btPermissionLauncher: ManagedActivityResultLauncher<String, Boolean>,
    bluetoothPrintersState: MutableState<List<Pair<String, String>>>,
) {
    val context = LocalContext.current
    var bluetoothDeviceName by uiState.bluetoothDeviceName
    var bluetoothMacAddress by uiState.bluetoothMacAddress
    var bluetoothPrintersList by bluetoothPrintersState

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Bluetooth, contentDescription = null, tint = PosPrimary)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.printer_bluetooth_card_3),
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }

                OutlinedButton(
                    onClick = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED
                        ) {
                            btPermissionLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
                        } else {
                            val list = PrinterConfigManager.getPairedBluetoothPrinters(context)
                            bluetoothPrintersList = list
                            if (list.isEmpty()) {
                                Toast.makeText(context, "لم يتم العثور على أجهزة مقترنة. تأكد من تشغيل البلوتوث وإقران الطابعة أولاً", Toast.LENGTH_LONG).show()
                            } else {
                                Toast.makeText(context, "تم تحديث القائمة: العثور على ${list.size} طابعة مقترنة", Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                    shape = RoundedCornerShape(8.dp),
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(stringResource(R.string.printer_bluetooth_card_5), fontSize = 11.sp)
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            PrinterBluetoothPrinterList(
                bluetoothPrintersList = bluetoothPrintersList,
                uiState = uiState,
            )

            Spacer(modifier = Modifier.height(10.dp))

            // أزرار وإدخال يدوي لإدارة عنوان الماك
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = bluetoothDeviceName,
                    onValueChange = { bluetoothDeviceName = it },
                    label = {
                        Text(
                            stringResource(R.string.printer_bluetooth_card_2),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            softWrap = false,
                        )
                    },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = bluetoothMacAddress,
                    onValueChange = { bluetoothMacAddress = it },
                    label = {
                        Text(
                            stringResource(R.string.printer_bluetooth_card_6),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            softWrap = false,
                        )
                    },
                    placeholder = { Text("66:22:33:44:55:66", maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false) },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            OutlinedButton(
                onClick = {
                    try {
                        val intent = Intent(Settings.ACTION_BLUETOOTH_SETTINGS)
                        context.startActivity(intent)
                    } catch (e: android.content.ActivityNotFoundException) {
                        AppLog.w("PrinterBluetoothCard", "Bluetooth settings activity unavailable: ${e.javaClass.simpleName}")
                        Toast.makeText(context, PAIR_PRINTER_HINT, Toast.LENGTH_SHORT).show()
                    } catch (e: SecurityException) {
                        AppLog.w("PrinterBluetoothCard", "Bluetooth settings launch denied: ${e.javaClass.simpleName}")
                        Toast.makeText(context, PAIR_PRINTER_HINT, Toast.LENGTH_SHORT).show()
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(8.dp),
            ) {
                Icon(Icons.Default.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    stringResource(R.string.printer_bluetooth_card_1),
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    softWrap = false,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrinterBluetoothPrinterList(
    bluetoothPrintersList: List<Pair<String, String>>,
    uiState: PrinterSettingsScreenState,
) {
    var bluetoothDeviceName by uiState.bluetoothDeviceName
    var bluetoothMacAddress by uiState.bluetoothMacAddress

    // قائمة طابعات البلوتوث المتاحة
    if (bluetoothPrintersList.isNotEmpty()) {
        bluetoothPrintersList.forEach { (name, mac) ->
            val isSelected = (bluetoothMacAddress == mac) || (bluetoothDeviceName == name && bluetoothMacAddress.isBlank())
            Surface(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .clickable {
                            bluetoothDeviceName = name
                            bluetoothMacAddress = mac
                        },
                shape = RoundedCornerShape(8.dp),
                color = if (isSelected) PosPrimary.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, if (isSelected) PosPrimary else MaterialTheme.colorScheme.outlineVariant),
            ) {
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (isSelected) Icons.Default.BluetoothConnected else Icons.Default.Bluetooth,
                            contentDescription = null,
                            tint = if (isSelected) PosPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = name,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 13.sp,
                                color = if (isSelected) PosPrimary else MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "MAC: $mac",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    if (isSelected) {
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = PosSuccess.copy(alpha = 0.15f),
                        ) {
                            Text(
                                text = stringResource(R.string.printer_bluetooth_card_4),
                                color = PosSuccess,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }
            }
        }
    } else {
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = stringResource(R.string.printer_bluetooth_card_7),
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}
