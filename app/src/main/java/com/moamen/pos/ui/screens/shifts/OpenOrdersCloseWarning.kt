package com.moamen.pos.ui.screens.shifts

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import com.moamen.pos.R
import com.moamen.pos.domain.shift.OpenOrdersSummary
import com.moamen.pos.ui.theme.PosDanger

/** تنبيه قبل قفل الوردية لو فيه طلبات مفتوحة لسه ما اتدفعتش. بينبّه ومش بيمنع. */
@Composable
fun OpenOrdersCloseWarning(
    summary: OpenOrdersSummary,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("open_orders_close_warning"),
        title = { Text(stringResource(R.string.shift_open_orders_title), fontWeight = FontWeight.Bold) },
        text = {
            Column {
                Text(stringResource(R.string.shift_open_orders_message, summary.count))
                if (summary.tables.isNotEmpty()) {
                    val separator = stringResource(R.string.table_list_separator)
                    val tables = summary.tables.joinToString(separator)
                    Text(stringResource(R.string.shift_open_orders_tables, tables), fontWeight = FontWeight.Bold)
                }
            }
        },
        confirmButton = {
            Button(onClick = onConfirm, colors = ButtonDefaults.buttonColors(containerColor = PosDanger)) {
                Text(stringResource(R.string.shift_open_orders_confirm), color = Color.White)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.shift_open_orders_cancel)) } },
    )
}
