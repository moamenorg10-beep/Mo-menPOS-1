package com.moamen.pos.ui.screens.reports

import android.content.Context
import androidx.annotation.StringRes
import com.moamen.pos.R
import com.moamen.pos.data.model.PurchaseInvoice
import com.moamen.pos.data.model.PurchaseItem
import com.moamen.pos.data.model.PurchasePaymentStatus
import com.moamen.pos.data.model.PurchasePaymentType
import com.moamen.pos.data.model.PurchaseReturnItem
import com.moamen.pos.data.model.PurchaseReturnTransaction
import com.moamen.pos.util.AppDateFormatter
import com.moamen.pos.util.Money
import com.moamen.pos.util.Qty
import java.util.Date
import java.util.Locale

/*
 * خطة محطات الطباعة — المرحلة 8: مستندات المخزن.
 * كل مستند بيتبني كـ [ReportTable] (نفس نموذج التقارير)، فيعدّي على القالبين الموجودين من غير رسم جديد:
 * المضغوط للحراري 58 و80 (صورة Raster أو بطاقات مكدّسة) والكامل لـ A4 (PDF). الإرسال في [ReportPrinting].
 * كل النصوص من strings.xml عن طريق [WarehouseDocText]، والدوال هنا نقية (من غير Android غير الموارد).
 * فاتورة الشراء ومرتجعها هنا، وإذن الحركة والهالك والأرصدة والنواقص في [StockDocuments].
 */

/** مصدر نصوص المستندات: بياخد معرّف المورد وعوامله ويرجّع النص. الاختبارات بتديه بديل بسيط من غير Resources. */
class WarehouseDocText(
    private val resolver: (Int, List<Any>) -> String,
) {
    fun t(
        @StringRes id: Int,
        vararg args: Any,
    ): String = resolver(id, args.toList())

    companion object {
        fun of(context: Context): WarehouseDocText = WarehouseDocText { id, args -> context.getString(id, *args.toTypedArray()) }
    }
}

object WarehouseDocuments {
    private const val TOTAL_COLUMN = 3
    private const val DASH = "-"
    private const val REFUND_CASH = "CASH"

    /** صيغة التاريخ والوقت في المستندات. */
    fun defaultDate(millis: Long): String = AppDateFormatter("yyyy-MM-dd HH:mm", Locale.US).format(Date(millis))

    // ---------------------------------------------------------------- 8.1 فاتورة شراء

    fun purchaseInvoice(
        invoice: PurchaseInvoice,
        items: List<PurchaseItem>,
        text: WarehouseDocText,
        currency: String,
        formatDate: (Long) -> String = ::defaultDate,
    ): ReportTable {
        val withBatch = items.any { it.batchNumber.isNotBlank() || it.expiryDate.isNotBlank() }
        val batchColumns = listOf(ReportColumn(text.t(R.string.wh_col_batch)), ReportColumn(text.t(R.string.wh_col_expiry)))
        val columns = lineColumns(text) + if (withBatch) batchColumns else emptyList()
        val rows =
            items.map { item ->
                val base = lineCells(item.itemName, item.quantity, item.unit, item.unitCostMilli, item.totalCost)
                ReportTableRow(if (withBatch) base + item.batchNumber.ifBlank { DASH } + item.expiryDate.ifBlank { DASH } else base)
            }
        val notes =
            buildList {
                if (invoice.paymentStatus == PurchasePaymentStatus.CANCELLED) {
                    add(text.t(R.string.wh_note_cancelled, invoice.cancelReason.orEmpty().ifBlank { DASH }))
                }
                if (invoice.notes.isNotBlank()) add(text.t(R.string.wh_note_text, invoice.notes))
            }
        return ReportTable(
            title = text.t(R.string.wh_doc_purchase_invoice, invoice.invoiceNumber),
            columns = columns,
            rows = rows,
            totals = totalsRow(columns.size, text.t(R.string.wh_col_total), Money.format(invoice.totalAmount)),
            summary = invoiceSummary(invoice, text, currency, formatDate),
            notes = notes,
            emptyMessage = text.t(R.string.wh_empty_items),
        )
    }

    private fun invoiceSummary(
        invoice: PurchaseInvoice,
        text: WarehouseDocText,
        currency: String,
        formatDate: (Long) -> String,
    ): List<ReportSummaryLine> {
        val remaining = (invoice.totalAmount - invoice.paidAmount).coerceAtLeast(0L)
        return buildList {
            add(ReportSummaryLine(text.t(R.string.wh_lbl_supplier), invoice.supplierName))
            add(ReportSummaryLine(text.t(R.string.wh_lbl_date), formatDate(invoice.createdAt)))
            add(ReportSummaryLine(text.t(R.string.wh_lbl_payment_type), paymentTypeLabel(invoice.paymentType, text)))
            add(ReportSummaryLine(text.t(R.string.wh_lbl_payment_status), paymentStatusLabel(invoice.paymentStatus, text)))
            add(ReportSummaryLine(text.t(R.string.wh_lbl_total), Money.format(invoice.totalAmount, true, currency)))
            add(ReportSummaryLine(text.t(R.string.wh_lbl_paid), Money.format(invoice.paidAmount, true, currency)))
            if (remaining > 0L) add(ReportSummaryLine(text.t(R.string.wh_lbl_remaining), Money.format(remaining, true, currency)))
        }
    }

    // ---------------------------------------------------------------- 8.2 مرتجع شراء

    fun purchaseReturn(
        header: PurchaseReturnTransaction,
        items: List<PurchaseReturnItem>,
        text: WarehouseDocText,
        currency: String,
        formatDate: (Long) -> String = ::defaultDate,
    ): ReportTable {
        val withBatch = items.any { it.batchNumber.isNotBlank() }
        val columns = lineColumns(text) + if (withBatch) listOf(ReportColumn(text.t(R.string.wh_col_batch))) else emptyList()
        val rows =
            items.map { item ->
                val base = lineCells(item.itemName, item.quantity, item.unit, item.unitCostMilli, item.totalCost)
                ReportTableRow(if (withBatch) base + item.batchNumber.ifBlank { DASH } else base)
            }
        val isCash = header.refundMethod.equals(REFUND_CASH, ignoreCase = true)
        val refund = text.t(if (isCash) R.string.wh_refund_cash else R.string.wh_refund_supplier)
        val summary =
            buildList {
                add(ReportSummaryLine(text.t(R.string.wh_lbl_supplier), header.supplierName))
                add(ReportSummaryLine(text.t(R.string.wh_lbl_invoice_number), header.invoiceNumber))
                add(ReportSummaryLine(text.t(R.string.wh_lbl_date), formatDate(header.createdAt)))
                add(ReportSummaryLine(text.t(R.string.wh_lbl_refund_method), refund))
                add(ReportSummaryLine(text.t(R.string.wh_lbl_refund_total), Money.format(header.totalAmount, true, currency)))
                if (header.reason.isNotBlank()) add(ReportSummaryLine(text.t(R.string.wh_lbl_reason), header.reason))
            }
        return ReportTable(
            title = text.t(R.string.wh_doc_purchase_return, header.returnNumber),
            columns = columns,
            rows = rows,
            totals = totalsRow(columns.size, text.t(R.string.wh_col_total), Money.format(header.totalAmount)),
            summary = summary,
            emptyMessage = text.t(R.string.wh_empty_items),
        )
    }

    // ---------------------------------------------------------------- مساعدات

    /** أعمدة بنود الفاتورة والمرتجع: الصنف والكمية وسعر الوحدة والإجمالي. */
    private fun lineColumns(text: WarehouseDocText): List<ReportColumn> =
        listOf(
            ReportColumn(text.t(R.string.wh_col_item), 2f),
            ReportColumn(text.t(R.string.wh_col_qty), 1f, ReportColumnAlign.END),
            ReportColumn(text.t(R.string.wh_col_unit_cost), 1f, ReportColumnAlign.END),
            ReportColumn(text.t(R.string.wh_col_total), 1f, ReportColumnAlign.END),
        )

    /** خلايا بند الفاتورة أو المرتجع بنفس ترتيب [lineColumns]. */
    private fun lineCells(
        name: String,
        quantity: Long,
        unit: String,
        unitCostMilli: Long,
        totalCost: Long,
    ): List<String> = listOf(name, Qty.format(quantity, unit), Money.formatCost(unitCostMilli), Money.format(totalCost))

    /** صف إجمالي: [label] في أول عمود و[value] تحت عمود «الإجمالي» (الرابع)، والباقي فاضي. */
    internal fun totalsRow(
        columnCount: Int,
        label: String,
        value: String,
    ): ReportTableRow =
        ReportTableRow(
            cells =
                List(columnCount) { index ->
                    if (index == 0) {
                        label
                    } else if (index == TOTAL_COLUMN) {
                        value
                    } else {
                        ""
                    }
                },
            isEmphasized = true,
        )

    private fun paymentTypeLabel(
        type: String,
        text: WarehouseDocText,
    ): String =
        when (type) {
            PurchasePaymentType.CASH -> text.t(R.string.wh_pay_cash)
            PurchasePaymentType.CREDIT -> text.t(R.string.wh_pay_credit)
            PurchasePaymentType.BANK -> text.t(R.string.wh_pay_bank)
            else -> type
        }

    private fun paymentStatusLabel(
        status: String,
        text: WarehouseDocText,
    ): String =
        when (status) {
            PurchasePaymentStatus.PAID -> text.t(R.string.wh_status_paid)
            PurchasePaymentStatus.PARTIAL -> text.t(R.string.wh_status_partial)
            PurchasePaymentStatus.UNPAID -> text.t(R.string.wh_status_unpaid)
            PurchasePaymentStatus.CANCELLED -> text.t(R.string.wh_status_cancelled)
            else -> status
        }
}
