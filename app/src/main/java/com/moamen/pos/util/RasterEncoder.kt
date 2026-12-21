package com.moamen.pos.util

import android.graphics.Bitmap
import java.io.ByteArrayOutputStream

/**
 * تحويل صورة الفاتورة أو المستند أو التقرير إلى أوامر Raster لطابعة ESC/POS الحرارية. كل طباعة في التطبيق بتعدّي من هنا،
 * فالطابعة بتستقبل نقط بس ومفيش أي اعتماد على كود صفحة الحروف.
 *
 * وضعين لأقصى توافق مع الطابعات الحرارية:
 *  - "GSV0": GS v 0 (Raster) على شرائح صغيرة. مدعوم في أغلب الطابعات (Epson/Xprinter/Rongta/Sunmi/...).
 *  - "ESC_STAR": ESC * 33 (24-dot). للطابعات القديمة اللي مابتفهمش GS v 0.
 * threshold: كل بكسل سطوعه أقل منه يتطبع أسود (أعلى = طباعة أغمق).
 */
object RasterEncoder {
    private const val MIN_THRESHOLD = 80
    private const val MAX_THRESHOLD = 220
    private const val ALPHA_OPAQUE_MIN = 0x80
    private const val LUMA_RED = 299 // أوزان السطوع (ITU-R BT.601) بالأجزاء من ألف
    private const val LUMA_GREEN = 587
    private const val LUMA_BLUE = 114
    private const val LUMA_SCALE = 1000

    fun toRasterBytes(
        bitmap: Bitmap,
        mode: String = "GSV0",
        threshold: Int = 160,
        bandHeight: Int = 64,
    ): ByteArray {
        val width = bitmap.width
        val height = bitmap.height
        val pixels = IntArray(width * height)
        bitmap.getPixels(pixels, 0, width, 0, 0, width, height)
        return encode(pixels, width, height, mode, threshold, bandHeight)
    }

    /**
     * نفس [toRasterBytes] على مصفوفة بكسلات ARGB جاهزة (نقية، قابلة للاختبار من غير Android). البكسل الشفاف بيتعامل كأبيض.
     * [width] مش لازم يكون من مضاعفات 8: الباقي بيتحط أبيض.
     */
    @Suppress("LongParameterList") // خيارات/تبعيات بقيم افتراضية
    fun encode(
        pixels: IntArray,
        width: Int,
        height: Int,
        mode: String = "GSV0",
        threshold: Int = 160,
        bandHeight: Int = 64,
    ): ByteArray {
        require(pixels.size >= width * height) { "pixels smaller than width*height" }
        val th = threshold.coerceIn(MIN_THRESHOLD, MAX_THRESHOLD)

        @Suppress("ReturnCount") // فحوص مبكرة
        fun dark(
            x: Int,
            y: Int,
        ): Boolean {
            if (x >= width || y >= height) return false
            val p = pixels[y * width + x]
            if ((p ushr 24) < ALPHA_OPAQUE_MIN) return false
            val lum = (LUMA_RED * ((p shr 16) and 0xFF) + LUMA_GREEN * ((p shr 8) and 0xFF) + LUMA_BLUE * (p and 0xFF)) / LUMA_SCALE
            return lum < th
        }

        val widthBytes = (width + 7) / 8
        val out = ByteArrayOutputStream(widthBytes * height + 64)
        if (mode == "ESC_STAR") {
            writeEscStar(out, width, height, ::dark)
        } else {
            writeGsV0(out, widthBytes, height, bandHeight.coerceAtLeast(1), ::dark)
        }
        return out.toByteArray()
    }

    @Suppress("NestedBlockDepth") // حلقات تحويل البكسلات المتداخلة
    private fun writeEscStar(
        out: ByteArrayOutputStream,
        width: Int,
        height: Int,
        dark: (Int, Int) -> Boolean,
    ) {
        out.write(0x1B)
        out.write(0x33)
        out.write(24) // ESC 3 24 (تباعد الأسطر 24)
        var y = 0
        while (y < height) {
            out.write(0x1B)
            out.write(0x2A)
            out.write(33) // ESC * 33 (24-dot double density)
            out.write(width and 0xFF)
            out.write((width shr 8) and 0xFF)
            for (x in 0 until width) {
                for (k in 0 until 3) {
                    var v = 0
                    for (bit in 0 until 8) {
                        if (dark(x, y + k * 8 + bit)) v = v or (1 shl (7 - bit))
                    }
                    out.write(v)
                }
            }
            out.write(0x0A)
            y += 24
        }
        out.write(0x1B)
        out.write(0x32) // ESC 2 (رجوع تباعد الأسطر الافتراضي)
    }

    @Suppress("NestedBlockDepth") // حلقات تحويل البكسلات المتداخلة
    private fun writeGsV0(
        out: ByteArrayOutputStream,
        widthBytes: Int,
        height: Int,
        bandHeight: Int,
        dark: (Int, Int) -> Boolean,
    ) {
        var yStart = 0
        while (yStart < height) {
            val rows = minOf(bandHeight, height - yStart)
            out.write(0x1D)
            out.write(0x76)
            out.write(0x30)
            out.write(0x00) // GS v 0 m=0
            out.write(widthBytes and 0xFF)
            out.write((widthBytes shr 8) and 0xFF)
            out.write(rows and 0xFF)
            out.write((rows shr 8) and 0xFF)
            for (row in 0 until rows) {
                for (xb in 0 until widthBytes) {
                    var v = 0
                    for (bit in 0 until 8) {
                        if (dark(xb * 8 + bit, yStart + row)) v = v or (1 shl (7 - bit))
                    }
                    out.write(v)
                }
            }
            yStart += rows
        }
    }
}
