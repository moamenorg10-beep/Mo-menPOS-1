package com.moamen.pos.ui.screens.reports

/*
 * خطة صفحة الاستعلامات — المرحلة 1: نموذج النتيجة الموحّد.
 * كل Builder (يُكتب في مراحله) يُرجع [ReportTable]؛ يعرضه Viewer واحد ([ReportViewerScreen]) ويصدّره Exporter واحد (المرحلة 8).
 * المبالغ هنا نصوص جاهزة للعرض: التنسيق يتم عند البناء عبر Money.format فقط، لا هنا.
 */

enum class ReportColumnAlign { START, CENTER, END }

data class ReportColumn(
    val title: String,
    /** وزن عرض العمود النسبي داخل الصف. */
    val weight: Float = 1f,
    val align: ReportColumnAlign = ReportColumnAlign.START,
)

data class ReportTableRow(
    val cells: List<String>,
    val isEmphasized: Boolean = false,
)

/** سطر في الملخص الرأسي (اسم + قيمة) أعلى الجدول. */
data class ReportSummaryLine(
    val label: String,
    val value: String,
)

/**
 * سلسلة في الرسم البياني: [values] بالقرش، واحدة لكل تسمية في [ReportChart.labels].
 * [asLine] = true ترسمها كخط (مثل صافي الحركة)، وإلا أعمدة متجاورة. [colorArgb] لون ARGB.
 */
data class ReportChartSeries(
    val name: String,
    val colorArgb: Long,
    val values: List<Long>,
    val asLine: Boolean = false,
)

/** رسم بياني بسيط (المرحلة 2): [labels] على المحور الأفقي، و[series] قيمها بالقرش. يرسمه ReportChartView بـ Canvas. */
data class ReportChart(
    val labels: List<String>,
    val series: List<ReportChartSeries>,
) {
    /** صحيح إن طابق طول كل سلسلة عدد التسميات (يستخدمه اختبار المُنشئ). */
    val isWellFormed: Boolean get() = series.all { it.values.size == labels.size }
}

data class ReportTable(
    val title: String,
    val columns: List<ReportColumn> = emptyList(),
    val rows: List<ReportTableRow> = emptyList(),
    /** صف الإجماليات أسفل الجدول (اختياري). */
    val totals: ReportTableRow? = null,
    val summary: List<ReportSummaryLine> = emptyList(),
    /** ملاحظات تُعرض أسفل التقرير (قيود البيانات، تنبيه ضريبة المشتريات...). */
    val notes: List<String> = emptyList(),
    val emptyMessage: String = "لا توجد بيانات في الفترة المحددة",
    /** رسم بياني يُعرض أسفل الملخص وفوق الجدول (اختياري). */
    val chart: ReportChart? = null,
    /** صحيح لجداول الانتظار والخطأ والمؤقت: لا تُصدَّر ولا تُطبع (المرحلة 8). */
    val isPlaceholder: Boolean = false,
) {
    /** صحيح إن طابقت كل الصفوف والإجماليات عدد الأعمدة (يستخدمه اختبار كل Builder). */
    val isWellFormed: Boolean
        get() =
            columns.isEmpty() ||
                (rows.all { it.cells.size == columns.size } && (totals?.cells?.size ?: columns.size) == columns.size)

    /** جدول بلا أعمدة ولا صفوف ولا ملخص: يعرض الـ Viewer رسالة [emptyMessage] أو الملاحظات فقط. */
    val hasNoContent: Boolean
        get() = columns.isEmpty() && rows.isEmpty() && summary.isEmpty() && chart == null
}

object ReportTables {
    /** جدول انتظار يظهر لحظة تحميل بيانات التقرير. */
    fun loading(def: ReportDef): ReportTable = ReportTable(title = def.titleAr, emptyMessage = "جارٍ تحميل التقرير…", isPlaceholder = true)

    /** جدول خطأ يظهر إن تعذّر بناء التقرير (بدل أن تتعطل الشاشة). */
    fun failed(
        def: ReportDef,
        reason: String?,
    ): ReportTable =
        ReportTable(
            title = def.titleAr,
            notes = listOf("تعذّر بناء التقرير" + (reason?.takeIf { it.isNotBlank() }?.let { ": $it" } ?: ".")),
            emptyMessage = "تعذّر بناء التقرير",
            isPlaceholder = true,
        )

    /**
     * جدول مؤقت للصفوف التي لم يُبنَ تقريرها بعد: عنوان الصف + ملاحظة بمرحلة التنفيذ + قيد البيانات إن وُجد.
     * يزول الصف من هذا المسار حين يُسجَّل له Builder في مرحلته.
     */
    fun pending(def: ReportDef): ReportTable {
        val notes = mutableListOf("هذا التقرير غير مفعّل بعد، ويُنفَّذ في المرحلة ${def.phase} من خطة صفحة الاستعلامات.")
        def.limitationAr?.let { notes.add("قيد البيانات: $it") }
        return ReportTable(
            title = def.titleAr,
            notes = notes,
            emptyMessage = "لا توجد بيانات لعرضها بعد",
            isPlaceholder = true,
        )
    }
}
