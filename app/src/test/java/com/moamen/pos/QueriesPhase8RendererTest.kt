package com.moamen.pos

import android.graphics.Canvas
import com.moamen.pos.ui.screens.reports.PrintBlock
import com.moamen.pos.ui.screens.reports.ReportColumn
import com.moamen.pos.ui.screens.reports.ReportColumnAlign
import com.moamen.pos.ui.screens.reports.ReportExportMeta
import com.moamen.pos.ui.screens.reports.ReportRenderer
import com.moamen.pos.ui.screens.reports.ReportSummaryLine
import com.moamen.pos.ui.screens.reports.ReportTable
import com.moamen.pos.ui.screens.reports.ReportTableRow
import com.moamen.pos.util.PrinterSettings
import com.moamen.pos.util.ReceiptBitmapRenderer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * خطة صفحة الاستعلامات — المرحلة 8: رسم الطباعة الحرارية وPDF. الرسم الفعلي للنص العربي يُراجَع بصريًا على جهاز
 * وطابعة (راجع README)؛ هنا نتحقق من البنية: أوامر الطباعة، التقطيع إلى صور، تكرار ترويسة الجدول، وسلامة التنفيذ.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class QueriesPhase8RendererTest {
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

    private fun indexOf(
        haystack: ByteArray,
        needle: ByteArray,
    ): Int {
        outer@ for (i in 0..haystack.size - needle.size) {
            for (j in needle.indices) if (haystack[i + j] != needle[j]) continue@outer
            return i
        }
        return -1
    }

    @Test
    fun thermalBytes_haveInitRasterFeedAndCut() {
        val settings = PrinterSettings(autoCutPaper = true)
        val bytes = ReportRenderer.buildThermalBytes(table(columns = 3, rows = 5), meta, settings)
        assertTrue(bytes.size > 20)
        assertEquals(0x1B.toByte(), bytes[0])
        assertEquals(0x40.toByte(), bytes[1])
        assertTrue("أمر Raster (GS v 0) موجود", indexOf(bytes, byteArrayOf(0x1D, 0x76, 0x30)) > 0)
        val tail = bytes.takeLast(4).toByteArray()
        assertTrue("قص الورق في النهاية", tail.contentEquals(byteArrayOf(0x1D, 0x56, 0x42, 0x00)))
    }

    @Test
    fun thermalBytes_withoutAutoCut_endsWithFeed() {
        val bytes = ReportRenderer.buildThermalBytes(table(2, 2), meta, PrinterSettings(autoCutPaper = false))
        assertTrue(bytes.takeLast(3).toByteArray().contentEquals(byteArrayOf(0x1B, 0x64, 0x04)))
    }

    @Test
    fun thermalChunks_matchPaperWidth_andStayBounded() {
        val settings = PrinterSettings()
        val expectedWidth = ReceiptBitmapRenderer.widthPx(settings)
        var chunks = 0
        ReportRenderer.forEachThermalChunk(table(columns = 8, rows = 300), meta, settings) { bitmap ->
            chunks++
            assertEquals(expectedWidth, bitmap.width)
            assertEquals(0, bitmap.width % 8)
            assertTrue(bitmap.height <= ReportRenderer.THERMAL_CHUNK_PX + 200)
        }
        // عدد الصور يتوقف على مقاييس الخط في بيئة الاختبار؛ التقطيع نفسه مختبَر بكتل مصطنعة في chunkBlocks_*
        assertTrue(chunks >= 1)
    }

    @Test
    fun thermal_wideTableOver300Rows_isTruncated() {
        val small = ReportRenderer.buildThermalBytes(table(8, 300), meta, PrinterSettings())
        val huge = ReportRenderer.buildThermalBytes(table(8, 3_000), meta, PrinterSettings())
        // 3000 صف يُقتطع إلى 300 فيقارب حجمه حجم الـ300 (الفرق سطر ملاحظة فقط)
        assertTrue(huge.size < small.size * 2)
    }

    // اختبار كتابة PDF نُقل إلى QueriesPhase8PdfTest: PdfDocument الحقيقي يحتاج وضع الرسم NATIVE في Robolectric.

    // ------------------------------------------------------------------ منطق الصفحات (بكتل مصطنعة)

    private fun block(
        h: Int,
        kind: PrintBlock.Kind,
    ) = PrintBlock(h, kind) { _: Canvas -> }

    @Test
    fun paginate_repeatsTableHeaderOnEveryContinuationPage() {
        val header = block(20, PrintBlock.Kind.TABLE_HEADER)
        val blocks = listOf(block(50, PrintBlock.Kind.PLAIN), header) + (1..30).map { block(20, PrintBlock.Kind.TABLE_ROW) }
        val pages = ReportRenderer.paginate(blocks, usable = 200)
        assertTrue(pages.size > 1)
        pages.drop(1).forEach { page -> assertTrue("الترويسة أول كل صفحة تالية", page.first() === header) }
        pages.forEach { page -> assertTrue(page.sumOf { it.height } <= 200) }
    }

    @Test
    fun paginate_doesNotRepeatHeaderAfterTableEnds() {
        val header = block(20, PrintBlock.Kind.TABLE_HEADER)
        val blocks =
            listOf(header, block(20, PrintBlock.Kind.TABLE_ROW), block(150, PrintBlock.Kind.PLAIN), block(150, PrintBlock.Kind.PLAIN))
        val pages = ReportRenderer.paginate(blocks, usable = 200)
        assertTrue(pages.drop(1).none { it.first() === header })
    }

    @Test
    fun chunkBlocks_neverExceedsMaxExceptSingleOversizedBlock() {
        val blocks = (1..50).map { block(90, PrintBlock.Kind.PLAIN) } + block(5_000, PrintBlock.Kind.PLAIN)
        val chunks = ReportRenderer.chunkBlocks(blocks, 1_000)
        assertEquals(blocks.size, chunks.sumOf { it.size })
        chunks.filter { it.size > 1 }.forEach { assertTrue(it.sumOf { b -> b.height } <= 1_000) }
    }
}
