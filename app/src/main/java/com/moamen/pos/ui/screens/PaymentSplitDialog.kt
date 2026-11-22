package com.moamen.pos.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.moamen.pos.R
import com.moamen.pos.data.model.PaymentMethod
import com.moamen.pos.ui.icons.AccountBalanceWallet
import com.moamen.pos.ui.icons.CallSplit
import com.moamen.pos.ui.icons.CheckCircle
import com.moamen.pos.ui.icons.CreditCard
import com.moamen.pos.ui.icons.LocalAtm
import com.moamen.pos.ui.icons.QrCode
import com.moamen.pos.ui.icons.Warning
import com.moamen.pos.ui.theme.PosDanger
import com.moamen.pos.ui.theme.PosPrimary
import com.moamen.pos.ui.theme.PosSuccess
import com.moamen.pos.util.Money

@Composable
fun PaymentSplitDialog(
    totalAmount: Long,
    currencySymbol: String,
    onDismiss: () -> Unit,
    onConfirm: (Long, Long, Long, Long) -> Unit,
    allowSplit: Boolean = true,
    allowCredit: Boolean = true,
    creditHint: String? = null,
    defaultMethod: String = PaymentMethod.CASH,
) {
    var cashStr by remember { mutableStateOf(if (allowSplit) Money.format(totalAmount).replace(",", "") else "") }
    var cardStr by rememberSaveable { mutableStateOf("0.00") }
    var qrStr by rememberSaveable { mutableStateOf("0.00") }
    var creditStr by rememberSaveable { mutableStateOf("0.00") }
    // وضع مبسّط (التجزئة معطّلة والآجل مفعّل): مسدد الآن بطريقة الدفع المختارة + الباقي آجل
    var paidNowStr by remember { mutableStateOf(Money.format(totalAmount).replace(",", "")) }

    val parts: List<Long?>
    val paidTotal: Long
    val inputsValid: Boolean
    val cash: Long?
    val card: Long?
    val qr: Long?
    val credit: Long?

    if (allowSplit) {
        cash = parseQirsh(cashStr)
        card = parseQirsh(cardStr)
        qr = parseQirsh(qrStr)
        credit = if (allowCredit) parseQirsh(creditStr) else 0L
        parts = listOf(cash, card, qr, credit)
        inputsValid = parts.all { it != null && it in 0L..totalAmount }
        paidTotal = parts.sumOf { it ?: 0L }
    } else {
        val paidNow = parseQirsh(paidNowStr)
        inputsValid = paidNow != null && paidNow in 0L..totalAmount
        val paid = if (inputsValid) paidNow ?: 0L else 0L
        credit = if (inputsValid) totalAmount - paid else null
        cash = if (defaultMethod == PaymentMethod.CASH) paid else 0L
        card = if (defaultMethod == PaymentMethod.CARD) paid else 0L
        qr = if (defaultMethod != PaymentMethod.CASH && defaultMethod != PaymentMethod.CARD) paid else 0L
        parts = listOf(cash, card, qr, credit)
        paidTotal = paid + (credit ?: 0L)
    }
    val isValid = inputsValid && paidTotal == totalAmount
    val remaining = totalAmount - paidTotal

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            Card(
                modifier =
                    Modifier
                        .fillMaxWidth(0.94f)
                        .widthIn(max = 480.dp)
                        .windowInsetsPadding(WindowInsets.systemBars)
                        .imePadding()
                        .padding(vertical = 16.dp),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
            ) {
                Column(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    // Header
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = PosPrimary.copy(alpha = 0.12f),
                            modifier = Modifier.size(40.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (allowSplit) Icons.AutoMirrored.Filled.CallSplit else Icons.Default.LocalAtm,
                                    contentDescription = null,
                                    tint = PosPrimary,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text =
                                    if (allowSplit) {
                                        stringResource(
                                            R.string.payment_split_dialog_12,
                                        )
                                    } else {
                                        stringResource(R.string.payment_split_dialog_14)
                                    },
                                fontWeight = FontWeight.Bold,
                                fontSize = 17.sp,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text =
                                    stringResource(
                                        R.string.payment_split_dialog_1,
                                        Money.format(totalAmount).toString(),
                                        currencySymbol.toString(),
                                    ),
                                fontSize = 13.sp,
                                color = PosPrimary,
                                fontWeight = FontWeight.ExtraBold,
                            )
                        }
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))

                    if (allowSplit) {
                        // Quick split presets
                        Row(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            FilterChip(
                                selected = cash == totalAmount,
                                onClick = {
                                    cashStr = Money.format(totalAmount).replace(",", "")
                                    cardStr = "0.00"
                                    qrStr = "0.00"
                                    creditStr = "0.00"
                                },
                                label = { Text(stringResource(R.string.payment_split_dialog_17), fontSize = 11.5.sp) },
                                leadingIcon = { Icon(Icons.Default.LocalAtm, contentDescription = null, modifier = Modifier.size(14.dp)) },
                            )
                            FilterChip(
                                selected = card == totalAmount,
                                onClick = {
                                    cashStr = "0.00"
                                    cardStr = Money.format(totalAmount).replace(",", "")
                                    qrStr = "0.00"
                                    creditStr = "0.00"
                                },
                                label = { Text(stringResource(R.string.payment_split_dialog_16), fontSize = 11.5.sp) },
                                leadingIcon = { Icon(Icons.Default.CreditCard, contentDescription = null, modifier = Modifier.size(14.dp)) },
                            )
                            if (allowCredit) {
                                FilterChip(
                                    selected = credit == totalAmount,
                                    onClick = {
                                        cashStr = "0.00"
                                        cardStr = "0.00"
                                        qrStr = "0.00"
                                        creditStr = Money.format(totalAmount).replace(",", "")
                                    },
                                    label = { Text(stringResource(R.string.payment_split_dialog_15), fontSize = 11.5.sp) },
                                    leadingIcon = { Icon(Icons.Default.AccountBalanceWallet, contentDescription = null, modifier = Modifier.size(14.dp)) },
                                )
                            }
                        }

                        PaymentField(
                            label = stringResource(R.string.payment_split_dialog_7),
                            value = cashStr,
                            icon = Icons.Default.LocalAtm,
                            onFillRemaining =
                                if (remaining > 0L) {
                                    {
                                        val currentCash = cash ?: 0L
                                        cashStr = Money.format(currentCash + remaining).replace(",", "")
                                    }
                                } else {
                                    null
                                },
                            onValueChange = { cashStr = it },
                        )

                        PaymentField(
                            label = stringResource(R.string.payment_split_dialog_5),
                            value = cardStr,
                            icon = Icons.Default.CreditCard,
                            onFillRemaining =
                                if (remaining > 0L) {
                                    {
                                        val currentCard = card ?: 0L
                                        cardStr = Money.format(currentCard + remaining).replace(",", "")
                                    }
                                } else {
                                    null
                                },
                            onValueChange = { cardStr = it },
                        )

                        PaymentField(
                            label = stringResource(R.string.payment_split_dialog_3),
                            value = qrStr,
                            icon = Icons.Default.QrCode,
                            onFillRemaining =
                                if (remaining > 0L) {
                                    {
                                        val currentQr = qr ?: 0L
                                        qrStr = Money.format(currentQr + remaining).replace(",", "")
                                    }
                                } else {
                                    null
                                },
                            onValueChange = { qrStr = it },
                        )

                        if (allowCredit) {
                            PaymentField(
                                label = stringResource(R.string.payment_split_dialog_4),
                                value = creditStr,
                                icon = Icons.Default.AccountBalanceWallet,
                                onFillRemaining =
                                    if (remaining > 0L) {
                                        {
                                            val currentCredit = credit ?: 0L
                                            creditStr = Money.format(currentCredit + remaining).replace(",", "")
                                        }
                                    } else {
                                        null
                                    },
                                onValueChange = { creditStr = it },
                            )
                        }
                    } else {
                        PaymentField(
                            label = stringResource(R.string.payment_split_dialog_18, defaultMethod.toString()),
                            value = paidNowStr,
                            icon = Icons.Default.LocalAtm,
                            onFillRemaining = null,
                            onValueChange = { paidNowStr = it },
                        )
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(stringResource(R.string.payment_split_dialog_9), fontSize = 12.5.sp)
                                Text(
                                    text = "${Money.format(credit ?: 0L)} $currencySymbol",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.5.sp,
                                    color = if ((credit ?: 0L) > 0L) PosDanger else PosSuccess,
                                )
                            }
                        }
                    }

                    if (creditHint != null) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = creditHint,
                                fontSize = 11.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(8.dp),
                            )
                        }
                    }

                    // Calculation status card
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color =
                            when {
                                isValid -> PosSuccess.copy(alpha = 0.10f)
                                paidTotal > totalAmount -> PosDanger.copy(alpha = 0.10f)
                                else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                            },
                        border =
                            BorderStroke(
                                width = 1.dp,
                                color =
                                    when {
                                        isValid -> PosSuccess
                                        paidTotal > totalAmount -> PosDanger
                                        else -> MaterialTheme.colorScheme.outlineVariant
                                    },
                            ),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = stringResource(R.string.payment_split_dialog_2),
                                    fontSize = 12.5.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = "${Money.format(paidTotal)} $currencySymbol",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = if (isValid) PosSuccess else MaterialTheme.colorScheme.onSurface,
                                )
                            }

                            if (!isValid) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Warning,
                                        contentDescription = null,
                                        tint = if (paidTotal > totalAmount) PosDanger else Color(0xFFD97706),
                                        modifier = Modifier.size(14.dp),
                                    )
                                    Text(
                                        text =
                                            if (paidTotal > totalAmount) {
                                                stringResource(
                                                    R.string.payment_split_dialog_13,
                                                    (Money.format(paidTotal - totalAmount)).toString(),
                                                    currencySymbol.toString(),
                                                )
                                            } else {
                                                stringResource(
                                                    R.string.payment_split_dialog_10,
                                                    Money.format(remaining).toString(),
                                                    currencySymbol.toString(),
                                                )
                                            },
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (paidTotal > totalAmount) PosDanger else Color(0xFFD97706),
                                    )
                                }
                            } else {
                                Spacer(modifier = Modifier.height(4.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = null,
                                        tint = PosSuccess,
                                        modifier = Modifier.size(14.dp),
                                    )
                                    Text(
                                        text = stringResource(R.string.payment_split_dialog_6),
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = PosSuccess,
                                    )
                                }
                            }
                        }
                    }

                    // Actions
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = onDismiss,
                            shape = RoundedCornerShape(10.dp),
                            modifier =
                                Modifier
                                    .weight(1f)
                                    .height(48.dp),
                        ) {
                            Text(stringResource(R.string.common_cancel))
                        }

                        Button(
                            onClick = {
                                onConfirm(cash ?: 0L, card ?: 0L, qr ?: 0L, credit ?: 0L)
                            },
                            enabled = isValid,
                            shape = RoundedCornerShape(10.dp),
                            colors =
                                ButtonDefaults.buttonColors(
                                    containerColor = PosSuccess,
                                    disabledContainerColor = Color.LightGray,
                                ),
                            modifier =
                                Modifier
                                    .weight(1.4f)
                                    .height(48.dp),
                        ) {
                            Text(stringResource(R.string.payment_split_dialog_11), fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

private fun parseQirsh(text: String): Long? {
    if (text.isBlank()) return 0L
    if (Money.parseDouble(text) == null) return null
    return try {
        Money.fromPounds(text)
    } catch (e: ArithmeticException) {
        null
    }
}

@Composable
private fun PaymentField(
    label: String,
    value: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onFillRemaining: (() -> Unit)?,
    onValueChange: (String) -> Unit,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, fontSize = 12.5.sp) },
        leadingIcon = {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        },
        trailingIcon =
            if (onFillRemaining != null) {
                {
                    TextButton(
                        onClick = onFillRemaining,
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                    ) {
                        Text(
                            stringResource(R.string.payment_split_dialog_8),
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = PosPrimary,
                        )
                    }
                }
            } else {
                null
            },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
    )
}
