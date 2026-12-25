package com.moamen.pos.ui.screens.shifts

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moamen.pos.R
import com.moamen.pos.data.model.Shift
import com.moamen.pos.data.model.ShiftLiveStats
import com.moamen.pos.ui.components.FullScreenWindow
import com.moamen.pos.ui.icons.CheckCircle
import com.moamen.pos.ui.icons.Close
import com.moamen.pos.ui.icons.Error
import com.moamen.pos.ui.theme.PosDanger
import com.moamen.pos.ui.theme.PosPrimary
import com.moamen.pos.ui.theme.PosSuccess
import com.moamen.pos.ui.theme.Sky600
import com.moamen.pos.ui.toInputDouble
import com.moamen.pos.util.Money

// =============================================================================
// نافذة حوار: إغلاق وتقفيل الوردية (Z-Report)
// =============================================================================
@Composable
fun CloseShiftDialog(
    shift: Shift,
    stats: ShiftLiveStats,
    currencySymbol: String,
    onDismiss: () -> Unit,
    onConfirm: (Double, String) -> Unit,
) {
    var actualCashText by rememberSaveable { mutableStateOf("") }
    var closingNotes by rememberSaveable { mutableStateOf("") }

    val actualCash = actualCashText.toInputDouble()
    val isActualCashValid = actualCash?.let { it.isFinite() && it >= 0.0 } == true
    val diff = (actualCash ?: 0.0) - Money.toPounds(stats.currentExpectedCash)
    val isMatched = kotlin.math.abs(diff) < 0.01
    val isDeficit = diff < -0.01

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
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.shifts_close_shift_dialog_11),
                            fontWeight = FontWeight.Black,
                            fontSize = 16.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            softWrap = false,
                        )
                        Text(
                            text =
                                stringResource(
                                    R.string.shifts_close_shift_dialog_10,
                                    shift.shiftNumber.toString(),
                                    shift.cashierName.toString(),
                                ),
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            softWrap = false,
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = stringResource(R.string.common_close))
                    }
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp), color = MaterialTheme.colorScheme.outlineVariant)

                // بطاقة ملخص الحساب المتوقع
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                stringResource(R.string.shifts_close_shift_dialog_7),
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                "${Money.format(shift.openingCash)} $currencySymbol",
                                maxLines = 1,
                                softWrap = false,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                stringResource(R.string.shifts_close_shift_dialog_2),
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                fontSize = 12.sp,
                                color = PosSuccess,
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                "+${Money.format(stats.currentCashSales)} $currencySymbol",
                                maxLines = 1,
                                softWrap = false,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = PosSuccess,
                            )
                        }
                        if (stats.currentReturns > 0) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    stringResource(R.string.shifts_close_shift_dialog_3),
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                    fontSize = 12.sp,
                                    color = PosDanger,
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    "-${Money.format(stats.currentReturns)} $currencySymbol",
                                    maxLines = 1,
                                    softWrap = false,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = PosDanger,
                                )
                            }
                        }
                        if (stats.currentExpenses > 0) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    stringResource(R.string.shifts_close_shift_dialog_4),
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                    fontSize = 12.sp,
                                    color = PosDanger,
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    "-${Money.format(stats.currentExpenses)} $currencySymbol",
                                    maxLines = 1,
                                    softWrap = false,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = PosDanger,
                                )
                            }
                        }
                        HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp), color = MaterialTheme.colorScheme.outlineVariant)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                stringResource(R.string.shifts_close_shift_dialog_8),
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                "${Money.format(stats.currentExpectedCash)} $currencySymbol",
                                maxLines = 1,
                                softWrap = false,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Black,
                                color = PosPrimary,
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    stringResource(R.string.shifts_close_shift_dialog_5, currencySymbol.toString()),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    softWrap = false,
                )
                Spacer(modifier = Modifier.height(4.dp))
                OutlinedTextField(
                    value = actualCashText,
                    onValueChange = { actualCashText = it },
                    modifier = Modifier.fillMaxWidth().testTag("close_shift_actual_cash_input"),
                    shape = RoundedCornerShape(10.dp),
                    isError = !isActualCashValid,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                )
                if (!isActualCashValid) {
                    Text(
                        stringResource(R.string.shifts_close_shift_dialog_1),
                        color = MaterialTheme.colorScheme.error,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        softWrap = false,
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                // لا تظهر النتيجة قبل إدخال العد الفعلي
                if (actualCash != null) {
                    // بطاقة نتيجة المطابقة والتسوية
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color =
                            when {
                                isMatched -> PosSuccess.copy(alpha = 0.12f)
                                isDeficit -> PosDanger.copy(alpha = 0.12f)
                                else -> Sky600.copy(alpha = 0.12f)
                            },
                        border =
                            BorderStroke(
                                1.dp,
                                when {
                                    isMatched -> PosSuccess.copy(alpha = 0.3f)
                                    isDeficit -> PosDanger.copy(alpha = 0.3f)
                                    else -> Sky600.copy(alpha = 0.3f)
                                },
                            ),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector =
                                    when {
                                        isMatched -> Icons.Default.CheckCircle
                                        isDeficit -> Icons.Default.Error
                                        else -> Icons.Default.CheckCircle
                                    },
                                contentDescription = null,
                                tint =
                                    when {
                                        isMatched -> PosSuccess
                                        isDeficit -> PosDanger
                                        else -> Sky600
                                    },
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text =
                                        when {
                                            isMatched -> {
                                                stringResource(R.string.shifts_close_shift_dialog_9)
                                            }

                                            isDeficit -> {
                                                stringResource(
                                                    R.string.shifts_close_shift_dialog_13,
                                                    (Money.format(Money.fromPounds(diff))).toString(),
                                                    currencySymbol.toString(),
                                                )
                                            }

                                            else -> {
                                                stringResource(
                                                    R.string.shifts_close_shift_dialog_12,
                                                    (Money.format(Money.fromPounds(diff))).toString(),
                                                    currencySymbol.toString(),
                                                )
                                            }
                                        },
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color =
                                        when {
                                            isMatched -> PosSuccess
                                            isDeficit -> PosDanger
                                            else -> Sky600
                                        },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    softWrap = false,
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    stringResource(R.string.shifts_close_shift_dialog_14),
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    softWrap = false,
                )
                Spacer(modifier = Modifier.height(4.dp))
                OutlinedTextField(
                    value = closingNotes,
                    onValueChange = { closingNotes = it },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    placeholder = {
                        Text(
                            stringResource(R.string.caller_id_components_3),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            softWrap = false,
                        )
                    },
                    singleLine = true,
                )

                Spacer(modifier = Modifier.height(18.dp))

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
                        onClick = { actualCash?.takeIf { isActualCashValid }?.let { onConfirm(it, closingNotes) } },
                        enabled = isActualCashValid,
                        modifier = Modifier.weight(1.5f).testTag("confirm_close_shift_button"),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PosDanger),
                    ) {
                        Text(
                            stringResource(R.string.shifts_close_shift_dialog_6),
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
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
