package com.moamen.pos.ui.screens.barcode

import androidx.compose.foundation.layout.Row
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.moamen.pos.R
import com.moamen.pos.ui.icons.Close
import com.moamen.pos.ui.icons.QrCodeScanner
import com.moamen.pos.ui.theme.PosPrimary

/**
 * زر مسح باركود لحقول البحث برقم الفاتورة (الطلبات، سجل المشتريات، مرتجعات المشتريات، إلغاء الفاتورة).
 * يفتح الماسح؛ عند قراءة رمز يمرّر النص المنظّف إلى [onScanned] (وعادةً يضعه في حقل البحث) ثم يغلق الماسح.
 * باركود الإيصال (Code128) يحمل رقم الفاتورة نفسه، فالبحث يعمل على الفور بنفس مطابقة البحث اليدوي.
 */
@Composable
fun InvoiceScanButton(
    onScanned: (String) -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = "invoice_scan_button",
    contentDescriptionRes: Int = R.string.invoice_scan_button,
) {
    var showScanner by rememberSaveable { mutableStateOf(false) }
    IconButton(onClick = { showScanner = true }, modifier = modifier.testTag(testTag)) {
        Icon(
            Icons.Default.QrCodeScanner,
            contentDescription = stringResource(contentDescriptionRes),
            tint = PosPrimary,
        )
    }
    if (showScanner) {
        BarcodeScannerModal(
            onDismiss = { showScanner = false },
            onBarcodeScanned = { code, onResult ->
                val clean = code.trim()
                onScanned(clean)
                onResult(true, clean)
                showScanner = false
            },
        )
    }
}

/** زرّا الحذف والمسح معاً لحقول البحث برقم الفاتورة: الحذف يظهر فقط عند وجود نص. */
@Composable
fun InvoiceSearchTrailing(
    query: String,
    onClear: () -> Unit,
    onScanned: (String) -> Unit,
    testTag: String,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (query.isNotEmpty()) {
            IconButton(onClick = onClear) {
                Icon(Icons.Default.Close, contentDescription = stringResource(R.string.common_clear))
            }
        }
        InvoiceScanButton(onScanned = onScanned, testTag = testTag)
    }
}
