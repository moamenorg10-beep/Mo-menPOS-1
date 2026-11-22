package com.moamen.pos.ui.screens.reports

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.moamen.pos.R
import com.moamen.pos.util.AppDateFormatter
import com.moamen.pos.util.AppDispatchers
import com.moamen.pos.util.AppLog
import com.moamen.pos.util.BackupHelper
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Date
import java.util.Locale

/**
 * نافذة تصدير التقرير (المرحلة 8) مع منفّذاتها: طباعة حرارية، حفظ PDF / CSV، مشاركة نص.
 * خرجت من ReportsScreen لتقليص حجمه؛ [job] = null تعني لا نافذة مفتوحة.
 */
@Composable
internal fun ReportExportHost(
    exportJob: ReportExportJob?,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pendingFileJob by remember { mutableStateOf<ReportExportJob?>(null) }

    fun exportFileName(
        job: ReportExportJob,
        extension: String,
    ): String {
        val stamp = AppDateFormatter("yyyyMMdd_HHmm", Locale.US).format(Date())
        return ReportExporter.fileName(job.table.title, extension, stamp)
    }

    val pdfLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.CreateDocument("application/pdf"),
        ) { uri: Uri? ->
            val job = pendingFileJob
            pendingFileJob = null
            if (uri != null && job != null) {
                scope.launch {
                    val saved =
                        withContext(AppDispatchers.io) {
                            try {
                                context.contentResolver.openOutputStream(uri)?.use { stream ->
                                    ReportRenderer.writePdf(job.table, job.meta, stream)
                                } != null
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: java.io.IOException) {
                                AppLog.w("ReportsScreen", "PDF report export failed: ${e.javaClass.simpleName}")
                                false
                            } catch (e: SecurityException) {
                                AppLog.w("ReportsScreen", "PDF report export denied: ${e.javaClass.simpleName}")
                                false
                            } catch (e: IllegalArgumentException) {
                                AppLog.w("ReportsScreen", "PDF report export rejected: ${e.javaClass.simpleName}")
                                false
                            }
                        }
                    Toast
                        .makeText(
                            context,
                            if (saved) {
                                context.getString(
                                    R.string.reports_report_export_host_4,
                                )
                            } else {
                                context.getString(R.string.reports_report_export_host_2)
                            },
                            Toast.LENGTH_SHORT,
                        ).show()
                }
            }
        }

    val csvLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.CreateDocument("text/csv"),
        ) { uri: Uri? ->
            val job = pendingFileJob
            pendingFileJob = null
            if (uri != null && job != null) {
                scope.launch {
                    val saved =
                        withContext(AppDispatchers.io) {
                            try {
                                BackupHelper.writeTextToUri(context, uri, ReportExporter.toCsv(job.table, job.meta))
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: java.io.IOException) {
                                AppLog.w("ReportsScreen", "CSV report export failed: ${e.javaClass.simpleName}")
                                false
                            } catch (e: SecurityException) {
                                AppLog.w("ReportsScreen", "CSV report export denied: ${e.javaClass.simpleName}")
                                false
                            } catch (e: IllegalArgumentException) {
                                AppLog.w("ReportsScreen", "CSV report export rejected: ${e.javaClass.simpleName}")
                                false
                            }
                        }
                    Toast
                        .makeText(
                            context,
                            if (saved) {
                                context.getString(
                                    R.string.reports_report_export_host_3,
                                )
                            } else {
                                context.getString(R.string.reports_report_export_host_1)
                            },
                            Toast.LENGTH_SHORT,
                        ).show()
                }
            }
        }

    // الطباعة: القالب المضغوط (صورة Raster للحراري، يتحمّل العربية والأعمدة العريضة)، أو القالب الكامل PDF لو التقرير
    // اتوجّه لمحطة A4 (المرحلة 7). نوع المستند من [ReportExportJob.docType] (مستندات المخزن في المرحلة 8).
    fun printThermal(job: ReportExportJob) {
        scope.launch {
            val printed = ReportPrinting.send(context, job.docType, job)
            val message =
                printed.result.fold(
                    onSuccess = {
                        if (printed.viaSystemDialog) context.getString(R.string.print_a4_dialog_opened) else "تم إرسال التقرير إلى الطابعة"
                    },
                    onFailure = { it.message ?: "تعذّرت الطباعة" },
                ) + (printed.notice?.let { "\n$it" } ?: "")
            Toast.makeText(context, message, Toast.LENGTH_LONG).show()
        }
    }

    fun shareText(job: ReportExportJob) {
        val send =
            Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, job.table.title)
                putExtra(Intent.EXTRA_TEXT, ReportExporter.toText(job.table, job.meta))
            }
        context.startActivity(Intent.createChooser(send, "مشاركة التقرير"))
    }

    exportJob?.let { job ->
        ReportExportDialog(
            job = job,
            onDismiss = onDismiss,
            onPrint = { printThermal(job) },
            onSavePdf = {
                pendingFileJob = job
                pdfLauncher.launch(exportFileName(job, "pdf"))
            },
            onSaveCsv = {
                pendingFileJob = job
                csvLauncher.launch(exportFileName(job, "csv"))
            },
            onShareText = { shareText(job) },
        )
    }
}
