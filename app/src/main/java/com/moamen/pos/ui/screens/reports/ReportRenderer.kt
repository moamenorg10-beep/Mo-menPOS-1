package com.moamen.pos.ui.screens.reports

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfDocument
import android.text.Layout
import androidx.core.graphics.createBitmap
import androidx.core.graphics.withTranslation
import com.moamen.pos.util.PrinterSettings
import com.moamen.pos.util.RasterEncoder
import com.moamen.pos.util.ReceiptBitmapRenderer
import java.io.ByteArrayOutputStream
import java.io.OutputStream

/*
 * خطة صفحة الاستعلامات — المرحلة 8: رسم التقرير للطباعة الحرارية وPDF.
 *
 * يُبنى التقرير مرة واحدة كقائمة كتل ([PrintBlock]) لكل منها ارتفاعها ودالة رسمها؛ ثم يوزّعها المُصيِّر:
 *  - الحراري: على صور Bitmap بعرض الورق (58mm = 384 نقطة، و80mm من الإعدادات) كل صورة بحد أقصى 2000 نقطة ارتفاعًا،
 *    وتُرسَل كـRaster عبر مسار الطباعة الحالي ([RasterEncoder.toRasterBytes] + PrinterConfigManager.printReceipt).
 *    الرسم بصورة (لا بنص ESC/POS) لأن Android يشكّل الحروف العربية ويرتّب الاتجاه بنفسه، كما في فاتورة العميل.
 *  - PDF: على صفحات A4 (أفقية إن زادت الأعمدة عن 6) بـPdfDocument المدمج، مع تكرار ترويسة الجدول في كل صفحة وترقيم الصفحات.
 * الاتجاه RTL: العمود الأول يمين الصفحة، ومحاذاة END (المبالغ) تقع يسار الخلية، كما في العارض.
 */

/** كتلة رسم بعرض المحتوى: ترسم نفسها بدءًا من (0,0) بعد أن ينقل المُصيِّر اللوحة إلى موضعها. */
internal class PrintBlock(
    val height: Int,
    val kind: Kind = Kind.PLAIN,
    val draw: (Canvas) -> Unit,
) {
    enum class Kind { PLAIN, TABLE_HEADER, TABLE_ROW }
}

/** مقاسات وألوان الرسم (بالنقطة للحراري وبالـpt لـPDF). */
internal class ReportPrintStyle(
    val title: Float,
    val sub: Float,
    val body: Float,
    val small: Float,
    val pad: Float,
    val gap: Float,
    val line: Float,
    val ink: Int,
    val muted: Int,
    val shade: Int?,
)

object ReportRenderer {
    /** أقصى ارتفاع لصورة حرارية واحدة (يُبقي الذاكرة صغيرة: 576×2000 بكسل ≈ 4.6MB). */
    const val THERMAL_CHUNK_PX = 2000

    private const val PDF_MARGIN = 28
    private const val PDF_FOOTER_H = 22

    internal fun thermalStyle(scale: Float) =
        ReportPrintStyle(
            title = 18f * scale,
            sub = 15f * scale,
            body = 14f * scale,
            small = 12f * scale,
            pad = 6f * scale,
            gap = 6f * scale,
            line = (1.5f * scale).coerceAtLeast(1.5f),
            ink = Color.BLACK,
            muted = Color.rgb(60, 60, 60),
            shade = null,
        )

    internal fun pdfStyle() =
        ReportPrintStyle(
            title = 16f,
            sub = 12f,
            body = 10f,
            small = 9f,
            pad = 5f,
            gap = 6f,
            line = 0.9f,
            ink = Color.rgb(20, 30, 50),
            muted = Color.rgb(100, 110, 125),
            shade = Color.rgb(232, 237, 244),
        )

    /** يوزّع الكتل على شرائح لا يتجاوز ارتفاع الواحدة [maxHeight] (كتلة أطول منها تأخذ شريحة وحدها). */
    internal fun chunkBlocks(
        blocks: List<PrintBlock>,
        maxHeight: Int,
    ): List<List<PrintBlock>> {
        val chunks = mutableListOf<List<PrintBlock>>()
        var current = mutableListOf<PrintBlock>()
        var used = 0
        for (block in blocks) {
            if (current.isNotEmpty() && used + block.height > maxHeight) {
                chunks.add(current)
                current = mutableListOf()
                used = 0
            }
            current.add(block)
            used += block.height
        }
        if (current.isNotEmpty()) chunks.add(current)
        return chunks
    }

    /**
     * يرسم التقرير الحراري صورةً صورةً ويسلّم كل صورة إلى [action] ثم يحرّرها (فلا تتراكم الصور في الذاكرة).
     * عرض الصورة من إعدادات الطابعة، وعدد الصفوف مقيَّد بـ[ReportExporter.THERMAL_MAX_ROWS].
     */
    fun forEachThermalChunk(
        table: ReportTable,
        meta: ReportExportMeta,
        settings: PrinterSettings,
        action: (Bitmap) -> Unit,
    ) {
        val width = ReceiptBitmapRenderer.widthPx(settings)
        val scale = width / 384f
        val margin = (6f * scale).toInt()
        val layoutMode = ReportExporter.thermalLayout(table.columns.size, width)
        val limitedRows = ReportExporter.limitRows(table)
        // قاعدة العرض الآمن (المرحلة 7): الجدول العريض بيتطبع بكل أعمدته بطاقات مكدّسة من غير قطع، ومعاه تنبيه «الأفضل A4»
        val limited =
            if (layoutMode == ReportThermalLayout.STACKED && settings.wideReportHint.isNotBlank()) {
                limitedRows.copy(notes = limitedRows.notes + settings.wideReportHint)
            } else {
                limitedRows
            }
        val blocks = ReportBlocks.build(limited, meta, width - 2 * margin, thermalStyle(scale), layoutMode)
        val chunks = chunkBlocks(blocks, THERMAL_CHUNK_PX)
        chunks.forEachIndexed { index, chunk ->
            val top = if (index == 0) margin else 0
            val bottom = if (index == chunks.size - 1) margin else 0
            val height = (chunk.sumOf { it.height } + top + bottom).coerceAtLeast(1)
            val bitmap = createBitmap(width, height)
            try {
                val canvas = Canvas(bitmap)
                canvas.drawColor(Color.WHITE)
                var y = top.toFloat()
                for (block in chunk) {
                    canvas.withTranslation(margin.toFloat(), y) { block.draw(canvas) }
                    y += block.height
                }
                action(bitmap)
            } finally {
                bitmap.recycle()
            }
        }
    }

    /** أوامر الطباعة الكاملة: تهيئة + صور Raster + تغذية + قص (بلا درج نقدية). تُرسَل عبر PrinterConfigManager.printReceipt. */
    fun buildThermalBytes(
        table: ReportTable,
        meta: ReportExportMeta,
        settings: PrinterSettings,
    ): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(byteArrayOf(0x1B, 0x40, 0x1B, 0x61, 0x01)) // ESC @ ثم توسيط
        forEachThermalChunk(table, meta, settings) { bitmap ->
            out.write(RasterEncoder.toRasterBytes(bitmap, settings.rasterMode, settings.rasterThreshold))
        }
        out.write(byteArrayOf(0x1B, 0x64, 0x04)) // تغذية 4 أسطر
        if (settings.autoCutPaper) out.write(byteArrayOf(0x1D, 0x56, 0x42, 0x00))
        return out.toByteArray()
    }

    /** يوزّع الكتل على صفحات ارتفاعها المتاح [usable]؛ ترويسة الجدول تتكرر أعلى كل صفحة تبدأ بصفوف منه. */
    internal fun paginate(
        blocks: List<PrintBlock>,
        usable: Int,
    ): List<List<PrintBlock>> {
        val pages = mutableListOf<List<PrintBlock>>()
        var current = mutableListOf<PrintBlock>()
        var used = 0
        var header: PrintBlock? = null
        for (block in blocks) {
            when (block.kind) {
                PrintBlock.Kind.TABLE_HEADER -> header = block
                PrintBlock.Kind.PLAIN -> header = null
                PrintBlock.Kind.TABLE_ROW -> Unit
            }
            if (current.isNotEmpty() && used + block.height > usable) {
                pages.add(current)
                current = mutableListOf()
                used = 0
                val repeated = header
                if (block.kind == PrintBlock.Kind.TABLE_ROW && repeated != null) {
                    current.add(repeated)
                    used += repeated.height
                }
            }
            current.add(block)
            used += block.height
        }
        if (current.isNotEmpty()) pages.add(current)
        return pages
    }

    /** الأعمدة اللي فوقها بتتطبع صفحات A4 أفقية بدل الطولية. */
    const val PDF_MAX_PORTRAIT_COLUMNS = 6

    /** هل صفحات PDF الخاصة بالتقرير أفقية (عدد الأعمدة فوق [PDF_MAX_PORTRAIT_COLUMNS])؟ نافذة الطباعة بتحتاجها كمان. */
    fun isLandscape(table: ReportTable): Boolean = table.columns.size > PDF_MAX_PORTRAIT_COLUMNS

    /** يكتب التقرير ملف PDF (A4؛ أفقي إن زادت الأعمدة عن 6) إلى [out]. الإغلاق على المستدعي. */
    fun writePdf(
        table: ReportTable,
        meta: ReportExportMeta,
        out: OutputStream,
    ) {
        val landscape = isLandscape(table)
        val pageW = if (landscape) 842 else 595
        val pageH = if (landscape) 595 else 842
        val contentW = pageW - 2 * PDF_MARGIN
        val style = pdfStyle()
        val blocks = ReportBlocks.build(table, meta, contentW, style, ReportThermalLayout.TABLE)
        val pages = paginate(blocks, pageH - 2 * PDF_MARGIN - PDF_FOOTER_H)

        val document = PdfDocument()
        try {
            pages.forEachIndexed { index, pageBlocks ->
                val page = document.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, index + 1).create())
                val canvas = page.canvas
                var y = PDF_MARGIN.toFloat()
                for (block in pageBlocks) {
                    canvas.withTranslation(PDF_MARGIN.toFloat(), y) { block.draw(canvas) }
                    y += block.height
                }
                val footer =
                    ReportBlocks.layoutText(
                        "صفحة " + (index + 1) + " من " + pages.size,
                        contentW,
                        style.small,
                        false,
                        Layout.Alignment.ALIGN_CENTER,
                        style.muted,
                    )
                canvas.withTranslation(PDF_MARGIN.toFloat(), (pageH - PDF_MARGIN - PDF_FOOTER_H + 4).toFloat()) { footer.draw(canvas) }
                document.finishPage(page)
            }
            document.writeTo(out)
        } finally {
            document.close()
        }
    }
}
