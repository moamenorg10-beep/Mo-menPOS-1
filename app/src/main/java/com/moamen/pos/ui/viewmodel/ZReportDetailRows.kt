package com.moamen.pos.ui.viewmodel

import android.content.Context
import com.moamen.pos.R
import com.moamen.pos.data.ZReportDetails
import com.moamen.pos.domain.pricing.TaxKinds
import com.moamen.pos.domain.pricing.TaxRateSpec
import com.moamen.pos.util.Money

/** عناوين تفاصيل تقرير Z. القيم الافتراضية للاختبارات فقط؛ التطبيق يمرر [from]. */
internal data class ZDetailLabels(
    val title: String = "details",
    val first: String = "first",
    val last: String = "last",
    val discounts: String = "discounts",
    val cashIn: String = "cash_in",
    val cashOut: String = "cash_out",
    val tax: String = "tax",
    val otherTax: String = "other_tax",
    val refunds: String = "refunds",
) {
    companion object {
        fun from(context: Context): ZDetailLabels =
            ZDetailLabels(
                title = context.getString(R.string.ops_z_extra),
                first = context.getString(R.string.ops_z_first),
                last = context.getString(R.string.ops_z_last),
                discounts = context.getString(R.string.ops_z_discounts),
                cashIn = context.getString(R.string.ops_z_cash_in),
                cashOut = context.getString(R.string.ops_z_cash_out),
                tax = context.getString(R.string.ops_z_tax),
                otherTax = context.getString(R.string.ops_z_other_tax),
                refunds = context.getString(R.string.ops_z_refunds),
            )
    }
}

internal data class ZExtra(
    val details: ZReportDetails,
    val labels: ZDetailLabels,
)

internal fun zDetailRows(
    extra: ZExtra,
    curr: String,
): List<ShiftReportRow> =
    buildList {
        val d = extra.details
        val text = extra.labels

        fun amount(value: Long) = "${Money.format(value)} $curr"
        add(ShiftReportRow.Rule(double = false))
        add(ShiftReportRow.Section(text.title))
        d.firstOrderNumber?.let { add(ShiftReportRow.Item(text.first, it)) }
        d.lastOrderNumber?.let { add(ShiftReportRow.Item(text.last, it)) }
        add(ShiftReportRow.Item(text.discounts, amount(d.discounts)))
        add(ShiftReportRow.Item(text.cashIn, amount(d.cashIn)))
        add(ShiftReportRow.Item(text.cashOut, amount(d.cashOut)))
        if (d.taxByRate.isNotEmpty() || d.otherTax > 0L) {
            add(ShiftReportRow.Section(text.tax))
            d.taxByRate.forEach {
                val rate = if (it.kind == TaxKinds.PERCENT) " ${TaxRateSpec.formatPercent(it.value)}%" else ""
                add(ShiftReportRow.Item(it.name + rate, amount(it.tax)))
            }
            if (d.otherTax > 0L) add(ShiftReportRow.Item(text.otherTax, amount(d.otherTax)))
        }
        if (d.refundsByMethod.isNotEmpty()) {
            add(ShiftReportRow.Section(text.refunds))
            d.refundsByMethod.forEach { add(ShiftReportRow.Item(it.name.orEmpty(), amount(it.amount))) }
        }
    }
