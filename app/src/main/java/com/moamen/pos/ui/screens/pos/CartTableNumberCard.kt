package com.moamen.pos.ui.screens.pos

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.moamen.pos.R
import com.moamen.pos.data.model.OrderType
import com.moamen.pos.data.model.TableNumberOutcome
import com.moamen.pos.data.model.TableNumbers
import com.moamen.pos.domain.feature.FeatureId
import com.moamen.pos.ui.components.FullScreenAlert
import com.moamen.pos.ui.theme.Amber100
import com.moamen.pos.ui.theme.Amber700
import com.moamen.pos.ui.theme.PosPrimary
import com.moamen.pos.ui.theme.Slate800
import com.moamen.pos.ui.viewmodel.PosViewModel
import com.moamen.pos.util.AppSettings

/** رسالة (من `strings.xml`) لنتيجة فاشلة في تحديد الطاولة، أو null لو العملية نجحت. */
@Composable
internal fun tableOutcomeMessage(
    outcome: TableNumberOutcome,
    table: String,
): String? =
    when (outcome) {
        TableNumberOutcome.OK, TableNumberOutcome.CLEARED -> null
        TableNumberOutcome.DISABLED -> stringResource(R.string.table_error_disabled)
        TableNumberOutcome.EDITING -> stringResource(R.string.table_error_editing)
        TableNumberOutcome.OCCUPIED -> stringResource(R.string.table_error_occupied, TableNumbers.canonical(table))
        TableNumberOutcome.TOO_LONG -> stringResource(R.string.table_error_too_long)
        TableNumberOutcome.INVALID_CHARS -> stringResource(R.string.table_error_invalid)
    }

/** بطاقة رقم الطاولة في شيت السلة: بتظهر لو الميزة مفعّلة والطلب صالة، وبتفتح نافذة الاختيار. */
@Composable
fun CartTableNumberCard(
    appSettings: AppSettings,
    orderType: String,
    editingOrderId: Long?,
    viewModel: PosViewModel,
) {
    if (!viewModel.features.isOn(FeatureId.TABLE_NUMBERS, appSettings) || orderType != OrderType.DINE_IN) return
    val table by viewModel.tableNumber.collectAsStateWithLifecycle()
    var showDialog by rememberSaveable { mutableStateOf(false) }
    val editing = editingOrderId != null

    Spacer(modifier = Modifier.height(10.dp))
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = Amber100,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier =
            Modifier
                .fillMaxWidth()
                .testTag("cart_table_card")
                .clickable(enabled = !editing) { showDialog = true },
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(stringResource(R.string.cart_table_title), fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Slate800)
            Text(
                text = table?.let { stringResource(R.string.cart_table_value, it) } ?: stringResource(R.string.cart_table_none),
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = Amber700,
            )
            Text(
                text = if (editing) stringResource(R.string.cart_table_locked) else stringResource(R.string.cart_table_change),
                fontSize = 11.sp,
                color = PosPrimary,
            )
        }
    }
    if (showDialog) {
        TableNumberDialog(viewModel = viewModel, current = table, onDismiss = { showDialog = false })
    }
}

/** نافذة اختيار رقم الطاولة: حقل نص، وطاولات مشغولة للإرشاد، ورسالة الخطأ من نتيجة [PosViewModel.setTableNumber]. */
@Composable
internal fun TableNumberDialog(
    viewModel: PosViewModel,
    current: String?,
    onDismiss: () -> Unit,
) {
    var input by rememberSaveable { mutableStateOf(current.orEmpty()) }
    var failure by rememberSaveable { mutableStateOf<TableNumberOutcome?>(null) }
    val held by viewModel.heldInvoicesWithDetails.collectAsStateWithLifecycle()
    val occupied = TableNumbers.occupied(held.map { it.heldInvoice.tableNumber })

    FullScreenAlert(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.table_dialog_title), fontWeight = FontWeight.Bold) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text(stringResource(R.string.table_dialog_hint), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = input,
                    onValueChange = {
                        input = it
                        failure = null
                    },
                    label = { Text(stringResource(R.string.table_dialog_field)) },
                    singleLine = true,
                    isError = failure != null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                    modifier = Modifier.fillMaxWidth().testTag("table_number_input"),
                )
                failure?.let { outcome ->
                    tableOutcomeMessage(outcome, input)?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 12.sp) }
                }
                if (occupied.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(stringResource(R.string.table_dialog_occupied_header), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        occupied.forEach { t ->
                            Surface(shape = RoundedCornerShape(6.dp), color = Amber100) {
                                Text(t, fontSize = 12.sp, color = Amber700, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val outcome = viewModel.setTableNumber(input)
                    if (outcome == TableNumberOutcome.OK || outcome == TableNumberOutcome.CLEARED) onDismiss() else failure = outcome
                },
            ) { Text(stringResource(R.string.table_dialog_confirm)) }
        },
        dismissButton = {
            Row {
                if (current != null) {
                    TextButton(
                        onClick = {
                            viewModel.setTableNumber(null)
                            onDismiss()
                        },
                    ) { Text(stringResource(R.string.table_dialog_clear)) }
                }
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.table_dialog_cancel)) }
            }
        },
    )
}
