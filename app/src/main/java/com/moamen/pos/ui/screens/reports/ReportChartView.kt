package com.moamen.pos.ui.screens.reports

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moamen.pos.R
import com.moamen.pos.util.Money
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * رسم بياني بـ Canvas (المرحلة 2): أعمدة متجاورة لكل سلسلة عادية وخط للسلاسل ذات [ReportChartSeries.asLine].
 * خط الصفر ثابت ويتسع المحور للقيم السالبة (صافي الحركة قد يكون سالبًا). لا مكتبة رسوم خارجية.
 * المحور الزمني من اليسار لليمين دائمًا (أقدم تسمية يسارًا) بغض النظر عن اتجاه الواجهة.
 */
@Composable
fun ReportChartView(
    chart: ReportChart,
    modifier: Modifier = Modifier,
) {
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    val bars = chart.series.filter { !it.asLine }
    val lines = chart.series.filter { it.asLine }
    val allValues = chart.series.flatMap { it.values }
    val maxValue = max(0L, allValues.maxOrNull() ?: 0L)
    val minValue = min(0L, allValues.minOrNull() ?: 0L)

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Column(modifier = modifier.testTag("report_chart")) {
            // مفتاح الألوان
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                chart.series.forEach { series ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Spacer(
                            modifier =
                                Modifier
                                    .size(9.dp)
                                    .background(Color(series.colorArgb), CircleShape),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(text = series.name, fontSize = 11.sp, color = labelColor)
                    }
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text =
                    stringResource(R.string.reports_report_chart_view_2) + Money.format(maxValue) +
                        if (minValue < 0L) stringResource(R.string.reports_report_chart_view_1) + Money.format(minValue) else "",
                fontSize = 10.sp,
                color = labelColor,
            )
            Spacer(modifier = Modifier.height(4.dp))

            Canvas(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .height(180.dp)
                        .testTag("report_chart_canvas"),
            ) {
                val range = (maxValue - minValue).coerceAtLeast(1L).toFloat()
                val slotCount = chart.labels.size.coerceAtLeast(1)
                val slotWidth = size.width / slotCount

                fun yOf(value: Long): Float = size.height * ((maxValue - value).toFloat() / range)
                val zeroY = yOf(0L)

                drawLine(
                    color = gridColor,
                    start = Offset(0f, zeroY),
                    end = Offset(size.width, zeroY),
                    strokeWidth = 1.dp.toPx(),
                )

                // الأعمدة: مجموعة لكل تسمية تشغل 80% من خانتها
                if (bars.isNotEmpty()) {
                    val barWidth = slotWidth * 0.8f / bars.size
                    for (index in 0 until slotCount) {
                        bars.forEachIndexed { seriesIndex, series ->
                            val value = series.values.getOrElse(index) { 0L }
                            val y = yOf(value)
                            drawRect(
                                color = Color(series.colorArgb),
                                topLeft = Offset(slotWidth * index + slotWidth * 0.1f + barWidth * seriesIndex, min(y, zeroY)),
                                size = Size(barWidth, abs(y - zeroY)),
                            )
                        }
                    }
                }

                // الخطوط: تمر بمركز كل خانة
                lines.forEach { series ->
                    val color = Color(series.colorArgb)
                    val path = Path()
                    series.values.forEachIndexed { index, value ->
                        val point = Offset(slotWidth * index + slotWidth / 2f, yOf(value))
                        if (index == 0) path.moveTo(point.x, point.y) else path.lineTo(point.x, point.y)
                        drawCircle(color = color, radius = 3.dp.toPx(), center = point)
                    }
                    drawPath(path = path, color = color, style = Stroke(width = 2.dp.toPx()))
                }
            }

            // تسميات المحور: أول وآخر تسمية
            if (chart.labels.isNotEmpty()) {
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(text = chart.labels.first(), fontSize = 10.sp, color = labelColor)
                    if (chart.labels.size > 1) {
                        Text(text = chart.labels.last(), fontSize = 10.sp, color = labelColor)
                    }
                }
            }
        }
    }
}
