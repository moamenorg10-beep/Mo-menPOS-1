package com.moamen.pos.domain.printing

import java.io.ByteArrayOutputStream

/**
 * صفحة تجربة ESC/POS للتأكد من الطابعة المكتشفة (دوال نقية). ASCII بس (أي حرف تاني بيتحوّل لـ `?`) علشان تطلع
 * مقروءة على أي طابعة من غير ما نعرف كود صفحة الحروف بتاعها، وفيها مسطرة بعرض الورق بالظبط: لو علامتي `+` على الحافتين
 * ظاهرين يبقى عرض الورق صح، ولو الطابعة طبعت رموز غريبة أو سكتت يبقى مش طابعة ESC/POS.
 */
object PrinterTestPage {
    const val COLUMNS_58 = 32
    const val COLUMNS_80 = 48
    private const val ESC: Byte = 0x1B
    private const val GS: Byte = 0x1D
    private const val LF: Byte = 0x0A
    private const val FEED_LINES = 3
    private const val ASCII_MIN = 0x20
    private const val ASCII_MAX = 0x7E

    private val INIT = byteArrayOf(ESC, 0x40)
    private val CENTER = byteArrayOf(ESC, 0x61, 0x01)
    private val LEFT = byteArrayOf(ESC, 0x61, 0x00)
    private val BOLD_ON = byteArrayOf(ESC, 0x45, 0x01)
    private val BOLD_OFF = byteArrayOf(ESC, 0x45, 0x00)
    private val CUT = byteArrayOf(GS, 0x56, 0x42, 0x00)

    /** عدد أعمدة الحروف لعرض الورق [paperWidth] (58 = 32، وغير كده 48). */
    fun columnsFor(paperWidth: Int): Int = if (paperWidth == PrinterGuesser.PAPER_58) COLUMNS_58 else COLUMNS_80

    /** مسطرة بعرض الورق بالظبط: `+` على الحافتين و`-` بينهم. */
    fun ruler(columns: Int): String = "+" + "-".repeat((columns - 2).coerceAtLeast(0)) + "+"

    /** نص [text] بحروف ASCII فقط ومقصوص على [columns]. */
    fun ascii(
        text: String,
        columns: Int,
    ): String = text.map { if (it.code in ASCII_MIN..ASCII_MAX) it else '?' }.joinToString("").take(columns)

    /** بايتات صفحة التجربة لطابعة بورق [paperWidth] متصلة بـ [connection] وعنوان [address]. */
    fun bytes(
        paperWidth: Int,
        connection: String,
        address: String,
    ): ByteArray {
        val columns = columnsFor(paperWidth)
        val out = ByteArrayOutputStream()

        fun line(text: String) {
            out.write(ascii(text, columns).toByteArray(Charsets.US_ASCII))
            out.write(LF.toInt())
        }
        out.write(INIT)
        out.write(CENTER)
        out.write(BOLD_ON)
        line("Mo'men POS")
        out.write(BOLD_OFF)
        line("Printer test")
        out.write(LEFT)
        line(ruler(columns))
        line("Connection: $connection")
        line("Address: $address")
        line("Paper: ${if (paperWidth == PrinterGuesser.PAPER_58) PrinterGuesser.PAPER_58 else PrinterGuesser.PAPER_80} mm ($columns cols)")
        line(ruler(columns))
        line("Both + marks must be visible")
        repeat(FEED_LINES) { out.write(LF.toInt()) }
        out.write(CUT)
        return out.toByteArray()
    }
}
