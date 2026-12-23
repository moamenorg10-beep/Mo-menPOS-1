@file:OptIn(ExperimentalLayoutApi::class)

package com.moamen.pos.ui.screens.inventory

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moamen.pos.R
import com.moamen.pos.data.model.StockCount
import com.moamen.pos.data.model.StockCountStatus
import com.moamen.pos.ui.components.FullScreenAlert
import com.moamen.pos.ui.icons.Add
import com.moamen.pos.ui.icons.Delete
import com.moamen.pos.ui.screens.reports.WarehouseDocuments
import com.moamen.pos.ui.theme.PosDanger
import com.moamen.pos.ui.theme.PosPrimary
import com.moamen.pos.ui.theme.PosSuccess
import com.moamen.pos.ui.viewmodel.StockCountViewModel
import com.moamen.pos.ui.viewmodel.create
import com.moamen.pos.ui.viewmodel.deleteDraft
import com.moamen.pos.ui.viewmodel.open
import com.moamen.pos.util.AppDateFormatter
import java.util.Locale

private const val DAY_MILLIS = 24L * 60L * 60L * 1000L

private enum class DateChoice { NOW, YESTERDAY, CUSTOM }

@Suppress("LongMethod")
@Composable
internal fun StockCountList(
    viewModel: StockCountViewModel,
    counts: List<StockCount>,
) {
    var showNew by rememberSaveable { mutableStateOf(false) }
    var toDelete by remember { mutableStateOf<StockCount?>(null) }

    Column(modifier = Modifier.fillMaxSize().padding(12.dp)) {
        if (viewModel.canCount()) {
            Button(
                onClick = { showNew = true },
                colors = ButtonDefaults.buttonColors(containerColor = PosPrimary),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth().testTag("stock_count_new"),
            ) {
                Icon(Icons.Default.Add, contentDescription = null, tint = Color.White)
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.sc_new), color = Color.White)
            }
        }
        if (counts.isEmpty()) {
            Text(
                text = stringResource(R.string.sc_empty),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 24.dp).fillMaxWidth(),
            )
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(top = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(counts, key = { it.id }) { count ->
                StockCountRow(
                    count = count,
                    onOpen = { viewModel.open(count.id) },
                    onDelete = { toDelete = count },
                    canDelete = viewModel.canCount(),
                )
            }
        }
    }

    if (showNew) {
        NewStockCountDialog(
            onDismiss = { showNew = false },
            onCreate = { date, note ->
                showNew = false
                viewModel.create(date, note)
            },
        )
    }
    toDelete?.let { count ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            title = { Text(stringResource(R.string.sc_delete_title)) },
            text = { Text(stringResource(R.string.sc_delete_body, count.countNumber)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteDraft(count.id)
                        toDelete = null
                    },
                ) { Text(stringResource(R.string.sc_confirm), color = PosDanger) }
            },
            dismissButton = { TextButton(onClick = { toDelete = null }) { Text(stringResource(R.string.sc_cancel)) } },
        )
    }
}

@Composable
private fun StockCountRow(
    count: StockCount,
    onOpen: () -> Unit,
    onDelete: () -> Unit,
    canDelete: Boolean,
) {
    val approved = count.status == StockCountStatus.APPROVED
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth().clickable(onClick = onOpen).testTag("stock_count_row"),
    ) {
        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(count.countNumber, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Text(
                    text =
                        stringResource(
                            R.string.sc_list_row,
                            WarehouseDocuments.defaultDate(count.countDate),
                            stringResource(if (approved) R.string.sc_status_approved else R.string.sc_status_draft),
                        ),
                    fontSize = 12.sp,
                    color = if (approved) PosSuccess else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (count.userName.isNotBlank()) {
                    Text(
                        text = stringResource(R.string.sc_list_by, count.userName),
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (!approved && canDelete) {
                IconButton(onClick = onDelete, modifier = Modifier.testTag("stock_count_delete")) {
                    Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.sc_delete), tint = PosDanger)
                }
            }
        }
    }
}

/** تاريخ الجرد: الآن، أو نهاية أمس، أو نهاية يوم يكتبه المستخدم (لا يتجاوز الآن). */
@Suppress("LongMethod")
@Composable
private fun NewStockCountDialog(
    onDismiss: () -> Unit,
    onCreate: (Long, String) -> Unit,
) {
    var choice by remember { mutableStateOf(DateChoice.NOW) }
    var dateText by rememberSaveable { mutableStateOf("") }
    var note by rememberSaveable { mutableStateOf("") }
    var invalid by rememberSaveable { mutableStateOf(false) }

    FullScreenAlert(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.sc_new_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    DateChoiceChip(DateChoice.NOW, R.string.sc_date_now, choice) { choice = it }
                    DateChoiceChip(DateChoice.YESTERDAY, R.string.sc_date_yesterday, choice) { choice = it }
                    DateChoiceChip(DateChoice.CUSTOM, R.string.sc_date_custom, choice) { choice = it }
                }
                if (choice == DateChoice.CUSTOM) {
                    OutlinedTextField(
                        value = dateText,
                        onValueChange = {
                            dateText = it
                            invalid = false
                        },
                        label = { Text(stringResource(R.string.sc_date_field)) },
                        isError = invalid,
                        supportingText = { Text(stringResource(if (invalid) R.string.sc_date_invalid else R.string.sc_date_hint)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("stock_count_date_input"),
                    )
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text(stringResource(R.string.sc_note_field)) },
                    modifier = Modifier.fillMaxWidth().testTag("stock_count_note_input"),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val date = countDateMillis(choice, dateText)
                    if (date == null) invalid = true else onCreate(date, note)
                },
                modifier = Modifier.testTag("stock_count_create"),
            ) { Text(stringResource(R.string.sc_create)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.sc_cancel)) } },
    )
}

@Composable
private fun DateChoiceChip(
    value: DateChoice,
    label: Int,
    selected: DateChoice,
    onSelect: (DateChoice) -> Unit,
) {
    FilterChip(selected = value == selected, onClick = { onSelect(value) }, label = { Text(stringResource(label)) })
}

/** null = تاريخ غير مفهوم. التاريخ المكتوب يُحسب حتى نهاية ذلك اليوم، ولا يتجاوز اللحظة الحالية. */
private fun countDateMillis(
    choice: DateChoice,
    custom: String,
): Long? {
    val now = System.currentTimeMillis()
    val day = AppDateFormatter("yyyy/MM/dd", Locale.US)
    val startOfToday = day.parseStartOfDayMillis(day.format(now)) ?: return now
    return when (choice) {
        DateChoice.NOW -> now
        DateChoice.YESTERDAY -> startOfToday - 1L
        DateChoice.CUSTOM -> day.parseStartOfDayMillis(custom.trim())?.let { (it + DAY_MILLIS - 1L).coerceAtMost(now) }
    }
}
