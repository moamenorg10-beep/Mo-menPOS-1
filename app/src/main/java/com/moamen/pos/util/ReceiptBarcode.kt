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

    /**
     * يرسم الباركود (ورقمه تحته) مبتدئاً من [top]، ويرجع الارتفاع المستهلك.
     * يرجع 0 دون رسم لو [enabled] خطأ أو النص غير قابل للترميز أو طويل لدرجة أن وحدة الباركود تصير أقل من نقطتين.
     */
    fun draw(
        enabled: Boolean,
        canvas: Canvas,
        text: String,
        left: Float,
        top: Float,
        inner: Float,
        scale: Float,
        gap: Float,
    ): Float {
        if (!enabled || !Code128.isEncodable(text)) return 0f
        val modules = Code128.modules(text)
        val moduleW = ((inner * USABLE_WIDTH_FRACTION) / (modules.size + 2 * QUIET_MODULES)).toInt()
        if (moduleW < MIN_MODULE_PX) return 0f

        var y = top + gap * 1.5f
        val startX = left + (inner - modules.size * moduleW) / 2f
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
        y += barH + gap * 0.5f

        val captionPaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                typeface = Typeface.DEFAULT_BOLD
                textSize = CAPTION_SIZE * scale
                textAlign = Paint.Align.CENTER
            }
        canvas.drawText(text, left + inner / 2f, y - captionPaint.ascent(), captionPaint)
        y += captionPaint.descent() - captionPaint.ascent()
        return y - top
    }
}
