package com.moamen.pos.ui.screens.reports

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moamen.pos.R
import com.moamen.pos.ui.components.FullScreenAlert
import com.moamen.pos.ui.components.SearchableDropdown

/**
 * اختيار معاملات التقرير (عميل / مورد / منتج / تصنيف / حساب) قبل فتحه، عبر SearchableDropdown الموجود.
 * [optionsFor] يعطي خيارات كل معامل من بيانات التطبيق؛ يبقى زر العرض معطّلًا حتى تُختار كل المعاملات.
 */
@Composable
fun ReportParamPickerDialog(
    def: ReportDef,
    optionsFor: (ReportParam) -> List<ReportParamValue>,
    onDismiss: () -> Unit,
    onConfirm: (Map<ReportParam, ReportParamValue>) -> Unit,
) {
    val selected = remember { mutableStateMapOf<ReportParam, ReportParamValue>() }
    val allChosen = def.params.all { selected.containsKey(it) }

    FullScreenAlert(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = def.titleAr,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                def.params.forEach { param ->
                    val options = optionsFor(param)
                    SearchableDropdown(
                        label = param.labelAr,
                        options = options,
                        selectedOption = selected[param],
                        onOptionSelected = { selected[param] = it },
                        optionToString = { it.label },
                        placeholder = stringResource(R.string.reports_report_param_picker_2) + param.labelAr,
                        searchPlaceholder = stringResource(R.string.reports_report_param_picker_3),
                        enabled = options.isNotEmpty(),
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .testTag("report_param_" + param.name.lowercase()),
                    )
                    if (options.isEmpty()) {
                        Text(
                            text =
                                stringResource(
                                    R.string.reports_report_param_picker_5,
                                ) + param.labelAr + stringResource(R.string.reports_report_param_picker_1),
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(selected.toMap()) },
                enabled = allChosen,
                modifier = Modifier.testTag("report_param_confirm"),
            ) {
                Text(text = stringResource(R.string.reports_report_param_picker_4), fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.common_cancel))
            }
        },
    )
}
