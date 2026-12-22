package com.moamen.pos.ui.screens.reports

import com.moamen.pos.data.CancelledOrderRow
import com.moamen.pos.data.CreditOrderRow
import com.moamen.pos.data.DiscountOrderRow
import com.moamen.pos.data.SalesBucketRow
import com.moamen.pos.util.Money

// ------------------------------------------------------------------
// المبيعات
// ------------------------------------------------------------------

internal fun SalesStoreReports.salesReport(
    def: ReportDef,
    buckets: List<SalesBucketRow>,
    formats: ReportFormats,
): ReportTable {
    class Acc {
        var count = 0
        var gross = 0L
        var cash = 0L
        var card = 0L
        var qr = 0L
        var credit = 0L
    }
    val byDay = java.util.TreeMap<Long, Acc>()
    buckets.forEach { b ->
        val a = byDay.getOrPut(formats.startOfDay(b.bucketStart)) { Acc() }
        a.count += b.count
        a.gross += b.gross
        a.cash += b.cash
        a.card += b.card
        a.qr += b.qr
        a.credit += b.credit
    }
    val columns =
        listOf(
            ReportColumn("التاريخ", 1.5f),
            ReportColumn("الفواتير", 0.8f, ReportColumnAlign.CENTER),
            ReportColumn("الإجمالي", 1.2f, ReportColumnAlign.END),
            ReportColumn("نقدي", 1f, ReportColumnAlign.END),
            ReportColumn("بطاقة", 1f, ReportColumnAlign.END),
            ReportColumn("QR", 1f, ReportColumnAlign.END),
            ReportColumn("آجل", 1f, ReportColumnAlign.END),
        )
    val rows =
        byDay.map { (dayStart, a) ->
            ReportTableRow(
                listOf(
                    formats.day(dayStart),
                    a.count.toString(),
                    Money.format(a.gross),
                    Money.format(a.cash),
                    Money.format(a.card),
                    Money.format(a.qr),
                    Money.format(a.credit),
                ),
            )
        }
    if (rows.isEmpty()) return ReportTable(title = def.titleAr, columns = columns)

    val count = buckets.sumOf { it.count }
    val gross = buckets.sumOf { it.gross }
    val tax = buckets.sumOf { it.tax }
    val delivery = buckets.sumOf { it.delivery }
    return ReportTable(
        title = def.titleAr,
        columns = columns,
        rows = rows,
        totals =
            ReportTableRow(
                listOf(
                    TOTAL_LABEL,
                    count.toString(),
                    Money.format(gross),
                    Money.format(buckets.sumOf { it.cash }),
                    Money.format(buckets.sumOf { it.card }),
                    Money.format(buckets.sumOf { it.qr }),
                    Money.format(buckets.sumOf { it.credit }),
                ),
                isEmphasized = true,
            ),
        summary =
            listOf(
                ReportSummaryLine("عدد الفواتير", count.toString()),
                ReportSummaryLine("إجمالي المبيعات (شامل الضريبة)", Money.format(gross)),
                ReportSummaryLine("ضريبة القيمة المضافة", Money.format(tax)),
                ReportSummaryLine("رسوم التوصيل", Money.format(delivery)),
                ReportSummaryLine("صافي المبيعات (بدون الضريبة)", Money.format(gross - tax)),
                ReportSummaryLine("متوسط الفاتورة", Money.format(if (count > 0) gross / count else 0L)),
            ),
        notes = listOf("الفواتير الملغاة مستبعدة. المرتجعات لا تُخصم هنا (انظر تقرير الفواتير المرتجعة)."),
    )
}

internal fun SalesStoreReports.salesDiscounts(
    def: ReportDef,
    orders: List<DiscountOrderRow>,
    formats: ReportFormats,
): ReportTable {
    val columns =
        listOf(
            ReportColumn("الفاتورة", 1.1f),
            ReportColumn("التاريخ", 1.4f),
            ReportColumn("العميل", 1.3f),
            ReportColumn("خصم الفاتورة", 1f, ReportColumnAlign.END),
            ReportColumn("خصم البنود", 1f, ReportColumnAlign.END),
            ReportColumn("الإجمالي", 1f, ReportColumnAlign.END),
        )
    if (orders.isEmpty()) return ReportTable(title = def.titleAr, columns = columns)
    val rows =
        orders.map { o ->
            ReportTableRow(
                listOf(
                    o.orderNumber,
                    formats.dateTime(o.createdAt),
                    customerLabel(o.customerName),
                    Money.format(o.orderDiscount),
                    Money.format(o.itemDiscount),
                    Money.format(o.orderDiscount + o.itemDiscount),
                ),
            )
        }
    val orderTotal = orders.sumOf { it.orderDiscount }
    val itemTotal = orders.sumOf { it.itemDiscount }
    return ReportTable(
        title = def.titleAr,
        columns = columns,
        rows = rows,
        totals =
            ReportTableRow(
                listOf(
                    totalWithCount(orders.size),
                    "",
                    "",
                    Money.format(orderTotal),
                    Money.format(itemTotal),
                    Money.format(orderTotal + itemTotal),
                ),
                isEmphasized = true,
            ),
        summary =
            formats.discountSourceLabels
                ?.let { (promotion, customer) ->
                    listOf(
                        ReportSummaryLine(promotion, Money.format(orders.sumOf { it.promotionDiscount })),
                        ReportSummaryLine(customer, Money.format(orders.sumOf { it.customerDiscount })),
                    )
                }.orEmpty(),
        notes = listOf("الفواتير الملغاة مستبعدة. الرقم بين قوسين في صف الإجماليات هو عدد الفواتير."),
    )
}

internal fun SalesStoreReports.salesCreditInvoices(
    def: ReportDef,
    orders: List<CreditOrderRow>,
    formats: ReportFormats,
    remaining: Map<Long, Long> = emptyMap(),
): ReportTable {
    val remainingColumn = formats.remainingLabel
    val columns =
        listOfNotNull(
            ReportColumn("الفاتورة", 1.1f),
            ReportColumn("التاريخ", 1.5f),
            ReportColumn("العميل", 1.4f),
            ReportColumn("إجمالي الفاتورة", 1.1f, ReportColumnAlign.END),
            ReportColumn("الآجل", 1f, ReportColumnAlign.END),
            remainingColumn?.let { ReportColumn(it, 1f, ReportColumnAlign.END) },
        )
    if (orders.isEmpty()) return ReportTable(title = def.titleAr, columns = columns)
    val rows =
        orders.map { o ->
            ReportTableRow(
                listOfNotNull(
                    o.orderNumber,
                    formats.dateTime(o.createdAt),
                    customerLabel(o.customerName),
                    Money.format(o.totalAmount),
                    Money.format(o.creditAmount),
                    remainingColumn?.let { Money.format(remaining[o.orderId] ?: 0L) },
                ),
            )
        }
    return ReportTable(
        title = def.titleAr,
        columns = columns,
        rows = rows,
        totals =
            ReportTableRow(
                listOfNotNull(
                    totalWithCount(orders.size),
                    "",
                    "",
                    Money.format(orders.sumOf { it.totalAmount }),
                    Money.format(orders.sumOf { it.creditAmount }),
                    remainingColumn?.let { Money.format(orders.sumOf { remaining[it.orderId] ?: 0L }) },
                ),
                isEmphasized = true,
            ),
        notes = listOf("الآجل = الجزء غير المدفوع وقت البيع، ولا يُخصم منه ما سُدِّد لاحقًا (انظر كشف حساب العميل)."),
    )
}

internal fun SalesStoreReports.salesCancelled(
    def: ReportDef,
    orders: List<CancelledOrderRow>,
    formats: ReportFormats,
): ReportTable {
    val columns =
        listOf(
            ReportColumn("الفاتورة", 1.1f),
            ReportColumn("التاريخ", 1.4f),
            ReportColumn("العميل", 1.2f),
            ReportColumn("القيمة", 1f, ReportColumnAlign.END),
            ReportColumn("السبب", 1.6f),
            ReportColumn("بواسطة", 1f),
        )
    if (orders.isEmpty()) return ReportTable(title = def.titleAr, columns = columns)
    val rows =
        orders.map { o ->
            val reason = o.cancelReason?.trim()?.takeIf { it.isNotEmpty() } ?: NONE_LABEL
            val reasonCell = if (o.cancelledAt != null) reason + "\n(" + formats.dateTime(o.cancelledAt) + ")" else reason
            ReportTableRow(
                listOf(
                    o.orderNumber,
                    formats.dateTime(o.createdAt),
                    customerLabel(o.customerName),
                    Money.format(o.totalAmount),
                    reasonCell,
                    o.cancelledByName?.takeIf { it.isNotBlank() } ?: NONE_LABEL,
                ),
            )
        }
    return ReportTable(
        title = def.titleAr,
        columns = columns,
        rows = rows,
        totals =
            ReportTableRow(
                listOf(totalWithCount(orders.size), "", "", Money.format(orders.sumOf { it.totalAmount }), "", ""),
                isEmphasized = true,
            ),
        notes = listOf("التاريخ = تاريخ إنشاء الفاتورة، وعليه يُحسب إجمالي الملغاة في ملخص الأرباح. وقت الإلغاء بين قوسين تحت السبب."),
    )
}
