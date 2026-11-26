package com.moamen.pos.util

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface

/** رسم باركود Code128 لرقم الفاتورة أسفل الإيصال المرسوم (يستعمله ReceiptBitmapRenderer). */
internal object ReceiptBarcode {
    private const val QUIET_MODULES = 10 // وحدات هادئة على كل جانب
    private const val MIN_MODULE_PX = 2 // أقل من نقطتين للوحدة = غير مقروء على الطابعات الحرارية
    private const val USABLE_WIDTH_FRACTION = 0.96f
    private const val BAR_HEIGHT = 46f
    private const val CAPTION_SIZE = 12f
    private const val TOP_GAP_FACTOR = 1.5f // فراغ فوق الباركود (مضاعف gap)
    private const val BOTTOM_GAP_FACTOR = 0.5f // فراغ بين الباركود ورقمه (مضاعف gap)

    /** مكان الباركود: حافته اليسرى [left] وأعلاه [top] وعرضه المتاح [inner]، مع مقياس الرسم [scale] والمسافة [gap]. */
    class Area(
        val left: Float,
        val top: Float,
        val inner: Float,
        val scale: Float,
        val gap: Float,
    )

    private class Encoded(
        val modules: BooleanArray,
        val moduleW: Int,
    )

    /** يرجع null لو النص غير قابل للترميز أو طويل لدرجة أن وحدة الباركود تصير أقل من نقطتين. */
    private fun encode(
        text: String,
        inner: Float,
    ): Encoded? {
        if (!Code128.isEncodable(text)) return null
        val modules = Code128.modules(text)
        val moduleW = ((inner * USABLE_WIDTH_FRACTION) / (modules.size + 2 * QUIET_MODULES)).toInt()
        return if (moduleW < MIN_MODULE_PX) null else Encoded(modules, moduleW)
    }

    /**
     * يرسم الباركود (ورقمه تحته) داخل [area]، ويرجع الارتفاع المستهلك.
     * يرجع 0 دون رسم لو [enabled] خطأ أو النص غير قابل للترميز أو طويل لدرجة أن وحدة الباركود تصير أقل من نقطتين.
     */
    fun draw(
        enabled: Boolean,
        canvas: Canvas,
        text: String,
        area: Area,
    ): Float {
        val encoded = (if (enabled) encode(text, area.inner) else null) ?: return 0f
        val scale = area.scale
        val gap = area.gap
        val modules = encoded.modules
        val moduleW = encoded.moduleW

        var y = area.top + gap * TOP_GAP_FACTOR
        val startX = area.left + (area.inner - modules.size * moduleW) / 2f
        val barH = BAR_HEIGHT * scale
        val barPaint =
            Paint().apply {
                style = Paint.Style.FILL
                color = Color.BLACK
            }
        var i = 0
        while (i < modules.size) {
            if (modules[i]) {
                var j = i
                while (j < modules.size && modules[j]) j++
                canvas.drawRect(startX + i * moduleW, y, startX + j * moduleW, y + barH, barPaint)
                i = j
            } else {
                i++
            }
        }
        y += barH + gap * BOTTOM_GAP_FACTOR

        val captionPaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                typeface = Typeface.DEFAULT_BOLD
                textSize = CAPTION_SIZE * scale
                textAlign = Paint.Align.CENTER
            }
        canvas.drawText(text, area.left + area.inner / 2f, y - captionPaint.ascent(), captionPaint)
        y += captionPaint.descent() - captionPaint.ascent()
        return y - area.top
    }
}
