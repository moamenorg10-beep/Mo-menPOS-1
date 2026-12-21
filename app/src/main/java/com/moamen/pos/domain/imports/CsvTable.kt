package com.moamen.pos.domain.imports

/** جدول CSV مقروء: صف العناوين ثم صفوف البيانات. [rowNumbers] رقم سطر كل صف في الملف (للأخطاء). */
data class CsvTable(
    val header: List<String>,
    val rows: List<List<String>>,
    val rowNumbers: List<Int>,
)

/**
 * قارئ CSV لمعالج الاستيراد: يقبل الفاصلة والفاصلة المنقوطة وTab (يُكتشف من صف العناوين)، والحقول بين
 * علامتي تنصيص ولو امتدت على أكثر من سطر، وBOM الذي يضيفه Excel. الأسطر الفارغة تُهمل.
 */
object CsvReader {
    private const val BOM = '\uFEFF'
    private const val QUOTE = '"'
    private val DELIMITERS = charArrayOf(',', ';', '\t')

    fun parse(text: String): CsvTable {
        val clean = text.removePrefix(BOM.toString())
        val records = records(clean, detectDelimiter(clean))
        val header = records.firstOrNull()?.cells.orEmpty()
        val body = records.drop(1)
        return CsvTable(header, body.map { it.cells }, body.map { it.line })
    }

    /** الفاصل الأكثر تكراراً في السطر الأول خارج علامات التنصيص؛ الفاصلة عند التساوي أو الغياب. */
    fun detectDelimiter(text: String): Char {
        val counts = IntArray(DELIMITERS.size)
        var quoted = false
        for (c in text) {
            if (c == QUOTE) quoted = !quoted
            if (!quoted && (c == '\n' || c == '\r')) break
            val index = DELIMITERS.indexOf(c)
            if (!quoted && index >= 0) counts[index]++
        }
        var best = 0
        for (i in 1 until counts.size) if (counts[i] > counts[best]) best = i
        return DELIMITERS[best]
    }

    private data class Record(
        val cells: List<String>,
        val line: Int,
    )

    private class Builder(
        private val delimiter: Char,
    ) {
        val records = mutableListOf<Record>()
        private var cells = mutableListOf<String>()
        private val cell = StringBuilder()
        private var quoted = false
        private var line = 1
        private var startLine = 1

        /** يعالج الحرف عند [i] ويعيد عدد الحروف المستهلكة. */
        fun accept(
            text: String,
            i: Int,
        ): Int {
            val c = text[i]
            if (c == '\n') line++
            consumeSpecialCharacter(text, i, c)?.let { return it }
            cell.append(c)
            return 1
        }

        private fun consumeSpecialCharacter(
            text: String,
            i: Int,
            c: Char,
        ): Int? =
            when {
                quoted && c == QUOTE && text.getOrNull(i + 1) == QUOTE -> {
                    cell.append(QUOTE)
                    2
                }

                c == QUOTE && (quoted || cell.isBlank()) -> {
                    quoted = !quoted
                    1
                }

                !quoted && c == delimiter -> {
                    endCell()
                    1
                }

                !quoted && c == '\n' -> {
                    endRecord()
                    1
                }

                !quoted && c == '\r' -> {
                    1
                }

                else -> {
                    null
                }
            }

        private fun endCell() {
            cells.add(cell.toString().trim())
            cell.setLength(0)
        }

        fun endRecord() {
            endCell()
            if (cells.any { it.isNotEmpty() }) records.add(Record(cells, startLine))
            cells = mutableListOf()
            startLine = line
        }
    }

    private fun records(
        text: String,
        delimiter: Char,
    ): List<Record> {
        val builder = Builder(delimiter)
        var i = 0
        while (i < text.length) i += builder.accept(text, i)
        builder.endRecord()
        return builder.records
    }
}
