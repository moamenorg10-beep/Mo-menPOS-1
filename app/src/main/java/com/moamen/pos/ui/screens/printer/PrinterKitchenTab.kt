package com.moamen.pos.ui.screens.printer

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moamen.pos.ui.icons.Print
import com.moamen.pos.ui.icons.Save
import com.moamen.pos.ui.theme.PosPrimary
import com.moamen.pos.ui.viewmodel.PosViewModel
import com.moamen.pos.ui.viewmodel.SettingsViewModel
import com.moamen.pos.util.PrinterSettings
import org.koin.androidx.compose.koinViewModel

// تبويب 3: فاتورة (بون) المطبخ، إعداداتها ومعاينتها.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrinterKitchenTab(
    uiState: PrinterSettingsScreenState,
    viewModel: PosViewModel,
    activeSettings: PrinterSettings,
    kitchenPreviewText: String,
) {
    val settingsViewModel: SettingsViewModel = koinViewModel()
    val context = LocalContext.current
    val paperWidth by uiState.paperWidth
    var kitchenAutoPrint by uiState.kitchenAutoPrint
    var kitchenShowOrderNumber by uiState.kitchenShowOrderNumber
    var kitchenShowDateTime by uiState.kitchenShowDateTime
    var kitchenShowOrderType by uiState.kitchenShowOrderType
    var kitchenShowCustomerName by uiState.kitchenShowCustomerName
    var kitchenShowDeliveryInfo by uiState.kitchenShowDeliveryInfo
    var kitchenShowAddons by uiState.kitchenShowAddons
    var kitchenShowItemNotes by uiState.kitchenShowItemNotes

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("فاتورة (بون) المطبخ", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = PosPrimary)
                    SettingSwitchRow("طباعة بون المطبخ تلقائياً", "يُطبع مع كل فاتورة بعد إنهاء الدفع على نفس الطابعة", kitchenAutoPrint) { kitchenAutoPrint = it }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    SettingSwitchRow("رقم الطلب", "", kitchenShowOrderNumber) { kitchenShowOrderNumber = it }
                    SettingSwitchRow("التاريخ والوقت", "", kitchenShowDateTime) { kitchenShowDateTime = it }
                    SettingSwitchRow("نوع الطلب", "صالة / سفري / دليفري", kitchenShowOrderType) { kitchenShowOrderType = it }
                    SettingSwitchRow("العميل / الطاولة", "", kitchenShowCustomerName) { kitchenShowCustomerName = it }
                    SettingSwitchRow("هاتف وعنوان التوصيل", "يظهر فقط إذا كانت البيانات مسجلة", kitchenShowDeliveryInfo) { kitchenShowDeliveryInfo = it }
                    SettingSwitchRow("إضافات الأصناف", "مثل: جبن زيادة، صلصة", kitchenShowAddons) { kitchenShowAddons = it }
                    SettingSwitchRow("تعليقات المطبخ", "مثل: بدون بصل، سكر خفيف", kitchenShowItemNotes) { kitchenShowItemNotes = it }
                }
            }
        }

        item {
            Text("معاينة بون المطبخ:", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = PosPrimary)
            Spacer(modifier = Modifier.height(8.dp))
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(8.dp))
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(8.dp))
                        .padding(12.dp),
            ) {
                Text(
                    text = kitchenPreviewText,
                    fontFamily = FontFamily.Monospace,
                    fontSize = if (paperWidth == 58) 11.sp else 12.sp,
                    lineHeight = 17.sp,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = {
                        settingsViewModel.updatePrinterSettings(activeSettings)
                        Toast.makeText(context, "تم حفظ إعدادات فاتورة المطبخ", Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = PosPrimary),
                    shape = RoundedCornerShape(10.dp),
                ) {
                    Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("حفظ", fontWeight = FontWeight.Bold, maxLines = 1)
                }
                OutlinedButton(
                    onClick = {
                        settingsViewModel.testKitchenPrint(activeSettings) { _, msg ->
                            Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                        }
                    },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp),
                ) {
                    Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("طباعة تجريبية", maxLines = 1)
                }
            }
        }
    }
}
