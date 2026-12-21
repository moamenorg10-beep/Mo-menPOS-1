package com.moamen.pos.ui.screens.products

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import com.moamen.pos.R
import com.moamen.pos.domain.stock.ScaleBarcodeConfig

/**
 * حقل رمز المنتج في ملصق الميزان (PLU) في نموذج المنتج. يظهر فقط عند تفعيل «باركود الميزان»؛ أرقام فقط
 * بحد [maxDigits] خانات (من إعدادات الميزان)، والأصفار البادئة تُهمل عند الحفظ (الرمز 00123 هو نفسه 123).
 */
@Composable
fun ProductScaleSection(
    plu: String,
    maxDigits: Int = ScaleBarcodeConfig.DEFAULT_PLU_DIGITS,
    onChange: (String) -> Unit,
) {
    OutlinedTextField(
        value = plu,
        onValueChange = { input -> onChange(input.filter { it.isDigit() }.take(maxDigits)) },
        label = { Text(stringResource(R.string.product_scale_plu_label)) },
        supportingText = { Text(stringResource(R.string.product_scale_plu_hint)) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = Modifier.fillMaxWidth(),
    )
}
