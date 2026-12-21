package com.moamen.pos.ui.screens.inventory

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.moamen.pos.R
import com.moamen.pos.domain.imports.DuplicatePolicy
import com.moamen.pos.domain.imports.ImportTarget
import com.moamen.pos.ui.icons.ArrowBack
import com.moamen.pos.ui.theme.PosDanger
import com.moamen.pos.ui.theme.PosPrimary
import com.moamen.pos.ui.viewmodel.ImportStep
import com.moamen.pos.ui.viewmodel.ImportUiState
import com.moamen.pos.ui.viewmodel.ImportViewModel
import com.moamen.pos.util.BackupHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** معالج الاستيراد بأربع خطوات (المرحلة 5ج): ملف، ربط أعمدة، معاينة، تنفيذ. */
@Suppress("LongMethod")
@Composable
fun ImportWizardDialog(
    viewModel: ImportViewModel,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val defaultUnit = stringResource(R.string.import_default_unit)
    val synonyms = importSynonyms(resources)

    LaunchedEffect(viewModel) { viewModel.setSynonyms(synonyms) }
    DisposableEffect(viewModel) { onDispose { viewModel.reset() } }

    val picker =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
            if (uri != null) {
                scope.launch {
                    val text = withContext(Dispatchers.IO) { BackupHelper.readTextFromUri(context, uri) }
                    viewModel.load(text)
                }
            }
        }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = false),
    ) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            Surface(modifier = Modifier.fillMaxSize().testTag("import_wizard"), color = MaterialTheme.colorScheme.background) {
                Column(modifier = Modifier.fillMaxSize()) {
                    val leaves = state.step == ImportStep.PICK || state.step == ImportStep.DONE
                    WizardHeader(state = state, onBack = { if (leaves) onDismiss() else viewModel.back() })
                    Column(
                        modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        StepBody(state = state, viewModel = viewModel, onPick = { picker.launch(arrayOf("*/*")) })
                        importBlockLabel(state.block)?.let {
                            Text(stringResource(it), color = PosDanger, modifier = Modifier.testTag("import_block"))
                        }
                    }
                    WizardFooter(state = state, viewModel = viewModel, defaultUnit = defaultUnit, onClose = onDismiss)
                }
            }
        }
    }
}

@Composable
private fun WizardHeader(
    state: ImportUiState,
    onBack: () -> Unit,
) {
    val titles = listOf(R.string.import_step_pick, R.string.import_step_map, R.string.import_step_preview, R.string.import_step_done)
    val index = state.step.ordinal
    Row(
        modifier = Modifier.fillMaxWidth().background(PosPrimary).padding(horizontal = 4.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack, modifier = Modifier.testTag("import_back")) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.import_back), tint = Color.White)
        }
        Column {
            Text(stringResource(R.string.import_title), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            Text(
                text = stringResource(R.string.import_step, index + 1, stringResource(titles[index])),
                color = Color.White,
                fontSize = 12.sp,
            )
        }
    }
}

@Composable
private fun StepBody(
    state: ImportUiState,
    viewModel: ImportViewModel,
    onPick: () -> Unit,
) {
    when (state.step) {
        ImportStep.PICK -> PickStep(state, viewModel, onPick)
        ImportStep.MAP -> ImportWizardMapStep(state, viewModel)
        ImportStep.PREVIEW -> state.plan?.let { ImportWizardPreviewStep(state, it, viewModel) }
        ImportStep.DONE -> DoneStep(state)
    }
}

@Composable
private fun PickStep(
    state: ImportUiState,
    viewModel: ImportViewModel,
    onPick: () -> Unit,
) {
    Text(stringResource(R.string.import_target_label), fontWeight = FontWeight.Bold)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(
            selected = state.target == ImportTarget.PRODUCTS,
            onClick = { viewModel.setTarget(ImportTarget.PRODUCTS) },
            label = { Text(stringResource(R.string.import_target_products)) },
            modifier = Modifier.testTag("import_target_products"),
        )
        FilterChip(
            selected = state.target == ImportTarget.STOCK_ITEMS,
            onClick = { viewModel.setTarget(ImportTarget.STOCK_ITEMS) },
            label = { Text(stringResource(R.string.import_target_stock)) },
            modifier = Modifier.testTag("import_target_stock"),
        )
    }
    Text(stringResource(R.string.import_policy_label), fontWeight = FontWeight.Bold)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        PolicyChip(DuplicatePolicy.SKIP, R.string.import_policy_skip, state, viewModel)
        PolicyChip(DuplicatePolicy.MERGE, R.string.import_policy_merge, state, viewModel)
        PolicyChip(DuplicatePolicy.UPDATE, R.string.import_policy_update, state, viewModel)
    }
    Text(stringResource(R.string.import_pick_hint), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Button(
        onClick = onPick,
        enabled = viewModel.canImport,
        colors = ButtonDefaults.buttonColors(containerColor = PosPrimary),
        modifier = Modifier.fillMaxWidth().testTag("import_pick_file"),
    ) { Text(stringResource(R.string.import_pick_file), color = Color.White) }
}

@Composable
private fun PolicyChip(
    policy: DuplicatePolicy,
    label: Int,
    state: ImportUiState,
    viewModel: ImportViewModel,
) {
    FilterChip(
        selected = state.policy == policy,
        onClick = { viewModel.setPolicy(policy) },
        label = { Text(stringResource(label)) },
        modifier = Modifier.testTag("import_policy_${policy.name.lowercase()}"),
    )
}

@Composable
private fun DoneStep(state: ImportUiState) {
    val outcome = state.outcome ?: return
    Text(stringResource(R.string.import_done_title), fontWeight = FontWeight.Bold, fontSize = 16.sp)
    Text(
        stringResource(R.string.import_done_body, outcome.created, outcome.changed, outcome.skipped, outcome.failed),
        modifier = Modifier.testTag("import_outcome"),
    )
    if (outcome.taxRatesCreated > 0) Text(stringResource(R.string.import_done_tax, outcome.taxRatesCreated))
}

@Composable
private fun WizardFooter(
    state: ImportUiState,
    viewModel: ImportViewModel,
    defaultUnit: String,
    onClose: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        when (state.step) {
            ImportStep.PICK -> {
                Unit
            }

            ImportStep.MAP -> {
                FooterButtons(R.string.import_back, R.string.import_preview_btn, !state.busy, viewModel::back, viewModel::preview)
            }

            ImportStep.PREVIEW -> {
                FooterButtons(R.string.import_back, R.string.import_run, !state.busy, viewModel::back) {
                    viewModel.execute(defaultUnit)
                }
            }

            ImportStep.DONE -> {
                Button(onClick = onClose, modifier = Modifier.fillMaxWidth().testTag("import_close")) {
                    Text(stringResource(R.string.import_close))
                }
            }
        }
    }
}

@Composable
private fun RowScope.FooterButtons(
    backLabel: Int,
    nextLabel: Int,
    enabled: Boolean,
    onBack: () -> Unit,
    onNext: () -> Unit,
) {
    OutlinedButton(onClick = onBack, modifier = Modifier.weight(1f)) { Text(stringResource(backLabel)) }
    Button(onClick = onNext, enabled = enabled, modifier = Modifier.weight(1f).testTag("import_next")) { Text(stringResource(nextLabel)) }
}
