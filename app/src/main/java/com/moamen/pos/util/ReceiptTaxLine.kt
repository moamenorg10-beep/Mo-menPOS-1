package com.moamen.pos.util

import com.moamen.pos.data.model.Order
import com.moamen.pos.data.model.OrderItem
import com.moamen.pos.domain.pricing.TaxCalculator
import com.moamen.pos.domain.pricing.TaxKinds
import com.moamen.pos.domain.pricing.TaxRateSpec
import com.moamen.pos.domain.pricing.TaxSnapshotLine

/** سطر ضريبة في الإيصال: التسمية والمبلغ بالقرش. */
internal data class ReceiptTaxLine(
    val label: String,
    val amount: Long,
)

/**
 * أسطر الضريبة في الإيصال من لقطات البنود المحفوظة. نسبة واحدة (أو فاتورة قديمة بلا لقطة) تبقى سطراً واحداً
 * بالتسمية القديمة [defaultLabel] وبإجمالي [Order.taxAmount]، فلا يتغير إيصال المتاجر القائمة. نسبتان فأكثر
 * تُفصَّل سطراً لكل نسبة (الضريبة صفر لا تظهر) ومجموعها يساوي ضريبة الفاتورة.
 */
internal fun receiptTaxLines(
    order: Order,
    items: List<OrderItem>,
    defaultLabel: String,
): List<ReceiptTaxLine> {
    val single = listOf(ReceiptTaxLine(defaultLabel, order.taxAmount))
    val snapshots = items.filter { it.hasTaxSnapshot }
    val rows =
        TaxCalculator
            .breakdown(snapshots.map { TaxSnapshotLine(it.taxName, it.taxKind, it.taxValue, it.taxNetAmount, it.taxAmount) })
            .filter { it.taxAmount > 0L }
    val detailed = snapshots.isNotEmpty() && rows.size >= 2 && rows.sumOf { it.taxAmount } == order.taxAmount
    return if (!detailed) {
        single
    } else {
        rows.map { row ->
            val rate = if (row.kind == TaxKinds.FIXED) Money.format(row.value) else "${TaxRateSpec.formatPercent(row.value)}%"
            ReceiptTaxLine("${row.name} ($rate):", row.taxAmount)
        }
    }
}
