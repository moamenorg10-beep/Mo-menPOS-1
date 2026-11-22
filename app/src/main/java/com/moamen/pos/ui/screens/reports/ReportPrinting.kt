package com.moamen.pos.ui.screens.reports

import android.content.Context
import android.widget.Toast
import com.moamen.pos.R
import com.moamen.pos.util.A4Document
import com.moamen.pos.util.A4Job
import com.moamen.pos.util.AppSettingsManager
import com.moamen.pos.util.PrintDispatcher
import com.moamen.pos.util.PrintDocType
import com.moamen.pos.util.PrinterConfigManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.io.ByteArrayOutputStream

/** نتيجة إرسال مستند: [result] وتنبيه الاحتياطي أو الطابور [notice] (لو فيه) و[viaSystemDialog] لو راح لنافذة طباعة أندرويد (A4). */
internal data class ReportPrintResult(
    val result: Result<String>,
    val notice: String?,
    val viaSystemDialog: Boolean,
)

/**
 * تقارير المخزن والموردين اللي بتتوجّه لنوع «مستندات المخزن» ([PrintDocType.INVENTORY_DOC]) لما زر «طباعة مستندات
 * المخزن» يكون مفعّل (المرحلة 8): الجرد وحركة المنتج والتالف والصلاحية (دفعات) وكشف حساب المورد. غيرها يفضل `REPORT`.
 */
internal object WarehouseReports {
    val IDS: Set<String> =
        setOf(
            "inventory_stocktake",
            "inventory_by_category",
            "inventory_for_category",
            "products_by_expiry",
            "product_movement",
            "damaged_products",
            "supplier_statement",
        )

    /** نوع المستند لتقرير معرّفه [reportId]. الزر مقفول = `REPORT` دايماً (السلوك القديم). */
    fun docTypeFor(
        reportId: String?,
        warehouseEnabled: Boolean,
    ): PrintDocType = if (warehouseEnabled && reportId in IDS) PrintDocType.INVENTORY_DOC else PrintDocType.REPORT
}

/**
 * إرسال جدول (تقرير أو مستند مخزن) للطباعة: القالب المضغوط (صورة Raster للحراري)، أو القالب الكامل PDF لو التوجيه
 * وصل لمحطة A4 (المرحلة 7). الـ PDF بيتولّد بس لو التوجيه وصل فعلاً لمحطة A4.
 */
internal object ReportPrinting {
    suspend fun send(
        context: Context,
        docType: PrintDocType,
        job: ReportExportJob,
    ): ReportPrintResult {
        val settings = PrinterConfigManager.getSettings(context)
        val a4Job =
            A4Job(job.table.title) {
                val out = ByteArrayOutputStream()
                ReportRenderer.writePdf(job.table, job.meta, out)
                A4Document(out.toByteArray(), ReportRenderer.isLandscape(job.table))
            }
        return try {
            val outcome =
                PrintDispatcher.printWithA4(context, docType, settings, a4Job) { s ->
                    ReportRenderer.buildThermalBytes(job.table, job.meta, s)
                }
            ReportPrintResult(outcome.result, outcome.notice(context), outcome.viaSystemDialog)
        } catch (e: CancellationException) {
            throw e
        } catch (e: java.io.IOException) {
            ReportPrintResult(Result.failure(e), null, false)
        } catch (e: SecurityException) {
            ReportPrintResult(Result.failure(e), null, false)
        } catch (e: IllegalArgumentException) {
            ReportPrintResult(Result.failure(e), null, false)
        } catch (e: IllegalStateException) {
            ReportPrintResult(Result.failure(e), null, false)
        }
    }

    /** يبعت مستند مخزن ويعرض النتيجة في Toast. للاستدعاء من أزرار الطباعة في الشاشات. */
    fun launch(
        context: Context,
        scope: CoroutineScope,
        job: ReportExportJob,
    ) {
        scope.launch {
            val printed = send(context, job.docType, job)
            Toast.makeText(context, message(context, printed), Toast.LENGTH_LONG).show()
        }
    }

    /** رسالة النتيجة لمستندات المخزن (من `strings.xml`) مع تنبيه الاحتياطي والطابور. */
    fun message(
        context: Context,
        printed: ReportPrintResult,
    ): String {
        val head =
            printed.result.fold(
                onSuccess = {
                    context.getString(if (printed.viaSystemDialog) R.string.print_a4_dialog_opened else R.string.wh_print_sent)
                },
                onFailure = { it.message ?: context.getString(R.string.wh_print_failed) },
            )
        return head + (printed.notice?.let { "\n$it" } ?: "")
    }

    /** ترويسة مستند المخزن: المتجر والفرع والرقم الضريبي من إعدادات الطباعة، و[periodText] تحت العنوان. */
    fun metaFor(
        context: Context,
        periodText: String,
    ): ReportExportMeta {
        val printer = PrinterConfigManager.getSettings(context)
        return ReportExportMeta(
            storeName = printer.storeName.ifBlank { AppSettingsManager.getSettings(context).storeName },
            branchName = printer.branchName,
            taxNumber = printer.taxNumber,
            periodText = periodText,
            generatedAt = WarehouseDocuments.defaultDate(System.currentTimeMillis()),
        )
    }

    /** مهمة طباعة لمستند مخزن جاهز: بتتوجّه كنوع «مستندات المخزن». */
    fun warehouseJob(
        context: Context,
        table: ReportTable,
        periodText: String = "",
    ): ReportExportJob = ReportExportJob(table, metaFor(context, periodText), PrintDocType.INVENTORY_DOC)
}
