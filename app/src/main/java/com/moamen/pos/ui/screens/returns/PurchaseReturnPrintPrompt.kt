package com.moamen.pos.ui.screens.returns

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.moamen.pos.R
import com.moamen.pos.data.model.PurchaseReturnWithItems
import com.moamen.pos.ui.screens.reports.ReportPrinting
import com.moamen.pos.ui.screens.reports.WarehouseDocText
import com.moamen.pos.ui.screens.reports.WarehouseDocuments

/**
 * بعد تسجيل مرتجع مشتريات بنجاح (وزر «طباعة مستندات المخزن» مفعّل): سؤال عن طباعة إيصال المرتجع كمستند مخزن
 * (المرحلة 8). الطباعة بزر مش تلقائية، حسب قرار القسم 2 من الخطة.
 */
@Composable
internal fun PurchaseReturnPrintPrompt(
    returned: PurchaseReturnWithItems,
    currency: String,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.wh_return_print_title)) },
        text = { Text(stringResource(R.string.wh_return_print_body, returned.header.returnNumber)) },
        confirmButton = {
            Button(onClick = {
                val table = WarehouseDocuments.purchaseReturn(returned.header, returned.items, WarehouseDocText.of(context), currency)
                ReportPrinting.launch(context, scope, ReportPrinting.warehouseJob(context, table))
                onDismiss()
            }) { Text(stringResource(R.string.wh_print_action)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.wh_return_print_no)) } },
    )
}
