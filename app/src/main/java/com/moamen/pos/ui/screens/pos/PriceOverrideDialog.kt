package com.moamen.pos.ui.screens.pos

import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import com.moamen.pos.R
import com.moamen.pos.ui.components.FullScreenAlert
import com.moamen.pos.ui.toInputDouble
import com.moamen.pos.util.Money

/** إدخال سعر جديد للبند؛ [onSave] بالقرش، وnull يعيد السعر الأصلي. */
@Composable
fun PriceOverrideDialog(
    onSave: (Long?) -> Unit,
    onDismiss: () -> Unit,
) {
    var text by rememberSaveable { mutableStateOf("") }
    val price = text.toInputDouble()?.takeIf { it.isFinite() && it >= 0.0 }
    FullScreenAlert(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.price_override_button)) },
        text = {
            OutlinedTextField(text, { text = it }, label = { Text(stringResource(R.string.price_override_label)) }, singleLine = true)
        },
        confirmButton = {
            TextButton(onClick = { price?.let { onSave(Money.fromPounds(it)) } }, enabled = price != null) {
                Text(stringResource(R.string.price_override_save))
            }
        },
        dismissButton = { TextButton(onClick = { onSave(null) }) { Text(stringResource(R.string.price_override_reset)) } },
    )
}
