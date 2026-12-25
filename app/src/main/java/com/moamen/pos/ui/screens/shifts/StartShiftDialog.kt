package com.moamen.pos.ui.screens.shifts

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moamen.pos.R
import com.moamen.pos.ui.components.FullScreenWindow
import com.moamen.pos.ui.icons.Close
import com.moamen.pos.ui.theme.PosPrimary
import com.moamen.pos.ui.toInputDouble
import com.moamen.pos.util.Money

// =============================================================================
// نافذة حوار: بدء وردية جديدة
// =============================================================================
@Composable
fun StartShiftDialog(
    defaultCashier: String,
    currencySymbol: String,
    onDismiss: () -> Unit,
    onConfirm: (Double, String, String) -> Unit,
    /** من الإعدادات: عند التفعيل لا تُقبل عهدة افتتاحية بقيمة صفر. */
    requireOpeningCash: Boolean = false,
) {
    var cashierName by rememberSaveable { mutableStateOf(defaultCashier) }
    var openingCashText by rememberSaveable { mutableStateOf("") }
    var notes by rememberSaveable { mutableStateOf("") }
    val openingCash = openingCashText.toInputDouble()
    val isOpeningCashValid = openingCash?.let { it.isFinite() && it >= 0.0 && (!requireOpeningCash || it > 0.0) } == true

    FullScreenWindow(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.shifts_start_shift_dialog_4),
                        fontWeight = FontWeight.Black,
                        fontSize = 17.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        softWrap = false,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = stringResource(R.string.common_close))
                    }
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp), color = MaterialTheme.colorScheme.outlineVariant)

                Text(
                    stringResource(R.string.shifts_start_shift_dialog_1),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    softWrap = false,
                )
                Spacer(modifier = Modifier.height(4.dp))
                OutlinedTextField(
                    value = cashierName,
                    onValueChange = { cashierName = it },
                    modifier = Modifier.fillMaxWidth().testTag("start_shift_cashier_input"),
                    shape = RoundedCornerShape(10.dp),
                    singleLine = true,
                )

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    stringResource(R.string.shifts_start_shift_dialog_5, currencySymbol.toString()),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    softWrap = false,
                )
                Spacer(modifier = Modifier.height(4.dp))
                OutlinedTextField(
                    value = openingCashText,
                    onValueChange = { openingCashText = it },
                    modifier = Modifier.fillMaxWidth().testTag("start_shift_opening_cash_input"),
                    shape = RoundedCornerShape(10.dp),
                    isError = !isOpeningCashValid,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                )
                if (!isOpeningCashValid) {
                    Text(
                        if (requireOpeningCash) {
                            stringResource(
                                R.string.shifts_start_shift_dialog_2,
                            )
                        } else {
                            stringResource(R.string.shifts_close_shift_dialog_1)
                        },
                        color = MaterialTheme.colorScheme.error,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        softWrap = false,
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    stringResource(R.string.shifts_start_shift_dialog_7),
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    softWrap = false,
                )
                Spacer(modifier = Modifier.height(4.dp))
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    placeholder = {
                        Text(
                            stringResource(R.string.shifts_start_shift_dialog_6),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            softWrap = false,
                        )
                    },
                    singleLine = true,
                )

                Spacer(modifier = Modifier.height(20.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        Text(stringResource(R.string.common_cancel), maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false)
                    }

                    Button(
                        onClick = {
                            openingCash?.takeIf { isOpeningCashValid }?.let { onConfirm(it, cashierName, notes) }
                        },
                        enabled = isOpeningCashValid,
                        modifier = Modifier.weight(1.5f).testTag("confirm_start_shift_button"),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PosPrimary),
                    ) {
                        Text(
                            stringResource(R.string.shifts_start_shift_dialog_3),
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            softWrap = false,
                        )
                    }
                }
            }
        }
    }
}
