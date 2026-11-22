package com.moamen.pos.ui.screens.reports

import com.moamen.pos.R
import com.moamen.pos.data.model.StockItem
import com.moamen.pos.data.model.StockMovement
import com.moamen.pos.data.model.WasteRow
import com.moamen.pos.util.Money
import com.moamen.pos.util.Qty

/*
 * خطة محطات الطباعة — المرحلة 8: مستندات حركة المخزون (إذن إضافة وصرف وتسوية وهالك، سجل الهالك، كشف الأرصدة والنواقص).
 * بنفس أسلوب [WarehouseDocuments]: جداول [ReportTable] نقية بنصوص من [WarehouseDocText].
 */

/** نوع إذن المخزن حسب الحركة. */
enum class VoucherKind { RECEIPT, ISSUE, ADJUSTMENT, WASTE }

object StockDocuments {
    private const val TYPE_WASTE = "WASTE"
    private const val TYPE_ADJUSTMENT = "ADJUSTMENT"

    // ---------------------------------------------------------------- 8.3 إذن حركة وهالك

    /** إذن إضافة لو الحركة زيادة، وصرف لو نقص، وتسوية للجرد، وهالك للهالك. */
    fun voucherKind(
        type: String,
        qtyDelta: Long,
    ): VoucherKind =
        when {
            type == TYPE_WASTE -> VoucherKind.WASTE
            type == TYPE_ADJUSTMENT -> VoucherKind.ADJUSTMENT
            qtyDelta >= 0L -> VoucherKind.RECEIPT
            else -> VoucherKind.ISSUE
        }

    fun stockVoucher(
        movement: StockMovement,
        itemName: String,
        unit: String,
        text: WarehouseDocText,
        currency: String,
        formatDate: (Long) -> String = WarehouseDocuments::defaultDate,
    ): ReportTable {
        val titleRes =
            when (voucherKind(movement.type, movement.qtyDelta)) {
                VoucherKind.RECEIPT -> R.string.wh_doc_voucher_receipt
                VoucherKind.ISSUE -> R.string.wh_doc_voucher_issue
                VoucherKind.ADJUSTMENT -> R.string.wh_doc_voucher_adjust
                VoucherKind.WASTE -> R.string.wh_doc_voucher_waste
            }
        val columns =
            listOf(
                ReportColumn(text.t(R.string.wh_col_item), 2f),
                ReportColumn(text.t(R.string.wh_col_qty), 1f, ReportColumnAlign.END),
                ReportColumn(text.t(R.string.wh_col_unit_cost), 1f, ReportColumnAlign.END),
                ReportColumn(text.t(R.string.wh_col_value), 1f, ReportColumnAlign.END),
                ReportColumn(text.t(R.string.wh_col_balance), 1f, ReportColumnAlign.END),
            )
        val value = Money.costForQty(kotlin.math.abs(movement.qtyDelta), movement.unitCostMilli)
        val sign = if (movement.qtyDelta > 0L) "+" else ""
        val row =
            ReportTableRow(
                listOf(
                    itemName,
                    sign + Qty.format(movement.qtyDelta, unit),
                    Money.formatCost(movement.unitCostMilli),
                    Money.format(value),
                    Qty.format(movement.balanceAfter, unit),
                ),
            )
        val summary =
            buildList {
                add(ReportSummaryLine(text.t(R.string.wh_lbl_movement_type), movementTypeLabel(movement.type, text)))
                add(ReportSummaryLine(text.t(R.string.wh_lbl_date), formatDate(movement.createdAt)))
                add(ReportSummaryLine(text.t(R.string.wh_lbl_total), Money.format(value, true, currency)))
                if (movement.note.isNotBlank()) add(ReportSummaryLine(text.t(R.string.wh_lbl_note), movement.note))
            }
        return ReportTable(title = text.t(titleRes), columns = columns, rows = listOf(row), summary = summary)
    }

    fun wasteLog(
        rows: List<WasteRow>,
        text: WarehouseDocText,
        currency: String,
        formatDate: (Long) -> String = WarehouseDocuments::defaultDate,
    ): ReportTable {
        val columns =
            listOf(
                ReportColumn(text.t(R.string.wh_col_date), 2f),
                ReportColumn(text.t(R.string.wh_col_item), 2f),
                ReportColumn(text.t(R.string.wh_col_qty), 1f, ReportColumnAlign.END),
                ReportColumn(text.t(R.string.wh_col_cost), 1f, ReportColumnAlign.END),
            )
        val total = rows.sumOf { it.costQirsh }
        return ReportTable(
            title = text.t(R.string.wh_doc_waste_log),
            columns = columns,
            rows =
                rows.map { row ->
                    val cells = listOf(formatDate(row.createdAt), row.itemName, Qty.format(row.qty, row.unit), Money.format(row.costQirsh))
                    ReportTableRow(cells)
                },
            totals = WarehouseDocuments.totalsRow(columns.size, text.t(R.string.wh_col_total), Money.format(total)),
            summary =
                listOf(
                    ReportSummaryLine(text.t(R.string.wh_lbl_records_count), rows.size.toString()),
                    ReportSummaryLine(text.t(R.string.wh_lbl_waste_cost), Money.format(total, true, currency)),
                ),
            emptyMessage = text.t(R.string.wh_empty_waste),
        )
    }

    // ---------------------------------------------------------------- 8.4 أرصدة ونواقص

    fun stockBalances(
        items: List<StockItem>,
        text: WarehouseDocText,
        currency: String,
    ): ReportTable {
        val columns =
            listOf(
                ReportColumn(text.t(R.string.wh_col_item), 2f),
                ReportColumn(text.t(R.string.wh_col_qty), 1f, ReportColumnAlign.END),
                ReportColumn(text.t(R.string.wh_col_unit_cost), 1f, ReportColumnAlign.END),
                ReportColumn(text.t(R.string.wh_col_value), 1f, ReportColumnAlign.END),
            )
        val sorted = items.sortedBy { it.name }
        val values = sorted.map { Money.costForQty(it.stockQuantity.coerceAtLeast(0L), it.costPerUnitMilli) }
        val total = values.sum()
        return ReportTable(
            title = text.t(R.string.wh_doc_balances),
            columns = columns,
            rows =
                sorted.mapIndexed { index, item ->
                    val cells =
                        listOf(
                            item.name,
                            Qty.format(item.stockQuantity, item.unit),
                            Money.formatCost(item.costPerUnitMilli),
                            Money.format(values[index]),
                        )
                    ReportTableRow(cells)
                },
            totals = WarehouseDocuments.totalsRow(columns.size, text.t(R.string.wh_col_total), Money.format(total)),
            summary =
                listOf(
                    ReportSummaryLine(text.t(R.string.wh_lbl_items_count), sorted.size.toString()),
                    ReportSummaryLine(text.t(R.string.wh_lbl_stock_value), Money.format(total, true, currency)),
                ),
            emptyMessage = text.t(R.string.wh_empty_items),
        )
    }

    /** النواقص مرتبة بالأكبر عجزاً أولاً. المطلوب = حد الأمان ناقص الرصيد (صفر لو الرصيد أعلى). */
    fun shortages(
        items: List<StockItem>,
        text: WarehouseDocText,
    ): ReportTable {
        val columns =
            listOf(
                ReportColumn(text.t(R.string.wh_col_item), 2f),
                ReportColumn(text.t(R.string.wh_col_current), 1f, ReportColumnAlign.END),
                ReportColumn(text.t(R.string.wh_col_min), 1f, ReportColumnAlign.END),
                ReportColumn(text.t(R.string.wh_col_needed), 1f, ReportColumnAlign.END),
            )
        val sorted = items.sortedWith(compareByDescending<StockItem> { neededOf(it) }.thenBy { it.name })
        return ReportTable(
            title = text.t(R.string.wh_doc_shortages),
            columns = columns,
            rows =
                sorted.map { item ->
                    val cells =
                        listOf(
                            item.name,
                            Qty.format(item.stockQuantity, item.unit),
                            Qty.format(item.minStockAlert, item.unit),
                            Qty.format(neededOf(item), item.unit),
                        )
                    ReportTableRow(cells)
                },
            summary = listOf(ReportSummaryLine(text.t(R.string.wh_lbl_items_count), sorted.size.toString())),
            emptyMessage = text.t(R.string.wh_empty_shortages),
        )
    }

    private fun neededOf(item: StockItem): Long = (item.minStockAlert - item.stockQuantity).coerceAtLeast(0L)

    /** اسم نوع الحركة؛ نوع مش معروف بيتعرض بقيمته. */
    fun movementTypeLabel(
        type: String,
        text: WarehouseDocText,
    ): String =
        when (type) {
            "OPENING" -> text.t(R.string.wh_move_opening)
            "PURCHASE" -> text.t(R.string.wh_move_purchase)
            "SALE" -> text.t(R.string.wh_move_sale)
            "RETURN" -> text.t(R.string.wh_move_return)
            "CANCEL" -> text.t(R.string.wh_move_cancel)
            TYPE_ADJUSTMENT -> text.t(R.string.wh_move_adjustment)
            TYPE_WASTE -> text.t(R.string.wh_move_waste)
            "PURCHASE_RETURN" -> text.t(R.string.wh_move_purchase_return)
            else -> type
        }
}
