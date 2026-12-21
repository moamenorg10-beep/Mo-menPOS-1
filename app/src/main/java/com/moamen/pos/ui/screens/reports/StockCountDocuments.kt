package com.moamen.pos.ui.screens.reports

import com.moamen.pos.R
import com.moamen.pos.data.model.StockCount
import com.moamen.pos.data.model.StockCountLine
import com.moamen.pos.data.model.StockCountStatus
import com.moamen.pos.data.repository.ReorderGroup
import com.moamen.pos.util.Money
import com.moamen.pos.util.Qty

/*
 * مستندات الجرد وإعادة الطلب (المرحلة 5). كلها [ReportTable] تمر على محطة «مستندات المخزن» كبقية مستندات المرحلة 8،
 * والنصوص من strings.xml عبر [WarehouseDocText]، والدوال نقية فتُختبر بلا Android.
 */
object StockCountDocuments {
    private const val DASH = "-"

    /**
     * مستند الجرد. [expected] المتوقع لكل صنف (للمسودة يُحسب حياً، وللمعتمد هو المثبّت في السطر).
     * [showCost] = false يُخفي قيمة الفروق عمن لا يملك صلاحية رؤية التكلفة.
     */
    fun stockCount(
        count: StockCount,
        lines: List<StockCountLine>,
        expected: Map<Long, Long>,
        text: WarehouseDocText,
        currency: String,
        showCost: Boolean,
        formatDate: (Long) -> String = WarehouseDocuments::defaultDate,
    ): ReportTable {
        val sorted = lines.sortedBy { it.itemName }
        val diffs = sorted.map { line -> line.actualQty?.let { it - (expected[line.itemId] ?: line.expectedQty) } }
        val values = sorted.mapIndexed { i, line -> diffs[i]?.let { Money.costForQty(it, line.unitCostMilli) } ?: 0L }
        val columns =
            buildList {
                add(ReportColumn(text.t(R.string.wh_col_item), 2f))
                add(ReportColumn(text.t(R.string.sc_col_expected), 1f, ReportColumnAlign.END))
                add(ReportColumn(text.t(R.string.sc_col_counted), 1f, ReportColumnAlign.END))
                add(ReportColumn(text.t(R.string.sc_col_diff), 1f, ReportColumnAlign.END))
                if (showCost) add(ReportColumn(text.t(R.string.sc_col_diff_value), 1f, ReportColumnAlign.END))
            }
        val rows =
            sorted.mapIndexed { i, line ->
                val before = expected[line.itemId] ?: line.expectedQty
                val cells =
                    buildList {
                        add(line.itemName)
                        add(Qty.format(before, line.unit))
                        add(line.actualQty?.let { Qty.format(it, line.unit) } ?: DASH)
                        add(diffs[i]?.let(::signed) ?: DASH)
                        if (showCost) add(if (diffs[i] == null) DASH else Money.format(values[i]))
                    }
                ReportTableRow(cells, isEmphasized = (diffs[i] ?: 0L) != 0L)
            }
        val counted = sorted.count { it.actualQty != null }
        val status =
            text.t(if (count.status == StockCountStatus.APPROVED) R.string.sc_status_approved else R.string.sc_status_draft)
        return ReportTable(
            title = text.t(R.string.sc_doc_title, count.countNumber),
            columns = columns,
            rows = rows,
            totals =
                if (showCost) {
                    val cells = List(columns.size) { "" }.toMutableList()
                    cells[0] = text.t(R.string.wh_col_total)
                    cells[columns.size - 1] = Money.format(values.sum())
                    ReportTableRow(cells, isEmphasized = true)
                } else {
                    null
                },
            summary =
                buildList {
                    add(ReportSummaryLine(text.t(R.string.sc_lbl_date), formatDate(count.countDate)))
                    add(ReportSummaryLine(text.t(R.string.sc_lbl_status), status))
                    add(ReportSummaryLine(text.t(R.string.sc_lbl_lines), sorted.size.toString()))
                    add(ReportSummaryLine(text.t(R.string.sc_lbl_counted), counted.toString()))
                    add(ReportSummaryLine(text.t(R.string.sc_lbl_uncounted), (sorted.size - counted).toString()))
                    if (showCost) add(ReportSummaryLine(text.t(R.string.sc_lbl_net_value), Money.format(values.sum(), true, currency)))
                },
            notes = if (count.note.isNotBlank()) listOf(text.t(R.string.wh_note_text, count.note)) else emptyList(),
            emptyMessage = text.t(R.string.wh_empty_items),
        ).let { table ->
            if (count.status == StockCountStatus.DRAFT) table.copy(notes = table.notes + text.t(R.string.sc_note_draft)) else table
        }
    }

    /** طلب شراء مقترح لمورد واحد (أو «بلا مورد»): المطلوب = المفضّلة − الرصيد. */
    fun reorder(
        group: ReorderGroup,
        text: WarehouseDocText,
    ): ReportTable {
        val columns =
            listOf(
                ReportColumn(text.t(R.string.wh_col_item), 2f),
                ReportColumn(text.t(R.string.ro_col_balance), 1f, ReportColumnAlign.END),
                ReportColumn(text.t(R.string.ro_col_preferred), 1f, ReportColumnAlign.END),
                ReportColumn(text.t(R.string.ro_col_required), 1f, ReportColumnAlign.END),
            )
        val entries = group.entries.sortedBy { it.item.name }
        val supplierName = group.supplier?.name ?: text.t(R.string.ro_no_supplier)
        return ReportTable(
            title =
                if (group.supplier == null) {
                    text.t(R.string.ro_doc_title)
                } else {
                    text.t(R.string.ro_doc_title_supplier, supplierName)
                },
            columns = columns,
            rows =
                entries.map {
                    ReportTableRow(
                        listOf(
                            it.item.name,
                            Qty.format(it.item.stockQuantity, it.item.unit),
                            Qty.format(it.item.preferredQty, it.item.unit),
                            Qty.format(it.required, it.item.unit),
                        ),
                    )
                },
            summary =
                listOf(
                    ReportSummaryLine(text.t(R.string.wh_lbl_supplier), supplierName),
                    ReportSummaryLine(text.t(R.string.wh_lbl_items_count), entries.size.toString()),
                ),
            emptyMessage = text.t(R.string.ro_empty),
        )
    }

    private fun signed(delta: Long): String = (if (delta > 0L) "+" else "") + Qty.format(delta)
}
