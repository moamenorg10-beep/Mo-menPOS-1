package com.moamen.pos.ui.screens.customers

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.sp
import com.moamen.pos.R
import com.moamen.pos.util.Money
import com.moamen.pos.util.invoiceNumberLtr

/** فاتورة آجلة مفتوحة كما تُعرض في نافذة السداد. */
data class OpenDebtInvoice(
    val orderId: Long,
    val orderNumber: String,
    val remaining: Long,
)

@Composable
internal fun DebtInvoiceChooser(
    invoices: List<OpenDebtInvoice>,
    selected: Set<Long>,
    tooSmall: Boolean,
    onToggle: (Long) -> Unit,
) {
    if (invoices.isEmpty()) return
    Column(Modifier.fillMaxWidth()) {
        Text(stringResource(R.string.debt_choose_invoices), fontSize = 12.sp)
        invoices.forEach { invoice ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = invoice.orderId in selected, onCheckedChange = { onToggle(invoice.orderId) })
                Text(
                    stringResource(
                        R.string.debt_invoice_line,
                        invoiceNumberLtr(invoice.orderNumber).toString(),
                        Money.format(invoice.remaining),
                    ),
                    fontSize = 12.sp,
                )
            }
        }
        if (tooSmall) Text(stringResource(R.string.debt_selected_too_small), fontSize = 12.sp)
    }
}
