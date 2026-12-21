package com.moamen.pos.ui.screens.barcode

import androidx.compose.foundation.layout.Row
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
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
import com.moamen.pos.ui.icons.QrCodeScanner
import com.moamen.pos.ui.icons.Refresh
import com.moamen.pos.ui.theme.PosPrimary

/**
 * حقل باركود موحّد: كتابة يدوية + مسح بالكاميرا + (اختياري) توليد.
 * [onGenerate] يحسب الباركود الجديد بنفسه ويمرّره إلى [onValueChange]؛ null يُخفي زر التوليد.
 * التفرد عبر الجداول يُفحص عند الحفظ (BarcodeDao.isBarcodeTaken) لا هنا.
 */
@Suppress("LongParameterList") // حقل واجهة: القيمة + الحدث + التسمية + modifier + testTag + توليد اختياري؛ الأخيران لهما قيمة افتراضية
@Composable
fun BarcodeInputField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    testTag: String = "barcode_input",
    onGenerate: (() -> Unit)? = null,
) {
    var showScanner by rememberSaveable { mutableStateOf(false) }
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        singleLine = true,
        modifier = modifier.testTag(testTag),
        trailingIcon = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (onGenerate != null) {
                    IconButton(onClick = onGenerate, modifier = Modifier.testTag("${testTag}_generate")) {
                        Icon(Icons.Default.Refresh, contentDescription = stringResource(R.string.barcode_field_generate), tint = PosPrimary)
                    }
                }
                IconButton(onClick = { showScanner = true }, modifier = Modifier.testTag("${testTag}_scan")) {
                    Icon(Icons.Default.QrCodeScanner, contentDescription = stringResource(R.string.barcode_field_scan), tint = PosPrimary)
                }
            }
        },
    )
    if (showScanner) {
        BarcodeScannerModal(
            onDismiss = { showScanner = false },
            onBarcodeScanned = { code, onResult ->
                val clean = code.trim()
                onValueChange(clean)
                onResult(true, clean)
                showScanner = false
            },
        )
    }
}
