package com.moamen.pos.ui.screens.shifts

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moamen.pos.R
import com.moamen.pos.data.model.Shift
import com.moamen.pos.data.model.ShiftLiveStats
import com.moamen.pos.ui.icons.AccountBalanceWallet
import com.moamen.pos.ui.icons.AssignmentReturn
import com.moamen.pos.ui.icons.CreditCard
import com.moamen.pos.ui.icons.Lock
import com.moamen.pos.ui.icons.Payments
import com.moamen.pos.ui.icons.Person
import com.moamen.pos.ui.icons.PlayArrow
import com.moamen.pos.ui.icons.Print
import com.moamen.pos.ui.icons.QrCode
import com.moamen.pos.ui.icons.TrendingUp
import com.moamen.pos.ui.theme.Amber600
import com.moamen.pos.ui.theme.PosDanger
import com.moamen.pos.ui.theme.PosPrimary
import com.moamen.pos.ui.theme.PosSuccess
import com.moamen.pos.ui.theme.Rose700
import com.moamen.pos.ui.theme.Sky400
import com.moamen.pos.ui.theme.Sky600
import com.moamen.pos.ui.theme.Slate400
import com.moamen.pos.ui.theme.Slate900
import com.moamen.pos.ui.theme.Violet600
import com.moamen.pos.util.AppDateFormatter
import com.moamen.pos.util.AppSettings
import com.moamen.pos.util.Money
import java.util.Date
import java.util.Locale

// =============================================================================
// محتوى التبويب الأول: الوردية الحالية وجرد اللحظي
// =============================================================================
@Composable
fun ActiveShiftTabContent(
    activeShift: Shift?,
    liveStats: ShiftLiveStats?,
    appSettings: AppSettings,
    onStartShiftClick: () -> Unit,
    onCloseShiftClick: () -> Unit,
    onPrintXReport: () -> Unit,
) {
    LazyColumn(
        modifier =
            Modifier
                .fillMaxSize()
                .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (activeShift == null) {
            // حالة عدم وجود وردية مفتوحة
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outlineVariant),
                    elevation = CardDefaults.cardElevation(2.dp),
                ) {
                    Column(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.size(72.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Default.Lock,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(36.dp),
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = stringResource(R.string.shifts_active_shift_tab_16),
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 18.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = stringResource(R.string.shifts_active_shift_tab_25),
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            lineHeight = 18.sp,
                        )
                        Spacer(modifier = Modifier.height(20.dp))
                        Button(
                            onClick = onStartShiftClick,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = PosPrimary),
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("start_shift_main_button"),
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                stringResource(R.string.shifts_active_shift_tab_7),
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                softWrap = false,
                            )
                        }
                    }
                }
            }
        } else {
            // وردية نشطة ومفتوحة
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.5.dp, PosSuccess.copy(alpha = 0.5f)),
                    elevation = CardDefaults.cardElevation(2.dp),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier =
                                        Modifier
                                            .size(10.dp)
                                            .clip(CircleShape)
                                            .background(PosSuccess),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.shifts_active_shift_tab_6),
                                    color = PosSuccess,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = PosSuccess.copy(alpha = 0.15f),
                                border = BorderStroke(1.dp, PosSuccess.copy(alpha = 0.4f)),
                            ) {
                                Text(
                                    text = activeShift.shiftNumber,
                                    color = PosSuccess,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 11.sp,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                shape = CircleShape,
                                color = PosSuccess,
                                modifier = Modifier.size(44.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Default.Person, contentDescription = null, tint = Color.White)
                                }
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = activeShift.cashierName,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 16.sp,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                val startTimeFormatted =
                                    AppDateFormatter("yyyy/MM/dd hh:mm a", Locale.US).format(Date(activeShift.startTime))
                                Text(
                                    text =
                                        stringResource(
                                            R.string.shifts_active_shift_tab_8,
                                            startTimeFormatted.toString(),
                                            (liveStats?.durationFormatted ?: "").toString(),
                                        ),
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        if (activeShift.notes.isNotBlank()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = stringResource(R.string.common_32, activeShift.notes.toString()),
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(8.dp),
                                )
                            }
                        }
                    }
                }
            }

            // بطاقة النقدية المتوقعة في الدرج (Expected Cash Focus)
            if (liveStats != null) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = Slate900),
                        elevation = CardDefaults.cardElevation(4.dp),
                    ) {
                        Column(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .padding(18.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.AccountBalanceWallet, contentDescription = null, tint = Sky400, modifier = Modifier.size(20.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = stringResource(R.string.shifts_active_shift_tab_5),
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        color = Slate400,
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = Sky400.copy(alpha = 0.2f),
                                ) {
                                    Text(
                                        text = stringResource(R.string.shifts_active_shift_tab_11),
                                        color = Sky400,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            Text(
                                text = "${Money.format(liveStats.currentExpectedCash)} ${appSettings.currencySymbol}",
                                fontWeight = FontWeight.Black,
                                fontSize = 28.sp,
                                color = Color.White,
                            )

                            Spacer(modifier = Modifier.height(6.dp))

                            Text(
                                text =
                                    stringResource(
                                        R.string.shifts_active_shift_tab_2,
                                        Money.format(activeShift.openingCash).toString(),
                                        Money.format(liveStats.currentCashSales).toString(),
                                        Money.format(liveStats.currentReturns).toString(),
                                        Money.format(liveStats.currentExpenses).toString(),
                                    ),
                                fontSize = 11.sp,
                                color = Slate400,
                                lineHeight = 16.sp,
                            )
                        }
                    }
                }

                // شبكة تفاصيل ومؤشرات الوردية الحالية
                item {
                    Text(
                        text = stringResource(R.string.shifts_active_shift_tab_9),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                    )
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        ShiftStatMiniCard(
                            title = stringResource(R.string.orders_screen_1),
                            value = "${Money.format(liveStats.currentTotalSales)} ${appSettings.currencySymbol}",
                            subtitle = stringResource(R.string.shifts_active_shift_tab_1, liveStats.currentOrdersCount.toString()),
                            icon = Icons.AutoMirrored.Filled.TrendingUp,
                            accentColor = PosPrimary,
                            modifier = Modifier.weight(1f),
                        )
                        ShiftStatMiniCard(
                            title = stringResource(R.string.shifts_active_shift_tab_14),
                            value = "${Money.format(activeShift.openingCash)} ${appSettings.currencySymbol}",
                            subtitle = stringResource(R.string.inventory_history_dialog_2),
                            icon = Icons.Default.Payments,
                            accentColor = Amber600,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        ShiftStatMiniCard(
                            title = stringResource(R.string.shifts_active_shift_tab_21),
                            value = "${Money.format(liveStats.currentCashSales)} ${appSettings.currencySymbol}",
                            subtitle = stringResource(R.string.shifts_active_shift_tab_22),
                            icon = Icons.Default.Payments,
                            accentColor = PosSuccess,
                            modifier = Modifier.weight(1f),
                        )
                        ShiftStatMiniCard(
                            title = stringResource(R.string.shifts_active_shift_tab_20),
                            value = "${Money.format(liveStats.currentCardSales)} ${appSettings.currencySymbol}",
                            subtitle = stringResource(R.string.shifts_active_shift_tab_12),
                            icon = Icons.Default.CreditCard,
                            accentColor = Sky600,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                if (liveStats.currentQrSales > 0L) {
                    item {
                        ShiftStatMiniCard(
                            title = stringResource(R.string.shifts_active_shift_tab_19),
                            value = "${Money.format(liveStats.currentQrSales)} ${appSettings.currencySymbol}",
                            subtitle = stringResource(R.string.shifts_active_shift_tab_13),
                            icon = Icons.Default.QrCode,
                            accentColor = Violet600,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }

                if (liveStats.currentCreditSales > 0L) {
                    item {
                        ShiftStatMiniCard(
                            title = stringResource(R.string.shifts_active_shift_tab_18),
                            value = "${Money.format(liveStats.currentCreditSales)} ${appSettings.currencySymbol}",
                            subtitle = stringResource(R.string.shifts_active_shift_tab_15),
                            icon = Icons.Default.AccountBalanceWallet,
                            accentColor = Rose700,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        ShiftStatMiniCard(
                            title = stringResource(R.string.shifts_active_shift_tab_3),
                            value = "${Money.format(liveStats.currentReturns)} ${appSettings.currencySymbol}",
                            subtitle = stringResource(R.string.shifts_active_shift_tab_17),
                            icon = Icons.AutoMirrored.Filled.AssignmentReturn,
                            accentColor = PosDanger,
                            modifier = Modifier.weight(1f),
                        )
                        ShiftStatMiniCard(
                            title = stringResource(R.string.shifts_active_shift_tab_4),
                            value = "${Money.format(liveStats.currentExpenses)} ${appSettings.currencySymbol}",
                            subtitle = stringResource(R.string.shifts_active_shift_tab_24),
                            icon = Icons.Default.AccountBalanceWallet,
                            accentColor = Rose700,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                // أزرار الإجراءات الرئيسية
                item {
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedButton(
                            onClick = onPrintXReport,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.5.dp, PosPrimary),
                            modifier =
                                Modifier
                                    .weight(1f)
                                    .height(52.dp)
                                    .testTag("print_x_report_button"),
                        ) {
                            Icon(Icons.Default.Print, contentDescription = null, tint = PosPrimary)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                stringResource(R.string.shifts_active_shift_tab_23),
                                fontWeight = FontWeight.Bold,
                                color = PosPrimary,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        Button(
                            onClick = onCloseShiftClick,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = PosDanger),
                            modifier =
                                Modifier
                                    .weight(1.3f)
                                    .height(52.dp)
                                    .testTag("close_shift_button"),
                        ) {
                            Icon(Icons.Default.Lock, contentDescription = null, tint = Color.White)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                stringResource(R.string.shifts_active_shift_tab_10),
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(20.dp))
                }
            }
        }
    }
}
