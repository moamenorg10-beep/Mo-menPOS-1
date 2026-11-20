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
import com.moamen.pos.util.AppDateFormatter
import com.moamen.pos.util.AppDispatchers
import com.moamen.pos.util.AppLog
import com.moamen.pos.util.BackupHelper
import com.moamen.pos.util.PrintDispatcher
import com.moamen.pos.util.PrintDocType
import com.moamen.pos.util.PrinterConfigManager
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
                    Toast.makeText(context, if (saved) "تم حفظ التقرير كملف PDF" else "تعذّر حفظ ملف PDF", Toast.LENGTH_SHORT).show()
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
                    Toast.makeText(context, if (saved) "تم حفظ التقرير كملف CSV" else "تعذّر حفظ ملف CSV", Toast.LENGTH_SHORT).show()
                }
            }
        }

    // الطباعة الحرارية: صورة Raster للتقرير عبر مسار الطباعة الحالي (يتحمّل العربية والأعمدة العريضة)
    fun printThermal(job: ReportExportJob) {
        scope.launch {
            val settings = PrinterConfigManager.getSettings(context)
            var notice: String? = null
            val result: Result<String> =
                try {
                    val outcome =
                        PrintDispatcher.print(context, PrintDocType.REPORT, settings) { s ->
                            ReportRenderer.buildThermalBytes(job.table, job.meta, s)
                        }
                    notice = outcome.notice(context)
                    outcome.result
                } catch (e: CancellationException) {
                    throw e
                } catch (e: java.io.IOException) {
                    Result.failure(e)
                } catch (e: SecurityException) {
                    Result.failure(e)
                } catch (e: IllegalArgumentException) {
                    Result.failure(e)
                } catch (e: IllegalStateException) {
                    Result.failure(e)
                }
            val message =
                result.fold(
                    onSuccess = { "تم إرسال التقرير إلى الطابعة" },
                    onFailure = { it.message ?: "تعذّرت الطباعة" },
                ) + (notice?.let { "\n$it" } ?: "")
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
