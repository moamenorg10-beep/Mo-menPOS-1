package com.moamen.pos.util

import android.graphics.Bitmap
import java.io.ByteArrayOutputStream

/** تحويل صورة الفاتورة أو التقرير إلى أوامر Raster لطابعة ESC/POS الحرارية. */
object RasterEncoder {
    // ------------------------------------------------------------------------------------
    // ESC/POS: تحويل الصورة لأوامر طباعة. وضعين لأقصى توافق مع الطابعات الحرارية:
    //  - "GSV0": GS v 0 (Raster) على شرائح صغيرة. مدعوم في أغلب الطابعات (Epson/Xprinter/Rongta/Sunmi/...).
    //  - "ESC_STAR": ESC * 33 (24-dot). للطابعات القديمة اللي مابتفهمش GS v 0.
    // threshold: كل بكسل سطوعه أقل منه يتطبع أسود (أعلى = طباعة أغمق).
    // ------------------------------------------------------------------------------------
    fun toRasterBytes(
        bitmap: Bitmap,
        mode: String = "GSV0",
        threshold: Int = 160,
        bandHeight: Int = 64,
    ): ByteArray {
        val width = bitmap.width
        val height = bitmap.height
        val th = threshold.coerceIn(80, 220)
        val pixels = IntArray(width * height)
        bitmap.getPixels(pixels, 0, width, 0, 0, width, height)

        fun dark(
            x: Int,
            y: Int,
        ): Boolean {
            if (x >= width || y >= height) return false
            val p = pixels[y * width + x]
            val lum = (0.299 * ((p shr 16) and 0xFF) + 0.587 * ((p shr 8) and 0xFF) + 0.114 * (p and 0xFF)).toInt()
            return lum < th
        }

        val widthBytes = (width + 7) / 8
        val out = ByteArrayOutputStream(widthBytes * height + 64)

        if (mode == "ESC_STAR") {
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
        } else {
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
        return out.toByteArray()
    }
}
