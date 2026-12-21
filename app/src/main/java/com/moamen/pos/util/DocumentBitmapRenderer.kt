package com.moamen.pos.util

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import androidx.core.graphics.createBitmap
import androidx.core.graphics.withTranslation
import kotlin.math.ceil

/**
 * يرسم [PrintDocument] كصورة Bitmap بعرض الورق (58mm = 384 نقطة، و80mm من [PrinterSettings.rasterWidthDots]).
 * Android بيشكّل الحروف العربية ويرتّب الاتجاه بنفسه، فالنتيجة واحدة على أي طابعة ومن غير أي كود صفحة.
 *
 * كله أسود على أبيض (من غير رمادي) عشان الطابعة الحرارية بتطبع نقطة أو بتسيبها: الشريط الأسود بنص أبيض، والخطوط الفاصلة
 * مصمتة أو متقطعة. المستند الطويل بيتقسم على صور ارتفاع الواحدة [CHUNK_PX] كحد أقصى فالذاكرة بتفضل صغيرة.
 */
@Suppress("TooManyFunctions") // مساعدات رسم وطباعة مترابطة
object DocumentBitmapRenderer {
    /** أقصى ارتفاع لصورة واحدة (576×2000 بكسل ≈ 4.6MB). */
    const val CHUNK_PX = 2000

    private const val BASE_WIDTH = 384f
    private const val MARGIN = 6f
    private const val LINE_GAP = 4f // بين سطرين من مستند
    private const val COLUMN_PAD = 4f
    private const val VALUE_GAP = 10f // أقل مسافة بين الـ label والـ value في نفس السطر
    private const val RULE_BOX = 10f // ارتفاع الصندوق اللي بيحتوي الخط الفاصل
    private const val BANNER_PAD = 6f
    private const val LOGO_MAX_HEIGHT = 80f
    private const val LOGO_MAX_WIDTH_FRACTION = 0.45f
    private const val MIN_SHRINK_SIZE = 10f
    private const val MIN_LAYOUT_WIDTH = 8
    private const val MIN_WEIGHT_TOTAL = 0.01f
    private const val DASH_ON = 6f
    private const val DASH_OFF = 5f

    /** مقياس الرسم لإعدادات الطباعة: 1 لورق 58mm. */
    internal fun scaleOf(settings: PrinterSettings): Float = ReceiptBitmapRenderer.widthPx(settings) / BASE_WIDTH

    /** كتلة مقاسة: ارتفاعها ودالة رسمها من (0,0) بعد ما اللوحة تتنقل لمكانها. */
    private class Block(
        val height: Int,
        val draw: (Canvas) -> Unit,
    )

    /** يرسم المستند كله كصورة واحدة (للمعاينة على الشاشة). الطباعة بتستعمل [forEachChunk] عشان الذاكرة. */
    fun render(
        document: PrintDocument,
        settings: PrinterSettings,
    ): Bitmap {
        val width = ReceiptBitmapRenderer.widthPx(settings)
        val blocks = measure(document, width, scaleOf(settings))
        return paint(blocks, width, edgeTop = true, edgeBottom = true)
    }

    /** يرسم المستند صورة صورة ويسلّم كل صورة لـ[action] ثم يحرّرها. */
    fun forEachChunk(
        document: PrintDocument,
        settings: PrinterSettings,
        action: (Bitmap) -> Unit,
    ) {
        val width = ReceiptBitmapRenderer.widthPx(settings)
        val chunks = chunk(measure(document, width, scaleOf(settings)), CHUNK_PX)
        chunks.forEachIndexed { index, part ->
            val bitmap = paint(part, width, edgeTop = index == 0, edgeBottom = index == chunks.lastIndex)
            try {
                action(bitmap)
            } finally {
                bitmap.recycle()
            }
        }
    }

    private fun chunk(
        blocks: List<Block>,
        maxHeight: Int,
    ): List<List<Block>> {
        val chunks = mutableListOf<List<Block>>()
        var current = mutableListOf<Block>()
        var used = 0
        for (block in blocks) {
            if (current.isNotEmpty() && used + block.height > maxHeight) {
                chunks += current
                current = mutableListOf()
                used = 0
            }
            current += block
            used += block.height
        }
        if (current.isNotEmpty()) chunks += current
        return chunks
    }

    private fun paint(
        blocks: List<Block>,
        width: Int,
        edgeTop: Boolean,
        edgeBottom: Boolean,
    ): Bitmap {
        val scale = width / BASE_WIDTH
        val top = if (edgeTop) (MARGIN * scale).toInt() else 0
        val bottom = if (edgeBottom) (MARGIN * scale).toInt() else 0
        val height = (blocks.sumOf { it.height } + top + bottom).coerceAtLeast(1)
        val bitmap = createBitmap(width, height)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.WHITE)
        var y = top.toFloat()
        for (block in blocks) {
            canvas.withTranslation(0f, y) { block.draw(canvas) }
            y += block.height
        }
        return bitmap
    }

    // ------------------------------------------------------------------------------------
    // القياس: كل سطر وصفي بيتحوّل لكتلة (ارتفاع + رسم)
    // ------------------------------------------------------------------------------------

    private fun measure(
        document: PrintDocument,
        width: Int,
        scale: Float,
    ): List<Block> {
        val ctx = Ctx(width.toFloat(), scale)
        return document.lines.mapNotNull { line ->
            when (line) {
                is DocLine.Text -> textBlock(ctx, line)
                is DocLine.Banner -> bannerBlock(ctx, line)
                is DocLine.LabelValue -> labelValueBlock(ctx, line)
                is DocLine.Columns -> columnsBlock(ctx, line)
                is DocLine.Rule -> ruleBlock(ctx, line.kind)
                is DocLine.Gap -> Block((line.dots * scale).toInt().coerceAtLeast(0)) {}
                is DocLine.Barcode -> barcodeBlock(ctx, line.value)
                is DocLine.Logo -> logoBlock(ctx, line.path)
            }
        }
    }

    private class Ctx(
        val width: Float,
        val scale: Float,
    ) {
        val margin = MARGIN * scale
        val left = margin
        val right = width - margin
        val inner = right - left
        val gap = LINE_GAP * scale
    }

    private fun paintFor(
        size: Float,
        bold: Boolean,
        color: Int = Color.BLACK,
    ): TextPaint =
        TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
            textSize = size
        }

    /** الاتجاه RTL دايماً: ALIGN_NORMAL = اليمين، ALIGN_OPPOSITE = الشمال. */
    private fun alignment(align: DocAlign): Layout.Alignment =
        when (align) {
            DocAlign.RIGHT -> Layout.Alignment.ALIGN_NORMAL
            DocAlign.CENTER -> Layout.Alignment.ALIGN_CENTER
            DocAlign.LEFT -> Layout.Alignment.ALIGN_OPPOSITE
        }

    private fun layout(
        text: String,
        paint: TextPaint,
        width: Float,
        align: Layout.Alignment,
    ): StaticLayout =
        StaticLayout.Builder
            .obtain(text, 0, text.length, paint, width.toInt().coerceAtLeast(MIN_LAYOUT_WIDTH))
            .setAlignment(align)
            .setTextDirection(TextDirectionHeuristics.RTL)
            .setLineSpacing(0f, 1f)
            .setIncludePad(false)
            .build()

    /** يصغّر الخط (لحد [MIN_SHRINK_SIZE]) لحد ما النص يكفي في سطر واحد، ولو لسه طويل بيلتف. */
    @Suppress("LongParameterList") // خيارات/تبعيات بقيم افتراضية
    private fun fitted(
        text: String,
        size: Float,
        bold: Boolean,
        width: Float,
        align: Layout.Alignment,
        scale: Float,
    ): StaticLayout {
        var current = size
        var l = layout(text, paintFor(current, bold), width, align)
        val floor = MIN_SHRINK_SIZE * scale
        while (current > floor && l.lineCount > 1) {
            current -= scale
            l = layout(text, paintFor(current, bold), width, align)
        }
        return l
    }

    private fun draw(
        canvas: Canvas,
        l: StaticLayout,
        x: Float,
        y: Float,
    ) = canvas.withTranslation(x, y) { l.draw(canvas) }

    private fun textBlock(
        ctx: Ctx,
        line: DocLine.Text,
    ): Block {
        val style = line.style
        val inset = style.inset * ctx.scale
        val l = layout(line.text, paintFor(style.size.dots * ctx.scale, style.bold), ctx.inner - inset, alignment(style.align))
        // الإزاحة من جهة اليمين: الصندوق بيبدأ من left وعرضه inner - inset، فحافته اليمنى بتتزحزح للداخل
        return Block(l.height + ctx.gap.toInt()) { c -> draw(c, l, ctx.left, 0f) }
    }

    private fun bannerBlock(
        ctx: Ctx,
        line: DocLine.Banner,
    ): Block {
        val pad = BANNER_PAD * ctx.scale
        val l = fitted(line.text, line.size.dots * ctx.scale, true, ctx.inner - 2 * pad, Layout.Alignment.ALIGN_CENTER, ctx.scale)
        l.paint.color = Color.WHITE
        val h = l.height + 2 * pad
        return Block((h + ctx.gap).toInt()) { c ->
            val fill = Paint().apply { color = Color.BLACK }
            c.drawRect(RectF(ctx.left, 0f, ctx.right, h), fill)
            draw(c, l, ctx.left + pad, pad)
        }
    }

    private fun labelValueBlock(
        ctx: Ctx,
        line: DocLine.LabelValue,
    ): Block {
        val size = line.size.dots * ctx.scale
        // الاتنين بخط عريض: الخط الرفيع بيتقطع على الطابعة الحرارية
        val paint = paintFor(size, true)
        val inset = line.inset * ctx.scale
        val right = ctx.right - inset
        val inner = ctx.inner - inset
        val labelW = ceil(paint.measureText(line.label)).coerceAtLeast(1f)
        val valueW = ceil(paint.measureText(line.value)).coerceAtLeast(1f)
        if (labelW + valueW + VALUE_GAP * ctx.scale <= inner) {
            val ll = layout(line.label, paint, labelW + 2f, Layout.Alignment.ALIGN_NORMAL)
            val vl = layout(line.value, paint, valueW + 2f, Layout.Alignment.ALIGN_NORMAL)
            val h = maxOf(ll.height, vl.height)
            return Block(h + ctx.gap.toInt()) { c ->
                draw(c, ll, right - ll.width, (h - ll.height) / 2f)
                draw(c, vl, ctx.left, (h - vl.height) / 2f)
            }
        }
        // مش داخلين في سطر: الـ label سطر، والـ value تحته (بتلتف لو طويلة) محاذاة لليمين
        val ll = layout(line.label, paint, inner, Layout.Alignment.ALIGN_NORMAL)
        val vl = layout(line.value, paint, inner, Layout.Alignment.ALIGN_NORMAL)
        return Block(ll.height + vl.height + ctx.gap.toInt()) { c ->
            draw(c, ll, ctx.left, 0f)
            draw(c, vl, ctx.left, ll.height.toFloat())
        }
    }

    private fun columnsBlock(
        ctx: Ctx,
        line: DocLine.Columns,
    ): Block {
        val total =
            line.cells
                .sumOf { it.weight.toDouble() }
                .toFloat()
                .coerceAtLeast(MIN_WEIGHT_TOTAL)
        val pad = COLUMN_PAD * ctx.scale
        var x = ctx.right
        val placed =
            line.cells.map { cell ->
                val w = ctx.inner * cell.weight / total
                x -= w
                val size = (cell.size ?: line.size).dots * ctx.scale
                val cellWidth = w - 2 * pad
                // الأرقام القصيرة بتصغّر عشان تكفي سطر، والنص (اسم الصنف) بيلتف على أسطر
                val l =
                    if (cell.shrink) {
                        fitted(cell.text, size, cell.bold, cellWidth, alignment(cell.align), ctx.scale)
                    } else {
                        layout(cell.text, paintFor(size, cell.bold), cellWidth, alignment(cell.align))
                    }
                l to (x + pad)
            }
        val h = placed.maxOfOrNull { it.first.height } ?: 0
        return Block(h + ctx.gap.toInt()) { c ->
            placed.forEach { (l, cx) -> draw(c, l, cx, 0f) }
        }
    }

    private fun ruleBlock(
        ctx: Ctx,
        kind: RuleKind,
    ): Block {
        val box = (RULE_BOX * ctx.scale).toInt()
        val stroke = (2f * ctx.scale).coerceAtLeast(2f)
        val paint =
            Paint().apply {
                color = Color.BLACK
                strokeWidth = stroke
                style = Paint.Style.STROKE
                if (kind == RuleKind.DASHED) pathEffect = DashPathEffect(floatArrayOf(DASH_ON * ctx.scale, DASH_OFF * ctx.scale), 0f)
            }
        return Block(box) { c ->
            val mid = box / 2f
            if (kind == RuleKind.DOUBLE) {
                c.drawLine(ctx.left, mid - stroke, ctx.right, mid - stroke, paint)
                c.drawLine(ctx.left, mid + stroke, ctx.right, mid + stroke, paint)
            } else {
                c.drawLine(ctx.left, mid, ctx.right, mid, paint)
            }
        }
    }

    private fun barcodeBlock(
        ctx: Ctx,
        value: String,
    ): Block? {
        val area = ReceiptBarcode.Area(ctx.left, 0f, ctx.inner, ctx.scale, ctx.gap)
        val scratch = createBitmap(1, 1)
        val h =
            try {
                ReceiptBarcode.draw(true, Canvas(scratch), value, area)
            } finally {
                scratch.recycle()
            }
        if (h <= 0f) return null
        return Block(h.toInt()) { c -> ReceiptBarcode.draw(true, c, value, area) }
    }

    private fun logoBlock(
        ctx: Ctx,
        path: String,
    ): Block? {
        val logo = ReceiptBitmapRenderer.loadLogo(path) ?: return null
        val ratio =
            minOf(
                ctx.inner * LOGO_MAX_WIDTH_FRACTION / logo.width,
                LOGO_MAX_HEIGHT * ctx.scale / logo.height,
                1f,
            )
        val w = logo.width * ratio
        val h = logo.height * ratio
        val dst = RectF((ctx.width - w) / 2f, 0f, (ctx.width + w) / 2f, h)
        return Block((h + ctx.gap).toInt()) { c ->
            c.drawBitmap(logo, null, dst, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
            logo.recycle()
        }
    }
}
