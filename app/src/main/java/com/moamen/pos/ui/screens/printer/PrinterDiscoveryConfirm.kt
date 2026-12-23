@file:OptIn(ExperimentalLayoutApi::class)

package com.moamen.pos.ui.screens.printer

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moamen.pos.R
import com.moamen.pos.domain.printing.DiscoveryEntry
import com.moamen.pos.domain.printing.DiscoveryMerge
import com.moamen.pos.domain.printing.PrinterGuesser
import com.moamen.pos.domain.printing.PrinterKind
import com.moamen.pos.ui.theme.PosDanger
import com.moamen.pos.ui.theme.PosPrimary
import com.moamen.pos.util.PrintStation
import com.moamen.pos.util.PrintStationRules
import com.moamen.pos.util.PrintStationStore
import com.moamen.pos.util.PrinterSettings
import com.moamen.pos.util.discovery.DiscoveryTestPrint
import com.moamen.pos.util.discovery.TestPrintOutcome
import kotlinx.coroutines.launch

/**
 * خطوة التأكيد بعد اختيار طابعة مكتشفة: النوع المرجَّح بيتعدّل يدوي (حرارية أو عادية)، وعرض الورق للحرارية،
 * وطباعة تجريبية للتأكد، وبعدها «استخدم كمحطة» بيفتح نافذة المحطة معبّأة ([onUse]) علشان المستخدم يسمّيها ويراجعها.
 * الطابعة العادية بتتضاف كمحطة «طابعة النظام (A4)» وبتحتاج زر «الطباعة على A4» مفعّل ([a4Enabled]).
 */
@Composable
internal fun DiscoveryConfirmStep(
    entry: DiscoveryEntry,
    printerSettings: PrinterSettings,
    a4Enabled: Boolean,
    onUse: (PrintStation) -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val candidate = entry.candidate
    val guess = candidate.guess
    var kind by remember(candidate.key) {
        mutableStateOf(if (guess.kind == PrinterKind.REGULAR) PrinterKind.REGULAR else PrinterKind.THERMAL)
    }
    var paper by remember(candidate.key) {
        mutableIntStateOf(guess.paperWidth.takeIf { it in PrintStationRules.SUPPORTED_PAPER_WIDTHS } ?: PrinterGuesser.PAPER_80)
    }
    var testing by rememberSaveable { mutableStateOf(false) }
    var outcome by remember(candidate.key) { mutableStateOf<TestPrintOutcome?>(null) }
    val regular = kind == PrinterKind.REGULAR
    val blocked = regular && !a4Enabled

    Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = candidate.name.ifBlank { stringResource(R.string.printer_discovery_unnamed) },
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
        )
        Text(
            text = stringResource(R.string.printer_discovery_address, candidate.address),
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text =
                stringResource(
                    R.string.printer_discovery_confirm_guess,
                    stringResource(guess.kind.labelRes()),
                    stringResource(guess.confidence.labelRes()),
                ),
            fontSize = 12.sp,
        )
        Text(stringResource(R.string.printer_discovery_confirm_type), fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChip(
                selected = !regular,
                onClick = {
                    kind = PrinterKind.THERMAL
                    outcome = null
                },
                label = { Text(stringResource(R.string.printer_discovery_kind_thermal), fontSize = 12.sp) },
                modifier = Modifier.testTag("discovery_kind_thermal"),
            )
            FilterChip(
                selected = regular,
                onClick = {
                    kind = PrinterKind.REGULAR
                    outcome = null
                },
                label = { Text(stringResource(R.string.printer_discovery_kind_regular), fontSize = 12.sp) },
                modifier = Modifier.testTag("discovery_kind_regular"),
            )
        }
        if (regular) {
            Text(stringResource(R.string.printer_discovery_regular_note), fontSize = 12.sp)
            if (blocked) {
                Text(stringResource(R.string.printer_discovery_regular_needs_a4), fontSize = 12.sp, color = PosDanger)
            }
        } else {
            ThermalTestSection(
                paper = paper,
                testing = testing,
                outcome = outcome,
                onPaper = {
                    paper = it
                    outcome = null
                },
                onTest = {
                    scope.launch {
                        testing = true
                        outcome = DiscoveryTestPrint.run(context, candidate, paper, printerSettings)
                        testing = false
                    }
                },
            )
        }
        Text(stringResource(R.string.printer_discovery_use_hint), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = onBack) { Text(stringResource(R.string.printer_discovery_back)) }
            Button(
                onClick = { DiscoveryMerge.suggestedStation(candidate, PrintStationStore.newStationId(), kind, paper)?.let(onUse) },
                enabled = !blocked && !testing,
                colors = ButtonDefaults.buttonColors(containerColor = PosPrimary),
                modifier = Modifier.testTag("discovery_use_button"),
            ) {
                Text(stringResource(R.string.printer_discovery_use))
            }
        }
    }
}

@Composable
private fun ThermalTestSection(
    paper: Int,
    testing: Boolean,
    outcome: TestPrintOutcome?,
    onPaper: (Int) -> Unit,
    onTest: () -> Unit,
) {
    Text(stringResource(R.string.printer_station_paper_label), fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        PrintStationRules.SUPPORTED_PAPER_WIDTHS.sorted().forEach { width ->
            FilterChip(
                selected = paper == width,
                onClick = { onPaper(width) },
                label = { Text(stringResource(R.string.printer_station_paper_mm, width.toString()), fontSize = 12.sp) },
            )
        }
    }
    OutlinedButton(onClick = onTest, enabled = !testing, modifier = Modifier.fillMaxWidth().testTag("discovery_test_button")) {
        Text(stringResource(if (testing) R.string.printer_discovery_testing else R.string.printer_discovery_test_print))
    }
    when (outcome) {
        TestPrintOutcome.Sent -> {
            Text(stringResource(R.string.printer_discovery_test_ok), fontSize = 12.sp)
        }

        TestPrintOutcome.UsbDenied -> {
            Text(stringResource(R.string.printer_discovery_usb_denied), fontSize = 12.sp, color = PosDanger)
        }

        is TestPrintOutcome.Failed -> {
            Text(stringResource(R.string.printer_discovery_test_failed, outcome.reason), fontSize = 12.sp, color = PosDanger)
        }

        null -> {
            Unit
        }
    }
}
