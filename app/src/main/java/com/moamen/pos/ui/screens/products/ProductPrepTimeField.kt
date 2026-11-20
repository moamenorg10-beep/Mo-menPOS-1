package com.moamen.pos.ui.screens.products

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import com.moamen.pos.R
import com.moamen.pos.domain.kitchen.PrepTimeInput

/** حقل «وقت التحضير» بالدقايق في حوار المنتج (بيظهر لما شاشة التحضير تكون مفعّلة). الفاضي = من غير وقت. */
@Composable
fun ProductPrepTimeField(
    value: String,
    onValueChange: (String) -> Unit,
) {
    val invalid = PrepTimeInput.parse(value) is PrepTimeInput.Parsed.Invalid
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(stringResource(R.string.product_prep_time_label)) },
        modifier = Modifier.fillMaxWidth().testTag("product_prep_time_field"),
        isError = invalid,
        supportingText = {
            Text(stringResource(if (invalid) R.string.product_prep_time_invalid else R.string.product_prep_time_hint))
        },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
    )
}
