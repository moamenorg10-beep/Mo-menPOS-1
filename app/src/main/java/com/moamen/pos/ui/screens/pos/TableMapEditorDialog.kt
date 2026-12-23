@file:OptIn(ExperimentalLayoutApi::class)

package com.moamen.pos.ui.screens.pos

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moamen.pos.R
import com.moamen.pos.data.model.TableDef
import com.moamen.pos.data.model.TableMapProblem
import com.moamen.pos.data.model.TableMapRules
import com.moamen.pos.data.model.TableNumbers
import com.moamen.pos.data.model.TableShape
import com.moamen.pos.data.model.TableStatus
import com.moamen.pos.ui.components.FullScreenAlert
import com.moamen.pos.ui.theme.Red600

/** رسالة (من `strings.xml`) لسبب رفض طاولة. */
@Composable
internal fun tableMapProblemText(problem: TableMapProblem): String =
    when (problem) {
        TableMapProblem.EMPTY -> stringResource(R.string.table_map_problem_empty)
        TableMapProblem.TOO_LONG -> stringResource(R.string.table_error_too_long)
        TableMapProblem.INVALID_CHARS -> stringResource(R.string.table_error_invalid)
        TableMapProblem.DUPLICATE -> stringResource(R.string.table_map_problem_duplicate)
        TableMapProblem.LIMIT_REACHED -> stringResource(R.string.table_map_problem_limit, TableMapRules.MAX_TABLES)
        TableMapProblem.BAD_SEATS -> stringResource(R.string.table_map_problem_seats, TableMapRules.MIN_SEATS, TableMapRules.MAX_SEATS)
    }

@Composable
private fun shapeLabel(shape: String): String =
    when (shape) {
        TableShape.ROUND -> stringResource(R.string.table_map_shape_round)
        TableShape.RECT -> stringResource(R.string.table_map_shape_rect)
        else -> stringResource(R.string.table_map_shape_square)
    }

/**
 * نافذة إضافة أو تعديل طاولة: رقم وعدد مقاعد وشكل، مع معاينة حية للرسم.
 * [replacing] = رقم الطاولة اللي بتتعدّل (null = إضافة). [locked] = عليها طلب مفتوح، فالرقم والحذف مقفولين
 * علشان الطلب ما يتيتّمش. الحفظ بيمرّ على [TableMapRules.validate] قبل ما [onSave] تتنادى.
 */
@Composable
internal fun TableEditorDialog(
    initial: TableDef,
    replacing: String?,
    existing: List<TableDef>,
    locked: Boolean,
    onSave: (TableDef) -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    var number by remember { mutableStateOf(initial.number) }
    var seats by remember { mutableIntStateOf(initial.seats) }
    var shape by remember { mutableStateOf(initial.shape) }
    var problem by remember { mutableStateOf<TableMapProblem?>(null) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    val canDelete = replacing != null && !locked

    FullScreenAlert(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(if (replacing == null) R.string.table_map_editor_add_title else R.string.table_map_editor_edit_title),
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Box(modifier = Modifier.fillMaxWidth().height(120.dp), contentAlignment = Alignment.Center) {
                    TableTile(
                        number = TableNumbers.canonical(number).ifEmpty { "-" },
                        shape = shape,
                        seats = seats,
                        status = TableStatus.FREE,
                        amountText = null,
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = number,
                    onValueChange = {
                        number = it
                        problem = null
                    },
                    label = { Text(stringResource(R.string.table_map_editor_number)) },
                    singleLine = true,
                    enabled = !locked,
                    isError = problem != null,
                    modifier = Modifier.fillMaxWidth().testTag("table_map_number_input"),
                )
                problem?.let { Text(tableMapProblemText(it), color = MaterialTheme.colorScheme.error, fontSize = 12.sp) }
                if (locked) {
                    Text(
                        text = stringResource(R.string.table_map_editor_locked),
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                Text(stringResource(R.string.table_map_editor_seats), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val lessLabel = stringResource(R.string.table_map_seats_less)
                    val moreLabel = stringResource(R.string.table_map_seats_more)
                    OutlinedButton(
                        onClick = { seats = (seats - 1).coerceAtLeast(TableMapRules.MIN_SEATS) },
                        enabled = seats > TableMapRules.MIN_SEATS,
                        modifier = Modifier.semantics { contentDescription = lessLabel },
                    ) { Text("-") }
                    Text(text = "$seats", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    OutlinedButton(
                        onClick = { seats = (seats + 1).coerceAtMost(TableMapRules.MAX_SEATS) },
                        enabled = seats < TableMapRules.MAX_SEATS,
                        modifier = Modifier.semantics { contentDescription = moreLabel },
                    ) { Text("+") }
                }
                Spacer(modifier = Modifier.height(12.dp))
                Text(stringResource(R.string.table_map_editor_shape), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TableShape.ALL.forEach { option ->
                        FilterChip(
                            selected = shape == option,
                            onClick = { shape = option },
                            label = { Text(shapeLabel(option), fontSize = 12.sp) },
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val candidate = TableDef(TableNumbers.canonical(number), shape, seats, initial.reserved)
                    val found = TableMapRules.validate(candidate, existing, replacing)
                    if (found == null) onSave(candidate) else problem = found
                },
                modifier = Modifier.testTag("table_map_editor_save"),
            ) { Text(stringResource(R.string.table_map_editor_save)) }
        },
        dismissButton = {
            Row {
                if (canDelete) {
                    TextButton(onClick = { confirmDelete = true }) {
                        Text(stringResource(R.string.table_map_editor_delete), color = Red600)
                    }
                }
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.table_map_editor_cancel)) }
            }
        },
    )

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.table_map_delete_title, replacing.orEmpty())) },
            text = { Text(stringResource(R.string.table_map_delete_desc)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDelete = false
                        onDelete()
                    },
                ) { Text(stringResource(R.string.table_map_editor_delete), color = Red600) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.table_map_editor_cancel)) }
            },
        )
    }
}
