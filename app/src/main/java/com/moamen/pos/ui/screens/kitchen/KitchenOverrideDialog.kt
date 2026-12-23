package com.moamen.pos.ui.screens.kitchen

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import com.moamen.pos.R
import com.moamen.pos.domain.kitchen.KitchenTicket
import com.moamen.pos.domain.kitchen.KitchenTimer
import com.moamen.pos.domain.kitchen.PrepTimeInput
import com.moamen.pos.ui.components.FullScreenAlert

/**
 * تعديل الشيف لوقت الطلب كله بالدقايق. الفاضي يرجّع الحساب التلقائي (أطول صنف).
 * [onSave] بتاخد الثواني، أو null لإلغاء التعديل.
 */
@Composable
fun KitchenOverrideDialog(
    ticket: KitchenTicket,
    onSave: (Int?) -> Unit,
    onDismiss: () -> Unit,
) {
    var text by remember { mutableStateOf(PrepTimeInput.toMinutesText(ticket.overrideSeconds)) }
    val parsed = PrepTimeInput.parse(text)
    FullScreenAlert(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.kitchen_display_override_title)) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text(stringResource(R.string.kitchen_display_override_text))
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    modifier = Modifier.testTag("kitchen_override_field"),
                    label = { Text(stringResource(R.string.kitchen_display_override_field)) },
                    placeholder = { Text(PrepTimeInput.toMinutesText(KitchenTimer.expectedSeconds(ticket))) },
                    isError = parsed is PrepTimeInput.Parsed.Invalid,
                    supportingText = {
                        if (parsed is PrepTimeInput.Parsed.Invalid) Text(stringResource(R.string.product_prep_time_invalid))
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { saveParsed(parsed, onSave) },
                enabled = parsed !is PrepTimeInput.Parsed.Invalid,
                modifier = Modifier.testTag("kitchen_override_save"),
            ) { Text(stringResource(R.string.kitchen_display_override_save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.kitchen_display_override_cancel)) }
        },
    )
}

private fun saveParsed(
    parsed: PrepTimeInput.Parsed,
    onSave: (Int?) -> Unit,
) {
    when (parsed) {
        is PrepTimeInput.Parsed.Value -> onSave(parsed.seconds)
        PrepTimeInput.Parsed.Empty -> onSave(null)
        PrepTimeInput.Parsed.Invalid -> Unit
    }
}
