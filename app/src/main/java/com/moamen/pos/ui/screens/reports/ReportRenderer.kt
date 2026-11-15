package com.moamen.pos.ui.screens.reports

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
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

internal object ReportBlocks {
    fun layoutText(
        text: String,
        width: Int,
        size: Float,
        bold: Boolean,
        align: Layout.Alignment,
        color: Int,
    ): StaticLayout {
        val paint =
            TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = color
                typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
                textSize = size
            }
        return StaticLayout.Builder
            .obtain(text, 0, text.length, paint, width.coerceAtLeast(10))
            .setAlignment(align)
            .setTextDirection(TextDirectionHeuristics.RTL)
            .setLineSpacing(0f, 1f)
            .setIncludePad(false)
            .build()
    }

    private fun alignmentOf(align: ReportColumnAlign): Layout.Alignment =
        when (align) {
            ReportColumnAlign.START -> Layout.Alignment.ALIGN_NORMAL
            ReportColumnAlign.CENTER -> Layout.Alignment.ALIGN_CENTER
            ReportColumnAlign.END -> Layout.Alignment.ALIGN_OPPOSITE
        }

    fun build(
        table: ReportTable,
        meta: ReportExportMeta,
        contentWidth: Int,
        style: ReportPrintStyle,
        layoutMode: ReportThermalLayout,
    ): List<PrintBlock> {
        val builder = Builder(contentWidth, style, layoutMode)
        builder.header(table, meta)
        if (table.summary.isNotEmpty()) {
            builder.spacer()
            table.summary.forEach { builder.pair(it.label, it.value, bold = true) }
        }
        if (table.columns.isNotEmpty()) {
            builder.spacer()
            builder.table(table)
        } else if (table.summary.isEmpty() && table.chart == null) {
            builder.spacer()
            builder.centered(table.emptyMessage)
        }
        table.chart?.let { chart ->
            builder.spacer()
            builder.sectionTitle("بيانات الرسم البياني")
            builder.table(ReportExporter.chartTable(chart))
        }
        if (table.notes.isNotEmpty()) {
            builder.spacer()
            builder.notes(table.notes)
        }
        return builder.blocks
    }

    private class Builder(
        private val width: Int,
        private val s: ReportPrintStyle,
        private val mode: ReportThermalLayout,
    ) {
        val blocks = mutableListOf<PrintBlock>()

        private val gapPx: Int = s.gap.toInt().coerceAtLeast(2)
        private val padPx: Int = s.pad.toInt().coerceAtLeast(2)
        private val linePaint =
            Paint().apply {
                color = s.ink
                strokeWidth = s.line
                style = Paint.Style.STROKE
            }
        private val hairPaint =
            Paint().apply {
                color = s.muted
                strokeWidth = (s.line / 2f).coerceAtLeast(1f)
                style = Paint.Style.STROKE
            }
        private val fillPaint = Paint().apply { style = Paint.Style.FILL }

        private fun add(
            height: Int,
            kind: PrintBlock.Kind = PrintBlock.Kind.PLAIN,
            draw: (Canvas) -> Unit,
        ) {
            blocks.add(PrintBlock(height, kind, draw))
        }

        private fun drawAt(
            canvas: Canvas,
            layout: StaticLayout,
            x: Float,
            y: Float,
        ) {
            canvas.save()
            canvas.translate(x, y)
            layout.draw(canvas)
            canvas.restore()
        }

        fun spacer() {
            add(gapPx) { }
        }

        fun header(
            table: ReportTable,
            meta: ReportExportMeta,
        ) {
            val lines = mutableListOf<Triple<String, Float, Boolean>>()
            lines.add(Triple(meta.storeName, s.title, true))
            if (meta.branchName.isNotBlank()) lines.add(Triple(meta.branchName, s.sub, false))
            if (meta.taxNumber.isNotBlank()) lines.add(Triple("الرقم الضريبي: " + meta.taxNumber, s.small, false))
            lines.add(Triple(table.title, s.sub + 1f, true))
            lines.add(Triple(meta.periodText, s.small, false))
            meta.paramLines.forEach { lines.add(Triple(it, s.small, true)) }
            lines.add(Triple("تاريخ الإصدار: " + meta.generatedAt, s.small, false))
            val layouts =
                lines.map { (text, size, bold) ->
                    layoutText(text, width, size, bold, Layout.Alignment.ALIGN_CENTER, s.ink)
                }
            val ruleH = s.line.toInt().coerceAtLeast(1) + gapPx
            val total = layouts.sumOf { it.height } + gapPx * layouts.size + ruleH
            add(total) { canvas ->
                var y = 0f
                layouts.forEach { layout ->
                    drawAt(canvas, layout, 0f, y)
                    y += layout.height + gapPx
                }
                canvas.drawLine(0f, y, width.toFloat(), y, linePaint)
            }
        }

        fun sectionTitle(text: String) {
            val layout = layoutText(text, width, s.sub, true, Layout.Alignment.ALIGN_NORMAL, s.ink)
            add(layout.height + padPx) { canvas -> drawAt(canvas, layout, 0f, 0f) }
        }

        fun centered(text: String) {
            val layout = layoutText(text, width, s.body, false, Layout.Alignment.ALIGN_CENTER, s.muted)
            add(layout.height + padPx) { canvas -> drawAt(canvas, layout, 0f, 0f) }
        }

        /** سطر اسم/قيمة: الاسم يمين الصفحة والقيمة يسارها. */
        fun pair(
            label: String,
            value: String,
            bold: Boolean,
        ) {
            val valueW = (width * 0.38f).toInt()
            val labelW = width - valueW - gapPx
            val labelLayout = layoutText(label, labelW, s.body, bold, Layout.Alignment.ALIGN_NORMAL, s.ink)
            val valueLayout = layoutText(value, valueW, s.body, true, Layout.Alignment.ALIGN_OPPOSITE, s.ink)
            val h = maxOf(labelLayout.height, valueLayout.height) + padPx
            add(h) { canvas ->
                drawAt(canvas, labelLayout, (width - labelW).toFloat(), 0f)
                drawAt(canvas, valueLayout, 0f, 0f)
                canvas.drawLine(0f, (h - 1).toFloat(), width.toFloat(), (h - 1).toFloat(), hairPaint)
            }
        }

        fun notes(notes: List<String>) {
            sectionTitle("ملاحظات")
            notes.forEach { note ->
                val layout = layoutText("- " + note, width, s.small, false, Layout.Alignment.ALIGN_NORMAL, s.ink)
                add(layout.height + padPx) { canvas -> drawAt(canvas, layout, 0f, 0f) }
            }
        }

        fun table(table: ReportTable) {
            if (table.columns.isEmpty()) return
            if (mode == ReportThermalLayout.TABLE) {
                tableHeader(table.columns)
                if (table.rows.isEmpty()) centered(table.emptyMessage)
                table.rows.forEach { tableRow(table.columns, it, header = false) }
                table.totals?.let { tableRow(table.columns, it.copy(isEmphasized = true), header = false) }
            } else {
                if (table.rows.isEmpty()) centered(table.emptyMessage)
                table.rows.forEach { stackedRow(table.columns, it) }
                table.totals?.let { stackedRow(table.columns, it.copy(isEmphasized = true)) }
            }
        }

        private fun columnWidths(columns: List<ReportColumn>): List<Int> {
            val totalWeight = columns.sumOf { it.weight.toDouble() }.toFloat().coerceAtLeast(0.1f)
            return columns.map { column -> (width * column.weight / totalWeight).toInt().coerceAtLeast(20) }
        }

        private fun tableHeader(columns: List<ReportColumn>) {
            tableRow(
                columns,
                ReportTableRow(cells = columns.map { it.title }, isEmphasized = true),
                header = true,
            )
        }

        private fun tableRow(
            columns: List<ReportColumn>,
            row: ReportTableRow,
            header: Boolean,
        ) {
            val widths = columnWidths(columns)
            val cellPad = (padPx / 2).coerceAtLeast(1)
            val layouts =
                columns.mapIndexed { index, column ->
                    layoutText(
                        row.cells
                            .getOrNull(index)
                            .orEmpty()
                            .ifEmpty { " " },
                        widths[index] - 2 * cellPad,
                        if (header) s.small else s.body,
                        row.isEmphasized,
                        alignmentOf(column.align),
                        s.ink,
                    )
                }
            val h = (layouts.maxOfOrNull { it.height } ?: 0) + padPx * 2
            val kind = if (header) PrintBlock.Kind.TABLE_HEADER else PrintBlock.Kind.TABLE_ROW
            add(h, kind) { canvas ->
                if (s.shade != null && (header || row.isEmphasized)) {
                    fillPaint.color = s.shade
                    canvas.drawRect(0f, 0f, width.toFloat(), h.toFloat(), fillPaint)
                }
                var right = width
                layouts.forEachIndexed { index, layout ->
                    val x = (right - widths[index] + cellPad).toFloat()
                    drawAt(canvas, layout, x, padPx.toFloat())
                    right -= widths[index]
                }
                if (header || row.isEmphasized) {
                    canvas.drawLine(0f, 0f, width.toFloat(), 0f, linePaint)
                }
                val paint = if (header) linePaint else hairPaint
                canvas.drawLine(0f, (h - 1).toFloat(), width.toFloat(), (h - 1).toFloat(), paint)
            }
        }

        /** بطاقة لكل صف: أول خلية عنوانًا ثم «اسم العمود: القيمة» للباقي (الخلايا الفارغة تُهمل). */
        private fun stackedRow(
            columns: List<ReportColumn>,
            row: ReportTableRow,
        ) {
            val titleLayout =
                layoutText(
                    row.cells
                        .getOrNull(0)
                        .orEmpty()
                        .ifEmpty { " " },
                    width,
                    s.body,
                    true,
                    Layout.Alignment.ALIGN_NORMAL,
                    s.ink,
                )
            val valueW = (width * 0.40f).toInt()
            val labelW = width - valueW - gapPx
            val pairs =
                (1 until columns.size).mapNotNull { index ->
                    val value = row.cells.getOrNull(index).orEmpty()
                    if (value.isBlank()) null else Pair(columns[index].title, value)
                }
            val pairLayouts =
                pairs.map { (label, value) ->
                    Pair(
                        layoutText(label, labelW, s.small, false, Layout.Alignment.ALIGN_NORMAL, s.muted),
                        layoutText(value, valueW, s.small + 1f, true, Layout.Alignment.ALIGN_OPPOSITE, s.ink),
                    )
                }
            val h = titleLayout.height + pairLayouts.sumOf { maxOf(it.first.height, it.second.height) } + padPx * 2
            add(h, PrintBlock.Kind.PLAIN) { canvas ->
                if (s.shade != null && row.isEmphasized) {
                    fillPaint.color = s.shade
                    canvas.drawRect(0f, 0f, width.toFloat(), h.toFloat(), fillPaint)
                }
                var y = padPx.toFloat() / 2f
                drawAt(canvas, titleLayout, 0f, y)
                y += titleLayout.height
                pairLayouts.forEach { (labelLayout, valueLayout) ->
                    drawAt(canvas, labelLayout, (width - labelW).toFloat(), y)
                    drawAt(canvas, valueLayout, 0f, y)
                    y += maxOf(labelLayout.height, valueLayout.height)
                }
                val paint = if (row.isEmphasized) linePaint else hairPaint
                canvas.drawLine(0f, (h - 1).toFloat(), width.toFloat(), (h - 1).toFloat(), paint)
            }
        }
    }
}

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
        val limited = ReportExporter.limitRows(table)
        val layoutMode = ReportExporter.thermalLayout(limited.columns.size, width)
        val blocks = ReportBlocks.build(limited, meta, width - 2 * margin, thermalStyle(scale), layoutMode)
        val chunks = chunkBlocks(blocks, THERMAL_CHUNK_PX)
        chunks.forEachIndexed { index, chunk ->
            val top = if (index == 0) margin else 0
            val bottom = if (index == chunks.size - 1) margin else 0
            val height = (chunk.sumOf { it.height } + top + bottom).coerceAtLeast(1)
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            try {
                val canvas = Canvas(bitmap)
                canvas.drawColor(Color.WHITE)
                var y = top.toFloat()
                for (block in chunk) {
                    canvas.save()
                    canvas.translate(margin.toFloat(), y)
                    block.draw(canvas)
                    canvas.restore()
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

    /** يكتب التقرير ملف PDF (A4؛ أفقي إن زادت الأعمدة عن 6) إلى [out]. الإغلاق على المستدعي. */
    fun writePdf(
        table: ReportTable,
        meta: ReportExportMeta,
        out: OutputStream,
    ) {
        val landscape = table.columns.size > 6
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
                    canvas.save()
                    canvas.translate(PDF_MARGIN.toFloat(), y)
                    block.draw(canvas)
                    canvas.restore()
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
                canvas.save()
                canvas.translate(PDF_MARGIN.toFloat(), (pageH - PDF_MARGIN - PDF_FOOTER_H + 4).toFloat())
                footer.draw(canvas)
                canvas.restore()
                document.finishPage(page)
            }
            document.writeTo(out)
        } finally {
            document.close()
        }
    }
}
