package com.moamen.pos.ui.screens.reports

import com.moamen.pos.data.CustomerLedgerRaw
import com.moamen.pos.data.CustomerOrderRow
import com.moamen.pos.data.OrderPaymentSplit
import com.moamen.pos.util.Money

object CustomerInvoiceReports {
    fun customerInvoices(
        def: ReportDef,
        raw: CustomerLedgerRaw,
        from: Long,
        formats: ReportFormats,
    ): ReportTable {
        val columns =
            listOf(
                ReportColumn("الفاتورة", 1.2f),
                ReportColumn("التاريخ", 1.5f),
                ReportColumn("الإجمالي", 1.1f, ReportColumnAlign.END),
                ReportColumn("المدفوع", 1.1f, ReportColumnAlign.END),
                ReportColumn("الآجل", 1f, ReportColumnAlign.END),
            )
        val orders = raw.orders.filter { it.createdAt >= from }.sortedByDescending { it.createdAt }
        if (orders.isEmpty()) return ReportTable(title = def.titleAr, columns = columns)
        return ReportTable(
            title = def.titleAr,
            columns = columns,
            rows =
                orders.map { o ->
                    ReportTableRow(
                        listOf(
                            o.orderNumber,
                            formats.dateTime(o.createdAt),
                            Money.format(o.totalAmount),
                            Money.format(o.paidAtSale),
                            Money.format(o.creditAmount),
                        ),
                    )
                },
            totals =
                ReportTableRow(
                    listOf(
                        "$TOTAL_LABEL (${orders.size})",
                        "",
                        Money.format(orders.sumOf { it.totalAmount }),
                        Money.format(orders.sumOf { it.paidAtSale }),
                        Money.format(orders.sumOf { it.creditAmount }),
                    ),
                    isEmphasized = true,
                ),
            notes =
                listOf(
                    "الفواتير الملغاة مستبعدة (انظر تقرير الفواتير الملغاة). المدفوع = الإجمالي − الآجل وقت البيع، ولا يشمل ما سُدِّد لاحقًا.",
                ),
        )
    }

    /** يوزّع فاتورة على طرق الدفع بنفس منطق [OrderPaymentSplit.of] (الأجزاء المحفوظة، وإلا الطريقة القديمة). */
    private fun splitOf(o: CustomerOrderRow): OrderPaymentSplit {
        val stored = o.cashPaid + o.cardPaid + o.qrPaid + o.creditAmount
        if (stored > 0L) return OrderPaymentSplit(o.cashPaid, o.cardPaid, o.qrPaid, o.creditAmount)
        val t = o.totalAmount
        return when {
            OrderPaymentSplit.isCashMethod(o.paymentMethod) -> OrderPaymentSplit(t, 0L, 0L, 0L)
            OrderPaymentSplit.isCardMethod(o.paymentMethod) -> OrderPaymentSplit(0L, t, 0L, 0L)
            else -> OrderPaymentSplit(0L, 0L, t, 0L)
        }
    }

    fun customerInvoicesTotal(
        def: ReportDef,
        raw: CustomerLedgerRaw,
        from: Long,
    ): ReportTable {
        val columns =
            listOf(
                ReportColumn("طريقة الدفع", 2f),
                ReportColumn("المبلغ", 1.2f, ReportColumnAlign.END),
            )
        val orders = raw.orders.filter { it.createdAt >= from }
        if (orders.isEmpty()) return ReportTable(title = def.titleAr, columns = columns)

        val splits = orders.map { splitOf(it) }
        val gross = orders.sumOf { it.totalAmount }
        val count = orders.size
        val rows =
            listOf(
                ReportTableRow(listOf("نقدي", Money.format(splits.sumOf { it.cash }))),
                ReportTableRow(listOf("بطاقة", Money.format(splits.sumOf { it.card }))),
                ReportTableRow(listOf("QR", Money.format(splits.sumOf { it.qr }))),
                ReportTableRow(listOf("آجل", Money.format(splits.sumOf { it.credit }))),
            )
        return ReportTable(
            title = def.titleAr,
            columns = columns,
            rows = rows,
            totals = ReportTableRow(listOf(TOTAL_LABEL, Money.format(splits.sumOf { it.total })), isEmphasized = true),
            summary =
                listOf(
                    ReportSummaryLine("عدد الفواتير", count.toString()),
                    ReportSummaryLine("إجمالي الفواتير (شامل الضريبة)", Money.format(gross)),
                    ReportSummaryLine("ضريبة القيمة المضافة", Money.format(orders.sumOf { it.taxAmount })),
                    ReportSummaryLine("خصم الفواتير", Money.format(orders.sumOf { it.discountAmount })),
                    ReportSummaryLine("رسوم التوصيل", Money.format(orders.sumOf { it.deliveryFee })),
                    ReportSummaryLine("المدفوع وقت البيع", Money.format(orders.sumOf { it.paidAtSale })),
                    ReportSummaryLine("الآجل", Money.format(orders.sumOf { it.creditAmount })),
                    ReportSummaryLine("متوسط الفاتورة", Money.format(if (count > 0) gross / count else 0L)),
                ),
            notes = listOf("الفواتير الملغاة مستبعدة والمرتجعات غير مخصومة (انظر تقرير الفواتير المرتجعة لعميل)."),
        )
    }

    // ------------------------------------------------------------------
    // مرتجعات العميل
    // ------------------------------------------------------------------
}
