package com.moamen.pos.ui.screens.reports

import com.moamen.pos.util.Money
import com.moamen.pos.util.PrintTemplates

/*
 * خطة صفحة الاستعلامات — المرحلة 8: التصدير.
 * دوال خالصة (بلا أندرويد) تحوّل [ReportTable] إلى نص أو CSV، وتقرر شكل الطباعة الحرارية.
 * الرسم نفسه (طباعة حرارية وPDF) في [ReportRenderer]. المبالغ تصل هنا منسّقة من المُنشئات،
 * وما يُنسَّق هنا (بيانات الرسم البياني) يمر عبر Money.format فقط.
 */

/** ترويسة التقرير المصدَّر: المتجر والفترة والمعاملات المختارة وتاريخ الإصدار. */
data class ReportExportMeta(
    val storeName: String,
    val branchName: String,
    val taxNumber: String,
    val periodText: String,
    val generatedAt: String,
    val paramLines: List<String> = emptyList(),
)

/** شكل الجدول على الورق الحراري الضيق: جدول عادي (أعمدة قليلة) أو بطاقات مكدّسة (أعمدة كثيرة). */
enum class ReportThermalLayout { TABLE, STACKED }

object ReportExporter {
    const val UTF8_BOM = "\uFEFF"

    /** أقصى عدد صفوف يُطبع حراريًا؛ ما فوقه يُقتطع مع ملاحظة (الورق الحراري ليس وسيلة لتقرير من آلاف الصفوف). */
    const val THERMAL_MAX_ROWS = 300

    private const val SEPARATOR = "--------------------------------"
    private val NUMBER_LIKE = Regex("^[+-]?[0-9][0-9,.]*%?$")
    private val UNSAFE_FILE_CHARS = Regex("[\\\\/:*?\"<>|\\s]+")

    /** أسطر المعاملات المختارة (العميل: س ...) بترتيب اختيارها. */
    fun paramLines(
        params: Map<ReportParam, ReportParamValue>,
        cashierLabel: String = "",
    ): List<String> =
        params.map { (param, value) ->
            val label = if (param == ReportParam.USER) cashierLabel else param.labelAr
            label + ": " + value.label
        }

    /** اسم ملف آمن من عنوان التقرير: بلا رموز ممنوعة في أسماء الملفات، مع ختم وقت واحتياطي إن كان العنوان فارغًا. */
    fun fileName(
        title: String,
        extension: String,
        stamp: String,
    ): String {
        val base =
            title
                .replace(UNSAFE_FILE_CHARS, "_")
                .trim('_')
                .take(60)
                .trim('_')
        val safe = if (base.isEmpty()) "report" else base
        return safe + "_" + stamp + "." + extension
    }

    /** جدول بيانات الرسم البياني (الفترة × السلاسل) كي يُصدَّر الرسم كأرقام في النص وCSV والطباعة. */
    fun chartTable(chart: ReportChart): ReportTable {
        val columns =
            listOf(ReportColumn("الفترة", 1.2f)) +
                chart.series.map { ReportColumn(it.name, 1f, ReportColumnAlign.END) }
        val rows =
            chart.labels.mapIndexed { index, label ->
                ReportTableRow(listOf(label) + chart.series.map { Money.format(it.values.getOrNull(index) ?: 0L) })
            }
        return ReportTable(title = "بيانات الرسم البياني", columns = columns, rows = rows)
    }

    /** يقتطع الصفوف الزائدة للطباعة الحرارية ويضيف ملاحظة بذلك؛ صف الإجماليات يبقى للتقرير الكامل. */
    fun limitRows(
        table: ReportTable,
        maxRows: Int = THERMAL_MAX_ROWS,
    ): ReportTable {
        if (table.rows.size <= maxRows) return table
        val note =
            "تم الاكتفاء بأول " + maxRows + " صف من " + table.rows.size +
                " في الطباعة الحرارية؛ استخدم PDF أو CSV للتقرير الكامل."
        return table.copy(rows = table.rows.take(maxRows), notes = table.notes + note)
    }

    /** ورق 58mm (384 نقطة) يتّسع لـ3 أعمدة، وورق 80mm لـ4؛ ما فوق ذلك يُطبع بطاقات مكدّسة. */
    fun thermalLayout(
        columnCount: Int,
        widthPx: Int,
    ): ReportThermalLayout = if (PrintTemplates.isWideForThermal(columnCount, widthPx)) ReportThermalLayout.STACKED else ReportThermalLayout.TABLE

    // ---------------------------------------------------------------- نص (مشاركة)

    fun toText(
        table: ReportTable,
        meta: ReportExportMeta,
    ): String {
        val sb = StringBuilder()
        sb.appendLine(meta.storeName)
        if (meta.branchName.isNotBlank()) sb.appendLine(meta.branchName)
        if (meta.taxNumber.isNotBlank()) sb.appendLine("الرقم الضريبي: " + meta.taxNumber)
        sb.appendLine(table.title)
        sb.appendLine(meta.periodText)
        meta.paramLines.forEach { sb.appendLine(it) }
        sb.appendLine("تاريخ الإصدار: " + meta.generatedAt)
        sb.appendLine(SEPARATOR)
        if (table.summary.isNotEmpty()) {
            table.summary.forEach { sb.appendLine(it.label + ": " + it.value) }
            sb.appendLine(SEPARATOR)
        }
        appendTableText(sb, table)
        table.chart?.let { chart ->
            sb.appendLine(SEPARATOR)
            sb.appendLine("بيانات الرسم البياني")
            appendTableText(sb, chartTable(chart))
        }
        if (table.notes.isNotEmpty()) {
            sb.appendLine(SEPARATOR)
            table.notes.forEach { sb.appendLine("- " + it) }
        }
        return sb.toString().trimEnd()
    }

    private fun appendTableText(
        sb: StringBuilder,
        table: ReportTable,
    ) {
        if (table.columns.isEmpty()) {
            if (table.summary.isEmpty() && table.chart == null) sb.appendLine(table.emptyMessage)
            return
        }
        sb.appendLine(table.columns.joinToString(" | ") { it.title })
        if (table.rows.isEmpty()) sb.appendLine(table.emptyMessage)
        table.rows.forEach { sb.appendLine(it.cells.joinToString(" | ").trimEnd(' ', '|')) }
        table.totals?.let { sb.appendLine(it.cells.joinToString(" | ").trimEnd(' ', '|')) }
    }

    // ---------------------------------------------------------------- CSV (Excel)

    /** UTF-8 مع BOM (كي يفتح Excel العربي سليمًا) وفواصل أسطر CRLF. الأرقام بلا فواصل آلاف لأن Money.format لا يضيفها. */
    fun toCsv(
        table: ReportTable,
        meta: ReportExportMeta,
    ): String {
        val sb = StringBuilder()
        sb.append(UTF8_BOM)
        sb.append(csvLine(listOf(meta.storeName)))
        if (meta.branchName.isNotBlank()) sb.append(csvLine(listOf(meta.branchName)))
        if (meta.taxNumber.isNotBlank()) sb.append(csvLine(listOf("الرقم الضريبي", meta.taxNumber)))
        sb.append(csvLine(listOf(table.title)))
        sb.append(csvLine(listOf(meta.periodText)))
        meta.paramLines.forEach { sb.append(csvLine(listOf(it))) }
        sb.append(csvLine(listOf("تاريخ الإصدار", meta.generatedAt)))
        if (table.summary.isNotEmpty()) {
            sb.append(csvLine(emptyList()))
            table.summary.forEach { sb.append(csvLine(listOf(it.label, it.value))) }
        }
        appendTableCsv(sb, table)
        table.chart?.let { chart ->
            sb.append(csvLine(emptyList()))
            sb.append(csvLine(listOf("بيانات الرسم البياني")))
            appendTableCsv(sb, chartTable(chart))
        }
        if (table.notes.isNotEmpty()) {
            sb.append(csvLine(emptyList()))
            table.notes.forEach { sb.append(csvLine(listOf(it))) }
        }
        return sb.toString()
    }

    private fun appendTableCsv(
        sb: StringBuilder,
        table: ReportTable,
    ) {
        if (table.columns.isEmpty()) return
        sb.append(csvLine(emptyList()))
        sb.append(csvLine(table.columns.map { it.title }))
        table.rows.forEach { sb.append(csvLine(it.cells)) }
        table.totals?.let { sb.append(csvLine(it.cells)) }
    }

    private fun csvLine(cells: List<String>): String = cells.joinToString(",") { csvCell(it) } + "\r\n"

    internal fun csvCell(raw: String): String {
        var s = raw.replace("\r", " ").replace("\n", " ")
        s = neutralizeFormula(s)
        if (s.contains(',') || s.contains('"') || s.contains(';')) {
            s = "\"" + s.replace("\"", "\"\"") + "\""
        }
        return s
    }

    /**
     * حماية من حقن الصيغ في Excel: خلية نصية تبدأ بـ = أو @ أو + أو - (وليست رقمًا) تُسبق بفاصلة عليا كي لا تُنفَّذ كصيغة.
     * الأرقام السالبة (مثل -5.00) تبقى كما هي.
     */
    internal fun neutralizeFormula(s: String): String {
        if (s.isEmpty()) return s
        val first = s[0]
        val risky =
            first == '=' || first == '@' || first == '\t' ||
                ((first == '+' || first == '-') && s.length > 1 && !NUMBER_LIKE.matches(s))
        return if (risky) "'" + s else s
    }
}
