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
 * يجمع ضريبة كل صنف بحسب الصنف: بنود الفواتير الجديدة من لقطتها المحفوظة (الصافي والضريبة كما سُجِّلا)،
 * والفواتير القديمة بلا لقطة تُوزَّع ضريبتها على بنودها بنسبة قيمة البند بعد خصمه (الكمية × السعر − خصم البند).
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
        if (group.all { it.taxKind.isNotEmpty() }) {
            // لقطة محفوظة وقت البيع: الصافي والضريبة كما سُجِّلا، بلا توزيع
            group.forEach { row ->
                val acc = byProduct.getOrPut(row.productId) { Acc(row.productName) }
                acc.qty += row.quantity
                acc.net += row.taxNetAmount
                acc.tax += row.itemTax
            }
            return@forEach
        }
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
            "الفواتير الجديدة: الصافي والضريبة من لقطة كل بند وقت البيع (بعد خصم البند وحصته من خصم الفاتورة).",
        )
    if (rows.any { it.taxKind.isEmpty() }) {
        notes.add("فواتير ما قبل نظام النسب: ضريبة الفاتورة موزّعة على بنودها بنسبة قيمة البند بعد خصمه.")
    }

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
