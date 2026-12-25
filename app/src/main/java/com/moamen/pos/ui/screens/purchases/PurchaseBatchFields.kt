package com.moamen.pos.ui.screens.purchases

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.moamen.pos.R
import java.text.ParsePosition
import java.text.SimpleDateFormat
import java.util.Locale

private val EXPIRY_PATTERN = Regex("""\d{4}-\d{2}-\d{2}""")

@Composable
internal fun PurchaseBatchFields(uiState: PurchasesScreenState) {
    BatchExpiryFields(
        batch = uiState.itemBatchInput,
        onBatchChange = { uiState.itemBatchInput = it },
        expiry = uiState.itemExpiryInput,
        onExpiryChange = { uiState.itemExpiryInput = it },
    )
}

/** رقم التشغيلة وتاريخ الصلاحية (اختياريان): لسطر المشتريات ورصيد الصنف الافتتاحي. */
@Composable
internal fun BatchExpiryFields(
    batch: String,
    onBatchChange: (String) -> Unit,
    expiry: String,
    onExpiryChange: (String) -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = batch,
            onValueChange = onBatchChange,
            label = { Text(stringResource(R.string.purchase_batch_number)) },
            singleLine = true,
            modifier = Modifier.weight(1f),
        )
        OutlinedTextField(
            value = expiry,
            onValueChange = onExpiryChange,
            label = { Text(stringResource(R.string.purchase_expiry_hint)) },
            singleLine = true,
            modifier = Modifier.weight(1f),
        )
    }
}

/** الفارغ يبقى فارغاً، والتاريخ الصحيح يعود بأرقام لاتينية، وغير الصحيح null. */
internal fun normalizeExpiry(raw: String): String? {
    val text =
        raw
            .trim()
            .map { c ->
                when (c) {
                    in '٠'..'٩' -> '0' + (c - '٠')
                    in '۰'..'۹' -> '0' + (c - '۰')
                    '/' -> '-'
                    else -> c
                }
            }.joinToString("")
    return when {
        text.isEmpty() -> ""
        isCalendarDate(text) -> text
        else -> null
    }
}

private fun isCalendarDate(text: String): Boolean {
    val format = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }
    return EXPIRY_PATTERN.matches(text) && format.parse(text, ParsePosition(0)) != null
}
