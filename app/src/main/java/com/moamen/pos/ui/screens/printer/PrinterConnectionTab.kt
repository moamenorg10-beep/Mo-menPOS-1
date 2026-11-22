package com.moamen.pos.ui.screens.printer

import android.widget.Toast
import androidx.activity.compose.ManagedActivityResultLauncher
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moamen.pos.R
import com.moamen.pos.ui.icons.Bluetooth
import com.moamen.pos.ui.icons.Lan
import com.moamen.pos.ui.icons.NetworkCheck
import com.moamen.pos.ui.icons.Print
import com.moamen.pos.ui.icons.Save
import com.moamen.pos.ui.icons.Usb
import com.moamen.pos.ui.icons.Wifi
import com.moamen.pos.ui.theme.PosPrimary
import com.moamen.pos.ui.theme.PosSuccess
import com.moamen.pos.ui.theme.Sky600
import com.moamen.pos.ui.viewmodel.PosViewModel
import com.moamen.pos.ui.viewmodel.SettingsViewModel
import com.moamen.pos.util.PrinterSettings
import org.koin.androidx.compose.koinViewModel

// تبويب 0: الربط والاتصال (نوع الاتصال، البلوتوث، الشبكة، الورق، وزر الحفظ والتجربة).
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrinterConnectionTab(
    uiState: PrinterSettingsScreenState,
    viewModel: PosViewModel,
    activeSettings: PrinterSettings,
    btPermissionLauncher: ManagedActivityResultLauncher<String, Boolean>,
    bluetoothPrintersState: MutableState<List<Pair<String, String>>>,
    isTestingState: MutableState<Boolean>,
) {
    val connectionType by uiState.connectionType

    LazyColumn(
        modifier =
            Modifier
                .fillMaxSize()
                .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // 1. اختيار نوع الاتصال
        item {
            PrinterConnectionTypeCard(uiState = uiState)
        }

        // 2. إعدادات البلوتوث (إذا كان مختاراً)
        if (connectionType == "BLUETOOTH") {
            item {
                PrinterBluetoothCard(
                    uiState = uiState,
                    btPermissionLauncher = btPermissionLauncher,
                    bluetoothPrintersState = bluetoothPrintersState,
                )
            }
        }

        // 3. إعدادات الشبكة / Wi-Fi (إذا كان مختاراً)
        if (connectionType == "NETWORK") {
            item {
                PrinterNetworkCard(
                    uiState = uiState,
                    viewModel = viewModel,
                    activeSettings = activeSettings,
                    isTestingState = isTestingState,
                )
            }
        }

        // 4. مواصفات الورق والطباعة (80mm vs 58mm & Toggles)
        item {
            PrinterPaperCard(uiState = uiState)
        }

        // زر حفظ وتجربة الطباعة
        item {
            PrinterSaveTestRow(
                viewModel = viewModel,
                activeSettings = activeSettings,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrinterConnectionTypeCard(
    uiState: PrinterSettingsScreenState,
) {
    var connectionType by uiState.connectionType

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = stringResource(R.string.printer_connection_tab_11),
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ConnectionTypeChip(
                    title = stringResource(R.string.printer_connection_tab_7),
                    icon = Icons.Default.Bluetooth,
                    selected = connectionType == "BLUETOOTH",
                    onClick = { connectionType = "BLUETOOTH" },
                    modifier = Modifier.weight(1f),
                )

                ConnectionTypeChip(
                    title = stringResource(R.string.printer_connection_tab_5),
                    icon = Icons.Default.Wifi,
                    selected = connectionType == "NETWORK",
                    onClick = { connectionType = "NETWORK" },
                    modifier = Modifier.weight(1f),
                )

                ConnectionTypeChip(
                    title = stringResource(R.string.printer_connection_tab_6),
                    icon = Icons.Default.Usb,
                    selected = connectionType == "USB",
                    onClick = { connectionType = "USB" },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrinterNetworkCard(
    uiState: PrinterSettingsScreenState,
    viewModel: PosViewModel,
    activeSettings: PrinterSettings,
    isTestingState: MutableState<Boolean>,
) {
    val settingsViewModel: SettingsViewModel = koinViewModel()
    val context = LocalContext.current
    var networkIpAddress by uiState.networkIpAddress
    var networkPortText by uiState.networkPortText
    var isTestingConnection by isTestingState

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Lan, contentDescription = null, tint = PosPrimary)
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.printer_connection_tab_1),
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = networkIpAddress,
                onValueChange = { networkIpAddress = it },
                label = {
                    Text(
                        stringResource(R.string.printer_connection_tab_8),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        softWrap = false,
                    )
                },
                placeholder = {
                    Text(
                        stringResource(R.string.printer_connection_tab_10),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        softWrap = false,
                    )
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(modifier = Modifier.height(10.dp))

            OutlinedTextField(
                value = networkPortText,
                onValueChange = { networkPortText = it },
                label = {
                    Text(
                        stringResource(R.string.printer_connection_tab_4),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        softWrap = false,
                    )
                },
                placeholder = {
                    Text(
                        stringResource(R.string.printer_connection_tab_2),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        softWrap = false,
                    )
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(modifier = Modifier.height(12.dp))

            Button(
                onClick = {
                    isTestingConnection = true
                    settingsViewModel.testPrint(activeSettings) { success, msg ->
                        isTestingConnection = false
                        Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = Sky600),
                shape = RoundedCornerShape(8.dp),
            ) {
                Icon(Icons.Default.NetworkCheck, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    stringResource(R.string.printer_connection_tab_9),
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    softWrap = false,
                )
            }
        }
    }
}

// زرّا الحفظ وتجربة الطباعة في نهاية تبويب الربط.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrinterSaveTestRow(
    viewModel: PosViewModel,
    activeSettings: PrinterSettings,
) {
    val settingsViewModel: SettingsViewModel = koinViewModel()
    val context = LocalContext.current

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Button(
            onClick = {
                settingsViewModel.updatePrinterSettings(activeSettings)
                Toast.makeText(context, "تم حفظ الإعدادات بنجاح!", Toast.LENGTH_SHORT).show()
            },
            colors = ButtonDefaults.buttonColors(containerColor = PosPrimary),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.weight(1f),
        ) {
            Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                stringResource(R.string.common_save),
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                softWrap = false,
            )
        }

        Button(
            onClick = {
                settingsViewModel.testPrint(activeSettings) { success, msg ->
                    Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                }
            },
            colors = ButtonDefaults.buttonColors(containerColor = PosSuccess),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.weight(1f),
        ) {
            Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                stringResource(R.string.printer_connection_tab_3),
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                softWrap = false,
            )
        }
    }
}
