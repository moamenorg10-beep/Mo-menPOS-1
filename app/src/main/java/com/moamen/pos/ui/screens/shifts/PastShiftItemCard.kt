package com.moamen.pos.ui.screens.shifts

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moamen.pos.R
import com.moamen.pos.data.model.Shift
import com.moamen.pos.ui.icons.Delete
import com.moamen.pos.ui.icons.ReceiptLong
import com.moamen.pos.ui.theme.PosDanger
import com.moamen.pos.ui.theme.PosPrimary
import com.moamen.pos.ui.theme.PosSuccess
import com.moamen.pos.ui.theme.Red500
import com.moamen.pos.ui.theme.Sky600
import com.moamen.pos.util.AppDateFormatter
import com.moamen.pos.util.Money
import java.util.Date
import java.util.Locale

@Composable
fun PastShiftItemCard(
    shift: Shift,
    currencySymbol: String,
    onViewZReport: () -> Unit,
    onDelete: () -> Unit,
) {
    val startStr = AppDateFormatter("yyyy/MM/dd hh:mm a", Locale.US).format(Date(shift.startTime))
    val endStr = if (shift.endTime != null) AppDateFormatter("yyyy/MM/dd hh:mm a", Locale.US).format(Date(shift.endTime)) else "-"

    val diff = shift.cashDifference
    val isMatched = kotlin.math.abs(diff) < 0.01
    val isDeficit = diff < -0.01
    val isSurplus = diff > 0.01

    Card(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable { onViewZReport() },
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(2.dp),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = PosPrimary.copy(alpha = 0.12f),
                    ) {
                        Text(
                            text = shift.shiftNumber,
                            color = PosPrimary,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = shift.cashierName,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }

                // شارة المطابقة أو العجز
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color =
                        when {
                            isMatched -> PosSuccess.copy(alpha = 0.12f)
                            isDeficit -> PosDanger.copy(alpha = 0.12f)
                            else -> Sky600.copy(alpha = 0.12f)
                        },
                ) {
                    Text(
                        text =
                            when {
                                isMatched -> {
                                    stringResource(R.string.shifts_past_shift_item_card_8)
                                }

                                isDeficit -> {
                                    stringResource(
                                        R.string.shifts_past_shift_item_card_7,
                                        Money.format(diff).toString(),
                                        currencySymbol.toString(),
                                    )
                                }

                                else -> {
                                    stringResource(
                                        R.string.shifts_past_shift_item_card_6,
                                        Money.format(diff).toString(),
                                        currencySymbol.toString(),
                                    )
                                }
                            },
                        color =
                            when {
                                isMatched -> PosSuccess
                                isDeficit -> PosDanger
                                else -> Sky600
                            },
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        stringResource(R.string.shifts_past_shift_item_card_11, startStr.toString()),
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        stringResource(R.string.shifts_past_shift_item_card_2, endStr.toString()),
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text =
                            stringResource(
                                R.string.shifts_past_shift_item_card_4,
                                Money.format(shift.totalSales).toString(),
                                currencySymbol.toString(),
                            ),
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = PosPrimary,
                        maxLines = 1,
                        softWrap = false,
                    )
                    Text(
                        text =
                            stringResource(
                                R.string.shifts_past_shift_item_card_3,
                                (Money.format(shift.actualCash ?: 0L)).toString(),
                                currencySymbol.toString(),
                            ),
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }

            if (shift.notes.isNotBlank() || shift.closingNotes.isNotBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (shift.notes.isNotBlank()) {
                        Text(
                            text = stringResource(R.string.shifts_past_shift_item_card_10, shift.notes.toString()),
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (shift.closingNotes.isNotBlank()) {
                        Text(
                            text = stringResource(R.string.shifts_past_shift_item_card_9, shift.closingNotes.toString()),
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.padding(vertical = 10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text =
                        stringResource(
                            R.string.shifts_past_shift_item_card_1,
                            shift.orderCount.toString(),
                            Money.format(shift.openingCash).toString(),
                            currencySymbol.toString(),
                        ),
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Row {
                    IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                        Icon(
                            Icons.Default.Delete,
                            contentDescription = stringResource(R.string.common_delete),
                            tint = Red500,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Button(
                        onClick = onViewZReport,
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PosPrimary),
                        contentPadding =
                            androidx.compose.foundation.layout
                                .PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.height(32.dp),
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ReceiptLong, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            stringResource(R.string.shifts_past_shift_item_card_5),
                            fontSize = 11.sp,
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
