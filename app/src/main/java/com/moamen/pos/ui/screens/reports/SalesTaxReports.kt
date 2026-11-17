package com.moamen.pos.ui.screens.reports

import com.moamen.pos.data.CustomerTaxRow
import com.moamen.pos.data.TaxItemRow
import com.moamen.pos.util.Money
import com.moamen.pos.util.Qty
import java.math.BigInteger

// ------------------------------------------------------------------
// الضرائب
// ------------------------------------------------------------------

/**
 * يوزّع ضريبة كل فاتورة على بنودها بنسبة قيمة البند بعد خصمه (الكمية × السعر − خصم البند)، ثم يجمع بحسب الصنف.
 * القسمة بالتقريب للأسفل وآخر بند يأخذ الباقي، فمجموع حصص الفاتورة = ضريبتها بالقرش بلا فرق تقريب.
 * فاتورة قيم بنودها صفر تُوزَّع ضريبتها بالتساوي.
 */
internal fun SalesStoreReports.allocateItemTax(rows: List<TaxItemRow>): List<ItemTaxShare> {
    class Acc(
        val name: String,
    ) {
        var qty = 0L
        var net = 0L
        var tax = 0L
    }
    val byProduct = LinkedHashMap<Long, Acc>()
    rows.groupBy { it.orderId }.values.forEach { group ->
        val tax = group.first().orderTax
        val nets = group.map { (Money.multiplyPriceByQty(it.unitPrice, it.quantity) - it.discountAmount).coerceAtLeast(0L) }
        val sumNet = nets.sum()
        var allocated = 0L
        group.forEachIndexed { index, row ->
            val share =
                when {
                    index == group.lastIndex -> {
                        tax - allocated
                    }

                    sumNet > 0L -> {
                        BigInteger
                            .valueOf(tax)
                            .multiply(BigInteger.valueOf(nets[index]))
                            .divide(BigInteger.valueOf(sumNet))
                            .toLong()
                    }

                    else -> {
                        tax / group.size
                    }
                }
            allocated += share
            val acc = byProduct.getOrPut(row.productId) { Acc(row.productName) }
            acc.qty += row.quantity
            acc.net += nets[index]
            acc.tax += share
        }
    }
    return byProduct
        .map { (id, a) -> ItemTaxShare(id, a.name, a.qty, a.net, a.tax) }
        .sortedWith(compareByDescending<ItemTaxShare> { it.tax }.thenBy { it.productName })
}

internal fun SalesStoreReports.taxByItem(
    def: ReportDef,
    rows: List<TaxItemRow>,
    salesTax: Long,
): ReportTable {
    val columns =
        listOf(
            ReportColumn("الصنف", 2f),
            ReportColumn("الكمية", 1f, ReportColumnAlign.CENTER),
            ReportColumn("المبيعات", 1.2f, ReportColumnAlign.END),
            ReportColumn("الضريبة", 1.2f, ReportColumnAlign.END),
        )
    val notes =
        mutableListOf(
            "الضريبة موزّعة على بنود كل فاتورة بنسبة قيمة البند بعد خصمه؛ خصم الفاتورة ورسوم التوصيل خارج أساس التوزيع.",
        )
    def.limitationAr?.let { notes.add("قيد البيانات: $it") }

    val shares = allocateItemTax(rows)
    val unallocated = salesTax - shares.sumOf { it.tax }
    if (shares.isEmpty() && unallocated <= 0L) return ReportTable(title = def.titleAr, columns = columns)

    val tableRows =
        shares
            .map { s ->
                ReportTableRow(listOf(s.productName, Qty.format(s.quantity), Money.format(s.net), Money.format(s.tax)))
            }.toMutableList()
    if (unallocated > 0L) {
        tableRows.add(ReportTableRow(listOf("ضريبة غير مرتبطة ببنود", "", "", Money.format(unallocated))))
    }
    return ReportTable(
        title = def.titleAr,
        columns = columns,
        rows = tableRows,
        totals =
            ReportTableRow(
                listOf(
                    TOTAL_LABEL,
                    "",
                    Money.format(shares.sumOf { it.net }),
                    Money.format(shares.sumOf { it.tax } + maxOf(unallocated, 0L)),
                ),
                isEmphasized = true,
            ),
        notes = notes,
    )
}

internal fun SalesStoreReports.taxByCustomer(
    def: ReportDef,
    rows: List<CustomerTaxRow>,
): ReportTable {
    val columns =
        listOf(
            ReportColumn("العميل", 2f),
            ReportColumn("الفواتير", 0.9f, ReportColumnAlign.CENTER),
            ReportColumn("المبيعات", 1.2f, ReportColumnAlign.END),
            ReportColumn("الضريبة", 1.2f, ReportColumnAlign.END),
        )
    if (rows.isEmpty()) return ReportTable(title = def.titleAr, columns = columns)
    return ReportTable(
        title = def.titleAr,
        columns = columns,
        rows =
            rows.map { r ->
                ReportTableRow(
                    listOf(customerLabel(r.customerName), r.ordersCount.toString(), Money.format(r.total), Money.format(r.tax)),
                )
            },
        totals =
            ReportTableRow(
                listOf(
                    TOTAL_LABEL,
                    rows.sumOf { it.ordersCount }.toString(),
                    Money.format(rows.sumOf { it.total }),
                    Money.format(rows.sumOf { it.tax }),
                ),
                isEmphasized = true,
            ),
        notes =
            listOf(
                "العملاء الذين لهم ضريبة في الفترة فقط، من فواتير المبيعات غير الملغاة. المرتجعات غير مخصومة " +
                    "(تظهر في «تقرير بالإقرار الضريبي مع المرتجع»).",
            ),
    )
}
