package com.moamen.pos.ui.screens.reports

internal const val TOTAL_LABEL = "الإجمالي"
internal const val NONE_LABEL = "—"
internal const val BALANCE_NOTE = "الرصيد الموجب = على العميل (دين)، والسالب = له."

internal fun customerNotFound(def: ReportDef): ReportTable =
    ReportTable(
        title = def.titleAr,
        notes = listOf("العميل المختار غير موجود."),
        emptyMessage = "العميل غير موجود",
    )

internal fun limitNotes(
    def: ReportDef,
    notes: MutableList<String>,
): MutableList<String> {
    def.limitationAr?.let { notes.add("قيد البيانات: $it") }
    return notes
}
