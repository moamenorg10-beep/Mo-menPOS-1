package com.moamen.pos.ui.screens.reports

import com.moamen.pos.R
import com.moamen.pos.data.model.StockCount
import com.moamen.pos.data.model.StockCountLine
import com.moamen.pos.data.model.StockCountStatus
import com.moamen.pos.data.repository.ReorderGroup
import com.moamen.pos.util.Money
import com.moamen.pos.util.Qty

data class StockCountSheet(
    val count: StockCount,
    val lines: List<StockCountLine>,
    val expected: Map<Long, Long>,
) {
    fun expectedFor(line: StockCountLine): Long = expected[line.itemId] ?: line.expectedQty
}

data class StockCountDocOptions(
    val currency: String,
    val showCost: Boolean,
    val formatDate: (Long) -> String = WarehouseDocuments::defaultDate,
)

/**
 * مستندات الجرد وإعادة الطلب (المرحلة 5). كلها [ReportTable] تمر على محطة «مستندات المخزن» كبقية مستندات المرحلة 8،
 * والنصوص من strings.xml عبر [WarehouseDocText]، والدوال نقية فتُختبر بلا Android.
 */
object StockCountDocuments {
    private const val DASH = "-"

    /**
     * مستند الجرد. المتوقع في [StockCountSheet.expected] لكل صنف (للمسودة يُحسب حياً، وللمعتمد هو المثبّت في السطر).
     * [StockCountDocOptions.showCost] = false يُخفي قيمة الفروق عمن لا يملك صلاحية رؤية التكلفة.
     */
    fun stockCount(
        sheet: StockCountSheet,
        text: WarehouseDocText,
        options: StockCountDocOptions,
    ): ReportTable {
        val count = sheet.count
        val sorted = sheet.lines.sortedBy { it.itemName }
        val diffs = sorted.map { line -> line.actualQty?.let { it - sheet.expectedFor(line) } }
        val values = sorted.mapIndexed { i, line -> diffs[i]?.let { Money.costForQty(it, line.unitCostMilli) } ?: 0L }
        val columns = countColumns(text, options.showCost)
        val rows =
            sorted.mapIndexed { i, line ->
                countRow(line, sheet.expectedFor(line), diffs[i], values[i].takeIf { options.showCost })
            }
        val draftNote = if (count.status == StockCountStatus.DRAFT) listOf(text.t(R.string.sc_note_draft)) else emptyList()
        val userNote = if (count.note.isNotBlank()) listOf(text.t(R.string.wh_note_text, count.note)) else emptyList()
        return ReportTable(
            title = text.t(R.string.sc_doc_title, count.countNumber),
            columns = columns,
            rows = rows,
            totals = if (options.showCost) totalsRow(text, columns.size, values.sum()) else null,
            summary = countSummary(count, sorted, values.sum(), text, options),
            notes = userNote + draftNote,
            emptyMessage = text.t(R.string.wh_empty_items),
        )
    }

    private fun countColumns(
        text: WarehouseDocText,
        showCost: Boolean,
    ): List<ReportColumn> =
        buildList {
            add(ReportColumn(text.t(R.string.wh_col_item), 2f))
            add(ReportColumn(text.t(R.string.sc_col_expected), 1f, ReportColumnAlign.END))
            add(ReportColumn(text.t(R.string.sc_col_counted), 1f, ReportColumnAlign.END))
            add(ReportColumn(text.t(R.string.sc_col_diff), 1f, ReportColumnAlign.END))
            if (showCost) add(ReportColumn(text.t(R.string.sc_col_diff_value), 1f, ReportColumnAlign.END))
        }

    /** [value] = null يعني أن عمود القيمة مخفي. */
    private fun countRow(
        line: StockCountLine,
        before: Long,
        diff: Long?,
        value: Long?,
    ): ReportTableRow {
        val cells =
            buildList {
                add(line.itemName)
                add(Qty.format(before, line.unit))
                add(line.actualQty?.let { Qty.format(it, line.unit) } ?: DASH)
                add(diff?.let(::signed) ?: DASH)
                if (value != null) add(if (diff == null) DASH else Money.format(value))
            }
        return ReportTableRow(cells, isEmphasized = (diff ?: 0L) != 0L)
    }

    private fun totalsRow(
        text: WarehouseDocText,
        columnCount: Int,
        total: Long,
    ): ReportTableRow {
        val cells = MutableList(columnCount) { "" }
        cells[0] = text.t(R.string.wh_col_total)
        cells[columnCount - 1] = Money.format(total)
        return ReportTableRow(cells, isEmphasized = true)
    }

    private fun countSummary(
        count: StockCount,
        lines: List<StockCountLine>,
        netValue: Long,
        text: WarehouseDocText,
        options: StockCountDocOptions,
    ): List<ReportSummaryLine> {
        val counted = lines.count { it.actualQty != null }
        val status =
            text.t(if (count.status == StockCountStatus.APPROVED) R.string.sc_status_approved else R.string.sc_status_draft)
        return buildList {
            add(ReportSummaryLine(text.t(R.string.sc_lbl_date), options.formatDate(count.countDate)))
            add(ReportSummaryLine(text.t(R.string.sc_lbl_status), status))
            add(ReportSummaryLine(text.t(R.string.sc_lbl_lines), lines.size.toString()))
            add(ReportSummaryLine(text.t(R.string.sc_lbl_counted), counted.toString()))
            add(ReportSummaryLine(text.t(R.string.sc_lbl_uncounted), (lines.size - counted).toString()))
            if (options.showCost) {
                add(ReportSummaryLine(text.t(R.string.sc_lbl_net_value), Money.format(netValue, true, options.currency)))
            }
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
