package com.moamen.pos.ui.screens.reports

import com.moamen.pos.data.CustomerPaymentMovementRow
import com.moamen.pos.util.Money

object CustomerPaymentReports {
    fun paymentsMovement(
        def: ReportDef,
        rows: List<CustomerPaymentMovementRow>,
        formats: ReportFormats,
    ): ReportTable {
        val columns =
            listOf(
                ReportColumn("التاريخ", 1.5f),
                ReportColumn("العميل", 1.6f),
                ReportColumn("الطريقة", 1f),
                ReportColumn("المبلغ", 1.1f, ReportColumnAlign.END),
                ReportColumn("الملاحظة", 1.4f),
            )
        if (rows.isEmpty()) return ReportTable(title = def.titleAr, columns = columns)
        return ReportTable(
            title = def.titleAr,
            columns = columns,
            rows =
                rows.map { p ->
                    ReportTableRow(
                        listOf(
                            formats.dateTime(p.createdAt),
                            p.customerName,
                            CustomerTransactionReports.methodLabel(p.method),
                            Money.format(p.amount),
                            p.note.ifBlank { NONE_LABEL },
                        ),
                    )
                },
            totals =
                ReportTableRow(
                    listOf("$TOTAL_LABEL (${rows.size})", "", "", Money.format(rows.sumOf { it.amount }), ""),
                    isEmphasized = true,
                ),
            notes = listOf("كل صف = دفعة سداد من عميل آجل، من الأقدم إلى الأحدث."),
        )
    }

    fun paymentsByMethod(
        def: ReportDef,
        rows: List<CustomerPaymentMovementRow>,
    ): ReportTable {
        val columns =
            listOf(
                ReportColumn("العميل", 2f),
                ReportColumn("نقدي", 1f, ReportColumnAlign.END),
                ReportColumn("بطاقة", 1f, ReportColumnAlign.END),
                ReportColumn("QR", 1f, ReportColumnAlign.END),
                ReportColumn("الإجمالي", 1.1f, ReportColumnAlign.END),
            )
        if (rows.isEmpty()) return ReportTable(title = def.titleAr, columns = columns)

        class Acc(
            val name: String,
        ) {
            val byKind = LongArray(3)
        }
        val byCustomer = LinkedHashMap<Long, Acc>()
        rows.forEach { p ->
            byCustomer.getOrPut(p.customerId) { Acc(p.customerName) }.byKind[CustomerTransactionReports.methodKind(p.method)] += p.amount
        }
        val customers = byCustomer.values.sortedWith(compareByDescending<Acc> { it.byKind.sum() }.thenBy { it.name })
        val tableRows =
            customers.map { a ->
                ReportTableRow(
                    listOf(
                        a.name,
                        Money.format(a.byKind[0]),
                        Money.format(a.byKind[1]),
                        Money.format(a.byKind[2]),
                        Money.format(a.byKind.sum()),
                    ),
                )
            }
        val cash = customers.sumOf { it.byKind[0] }
        val card = customers.sumOf { it.byKind[1] }
        val qr = customers.sumOf { it.byKind[2] }
        return ReportTable(
            title = def.titleAr,
            columns = columns,
            rows = tableRows,
            totals =
                ReportTableRow(
                    listOf(
                        "$TOTAL_LABEL (${customers.size})",
                        Money.format(cash),
                        Money.format(card),
                        Money.format(qr),
                        Money.format(cash + card + qr),
                    ),
                    isEmphasized = true,
                ),
            notes = listOf("أي طريقة سداد غير النقدي والبطاقة تُحسب ضمن QR."),
        )
    }
}
