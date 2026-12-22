package com.moamen.pos.ui.screens.reports

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moamen.pos.R
import com.moamen.pos.ui.components.FullScreenWindow
import com.moamen.pos.ui.icons.Close
import com.moamen.pos.ui.icons.FileDownload
import com.moamen.pos.ui.icons.Print
import com.moamen.pos.ui.icons.Share
import com.moamen.pos.ui.theme.PosPrimary
import com.moamen.pos.util.PrintDocType

/** تقرير ينتظر التصدير: الجدول وترويسته. */
data class ReportExportJob(
    val table: ReportTable,
    val meta: ReportExportMeta,
    /** نوع المستند للتوجيه: `REPORT` للتقارير، و`INVENTORY_DOC` لمستندات المخزن لما زرها مفعّل (المرحلة 8). */
    val docType: PrintDocType = PrintDocType.REPORT,
)

private const val PREVIEW_MAX_LINES = 120

/**
 * نافذة تصدير التقرير (المرحلة 8): معاينة نصية قصيرة، ثم أربعة مسارات: طباعة حرارية، PDF، CSV، مشاركة نص.
 * تحل محل نافذة المعاينة القديمة التي كان زر «طباعة» فيها يعرض رسالة نجاح دون إرسال شيء للطابعة.
 */
@Composable
fun ReportExportDialog(
    job: ReportExportJob,
    onDismiss: () -> Unit,
    onPrint: () -> Unit,
    onSavePdf: () -> Unit,
    onSaveCsv: () -> Unit,
    onShareText: () -> Unit,
) {
    val preview =
        remember(job) {
            val lines = ReportExporter.toText(job.table, job.meta).lines()
            if (lines.size > PREVIEW_MAX_LINES) {
                lines.take(PREVIEW_MAX_LINES).joinToString("\n") + "\n… (المعاينة أول " + PREVIEW_MAX_LINES + " سطر)"
            } else {
                lines.joinToString("\n")
            }
        }

    FullScreenWindow(onDismissRequest = onDismiss) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            Card(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(6.dp)
                        .testTag("report_export_dialog"),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.reports_report_export_dialog_1) + job.table.title,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(onClick = onDismiss, modifier = Modifier.testTag("report_export_close")) {
                            Icon(Icons.Default.Close, contentDescription = stringResource(R.string.common_close))
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Box(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .height(260.dp)
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f), RoundedCornerShape(6.dp))
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(6.dp))
                                .padding(10.dp)
                                .verticalScroll(rememberScrollState()),
                    ) {
                        Text(
                            text = preview,
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ExportActionButton(
                            stringResource(R.string.reports_report_export_dialog_2),
                            Icons.Default.Print,
                            "report_export_print",
                            primary = true,
                            onClick = onPrint,
                            modifier = Modifier.weight(1f),
                        )
                        ExportActionButton(
                            "PDF",
                            Icons.Default.FileDownload,
                            "report_export_pdf",
                            onClick = onSavePdf,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ExportActionButton(
                            "CSV (Excel)",
                            Icons.Default.FileDownload,
                            "report_export_csv",
                            onClick = onSaveCsv,
                            modifier = Modifier.weight(1f),
                        )
                        ExportActionButton(
                            stringResource(R.string.reports_report_export_dialog_3),
                            Icons.Default.Share,
                            "report_export_text",
                            onClick = onShareText,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ExportActionButton(
    label: String,
    icon: ImageVector,
    tag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
) {
    val content: @Composable () -> Unit = {
        Icon(icon, contentDescription = label, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.width(4.dp))
        Text(label, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false)
    }
    if (primary) {
        Button(
            onClick = onClick,
            colors = ButtonDefaults.buttonColors(containerColor = PosPrimary),
            modifier = modifier.testTag(tag),
        ) { content() }
    } else {
        OutlinedButton(onClick = onClick, modifier = modifier.testTag(tag)) { content() }
    }
}
