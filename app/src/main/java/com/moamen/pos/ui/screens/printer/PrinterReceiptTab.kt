package com.moamen.pos.ui.screens.printer

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.ManagedActivityResultLauncher
import androidx.activity.result.PickVisualMediaRequest
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moamen.pos.R
import com.moamen.pos.ui.icons.Save
import com.moamen.pos.ui.theme.PosPrimary
import com.moamen.pos.ui.viewmodel.SettingsViewModel
import com.moamen.pos.util.PrinterSettings
import org.koin.androidx.compose.koinViewModel

// تبويب 1: تخصيص الفاتورة (الشعار، بيانات المحل، الرسائل، وما يظهر للعميل).
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrinterReceiptTab(
    uiState: PrinterSettingsScreenState,
    activeSettings: PrinterSettings,
    logoPickerLauncher: ManagedActivityResultLauncher<PickVisualMediaRequest, Uri?>,
) {
    val settingsViewModel: SettingsViewModel = koinViewModel()
    val context = LocalContext.current

    LazyColumn(
        modifier =
            Modifier
                .fillMaxSize()
                .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Text(
                text = stringResource(R.string.printer_receipt_tab_12),
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                color = PosPrimary,
            )
        }

        // 1. قسم شعار المطعم واسم الفرع
        item {
            PrinterLogoCard(
                uiState = uiState,
                logoPickerLauncher = logoPickerLauncher,
            )
        }

        // 2. قسم البيانات الأساسية للمطعم
        item {
            PrinterStoreInfoCard(uiState = uiState)
        }

        // 3. قسم الرسالة الترحيبية أسفل الفاتورة المطبوعة
        item {
            PrinterFooterCard(uiState = uiState)
        }

        // 4. ما يظهر على فاتورة العميل
        item {
            PrinterCustomerReceiptCard(uiState = uiState)
        }

        // زر الحفظ
        item {
            Spacer(modifier = Modifier.height(6.dp))
            Button(
                onClick = {
                    settingsViewModel.updatePrinterSettings(activeSettings)
                    Toast.makeText(context, "تم حفظ إعدادات وشعار وتذييل الفاتورة بنجاح!", Toast.LENGTH_SHORT).show()
                },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = PosPrimary),
                shape = RoundedCornerShape(10.dp),
            ) {
                Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("حفظ الإعدادات", fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrinterStoreInfoCard(
    uiState: PrinterSettingsScreenState,
) {
    var storeName by uiState.storeName
    var storeSubtitle by uiState.storeSubtitle
    var taxNumber by uiState.taxNumber
    var phone by uiState.phone
    var address by uiState.address

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = stringResource(R.string.printer_receipt_tab_6),
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                softWrap = false,
            )

            OutlinedTextField(
                value = storeName,
                onValueChange = { storeName = it },
                label = {
                    Text(stringResource(R.string.printer_receipt_tab_5), maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false)
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            OutlinedTextField(
                value = storeSubtitle,
                onValueChange = { storeSubtitle = it },
                label = {
                    Text(stringResource(R.string.printer_receipt_tab_11), maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false)
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            OutlinedTextField(
                value = taxNumber,
                onValueChange = { taxNumber = it },
                label = {
                    Text(stringResource(R.string.printer_receipt_tab_9), maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false)
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            OutlinedTextField(
                value = phone,
                onValueChange = { phone = it },
                label = { Text(stringResource(R.string.common_3), maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            OutlinedTextField(
                value = address,
                onValueChange = { address = it },
                label = {
                    Text(stringResource(R.string.printer_receipt_tab_10), maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false)
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrinterFooterCard(
    uiState: PrinterSettingsScreenState,
) {
    var welcomeMessage by uiState.welcomeMessage
    var footerMessage by uiState.footerMessage
    var footerNote by uiState.footerNote

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = stringResource(R.string.printer_receipt_tab_8),
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                color = PosPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                softWrap = false,
            )

            OutlinedTextField(
                value = welcomeMessage,
                onValueChange = { welcomeMessage = it },
                label = {
                    Text(stringResource(R.string.printer_receipt_tab_7), maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false)
                },
                placeholder = {
                    Text(stringResource(R.string.printer_receipt_tab_3), maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false)
                },
                singleLine = false,
                maxLines = 2,
                modifier = Modifier.fillMaxWidth(),
            )

            OutlinedTextField(
                value = footerMessage,
                onValueChange = { footerMessage = it },
                label = {
                    Text(stringResource(R.string.printer_receipt_tab_17), maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false)
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            OutlinedTextField(
                value = footerNote,
                onValueChange = { footerNote = it },
                label = {
                    Text(stringResource(R.string.printer_receipt_tab_21), maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false)
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

// ما يظهر على فاتورة العميل (مفاتيح الإظهار).
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrinterCustomerReceiptCard(
    uiState: PrinterSettingsScreenState,
) {
    var receiptShowAddons by uiState.receiptShowAddons
    var receiptShowItemNotes by uiState.receiptShowItemNotes
    var receiptShowItemDiscount by uiState.receiptShowItemDiscount
    var receiptShowCustomerInfo by uiState.receiptShowCustomerInfo
    var receiptShowPaymentMethod by uiState.receiptShowPaymentMethod
    var receiptShowTax by uiState.receiptShowTax
    var receiptShowDiscount by uiState.receiptShowDiscount
    var receiptShowBarcode by uiState.receiptShowBarcode

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = stringResource(R.string.printer_receipt_tab_18),
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                color = PosPrimary,
            )
            SettingSwitchRow("إضافات الأصناف", "مثل: جبن زيادة، صلصة، شوت إضافي", receiptShowAddons) { receiptShowAddons = it }
            SettingSwitchRow("تعليقات المطبخ على الصنف", "مثل: بدون بصل. مخصصة للمطبخ وغالباً لا تُعرض للعميل", receiptShowItemNotes) { receiptShowItemNotes = it }
            SettingSwitchRow("خصم الصنف", "إظهار سطر الخصم تحت الصنف", receiptShowItemDiscount) { receiptShowItemDiscount = it }
            SettingSwitchRow("هاتف وعنوان العميل", "يظهر فقط إذا كانت البيانات مسجلة", receiptShowCustomerInfo) { receiptShowCustomerInfo = it }
            SettingSwitchRow("طريقة الدفع", "نقدي / بطاقة / محفظة", receiptShowPaymentMethod) { receiptShowPaymentMethod = it }
            SettingSwitchRow("سطر الضريبة", "يظهر فقط لو الضريبة مفعّلة في إعدادات التطبيق", receiptShowTax) { receiptShowTax = it }
            SettingSwitchRow("سطر الخصم", "يظهر فقط لو الخصم مفعّل في إعدادات التطبيق", receiptShowDiscount) { receiptShowDiscount = it }
            SettingSwitchRow(
                stringResource(R.string.printer_receipt_barcode_title),
                stringResource(R.string.printer_receipt_barcode_subtitle),
                receiptShowBarcode,
            ) { receiptShowBarcode = it }
        }
    }
}
