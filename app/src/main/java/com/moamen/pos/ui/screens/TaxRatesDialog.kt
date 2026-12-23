@file:OptIn(ExperimentalLayoutApi::class)

package com.moamen.pos.ui.screens

import android.widget.Toast
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.moamen.pos.R
import com.moamen.pos.data.model.TaxRate
import com.moamen.pos.data.repository.TaxRateOutcome
import com.moamen.pos.domain.pricing.TaxKinds
import com.moamen.pos.domain.pricing.TaxRateSpec
import com.moamen.pos.ui.components.FullScreenAlert
import com.moamen.pos.ui.viewmodel.TaxRateForm
import com.moamen.pos.ui.viewmodel.TaxRatesViewModel
import com.moamen.pos.util.Money
import org.koin.androidx.compose.koinViewModel

/** رسالة نتيجة عملية على نسبة؛ null = نجحت العملية. */
private fun outcomeMessage(outcome: TaxRateOutcome): Int? =
    when (outcome) {
        TaxRateOutcome.OK -> null
        TaxRateOutcome.INVALID -> R.string.tax_rates_err_invalid
        TaxRateOutcome.DUPLICATE_NAME -> R.string.tax_rates_err_duplicate
        TaxRateOutcome.NOT_FOUND -> R.string.tax_rates_err_not_found
        TaxRateOutcome.IN_USE -> R.string.tax_rates_err_in_use
        TaxRateOutcome.DEFAULT_PROTECTED -> R.string.tax_rates_err_default_protected
        TaxRateOutcome.NOT_ALLOWED -> R.string.tax_rates_err_not_allowed
    }

/** قائمة النسب مع الإضافة والتعديل والافتراضي والحذف. تُفتح من إعدادات الضريبة عند تفعيل النسب المتعددة. */
@Composable
fun TaxRatesDialog(onDismiss: () -> Unit) {
    val viewModel: TaxRatesViewModel = koinViewModel()
    val rates by viewModel.rates.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val resources = LocalResources.current
    var editing by remember { mutableStateOf<TaxRate?>(null) }
    var adding by rememberSaveable { mutableStateOf(false) }

    val report: (TaxRateOutcome) -> Boolean = { outcome ->
        val message = outcomeMessage(outcome)
        if (message != null) Toast.makeText(context, resources.getString(message), Toast.LENGTH_SHORT).show()
        message == null
    }

    FullScreenAlert(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.tax_rates_title), fontWeight = FontWeight.Bold) },
        text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                items(rates, key = { it.id }) { rate ->
                    TaxRateRow(
                        rate = rate,
                        onEdit = { editing = rate },
                        onMakeDefault = { viewModel.setDefault(rate.id) { report(it) } },
                        onDelete = { viewModel.delete(rate.id) { report(it) } },
                    )
                    HorizontalDivider()
                }
            }
        },
        confirmButton = { TextButton(onClick = { adding = true }) { Text(stringResource(R.string.tax_rates_add)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.tax_rates_close)) } },
    )
    if (adding || editing != null) {
        TaxRateFormDialog(
            rate = editing,
            viewModel = viewModel,
            onResult = {
                if (report(it)) {
                    adding = false
                    editing = null
                }
            },
            onDismiss = {
                adding = false
                editing = null
            },
        )
    }
}

@Composable
private fun TaxRateRow(
    rate: TaxRate,
    onEdit: () -> Unit,
    onMakeDefault: () -> Unit,
    onDelete: () -> Unit,
) {
    val valueText =
        if (rate.kind == TaxKinds.FIXED) {
            stringResource(R.string.tax_rates_fixed_value, Money.format(rate.rateValue))
        } else {
            "${TaxRateSpec.formatPercent(rate.rateValue)}%"
        }
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            Text(rate.name, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, modifier = Modifier.weight(1f, fill = false))
            Text(valueText, fontSize = 14.sp)
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            if (rate.isDefault) Text(stringResource(R.string.tax_rates_default_badge), fontSize = 11.sp)
            if (!rate.isActive) Text(stringResource(R.string.tax_rates_inactive_badge), fontSize = 11.sp)
            TextButton(onClick = onEdit) { Text(stringResource(R.string.tax_rates_edit)) }
            if (!rate.isDefault && rate.kind == TaxKinds.PERCENT && rate.isActive) {
                TextButton(onClick = onMakeDefault) { Text(stringResource(R.string.tax_rates_make_default)) }
            }
            if (!rate.isDefault) TextButton(onClick = onDelete) { Text(stringResource(R.string.tax_rates_delete)) }
        }
    }
}

@Composable
private fun TaxRateFormDialog(
    rate: TaxRate?,
    viewModel: TaxRatesViewModel,
    onResult: (TaxRateOutcome) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember(rate?.id) { mutableStateOf(rate?.name.orEmpty()) }
    var kind by remember(rate?.id) { mutableStateOf(rate?.kind ?: TaxKinds.PERCENT) }
    var active by remember(rate?.id) { mutableStateOf(rate?.isActive ?: true) }
    var value by remember(rate?.id) {
        mutableStateOf(
            when {
                rate == null -> ""
                rate.kind == TaxKinds.FIXED -> Money.format(rate.rateValue)
                else -> TaxRateSpec.formatPercent(rate.rateValue)
            },
        )
    }
    FullScreenAlert(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (rate == null) R.string.tax_rates_add else R.string.tax_rates_edit)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.tax_rates_name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                KindChips(kind = kind, percentOnly = rate?.isDefault == true, onKind = { kind = it })
                OutlinedTextField(
                    value = value,
                    onValueChange = { value = it },
                    label = { Text(stringResource(valueLabel(kind))) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (rate != null && !rate.isDefault) ActiveRow(active) { active = it }
            }
        },
        confirmButton = {
            TextButton(onClick = { viewModel.save(TaxRateForm(rate?.id, name, kind, value, active), onResult) }) {
                Text(stringResource(R.string.common_save))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) } },
    )
}

@StringRes
private fun valueLabel(kind: String): Int = if (kind == TaxKinds.FIXED) R.string.tax_rates_value_fixed else R.string.tax_rates_value_percent

@Composable
private fun KindChips(
    kind: String,
    percentOnly: Boolean,
    onKind: (String) -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(
            selected = kind == TaxKinds.PERCENT,
            onClick = { onKind(TaxKinds.PERCENT) },
            label = { Text(stringResource(R.string.tax_rates_kind_percent)) },
        )
        FilterChip(
            selected = kind == TaxKinds.FIXED,
            // النسبة الافتراضية تبقى نسبة مئوية؛ تحميها طبقة التحقق أيضاً
            enabled = !percentOnly,
            onClick = { onKind(TaxKinds.FIXED) },
            label = { Text(stringResource(R.string.tax_rates_kind_fixed)) },
        )
    }
}

@Composable
private fun ActiveRow(
    active: Boolean,
    onChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(stringResource(R.string.tax_rates_active), modifier = Modifier.weight(1f, fill = false))
        Switch(checked = active, onCheckedChange = onChange)
    }
}
