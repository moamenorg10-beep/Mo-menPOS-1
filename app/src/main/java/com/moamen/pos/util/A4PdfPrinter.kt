package com.moamen.pos.util

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import com.moamen.pos.R
import kotlinx.coroutines.withContext
import java.io.FileOutputStream
import java.io.IOException

/** مستند A4 جاهز للطباعة: بايتات PDF و[landscape] لو الصفحات أفقية (التقارير العريضة). */
class A4Document(
    val bytes: ByteArray,
    val landscape: Boolean = false,
)

/**
 * مستند A4 معلّق على محطة A4: [jobName] اسم المهمة في نافذة الطباعة، و[document] بتولّد الـ PDF (بتتنفذ على خيط خلفي،
 * وبس لو التوجيه وصل فعلاً لمحطة A4، فمفيش PDF بيتولّد على الفاضي).
 */
class A4Job(
    val jobName: String,
    val document: () -> A4Document,
)

/**
 * إرسال PDF لطابعة النظام (خطة محطات الطباعة، المرحلة 7). أندرويد بيفتح نافذة الطباعة بتاعته ويختار المستخدم الطابعة،
 * فمفيش طباعة صامتة. النجاح معناه إن النافذة اتفتحت، مش إن الورق خرج (أندرويد ما بيبلّغش التطبيق بنتيجة الطباعة هنا).
 * المهمة مش بتدخل طابور إعادة الطباعة ولا بتتحوّل للاحتياطي الحراري، لأن البايتات PDF مش ESC/POS.
 */
object A4PdfPrinter {
    suspend fun print(
        context: Context,
        jobName: String,
        document: A4Document,
    ): Result<String> =
        withContext(AppDispatchers.main) {
            val activity =
                findActivity(context)
                    ?: return@withContext Result.failure(IllegalStateException(context.getString(R.string.print_a4_needs_screen)))
            val manager =
                activity.getSystemService(Context.PRINT_SERVICE) as? PrintManager
                    ?: return@withContext Result.failure(IllegalStateException(context.getString(R.string.print_a4_unavailable)))
            val media =
                if (document.landscape) PrintAttributes.MediaSize.ISO_A4.asLandscape() else PrintAttributes.MediaSize.ISO_A4
            val attributes =
                PrintAttributes
                    .Builder()
                    .setMediaSize(media)
                    .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
                    .build()
            try {
                manager.print(jobName, PdfBytesPrintAdapter(jobName, document.bytes), attributes)
                Result.success(context.getString(R.string.print_a4_dialog_opened))
            } catch (e: IllegalStateException) {
                Result.failure(e)
            } catch (e: IllegalArgumentException) {
                Result.failure(e)
            } catch (e: SecurityException) {
                Result.failure(e)
            }
        }

    /** الـ Activity اللي ورا [context] (نافذة الطباعة بتتفتح من Activity بس)، أو null لو السياق تطبيق من غير شاشة. */
    internal fun findActivity(context: Context): Activity? {
        var current: Context? = context
        while (current is ContextWrapper) {
            if (current is Activity) return current
            current = current.baseContext
        }
        return null
    }
}

/** بيسلّم PDF جاهز لخدمة الطباعة صفحاته معمولة من قبل، فمفيش إعادة رسم حسب إعدادات الطابعة. */
internal class PdfBytesPrintAdapter(
    private val jobName: String,
    private val pdf: ByteArray,
) : PrintDocumentAdapter() {
    override fun onLayout(
        oldAttributes: PrintAttributes?,
        newAttributes: PrintAttributes?,
        cancellationSignal: CancellationSignal?,
        callback: LayoutResultCallback?,
        extras: Bundle?,
    ) {
        if (cancellationSignal?.isCanceled == true) {
            callback?.onLayoutCancelled()
            return
        }
        val info =
            PrintDocumentInfo
                .Builder(jobName)
                .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                .setPageCount(PrintDocumentInfo.PAGE_COUNT_UNKNOWN)
                .build()
        callback?.onLayoutFinished(info, newAttributes != oldAttributes)
    }

    override fun onWrite(
        pages: Array<out PageRange>?,
        destination: ParcelFileDescriptor?,
        cancellationSignal: CancellationSignal?,
        callback: WriteResultCallback?,
    ) {
        if (cancellationSignal?.isCanceled == true) {
            callback?.onWriteCancelled()
            return
        }
        if (destination == null) {
            callback?.onWriteFailed(null)
            return
        }
        try {
            FileOutputStream(destination.fileDescriptor).use { it.write(pdf) }
            callback?.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
        } catch (e: IOException) {
            callback?.onWriteFailed(e.localizedMessage)
        }
    }
}
