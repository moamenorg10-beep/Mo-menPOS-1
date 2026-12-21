package com.moamen.pos.ui.screens.inventory

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moamen.pos.R
import com.moamen.pos.domain.imports.ImportField
import com.moamen.pos.domain.imports.ImportTarget
import com.moamen.pos.ui.viewmodel.ImportUiState
import com.moamen.pos.ui.viewmodel.ImportViewModel

private const val COLUMN_SELECTOR_WEIGHT = 1.4f

/** ربط الأعمدة: لكل حقل قائمة بأعمدة الملف (التخمين التلقائي مختار مسبقاً). */
@Composable
internal fun ImportWizardMapStep(
    state: ImportUiState,
    viewModel: ImportViewModel,
) {
    val header = state.table?.header.orEmpty()
    Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth().testTag("import_map")) {
        Text(stringResource(R.string.import_map_hint), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        ImportField.entries.filter { state.target in it.targets }.forEach { field ->
            val required = field == ImportField.NAME || (field == ImportField.PRICE && state.target == ImportTarget.PRODUCTS)
            val name = stringResource(importFieldLabel(field))
            FieldRow(
                label = if (required) stringResource(R.string.import_required_mark, name) else name,
                header = header,
                selected = state.mapping[field],
                tag = "import_map_${field.name.lowercase()}",
                onSelect = { viewModel.setColumn(field, it) },
            )
        }
    }
}

@Composable
private fun FieldRow(
    label: String,
    header: List<String>,
    selected: Int?,
    tag: String,
    onSelect: (Int?) -> Unit,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, modifier = Modifier.weight(1f), fontSize = 14.sp)
        OutlinedButton(onClick = { expanded = true }, modifier = Modifier.weight(COLUMN_SELECTOR_WEIGHT).testTag(tag)) {
            Text(
                text = selected?.let { header.getOrNull(it) } ?: stringResource(R.string.import_column_none),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
            )
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.import_column_none)) },
                onClick = {
                    expanded = false
                    onSelect(null)
                },
            )
            header.forEachIndexed { index, title ->
                DropdownMenuItem(
                    text = { Text(title) },
                    onClick = {
                        expanded = false
                        onSelect(index)
                    },
                )
            }
        }
    }
}
