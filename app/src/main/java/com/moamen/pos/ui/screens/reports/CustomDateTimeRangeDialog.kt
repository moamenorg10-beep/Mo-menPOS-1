package com.moamen.pos.ui.screens.reports

import android.app.DatePickerDialog
import android.app.TimePickerDialog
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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.moamen.pos.R
import com.moamen.pos.ui.components.FullScreenWindow
import com.moamen.pos.ui.icons.AccessTime
import com.moamen.pos.ui.icons.CalendarMonth
import com.moamen.pos.ui.icons.Close
import com.moamen.pos.ui.icons.Tune
import com.moamen.pos.ui.theme.PosPrimary
import java.util.Calendar
import java.util.Locale

// -------------------------------------------------------------
// نافذة اختيار تاريخ ووقت مخصص (Custom Date & Time Picker Dialog)
// -------------------------------------------------------------
@Composable
fun CustomDateTimeRangeDialog(
    initialStartMillis: Long,
    initialEndMillis: Long,
    onDismiss: () -> Unit,
    onApply: (Long, Long) -> Unit,
) {
    val context = LocalContext.current

    val calStart =
        remember {
            Calendar.getInstance().apply { timeInMillis = initialStartMillis }
        }
    val calEnd =
        remember {
            Calendar.getInstance().apply { timeInMillis = initialEndMillis }
        }

    var startYear by remember { mutableIntStateOf(calStart.get(Calendar.YEAR)) }
    var startMonth by remember { mutableIntStateOf(calStart.get(Calendar.MONTH)) }
    var startDay by remember { mutableIntStateOf(calStart.get(Calendar.DAY_OF_MONTH)) }
    var startHour by remember { mutableIntStateOf(calStart.get(Calendar.HOUR_OF_DAY)) }
    var startMinute by remember { mutableIntStateOf(calStart.get(Calendar.MINUTE)) }

    var endYear by remember { mutableIntStateOf(calEnd.get(Calendar.YEAR)) }
    var endMonth by remember { mutableIntStateOf(calEnd.get(Calendar.MONTH)) }
    var endDay by remember { mutableIntStateOf(calEnd.get(Calendar.DAY_OF_MONTH)) }
    var endHour by remember { mutableIntStateOf(calEnd.get(Calendar.HOUR_OF_DAY)) }
    var endMinute by remember { mutableIntStateOf(calEnd.get(Calendar.MINUTE)) }

    fun openStartDatePicker() {
        DatePickerDialog(
            context,
            { _, y, m, d ->
                startYear = y
                startMonth = m
                startDay = d
            },
            startYear,
            startMonth,
            startDay,
        ).show()
    }

    fun openStartTimePicker() {
        TimePickerDialog(
            context,
            { _, h, m ->
                startHour = h
                startMinute = m
            },
            startHour,
            startMinute,
            true,
        ).show()
    }

    fun openEndDatePicker() {
        DatePickerDialog(
            context,
            { _, y, m, d ->
                endYear = y
                endMonth = m
                endDay = d
            },
            endYear,
            endMonth,
            endDay,
        ).show()
    }

    fun openEndTimePicker() {
        TimePickerDialog(
            context,
            { _, h, m ->
                endHour = h
                endMinute = m
            },
            endHour,
            endMinute,
            true,
        ).show()
    }

    FullScreenWindow(onDismissRequest = onDismiss) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            Card(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(8.dp),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
            ) {
                Column(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                ) {
                    // ترويسة النافذة
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Tune,
                                contentDescription = null,
                                tint = PosPrimary,
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.reports_custom_date_time_3),
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Default.Close, contentDescription = stringResource(R.string.common_close))
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // اختيار تاريخ ووقت البداية
                    Text(
                        text = stringResource(R.string.reports_custom_date_time_6),
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = { openStartDatePicker() },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(8.dp),
                        ) {
                            Icon(Icons.Default.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = String.format(Locale.US, "%04d/%02d/%02d", startYear, startMonth + 1, startDay),
                                fontSize = 12.sp,
                            )
                        }

                        OutlinedButton(
                            onClick = { openStartTimePicker() },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(8.dp),
                        ) {
                            Icon(Icons.Default.AccessTime, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = String.format(Locale.US, "%02d:%02d", startHour, startMinute),
                                fontSize = 12.sp,
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // اختيار تاريخ ووقت النهاية
                    Text(
                        text = stringResource(R.string.reports_custom_date_time_1),
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = { openEndDatePicker() },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(8.dp),
                        ) {
                            Icon(Icons.Default.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = String.format(Locale.US, "%04d/%02d/%02d", endYear, endMonth + 1, endDay),
                                fontSize = 12.sp,
                            )
                        }

                        OutlinedButton(
                            onClick = { openEndTimePicker() },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(8.dp),
                        ) {
                            Icon(Icons.Default.AccessTime, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = String.format(Locale.US, "%02d:%02d", endHour, endMinute),
                                fontSize = 12.sp,
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // اختصارات ورديات سريعة
                    Text(
                        text = stringResource(R.string.reports_custom_date_time_2),
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Surface(
                            modifier =
                                Modifier
                                    .weight(1f)
                                    .clickable {
                                        startHour = 8
                                        startMinute = 0
                                        endHour = 16
                                        endMinute = 0
                                    },
                            shape = RoundedCornerShape(6.dp),
                            color = PosPrimary.copy(alpha = 0.1f),
                        ) {
                            Text(
                                text = stringResource(R.string.reports_custom_date_time_7),
                                textAlign = TextAlign.Center,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = PosPrimary,
                                modifier = Modifier.padding(vertical = 4.dp),
                            )
                        }

                        Surface(
                            modifier =
                                Modifier
                                    .weight(1f)
                                    .clickable {
                                        startHour = 16
                                        startMinute = 0
                                        endHour = 23
                                        endMinute = 59
                                    },
                            shape = RoundedCornerShape(6.dp),
                            color = PosPrimary.copy(alpha = 0.1f),
                        ) {
                            Text(
                                text = stringResource(R.string.reports_custom_date_time_8),
                                textAlign = TextAlign.Center,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = PosPrimary,
                                modifier = Modifier.padding(vertical = 4.dp),
                            )
                        }

                        Surface(
                            modifier =
                                Modifier
                                    .weight(1f)
                                    .clickable {
                                        startHour = 0
                                        startMinute = 0
                                        endHour = 23
                                        endMinute = 59
                                    },
                            shape = RoundedCornerShape(6.dp),
                            color = PosPrimary.copy(alpha = 0.1f),
                        ) {
                            Text(
                                text = stringResource(R.string.reports_custom_date_time_5),
                                textAlign = TextAlign.Center,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = PosPrimary,
                                modifier = Modifier.padding(vertical = 4.dp),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    // أزرار التطبيق والإلغاء
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = onDismiss,
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(stringResource(R.string.common_cancel), maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false)
                        }

                        Button(
                            onClick = {
                                val s =
                                    Calendar
                                        .getInstance()
                                        .apply {
                                            set(Calendar.YEAR, startYear)
                                            set(Calendar.MONTH, startMonth)
                                            set(Calendar.DAY_OF_MONTH, startDay)
                                            set(Calendar.HOUR_OF_DAY, startHour)
                                            set(Calendar.MINUTE, startMinute)
                                            set(Calendar.SECOND, 0)
                                            set(Calendar.MILLISECOND, 0)
                                        }.timeInMillis

                                val e =
                                    Calendar
                                        .getInstance()
                                        .apply {
                                            set(Calendar.YEAR, endYear)
                                            set(Calendar.MONTH, endMonth)
                                            set(Calendar.DAY_OF_MONTH, endDay)
                                            set(Calendar.HOUR_OF_DAY, endHour)
                                            set(Calendar.MINUTE, endMinute)
                                            set(Calendar.SECOND, 59)
                                            set(Calendar.MILLISECOND, 999)
                                        }.timeInMillis

                                onApply(s, e)
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = PosPrimary),
                            modifier = Modifier.weight(1.4f),
                        ) {
                            Text(
                                stringResource(R.string.reports_custom_date_time_4),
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
}
