package com.moamen.pos.util

import androidx.core.graphics.get

/**
 * محرك تشكيل وعكس النصوص العربية المتوافق مع طابعات الإيصالات الحرارية ESC/POS
 * (Bluetooth / Network / USB).
 *
 * يقوم بـ:
 * 1. تشكيل الحروف العربية وربطها (Isolated, Initial, Medial, Final).
 * 2. دمج اللام ألف (لا، لأ، لإ، لآ).
 * 3. عكس المقاطع العربية لطباعتها من اليمين إلى اليسار (RTL) على الطابعات التي تطبع LTR.
 * 4. تنظيف الرموز التعبيرية (Emojis) لمنع طباعة رموز عشوائية مشوهة.
 */
object ArabicEscPosHelper {
    private data class CharForms(
        val isolated: Char,
        val final: Char,
        val initial: Char,
        val medial: Char,
        val canConnectPrev: Boolean = true,
        val canConnectNext: Boolean = true,
    )

    // جدول أشكال الحروف العربية (Presentation Forms-B)
    private val FORMS_MAP =
        mapOf(
            'ء' to CharForms('\uFE80', '\uFE80', '\uFE80', '\uFE80', canConnectPrev = false, canConnectNext = false),
            'آ' to CharForms('\uFE81', '\uFE82', '\uFE81', '\uFE82', canConnectPrev = true, canConnectNext = false),
            'أ' to CharForms('\uFE83', '\uFE84', '\uFE83', '\uFE84', canConnectPrev = true, canConnectNext = false),
            'ؤ' to CharForms('\uFE85', '\uFE86', '\uFE85', '\uFE86', canConnectPrev = true, canConnectNext = false),
            'إ' to CharForms('\uFE87', '\uFE88', '\uFE87', '\uFE88', canConnectPrev = true, canConnectNext = false),
            'ئ' to CharForms('\uFE89', '\uFE8A', '\uFE8B', '\uFE8C', canConnectPrev = true, canConnectNext = true),
            'ا' to CharForms('\uFE8D', '\uFE8E', '\uFE8D', '\uFE8E', canConnectPrev = true, canConnectNext = false),
            'ب' to CharForms('\uFE8F', '\uFE90', '\uFE91', '\uFE92', canConnectPrev = true, canConnectNext = true),
            'ة' to CharForms('\uFE93', '\uFE94', '\uFE93', '\uFE94', canConnectPrev = true, canConnectNext = false),
            'ت' to CharForms('\uFE95', '\uFE96', '\uFE97', '\uFE98', canConnectPrev = true, canConnectNext = true),
            'ث' to CharForms('\uFE99', '\uFE9A', '\uFE9B', '\uFE9C', canConnectPrev = true, canConnectNext = true),
            'ج' to CharForms('\uFE9D', '\uFE9E', '\uFE9F', '\uFEA0', canConnectPrev = true, canConnectNext = true),
            'ح' to CharForms('\uFEA1', '\uFEA2', '\uFEA3', '\uFEA4', canConnectPrev = true, canConnectNext = true),
            'خ' to CharForms('\uFEA5', '\uFEA6', '\uFEA7', '\uFEA8', canConnectPrev = true, canConnectNext = true),
            'د' to CharForms('\uFEA9', '\uFEAA', '\uFEA9', '\uFEAA', canConnectPrev = true, canConnectNext = false),
            'ذ' to CharForms('\uFEAB', '\uFEAC', '\uFEAB', '\uFEAC', canConnectPrev = true, canConnectNext = false),
            'ر' to CharForms('\uFEAD', '\uFEAE', '\uFEAD', '\uFEAE', canConnectPrev = true, canConnectNext = false),
            'ز' to CharForms('\uFEAF', '\uFEB0', '\uFEAF', '\uFEB0', canConnectPrev = true, canConnectNext = false),
            'س' to CharForms('\uFEB1', '\uFEB2', '\uFEB3', '\uFEB4', canConnectPrev = true, canConnectNext = true),
            'ش' to CharForms('\uFEB5', '\uFEB6', '\uFEB7', '\uFEB8', canConnectPrev = true, canConnectNext = true),
            'ص' to CharForms('\uFEB9', '\uFEBA', '\uFEBB', '\uFEBC', canConnectPrev = true, canConnectNext = true),
            'ض' to CharForms('\uFEBD', '\uFEBE', '\uFEBF', '\uFEC0', canConnectPrev = true, canConnectNext = true),
            'ط' to CharForms('\uFEC1', '\uFEC2', '\uFEC3', '\uFEC4', canConnectPrev = true, canConnectNext = true),
            'ظ' to CharForms('\uFEC5', '\uFEC6', '\uFEC7', '\uFEC8', canConnectPrev = true, canConnectNext = true),
            'ع' to CharForms('\uFEC9', '\uFECA', '\uFECB', '\uFECC', canConnectPrev = true, canConnectNext = true),
            'غ' to CharForms('\uFECD', '\uFECE', '\uFECF', '\uFED0', canConnectPrev = true, canConnectNext = true),
            'ف' to CharForms('\uFED1', '\uFED2', '\uFED3', '\uFED4', canConnectPrev = true, canConnectNext = true),
            'ق' to CharForms('\uFED5', '\uFED6', '\uFED7', '\uFED8', canConnectPrev = true, canConnectNext = true),
            'ك' to CharForms('\uFED9', '\uFEDA', '\uFEDB', '\uFEDC', canConnectPrev = true, canConnectNext = true),
            'ل' to CharForms('\uFEDD', '\uFEDE', '\uFEDF', '\uFEE0', canConnectPrev = true, canConnectNext = true),
            'م' to CharForms('\uFEE1', '\uFEE2', '\uFEE3', '\uFEE4', canConnectPrev = true, canConnectNext = true),
            'ن' to CharForms('\uFEE5', '\uFEE6', '\uFEE7', '\uFEE8', canConnectPrev = true, canConnectNext = true),
            'ه' to CharForms('\uFEE9', '\uFEEA', '\uFEEB', '\uFEEC', canConnectPrev = true, canConnectNext = true),
            'و' to CharForms('\uFEED', '\uFEEE', '\uFEED', '\uFEEE', canConnectPrev = true, canConnectNext = false),
            'ى' to CharForms('\uFEEF', '\uFEF0', '\uFEEF', '\uFEF0', canConnectPrev = true, canConnectNext = false),
            'ي' to CharForms('\uFEF1', '\uFEF2', '\uFEF3', '\uFEF4', canConnectPrev = true, canConnectNext = true),
        )

    private fun isArabicChar(c: Char): Boolean = FORMS_MAP.containsKey(c)

    /**
     * تشكيل النص العربي وربط الحروف ببعضها
     */
    fun shapeArabic(text: String): String {
        if (text.isEmpty()) return text

        val cleanText = sanitizeEmojis(text)
        val sb = java.lang.StringBuilder()
        var i = 0

        while (i < cleanText.length) {
            val c = cleanText[i]

            // فحص دمج اللام ألف (لا)
            if (c == 'ل' && i + 1 < cleanText.length) {
                val next = cleanText[i + 1]
                val prevConnects = i > 0 && isArabicChar(cleanText[i - 1]) && (FORMS_MAP[cleanText[i - 1]]?.canConnectNext == true)

                val lamAlef =
                    when (next) {
                        'آ' -> if (prevConnects) '\uFEF6' else '\uFEF5'
                        'أ' -> if (prevConnects) '\uFEF8' else '\uFEF7'
                        'إ' -> if (prevConnects) '\uFEFA' else '\uFEF9'
                        'ا' -> if (prevConnects) '\uFEFC' else '\uFEFB'
                        else -> null
                    }

                if (lamAlef != null) {
                    sb.append(lamAlef)
                    i += 2
                    continue
                }
            }

            val form = FORMS_MAP[c]
            if (form != null) {
                val prevConnects = i > 0 && isArabicChar(cleanText[i - 1]) && (FORMS_MAP[cleanText[i - 1]]?.canConnectNext == true)
                val nextConnects = i + 1 < cleanText.length && isArabicChar(cleanText[i + 1]) && form.canConnectNext

                val shapedChar =
                    when {
                        prevConnects && nextConnects -> form.medial
                        prevConnects -> form.final
                        nextConnects -> form.initial
                        else -> form.isolated
                    }
                sb.append(shapedChar)
            } else {
                sb.append(c)
            }
            i++
        }

        return sb.toString()
    }

    /**
     * إزالة الرموز التعبيرية والوجوه التي تسبب طباعة رموز عشوائية على الطابعات الحرارية
     */
    fun sanitizeEmojis(text: String): String =
        text
            .replace(Regex("[\uD83C-\uDBFF\uDC00-\uDFFF]+"), "")
            .replace("🍔", "")
            .replace("☕", "")
            .replace("👨‍🍳", "")
            .replace("👨🍳", "")
            .replace("🍽️", "")
            .replace("🍽", "")
            .replace("📋", "")
            .replace("⭐", "*")
            .replace("⚠️", "[!]")

    /**
     * تجهيز النص لترميز Windows-1256 دون تحويله إلى Presentation Forms-B لمنع علامات الاستفهام (؟)
     * يعكس اتجاه الكلمات العربية فقط للطباعة من اليمين إلى اليسار
     */
    fun processForWindows1256(text: String): String {
        val cleaned = sanitizeEmojis(text)
        return reverseArabicRuns(cleaned)
    }

    /**
     * تحويل صورة Bitmap أحادية اللون إلى أوامر ESC/POS Raster (GS v 0) متوافقة 100% مع كافة الطابعات الحرارية
     */
    fun convertBitmapToEscPosRaster(bitmap: android.graphics.Bitmap): ByteArray {
        val width = bitmap.width
        val height = bitmap.height
        val widthBytes = (width + 7) / 8
        val out = java.io.ByteArrayOutputStream()
        // ESC @ (Initialize)
        out.write(0x1B)
        out.write(0x40)
        // GS v 0 0 xL xH yL yH
        out.write(0x1D)
        out.write(0x76)
        out.write(0x30)
        out.write(0x00)
        out.write(widthBytes % 256)
        out.write(widthBytes / 256)
        out.write(height % 256)
        out.write(height / 256)

        for (y in 0 until height) {
            for (xByte in 0 until widthBytes) {
                var byteVal = 0
                for (bit in 0 until 8) {
                    val x = xByte * 8 + bit
                    if (x < width) {
                        val pixel = bitmap[x, y]
                        val r = (pixel shr 16) and 0xFF
                        val g = (pixel shr 8) and 0xFF
                        val b = pixel and 0xFF
                        val luminance = (0.299 * r + 0.587 * g + 0.114 * b).toInt()
                        if (luminance < 160) {
                            byteVal = byteVal or (1 shl (7 - bit))
                        }
                    }
                }
                out.write(byteVal)
            }
        }
        return out.toByteArray()
    }

    /**
     * عكس النص العربي للطباعة من اليمين لليسار على طابعات الإيصالات التي تفترض LTR
     */
    fun processForThermalPrinter(text: String): String {
        val shaped = shapeArabic(text)
        return reverseArabicRuns(shaped)
    }

    /**
     * عكس المقاطع العربية فقط مع الحفاظ على الأرقام والنصوص الإنجليزية مرتبة
     */
    private fun reverseArabicRuns(text: String): String {
        val words = text.split(" ")
        val processedWords = mutableListOf<String>()

        for (word in words) {
            val hasArabic = word.any { isPresentationForm(it) || isArabicChar(it) }
            if (hasArabic) {
                processedWords.add(word.reversed())
            } else {
                processedWords.add(word)
            }
        }

        // في أجهزة الكاشير العربية، نعكس ترتيب الكلمات في السطر ليطبع من اليمين
        val hasAnyArabic = text.any { isPresentationForm(it) || isArabicChar(it) }
        return if (hasAnyArabic) {
            processedWords.reversed().joinToString(" ")
        } else {
            text
        }
    }

    private fun isPresentationForm(c: Char): Boolean = c in '\uFE70'..'\uFEFF'
}
