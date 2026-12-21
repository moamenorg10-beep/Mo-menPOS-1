package com.moamen.pos.ui.screens.appsettings

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moamen.pos.R
import com.moamen.pos.domain.stock.ScaleBarcodeConfig
import com.moamen.pos.util.AppSettings

private const val PREFIX_FIELD_DIGITS = 2

/**
 * شكل ملصق الميزان (المرحلة 5د): بادئتا الميزان وعدد خانات رمز المنتج. القيمة المقبولة تُحفظ فور كتابتها،
 * وغير الرقمي أو خارج الحدود لا يُحفظ (البادئة 0 إلى 99، وخانات الرمز من 4 إلى 6). الباقي من الـ13 خانة للقيمة.
 */
@Composable
internal fun ScaleBarcodeFormatItems(
    settings: AppSettings,
    applyAndSave: (AppSettings) -> Unit,
) {
    var fromText by remember(settings.scaleBarcodePrefixFrom) { mutableStateOf(settings.scaleBarcodePrefixFrom.toString()) }
    var toText by remember(settings.scaleBarcodePrefixTo) { mutableStateOf(settings.scaleBarcodePrefixTo.toString()) }
    var pluText by remember(settings.scaleBarcodePluDigits) { mutableStateOf(settings.scaleBarcodePluDigits.toString()) }
    Column(modifier = Modifier.fillMaxWidth().padding(start = 56.dp, end = 16.dp, bottom = 12.dp)) {
        Text(stringResource(R.string.settings_scale_format_hint), fontSize = 12.sp)
        ScaleNumberField(fromText, R.string.settings_scale_prefix_from_label, "scale_prefix_from_input", PREFIX_FIELD_DIGITS) { digits ->
            fromText = digits
            val parsed = digits.toIntOrNull()
            if (parsed != null && parsed != settings.scaleBarcodePrefixFrom) {
                applyAndSave(settings.copy(scaleBarcodePrefixFrom = parsed))
            }
        }
        ScaleNumberField(toText, R.string.settings_scale_prefix_to_label, "scale_prefix_to_input", PREFIX_FIELD_DIGITS) { digits ->
            toText = digits
            val parsed = digits.toIntOrNull()
            if (parsed != null && parsed != settings.scaleBarcodePrefixTo) {
                applyAndSave(settings.copy(scaleBarcodePrefixTo = parsed))
            }
        }
        ScaleNumberField(pluText, R.string.settings_scale_plu_digits_label, "scale_plu_digits_input", 1) { digits ->
            pluText = digits
            val parsed = digits.toIntOrNull()
            val allowed = ScaleBarcodeConfig.MIN_PLU_DIGITS..ScaleBarcodeConfig.MAX_PLU_DIGITS
            if (parsed != null && parsed in allowed && parsed != settings.scaleBarcodePluDigits) {
                applyAndSave(settings.copy(scaleBarcodePluDigits = parsed))
            }
        }
    }
}

@Composable
private fun ScaleNumberField(
    value: String,
    @StringRes label: Int,
    testTag: String,
    maxDigits: Int,
    onDigits: (String) -> Unit,
) {
    OutlinedTextField(
        value = value,
        onValueChange = { raw -> onDigits(raw.filter { it.isDigit() }.take(maxDigits)) },
        label = { Text(stringResource(label), fontSize = 12.sp) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp).testTag(testTag),
        shape = RoundedCornerShape(10.dp),
        singleLine = true,
    )
}
