package com.moamen.pos.ui.screens.appsettings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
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
import com.moamen.pos.ui.icons.Security
import com.moamen.pos.ui.theme.Indigo500
import com.moamen.pos.util.AppSettings

/** حدّ أقصى للنسبة المئوية الصحيحة لحد الخصم. */
private const val MAX_DISCOUNT_LIMIT_PERCENT = 100
private const val MAX_LIMIT_DIGITS = 3

/**
 * مفتاح صلاحيات العمليات وتجاوز المدير مع حد الخصم الأقصى (المرحلة 2). الحفظ من المدير فقط (يفرضه `AppSettingsStore`).
 * الحد يُدخل رقماً صحيحاً من 0 إلى 100، وغير الرقمي لا يُحفظ.
 */
@Composable
internal fun ActionPermissionsSettingsItems(
    settings: AppSettings,
    applyAndSave: (AppSettings) -> Unit,
) {
    FeatureToggleItem(
        title = stringResource(R.string.action_perms_settings_switch),
        description = stringResource(R.string.action_perms_settings_switch_hint),
        icon = Icons.Default.Security,
        iconColor = Indigo500,
        checked = settings.enableActionPermissions,
        onCheckedChange = { applyAndSave(settings.copy(enableActionPermissions = it)) },
        testTag = "toggle_action_permissions",
    )
    AnimatedVisibility(visible = settings.enableActionPermissions) {
        var limitText by remember(settings.discountLimitPercent) { mutableStateOf(settings.discountLimitPercent.toString()) }
        Column(modifier = Modifier.fillMaxWidth().padding(start = 56.dp, end = 16.dp, bottom = 12.dp)) {
            OutlinedTextField(
                value = limitText,
                onValueChange = { raw ->
                    val digits = raw.filter { it.isDigit() }.take(MAX_LIMIT_DIGITS)
                    val value = digits.toIntOrNull()
                    limitText = if (value != null && value > MAX_DISCOUNT_LIMIT_PERCENT) MAX_DISCOUNT_LIMIT_PERCENT.toString() else digits
                    val parsed = limitText.toIntOrNull()
                    if (parsed != null && parsed != settings.discountLimitPercent) {
                        applyAndSave(settings.copy(discountLimitPercent = parsed))
                    }
                },
                label = { Text(stringResource(R.string.action_perms_discount_limit_label), fontSize = 12.sp) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth().testTag("discount_limit_input"),
                shape = RoundedCornerShape(10.dp),
                singleLine = true,
            )
        }
    }
}
