package com.moamen.pos.util

/**
 * ترميز الطباعة النصية.
 * "W1256": الطريقة القديمة للطابعات الخارجية التي بها صفحة Windows-1256.
 * "UTF8": للطابعات المدمجة في أجهزة الكاشير (مثل Sunmi) التي تبدأ بالوضع الصيني GB18030.
 */
object PrinterTextEncoding {
    const val W1256 = "W1256"
    const val UTF8 = "UTF8"

    private const val ESC: Byte = 0x1B
    private const val FS: Byte = 0x1C
    private const val SELECT_CODEPAGE: Byte = 0x74 // ESC t n
    private const val CODEPAGE_W1256: Byte = 70
    private const val KANJI_ON: Byte = 0x26 // FS &
    private const val KANJI_CODE_SET: Byte = 0x43 // FS C n
    private const val KANJI_UTF8: Byte = 0xFF.toByte()

    /** أمر اختيار الترميز، ويُرسل بعد ESC @ لأن التهيئة ترجع الطابعة لوضعها الافتراضي. */
    fun selectCommand(encoding: String): ByteArray =
        if (encoding == UTF8) {
            byteArrayOf(FS, KANJI_ON, FS, KANJI_CODE_SET, KANJI_UTF8) // FS & ثم FS C 0xFF
        } else {
            byteArrayOf(ESC, SELECT_CODEPAGE, CODEPAGE_W1256)
        }

    /**
     * تحويل السطر إلى بايتات. في وضع UTF-8 يُرسل النص بترتيبه الطبيعي دون عكس،
     * ووصل الحروف واتجاهها مسؤولية الطابعة. [legacy] هي معالجة النص في وضع Windows-1256.
     */
    fun encode(
        text: String,
        encoding: String,
        legacy: (String) -> String,
    ): ByteArray {
        if (encoding == UTF8) return ArabicEscPosHelper.sanitizeEmojis(text).toByteArray(Charsets.UTF_8)
        val processed = legacy(text)
        return try {
            processed.toByteArray(
                java.nio.charset.Charset
                    .forName("windows-1256"),
            )
        } catch (_: java.nio.charset.UnsupportedCharsetException) {
            processed.toByteArray(Charsets.UTF_8)
        }
    }
}
