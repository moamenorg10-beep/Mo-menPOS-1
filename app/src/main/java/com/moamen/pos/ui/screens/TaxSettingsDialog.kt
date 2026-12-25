package com.moamen.pos.ui.screens

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.moamen.pos.R
import com.moamen.pos.domain.pricing.TaxRoundingModes
import com.moamen.pos.ui.components.FullScreenAlert
import com.moamen.pos.ui.screens.appsettings.sanitizeDecimalInput
import com.moamen.pos.ui.theme.Blue600
import com.moamen.pos.ui.theme.PosPrimary
import com.moamen.pos.ui.toInputDouble
import com.moamen.pos.ui.viewmodel.PosViewModel
import com.moamen.pos.ui.viewmodel.SettingsViewModel
import org.koin.androidx.compose.koinViewModel

/**
 * Tax Settings Quick Dialog for "الضرائب"
 */
@Composable
fun TaxSettingsDialog(
    viewModel: PosViewModel,
    onDismiss: () -> Unit,
) {
    val settingsViewModel: SettingsViewModel = koinViewModel()
    val context = LocalContext.current
    val settingsSavedMessage = stringResource(R.string.tax_settings_saved)
    val appSettings by viewModel.appSettings.collectAsStateWithLifecycle()

    var enableTax by remember { mutableStateOf(appSettings.enableVatTax) }
    val initialTaxRate = remember { appSettings.vatRatePercent.toString() }
    var taxRate by remember { mutableStateOf(initialTaxRate) }
    var multiRates by remember { mutableStateOf(appSettings.enableMultiTaxRates) }
    var perLineRounding by remember { mutableStateOf(appSettings.taxRoundingMode == TaxRoundingModes.PER_LINE) }
    var allowExemption by remember { mutableStateOf(appSettings.enableTaxExemption) }
    var showRates by rememberSaveable { mutableStateOf(false) }
    if (showRates) TaxRatesDialog(onDismiss = { showRates = false })

    FullScreenAlert(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Blue600.copy(alpha = 0.15f),
                    modifier = Modifier.size(34.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("TAX", fontWeight = FontWeight.Black, fontSize = 11.sp, color = Blue600)
                    }
                }
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    stringResource(R.string.tax_settings_dialog_2),
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        stringResource(R.string.tax_settings_dialog_3),
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Switch(
                        checked = enableTax,
                        onCheckedChange = { enableTax = it },
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = taxRate,
                    onValueChange = { taxRate = sanitizeDecimalInput(it) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    label = { Text(stringResource(R.string.tax_settings_dialog_1), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    singleLine = true,
                    enabled = enableTax,
                    modifier = Modifier.fillMaxWidth(),
                )

                TaxOptionSwitch(R.string.tax_settings_multi_rates, multiRates, enableTax) { multiRates = it }
                if (multiRates && enableTax) {
                    TextButton(onClick = { showRates = true }) { Text(stringResource(R.string.tax_settings_manage_rates)) }
                }
                TaxOptionSwitch(R.string.tax_settings_rounding_per_line, perLineRounding, enableTax) { perLineRounding = it }
                TaxOptionSwitch(R.string.tax_settings_exemption, allowExemption, enableTax) { allowExemption = it }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val rate = sanitizeDecimalInput(taxRate).toInputDouble()
                    // لا نكتب النسبة إلا إن عدّلها المستخدم هنا؛ وإلا قد تُرجع نسبة افتراضية غُيّرت من شاشة النسب أثناء فتح النافذة
                    val editedRate = if (taxRate != initialTaxRate) rate else null
                    if (enableTax && (rate == null || !rate.isFinite() || rate < 0.0 || rate > 100.0)) {
                        // نسبة فارغة أو غير صالحة: لا نحفظ ولا نفترض 14%
                        Toast.makeText(context, "أدخل نسبة ضريبة صحيحة بين 0 و100", Toast.LENGTH_SHORT).show()
                    } else {
                        val saved =
                            settingsViewModel.updateAppSettings(
                                appSettings.copy(
                                    enableVatTax = enableTax,
                                    vatRatePercent = editedRate ?: appSettings.vatRatePercent,
                                    enableMultiTaxRates = multiRates,
                                    taxRoundingMode = if (perLineRounding) TaxRoundingModes.PER_LINE else TaxRoundingModes.PER_INVOICE,
                                    enableTaxExemption = allowExemption,
                                ),
                            )
                        if (saved) {
                            Toast.makeText(context, settingsSavedMessage, Toast.LENGTH_SHORT).show()
                            onDismiss()
                        } else {
                            Toast.makeText(context, "ليست لديك صلاحية تعديل الإعدادات", Toast.LENGTH_SHORT).show()
                        }
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = PosPrimary),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.height(44.dp),
            ) {
                Text(stringResource(R.string.common_save), fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.height(44.dp)) {
                Text(stringResource(R.string.common_cancel), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        },
    )
}

@Composable
private fun TaxOptionSwitch(
    labelRes: Int,
    checked: Boolean,
    enabled: Boolean,
    onChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(stringResource(labelRes), fontSize = 12.sp, modifier = Modifier.weight(1f))
        Switch(checked = checked, enabled = enabled, onCheckedChange = onChange)
    }
}
