package com.moamen.pos.ui.screens.customers

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moamen.pos.R
import com.moamen.pos.data.model.Customer
import com.moamen.pos.ui.components.FullScreenAlert
import com.moamen.pos.ui.icons.CreditCard
import com.moamen.pos.ui.icons.LocalAtm
import com.moamen.pos.ui.icons.QrCode
import com.moamen.pos.ui.theme.PosDanger
import com.moamen.pos.ui.theme.PosPrimary
import com.moamen.pos.ui.theme.PosSuccess
import com.moamen.pos.ui.toInputDouble
import com.moamen.pos.util.Money

/** المبلغ المكتوب بالقرش، أو null إن كان فارغاً أو غير رقمي أو خارج المدى. */
private fun parseDebtAmount(text: String): Long? {
    val pounds = text.takeIf { it.isNotBlank() }?.toInputDouble() ?: return null
    return try {
        Money.fromPounds(pounds)
    } catch (e: ArithmeticException) {
        null
    }
}

/** نافذة سداد دين عميل: مبلغ (جنيه) + طريقة الدفع. التحقق النهائي في PosDao.executeCustomerPaymentTransaction. */
@Composable
fun CustomerDebtPaymentDialog(
    customer: Customer,
    currencySymbol: String,
    onDismiss: () -> Unit,
    onConfirm: (Long, String, Set<Long>) -> Unit,
    openInvoices: List<OpenDebtInvoice> = emptyList(),
) {
    var chosen by remember { mutableStateOf(emptySet<Long>()) }
    var amountText by rememberSaveable { mutableStateOf(Money.format(customer.creditBalance).replace(",", "")) }
    var method by rememberSaveable { mutableStateOf("نقدي") }
    val amount = remember(amountText) { parseDebtAmount(amountText) }
    val chosenTotal = openInvoices.filter { it.orderId in chosen }.sumOf { it.remaining }
    val tooSmall = chosen.isNotEmpty() && (amount ?: 0L) > chosenTotal
    val isValid = amount != null && amount > 0L && amount <= customer.creditBalance && !tooSmall

    CompositionLocalProvider(LocalLayoutDirection provides androidx.compose.ui.unit.LayoutDirection.Rtl) {
        FullScreenAlert(
            onDismissRequest = onDismiss,
            modifier =
                Modifier
                    .fillMaxWidth(0.95f)
                    .widthIn(max = 480.dp)
                    .imePadding(),
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.CreditCard, contentDescription = null, tint = PosPrimary, modifier = Modifier.size(22.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        stringResource(R.string.customers_customer_debt_6, customer.name.toString()),
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                    )
                }
            },
            text = {
                Column(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = PosDanger.copy(alpha = 0.08f),
                        border = BorderStroke(1.dp, PosDanger.copy(alpha = 0.25f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                stringResource(R.string.customers_customer_debt_3),
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            Text(
                                text = "${Money.format(customer.creditBalance)} $currencySymbol",
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 14.sp,
                                color = PosDanger,
                            )
                        }
                    }

                    // Quick fill chips
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        FilterChip(
                            selected = amountText == Money.format(customer.creditBalance).replace(",", ""),
                            onClick = { amountText = Money.format(customer.creditBalance).replace(",", "") },
                            label = { Text(stringResource(R.string.customers_customer_debt_8), fontSize = 11.sp) },
                        )
                        if (customer.creditBalance >= 2000L) {
                            val half = customer.creditBalance / 2L
                            FilterChip(
                                selected = amountText == Money.format(half).replace(",", ""),
                                onClick = { amountText = Money.format(half).replace(",", "") },
                                label = {
                                    Text(
                                        stringResource(R.string.customers_customer_debt_4, Money.format(half).toString()),
                                        fontSize = 11.sp,
                                    )
                                },
                            )
                        }
                    }

                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { amountText = it },
                        label = { Text(stringResource(R.string.customers_customer_debt_1, currencySymbol.toString())) },
                        singleLine = true,
                        isError = !isValid && amountText.isNotBlank(),
                        shape = RoundedCornerShape(10.dp),
                        keyboardOptions =
                            androidx.compose.foundation.text.KeyboardOptions(
                                keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal,
                            ),
                        modifier = Modifier.fillMaxWidth(),
                    )

                    DebtInvoiceChooser(openInvoices, chosen, tooSmall) { id ->
                        chosen = if (id in chosen) chosen - id else chosen + id
                    }

                    Text(
                        stringResource(R.string.customers_customer_debt_7),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        listOf(
                            Triple(stringResource(R.string.common_cash), stringResource(R.string.common_cash), Icons.Default.LocalAtm),
                            Triple(
                                stringResource(R.string.customers_customer_debt_5),
                                stringResource(R.string.customers_customer_debt_5),
                                Icons.Default.CreditCard,
                            ),
                            Triple("QR", stringResource(R.string.customers_customer_debt_9), Icons.Default.QrCode),
                        ).forEach { (m, label, icon) ->
                            FilterChip(
                                selected = method == m,
                                onClick = { method = m },
                                label = { Text(label, fontSize = 11.5.sp) },
                                leadingIcon = { Icon(icon, contentDescription = null, modifier = Modifier.size(14.dp)) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { onConfirm(amount ?: 0L, method, chosen) },
                    enabled = isValid,
                    colors = ButtonDefaults.buttonColors(containerColor = PosSuccess),
                    shape = RoundedCornerShape(8.dp),
                ) {
                    Text(stringResource(R.string.customers_customer_debt_2), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.common_cancel))
                }
            },
        )
    }
}
