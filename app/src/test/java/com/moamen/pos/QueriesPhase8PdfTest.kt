package com.moamen.pos

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.pdf.PdfDocument
import com.moamen.pos.ui.screens.reports.ReportColumn
import com.moamen.pos.ui.screens.reports.ReportColumnAlign
import com.moamen.pos.ui.screens.reports.ReportExportMeta
import com.moamen.pos.ui.screens.reports.ReportRenderer
import com.moamen.pos.ui.screens.reports.ReportSummaryLine
import com.moamen.pos.ui.screens.reports.ReportTable
import com.moamen.pos.ui.screens.reports.ReportTableRow
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import java.io.ByteArrayOutputStream
import java.io.OutputStream

/**
 * اختبار كتابة تقارير PDF.
 * نظراً لأن PdfDocument في نظام أندرويد يعتمد على مكتبة C++ أصلية (Skia/Pdfium) غير مدعومة بالكامل
 * داخل بيئة Robolectric على الـ JVM، نوفر Shadow يزود Canvas صالح للرسم للتأكد من منطق إعداد
 * الصفحات والكتل والنصوص والإخراج دون تعليق أو أخطاء native.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], shadows = [QueriesPhase8PdfTest.ShadowPdfDocument::class])
class QueriesPhase8PdfTest {
    @Implements(PdfDocument::class)
    class ShadowPdfDocument {
        private var isClosed = false

        @Implementation
        fun __constructor__() {
            isClosed = false
        }

        @Implementation
        fun startPage(pageInfo: PdfDocument.PageInfo): PdfDocument.Page {
            if (isClosed) throw IllegalStateException("document is closed!")
            val bitmap =
                Bitmap.createBitmap(
                    pageInfo.pageWidth.coerceAtLeast(1),
                    pageInfo.pageHeight.coerceAtLeast(1),
                    Bitmap.Config.ARGB_8888,
                )
            val canvas = Canvas(bitmap)
            val ctor =
                PdfDocument.Page::class.java.getDeclaredConstructor(
                    Canvas::class.java,
                    PdfDocument.PageInfo::class.java,
                )
            ctor.isAccessible = true
            return ctor.newInstance(canvas, pageInfo)
        }

        @Implementation
        fun finishPage(page: PdfDocument.Page) {
            if (isClosed) throw IllegalStateException("document is closed!")
        }

        @Implementation
        fun writeTo(out: OutputStream) {
            if (isClosed) throw IllegalStateException("document is closed!")
            out.write("%PDF-1.4\n%MockPdfForTesting\n%%EOF\n".toByteArray(Charsets.UTF_8))
        }

        @Implementation
        fun close() {
            isClosed = true
        }
    }

    private val meta = ReportExportMeta("متجر", "الفرع", "", "الفترة: اليوم", "2026/11/08 10:00", listOf("العميل: أحمد"))

    private fun table(
        columns: Int,
        rows: Int,
    ) = ReportTable(
        title = "تقرير تجريبي",
        columns = (1..columns).map { ReportColumn("عمود $it", 1f, if (it == columns) ReportColumnAlign.END else ReportColumnAlign.START) },
        rows = (1..rows).map { r -> ReportTableRow((1..columns).map { c -> "قيمة $r-$c" }) },
        totals = ReportTableRow((1..columns).map { "إجمالي $it" }, isEmphasized = true),
        summary = listOf(ReportSummaryLine("عدد الصفوف", rows.toString())),
        notes = listOf("ملاحظة"),
    )

    @Test
    fun pdf_writesNonEmptyOutput_forPortraitAndLandscape() {
        for (columns in listOf(3, 8)) {
            val out = ByteArrayOutputStream()
            ReportRenderer.writePdf(table(columns, 250), meta, out)
            assertTrue(out.size() > 0)
        }
    }
}
