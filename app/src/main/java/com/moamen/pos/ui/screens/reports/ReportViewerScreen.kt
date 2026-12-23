package com.moamen.pos.ui.screens.reports

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moamen.pos.R
import com.moamen.pos.ui.icons.ArrowBack
import com.moamen.pos.ui.icons.Share
import com.moamen.pos.ui.theme.PosPrimary

// -------------------------------------------------------------
// عارض التقارير الموحّد (المرحلة 1): ترويسة المتجر، عنوان التقرير، الفترة، جدول، صف إجماليات
// -------------------------------------------------------------

/** إطار كل تقرير: شريط علوي (رجوع + عنوان + الفترة) ثم المحتوى. يستعمله العارض الجديد والعروض المنقولة من التبويبات القديمة. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportViewerScaffold(
    title: String,
    periodText: String,
    onBack: () -> Unit,
    actions: @Composable RowScope.() -> Unit = {},
    content: @Composable (PaddingValues) -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = title,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            fontSize = 15.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("report_viewer_title"),
                        )
                        Text(
                            text = periodText,
                            color = Color.White.copy(alpha = 0.8f),
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("report_viewer_back")) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.common_back),
                            tint = Color.White,
                        )
                    }
                },
                actions = actions,
                colors = TopAppBarDefaults.topAppBarColors(containerColor = PosPrimary),
            )
        },
    ) { innerPadding ->
        content(innerPadding)
    }
}

@Composable
fun ReportViewerScreen(
    request: ReportRequest,
    table: ReportTable,
    storeName: String,
    branchName: String,
    periodText: String,
    onBack: () -> Unit,
    /** المرحلة 8: فتح نافذة التصدير؛ null = بلا زر تصدير. يُخفى الزر لجداول الانتظار والخطأ. */
    onExport: (() -> Unit)? = null,
) {
    ReportViewerScaffold(
        title = table.title,
        periodText = periodText,
        onBack = onBack,
        actions = {
            if (onExport != null && !table.isPlaceholder) {
                ReportExportActionButton(onClick = onExport)
            }
        },
    ) { innerPadding ->
        ReportTableContent(
            request = request,
            table = table,
            storeName = storeName,
            branchName = branchName,
            periodText = periodText,
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
        )
    }
}

/** زر التصدير في الشريط العلوي للعارض (طباعة / PDF / CSV / نص). */
@Composable
fun ReportExportActionButton(onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.testTag("report_export_button")) {
        Icon(Icons.Default.Share, contentDescription = stringResource(R.string.reports_report_viewer_screen_1), tint = Color.White)
    }
}

@Composable
private fun paramTitle(param: ReportParam): String = if (param == ReportParam.USER) stringResource(R.string.ops_cashier) else param.labelAr

@Composable
fun ReportTableContent(
    request: ReportRequest,
    table: ReportTable,
    storeName: String,
    branchName: String,
    periodText: String,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier.testTag("report_viewer_content"),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // ترويسة المتجر + عنوان التقرير + الفترة + المعاملات المختارة
        item(key = "header") {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Column(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = storeName,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = PosPrimary,
                        textAlign = TextAlign.Center,
                    )
                    if (branchName.isNotBlank()) {
                        Text(
                            text = branchName,
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = table.title,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = periodText,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    request.params.forEach { (param, value) ->
                        Text(
                            text =
                                paramTitle(param) + ": " + value.label,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }

        // الملخص الرأسي (اسم + قيمة)
        if (table.summary.isNotEmpty()) {
            item(key = "summary") {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        table.summary.forEach { line ->
                            ArabicReportStatRow(label = line.label, value = line.value, color = PosPrimary)
                        }
                    }
                }
            }
        }

        // الرسم البياني (تقرير حركة المتجر — رسم بياني)
        table.chart?.let { chart ->
            item(key = "chart") {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    ReportChartView(chart = chart, modifier = Modifier.padding(14.dp))
                }
            }
        }

        // الجدول
        if (table.columns.isNotEmpty()) {
            item(key = "table_header") {
                ReportTableRowView(
                    columns = table.columns,
                    row = ReportTableRow(cells = table.columns.map { it.title }, isEmphasized = true),
                    background = MaterialTheme.colorScheme.surfaceVariant,
                )
            }
            if (table.rows.isEmpty()) {
                item(key = "table_empty") {
                    Text(
                        text = table.emptyMessage,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center,
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(vertical = 16.dp),
                    )
                }
            } else {
                items(count = table.rows.size, key = { "row_$it" }) { index ->
                    Column {
                        ReportTableRowView(
                            columns = table.columns,
                            row = table.rows[index],
                            background = Color.Transparent,
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }
            }
            table.totals?.let { totals ->
                item(key = "table_totals") {
                    ReportTableRowView(
                        columns = table.columns,
                        row = totals.copy(isEmphasized = true),
                        background = PosPrimary.copy(alpha = 0.10f),
                    )
                }
            }
        } else if (table.summary.isEmpty() && table.chart == null && table.notes.isEmpty()) {
            item(key = "empty") {
                Text(
                    text = table.emptyMessage,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center,
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp),
                )
            }
        }

        // الملاحظات (قيود البيانات، تنبيه ضريبة المشتريات...)
        if (table.notes.isNotEmpty()) {
            item(key = "notes") {
                Card(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .testTag("report_viewer_notes"),
                    shape = RoundedCornerShape(10.dp),
                    colors = CardDefaults.cardColors(containerColor = PosPrimary.copy(alpha = 0.06f)),
                    border = BorderStroke(1.dp, PosPrimary.copy(alpha = 0.2f)),
                ) {
                    Column(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        table.notes.forEach { note ->
                            Text(
                                text = note,
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReportTableRowView(
    columns: List<ReportColumn>,
    row: ReportTableRow,
    background: Color,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .background(background)
                .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        columns.forEachIndexed { index, column ->
            Text(
                text = row.cells.getOrNull(index).orEmpty(),
                fontSize = 12.sp,
                fontWeight = if (row.isEmphasized) FontWeight.Bold else FontWeight.Normal,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign =
                    when (column.align) {
                        ReportColumnAlign.START -> TextAlign.Start
                        ReportColumnAlign.CENTER -> TextAlign.Center
                        ReportColumnAlign.END -> TextAlign.End
                    },
                modifier =
                    Modifier
                        .weight(column.weight)
                        .padding(horizontal = 2.dp),
            )
        }
    }
}
