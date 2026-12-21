package com.moamen.pos.ui.screens.inventory

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moamen.pos.R
import com.moamen.pos.domain.imports.ImportField
import com.moamen.pos.domain.imports.ImportNumbers
import com.moamen.pos.domain.imports.ImportPlan
import com.moamen.pos.domain.imports.RowAction
import com.moamen.pos.ui.theme.PosDanger
import com.moamen.pos.ui.theme.PosWarning
import com.moamen.pos.ui.viewmodel.ImportUiState
import com.moamen.pos.ui.viewmodel.ImportViewModel

private const val MAX_ERRORS_SHOWN = 30

/** المعاينة: عدّادات الإجراءات، تنبيهات، ثم الأخطاء بالسطر والسبب. */
@Composable
internal fun ImportWizardPreviewStep(
    state: ImportUiState,
    plan: ImportPlan,
    viewModel: ImportViewModel,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().testTag("import_preview")) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(R.string.import_count_create, plan.count(RowAction.CREATE)), fontWeight = FontWeight.Bold)
            Text(stringResource(R.string.import_count_change, plan.count(RowAction.CHANGE)), fontWeight = FontWeight.Bold)
            Text(stringResource(R.string.import_count_skip, plan.count(RowAction.SKIP)))
            Text(stringResource(R.string.import_count_error, plan.count(RowAction.ERROR)), color = PosDanger)
        }
        if (plan.openingIgnoredCount > 0) {
            Text(stringResource(R.string.import_opening_ignored, plan.openingIgnoredCount), fontSize = 12.sp, color = PosWarning)
        }
        if (ImportField.TAX_RATE in state.mapping && !viewModel.multiTaxEnabled) {
            Text(stringResource(R.string.import_tax_off), fontSize = 12.sp, color = PosWarning)
        }
        if (plan.newTaxRates.isNotEmpty() && viewModel.multiTaxEnabled) {
            NewTaxRatesChoice(plan.newTaxRates, state.createMissingTaxRates, viewModel::setCreateTaxRates)
        }
        ImportErrorList(plan)
    }
}

@Composable
private fun NewTaxRatesChoice(
    basisPoints: List<Long>,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
) {
    val names = basisPoints.joinToString(stringResource(R.string.sc_names_separator)) { ImportNumbers.percentName(it) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked = checked, onCheckedChange = onChange, modifier = Modifier.testTag("import_create_tax"))
        Column {
            Text(stringResource(R.string.import_tax_create, names), fontSize = 13.sp)
            Text(stringResource(R.string.import_tax_create_hint), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun ImportErrorList(plan: ImportPlan) {
    val errors = plan.rows.filter { it.action == RowAction.ERROR }
    if (errors.isEmpty()) return
    Text(stringResource(R.string.import_errors_title), fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 6.dp))
    errors.take(MAX_ERRORS_SHOWN).forEach { row ->
        val field = row.errorField?.let { stringResource(importFieldLabel(it)) }.orEmpty()
        val reason = row.error?.let { stringResource(importErrorLabel(it), field) }.orEmpty()
        Text(stringResource(R.string.import_error_row, row.rowNumber, row.label, reason), fontSize = 12.sp, color = PosDanger)
    }
    if (errors.size > MAX_ERRORS_SHOWN) {
        Text(stringResource(R.string.import_errors_more, errors.size - MAX_ERRORS_SHOWN), fontSize = 12.sp)
    }
}
