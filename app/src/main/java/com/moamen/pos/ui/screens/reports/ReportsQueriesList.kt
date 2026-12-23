@file:OptIn(ExperimentalLayoutApi::class)

package com.moamen.pos.ui.screens.reports

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moamen.pos.R
import com.moamen.pos.ui.components.SearchableDropdown
import com.moamen.pos.ui.icons.KeyboardArrowRight
import com.moamen.pos.ui.icons.Save
import com.moamen.pos.ui.icons.Tune
import com.moamen.pos.ui.theme.PosDanger
import com.moamen.pos.ui.theme.PosPrimary

// -------------------------------------------------------------
// صفحة الاستعلامات: شريط «لفترة من / إلى» + أقسام بعناوين حمراء + صفوف بسهم (المرحلة 1)
// -------------------------------------------------------------

/** شريط الفترة: التاريخان المعروضان وأفعاله. */
class ReportsPeriodControls(
    val startLabel: String,
    val endLabel: String,
    val onPickStart: () -> Unit,
    val onPickEnd: () -> Unit,
    val onQuickPeriods: () -> Unit,
    val onSavePeriod: () -> Unit,
)

/** المفاتيح والاختيارات المضمّنة داخل صفوف التقارير. */
class ReportRowOptions(
    val states: Map<String, Boolean>,
    val onChange: (ReportDef, ReportOption, Boolean) -> Unit,
    val cashMethod: ReportCashMethod,
    val onCashMethodChange: (ReportCashMethod) -> Unit,
)

/** فلتر الكاشير على قسم المبيعات؛ لا يظهر ما لم يكن هناك أكثر من خيار. */
class CashierFilter(
    val options: List<ReportParamValue> = emptyList(),
    val selected: ReportParamValue? = null,
    val onChange: (ReportParamValue) -> Unit = {},
)

@Composable
fun ReportsQueriesList(
    period: ReportsPeriodControls,
    rowOptions: ReportRowOptions,
    onOpenReport: (ReportDef) -> Unit,
    cashierFilter: CashierFilter = CashierFilter(),
) {
    Column(modifier = Modifier.fillMaxSize()) {
        ReportsPeriodBar(
            startLabel = period.startLabel,
            endLabel = period.endLabel,
            onPickStart = period.onPickStart,
            onPickEnd = period.onPickEnd,
            onQuickPeriods = period.onQuickPeriods,
            onSavePeriod = period.onSavePeriod,
        )

        LazyColumn(
            modifier =
                Modifier
                    .fillMaxSize()
                    .testTag("reports_queries_list"),
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ReportCatalog.sections.forEach { (section, defs) ->
                item(key = "section_" + section.name) {
                    Text(
                        text = section.titleAr,
                        color = PosDanger,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 16.sp,
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(top = 10.dp, bottom = 2.dp)
                                .testTag("report_section_" + section.name.lowercase()),
                    )
                }
                if (section == ReportSection.SALES) cashierFilterItem(cashierFilter)
                items(defs, key = { "report_" + it.id }) { row ->
                    val def = if (row.titleRes != 0) row.copy(titleAr = stringResource(row.titleRes)) else row
                    ReportRowCard(
                        def = def,
                        optionStates = rowOptions.states,
                        onOptionChange = rowOptions.onChange,
                        cashMethod = rowOptions.cashMethod,
                        onCashMethodChange = rowOptions.onCashMethodChange,
                        onOpen = { onOpenReport(def) },
                    )
                }
            }
        }
    }
}

private fun LazyListScope.cashierFilterItem(filter: CashierFilter) {
    if (filter.options.size <= 1) return
    item(key = "cashier_filter") {
        SearchableDropdown(
            label = stringResource(R.string.ops_cashier),
            options = filter.options,
            selectedOption = filter.selected ?: filter.options.first(),
            onOptionSelected = filter.onChange,
            optionToString = { it.label },
            modifier =
                Modifier
                    .fillMaxWidth()
                    .testTag("report_cashier_filter"),
        )
    }
}

@Composable
private fun ReportsPeriodBar(
    startLabel: String,
    endLabel: String,
    onPickStart: () -> Unit,
    onPickEnd: () -> Unit,
    onQuickPeriods: () -> Unit,
    onSavePeriod: () -> Unit,
) {
    Surface(
        color = Color.White,
        shadowElevation = 2.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.reports_queries_list_1),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = PosPrimary,
                    maxLines = 1,
                    softWrap = false,
                )
                PeriodDateField(
                    value = startLabel,
                    onClick = onPickStart,
                    modifier =
                        Modifier
                            .weight(1f)
                            .testTag("report_period_start"),
                )
                Text(
                    text = stringResource(R.string.orders_screen_2),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = PosPrimary,
                    maxLines = 1,
                    softWrap = false,
                )
                PeriodDateField(
                    value = endLabel,
                    onClick = onPickEnd,
                    modifier =
                        Modifier
                            .weight(1f)
                            .testTag("report_period_end"),
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedButton(
                    onClick = onQuickPeriods,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.testTag("report_quick_periods_button"),
                ) {
                    Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = stringResource(R.string.reports_report_quick_periods_1), fontSize = 12.sp, maxLines = 1, softWrap = false)
                }
                Button(
                    onClick = onSavePeriod,
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = PosPrimary, contentColor = Color.White),
                    modifier = Modifier.testTag("report_save_period_button"),
                ) {
                    Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.common_save),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
    }
}

@Composable
private fun PeriodDateField(
    value: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = PosPrimary.copy(alpha = 0.08f),
        border = BorderStroke(1.dp, PosPrimary.copy(alpha = 0.25f)),
        modifier = modifier.clickable { onClick() },
    ) {
        Text(
            text = value,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = PosPrimary,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 9.dp),
        )
    }
}

@Composable
private fun ReportRowCard(
    def: ReportDef,
    optionStates: Map<String, Boolean>,
    onOptionChange: (ReportDef, ReportOption, Boolean) -> Unit,
    cashMethod: ReportCashMethod,
    onCashMethodChange: (ReportCashMethod) -> Unit,
    onOpen: () -> Unit,
) {
    Card(
        modifier =
            Modifier
                .fillMaxWidth()
                .testTag("report_row_" + def.id),
        shape = RoundedCornerShape(10.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clickable { onOpen() }
                        .padding(horizontal = 14.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = def.titleAr,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (def.options.isNotEmpty() || def.hasCashMethodChoice) {
                Column(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(start = 14.dp, end = 14.dp, bottom = 8.dp),
                ) {
                    def.options.forEach { option ->
                        val stateKey = reportOptionStateKey(def, option)
                        ReportOptionSwitchRow(
                            label = option.labelAr,
                            checked = optionStates[stateKey] ?: option.defaultOn,
                            onCheckedChange = { onOptionChange(def, option, it) },
                            tag = "report_option_" + stateKey,
                        )
                    }
                    if (def.hasCashMethodChoice) {
                        CashMethodChoice(selected = cashMethod, onSelected = onCashMethodChange)
                    }
                }
            }
        }
    }
}

@Composable
private fun ReportOptionSwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    tag: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(tag),
        )
    }
}

/** خيار الدفع في قسم الصندوق: نقدًا / بطاقة (لا «شيك» بقرار المستخدم). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CashMethodChoice(
    selected: ReportCashMethod,
    onSelected: (ReportCashMethod) -> Unit,
) {
    FlowRow(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(top = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = stringResource(R.string.printer_receipt_tab_2),
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.align(Alignment.CenterVertically),
        )
        ReportCashMethod.values().forEach { method ->
            FilterChip(
                selected = selected == method,
                onClick = { onSelected(method) },
                label = {
                    Text(
                        text = method.labelAr,
                        fontSize = 12.sp,
                        fontWeight = if (selected == method) FontWeight.Bold else FontWeight.Normal,
                        maxLines = 1,
                        softWrap = false,
                    )
                },
                colors =
                    FilterChipDefaults.filterChipColors(
                        selectedContainerColor = PosPrimary,
                        selectedLabelColor = Color.White,
                    ),
                modifier = Modifier.testTag("report_cash_method_" + method.name.lowercase()),
            )
        }
    }
}
