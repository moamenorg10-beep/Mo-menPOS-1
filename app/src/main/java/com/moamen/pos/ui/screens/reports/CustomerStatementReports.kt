package com.moamen.pos.ui.screens.reports

import com.moamen.pos.data.CustomerBalanceCheck
import com.moamen.pos.data.CustomerInfoRow
import com.moamen.pos.data.CustomerItemRow
import com.moamen.pos.data.CustomerLedgerRaw
import com.moamen.pos.data.CustomerStatementEngine
import com.moamen.pos.data.ReturnSettlement
import com.moamen.pos.data.StatementEntryType
import com.moamen.pos.util.Money
import com.moamen.pos.util.Qty

object CustomerStatementReports {
    fun customerStatement(
        def: ReportDef,
        raw: CustomerLedgerRaw,
        customer: CustomerInfoRow,
        from: Long,
        detailed: Boolean,
        hideBalance: Boolean,
        hideOpening: Boolean,
        showCash: Boolean,
        formats: ReportFormats,
    ): ReportTable {
        val st = CustomerStatementEngine.build(raw, from)
        val itemsByOrder = raw.items.groupBy { it.orderId }

        val columns =
            mutableListOf(
                ReportColumn("التاريخ", 1.5f),
                ReportColumn("المرجع", 1.1f),
                ReportColumn("البيان", 1.7f),
                ReportColumn("مدين", 1f, ReportColumnAlign.END),
                ReportColumn("دائن", 1f, ReportColumnAlign.END),
            )
        if (!hideBalance) columns.add(ReportColumn("الرصيد", 1.1f, ReportColumnAlign.END))

        fun cells(
            date: String,
            ref: String,
            text: String,
            debit: String,
            credit: String,
            balance: String,
        ): List<String> {
            val c = mutableListOf(date, ref, text, debit, credit)
            if (!hideBalance) c.add(balance)
            return c
        }

        val rows = ArrayList<ReportTableRow>()
        if (!hideOpening) {
            rows.add(ReportTableRow(cells("", "", "رصيد ما قبل الفترة", "", "", Money.format(st.openingBalance)), isEmphasized = true))
        }
        st.entries.filter { it.affectsBalance || showCash }.forEach { e ->
            val text =
                when (e.type) {
                    StatementEntryType.INVOICE -> if (e.affectsBalance) "فاتورة بيع" else "فاتورة نقدية"
                    StatementEntryType.RETURN -> "مرتجع" + (if (e.note.isNotBlank()) " — " + e.note.trim() else "")
                    StatementEntryType.PAYMENT -> "سداد: " + e.note
                }
            rows.add(
                ReportTableRow(
                    cells(
                        formats.dateTime(e.timestamp),
                        e.refNumber,
                        text,
                        Money.format(e.debit),
                        Money.format(e.credit),
                        Money.format(e.balanceAfter),
                    ),
                ),
            )
            val orderId = e.orderId
            if (detailed && e.type == StatementEntryType.INVOICE && orderId != null) {
                itemsByOrder[orderId].orEmpty().forEach { item ->
                    rows.add(ReportTableRow(cells("", "", itemText(item), "", "", "")))
                }
            }
        }

        val totals =
            if (st.entries.isEmpty()) {
                null
            } else {
                ReportTableRow(
                    cells(
                        TOTAL_LABEL,
                        "",
                        "",
                        Money.format(st.periodDebit),
                        Money.format(st.periodCredit),
                        Money.format(st.closingBalance),
                    ),
                    isEmphasized = true,
                )
            }

        val summary = ArrayList<ReportSummaryLine>()
        if (!hideOpening) summary.add(ReportSummaryLine("الرصيد قبل الفترة", Money.format(st.openingBalance)))
        summary.add(ReportSummaryLine("إجمالي المدين في الفترة", Money.format(st.periodDebit)))
        summary.add(ReportSummaryLine("إجمالي الدائن في الفترة", Money.format(st.periodCredit)))
        summary.add(ReportSummaryLine("الرصيد في نهاية الفترة", Money.format(st.closingBalance)))
        summary.add(ReportSummaryLine("الرصيد الحالي المخزَّن للعميل", Money.format(customer.storedBalance)))

        val notes =
            mutableListOf(
                BALANCE_NOTE,
                "الفاتورة الجزئية الآجل تظهر بجزئها الآجل فقط في خانة المدين؛ والمرتجع يظهر بالدين الذي أُلغي به وما رُدّ على حساب العميل.",
                "الرصيد قبل الفترة يُحسب من الحركات السابقة (لا رصيد افتتاحي مخزَّن). ورصيد نهاية الفترة يساوي الرصيد المخزَّن إذا " +
                    "انتهت الفترة الآن ولم يُعدَّل الرصيد يدويًا؛ للتحقق افتح «تقرير مطابقة حساب العميل».",
            )
        if (!showCash) {
            notes.add("الفواتير النقدية والمرتجعات التي لا تمس الحساب مخفية؛ فعّل «إظهار الفواتير النقدية» لعرضها.")
        }

        return ReportTable(
            title = def.titleAr,
            columns = columns,
            rows = rows,
            totals = totals,
            summary = summary,
            notes = notes,
            emptyMessage = "لا توجد حركات للعميل في الفترة المحددة",
        )
    }

    private fun itemText(item: CustomerItemRow): String {
        val discount = if (item.discountAmount > 0L) " (خصم ${Money.format(item.discountAmount)})" else ""
        return "• ${item.productName} × ${Qty.format(item.quantity)} × ${Money.format(item.unitPrice)}$discount"
    }

    // ------------------------------------------------------------------
    // مطابقة حساب العميل
    // ------------------------------------------------------------------

    /**
     * يقارن الرصيد المخزَّن بالمتوقَّع من [ReconciliationDao] ويفصّل مكوّنات المتوقَّع من محرك الكشف.
     * [check] = null إن كان العميل موقوفًا أو محذوفًا (لا يدخل في المطابقة).
     */
    fun reconciliationReport(
        def: ReportDef,
        raw: CustomerLedgerRaw,
        check: CustomerBalanceCheck?,
    ): ReportTable {
        raw.customer ?: return customerNotFound(def)
        val columns =
            listOf(
                ReportColumn("البند", 2.4f),
                ReportColumn("المبلغ", 1.2f, ReportColumnAlign.END),
            )
        if (check == null) {
            return ReportTable(
                title = def.titleAr,
                columns = columns,
                notes = listOf("العميل موقوف أو محذوف منطقيًا فلا تُجرى مطابقة لرصيده."),
                emptyMessage = "لا توجد مطابقة لهذا العميل",
            )
        }
        val c = CustomerStatementEngine.build(raw, 0L).components
        val rows =
            listOf(
                ReportTableRow(listOf("آجل الفواتير غير الملغاة", Money.format(c.creditSales))),
                ReportTableRow(listOf("ناقص: الدين الملغي بالمرتجعات", Money.format(-c.reversedCredit))),
                ReportTableRow(listOf("ناقص: دفعات السداد", Money.format(-c.payments))),
                ReportTableRow(listOf("ناقص: مرتجعات رُدّت على حساب العميل", Money.format(-c.creditRefunds))),
                ReportTableRow(listOf("المتوقَّع من الحركات", Money.format(check.expected)), isEmphasized = true),
                ReportTableRow(listOf("المخزَّن في حساب العميل", Money.format(check.stored)), isEmphasized = true),
                ReportTableRow(listOf("الفرق (المخزَّن − المتوقَّع)", Money.format(check.difference)), isEmphasized = true),
                ReportTableRow(listOf("الحالة", if (check.isConsistent) "مطابق" else "غير مطابق"), isEmphasized = true),
            )
        val notes =
            mutableListOf(
                BALANCE_NOTE,
                "المطابقة على كل الحركات منذ البداية، لا على الفترة المحددة.",
                if (check.isConsistent) {
                    "الرصيد المخزَّن يساوي ما تقوله الحركات."
                } else {
                    "الفرق يعني تعديلًا يدويًا في رصيد العميل أو خللًا في الحركات؛ يُراجع سجل التدقيق."
                },
            )
        if (c.expected != check.expected) {
            notes.add("تنبيه: اختلف احتساب مكوّنات الكشف (${Money.format(c.expected)}) عن المتوقَّع في المطابقة.")
        }
        return ReportTable(title = def.titleAr, columns = columns, rows = rows, notes = notes)
    }

    // ------------------------------------------------------------------
    // حركة الرصيد الافتتاحي والنقد للعميل
    // ------------------------------------------------------------------

    private class CashMove(
        val time: Long,
        val kind: String,
        val text: String,
        val received: Long,
        val paid: Long,
    )

    fun openingCash(
        def: ReportDef,
        raw: CustomerLedgerRaw,
        from: Long,
        formats: ReportFormats,
    ): ReportTable {
        val st = CustomerStatementEngine.build(raw, from)
        val moves = ArrayList<CashMove>()
        raw.payments.filter { it.createdAt >= from }.forEach { p ->
            moves.add(
                CashMove(
                    p.createdAt,
                    "سداد",
                    CustomerTransactionReports.methodLabel(p.method) + (if (p.note.isNotBlank()) " — " + p.note.trim() else ""),
                    received = p.amount,
                    paid = 0L,
                ),
            )
        }
        raw.returns
            .filter {
                it.createdAt >= from && it.settledAmount > 0L && !ReturnSettlement.isCustomerCreditRefund(it.refundMethod)
            }.forEach { r ->
                moves.add(
                    CashMove(r.createdAt, "رد مرتجع", "مرتجع ${r.returnNumber} (${r.refundMethod})", received = 0L, paid = r.settledAmount),
                )
            }
        moves.sortBy { it.time }

        val columns =
            listOf(
                ReportColumn("التاريخ", 1.5f),
                ReportColumn("النوع", 1f),
                ReportColumn("البيان", 2f),
                ReportColumn("مقبوض", 1f, ReportColumnAlign.END),
                ReportColumn("مدفوع", 1f, ReportColumnAlign.END),
            )
        val rows =
            moves.map { m ->
                ReportTableRow(
                    listOf(
                        formats.dateTime(m.time),
                        m.kind,
                        m.text,
                        if (m.received > 0L) Money.format(m.received) else "",
                        if (m.paid > 0L) Money.format(m.paid) else "",
                    ),
                )
            }
        val creditSales = st.entries.filter { it.type == StatementEntryType.INVOICE && it.affectsBalance }.sumOf { it.debit }
        val returnsEffect = st.entries.filter { it.type == StatementEntryType.RETURN && it.affectsBalance }.sumOf { it.credit }
        val paymentsTotal = st.entries.filter { it.type == StatementEntryType.PAYMENT }.sumOf { it.credit }
        return ReportTable(
            title = def.titleAr,
            columns = columns,
            rows = rows,
            totals =
                if (rows.isEmpty()) {
                    null
                } else {
                    ReportTableRow(
                        listOf(TOTAL_LABEL, "", "", Money.format(moves.sumOf { it.received }), Money.format(moves.sumOf { it.paid })),
                        isEmphasized = true,
                    )
                },
            summary =
                listOf(
                    ReportSummaryLine("الرصيد قبل الفترة (من الحركات)", Money.format(st.openingBalance)),
                    ReportSummaryLine("مبيعات آجلة في الفترة", Money.format(creditSales)),
                    ReportSummaryLine("مرتجعات أثّرت على الحساب", Money.format(returnsEffect)),
                    ReportSummaryLine("مسدَّد من العميل في الفترة", Money.format(paymentsTotal)),
                    ReportSummaryLine("الرصيد في نهاية الفترة", Money.format(st.closingBalance)),
                ),
            notes =
                limitNotes(
                    def,
                    mutableListOf(
                        BALANCE_NOTE,
                        "المقبوض = دفعات سداد العميل بأي طريقة؛ المدفوع = ما رُدّ للعميل نقدًا أو بطاقة من مرتجعاته " +
                            "(الراجع على حسابه لا يظهر هنا لأنه حركة رصيد وليس نقدًا).",
                    ),
                ),
            emptyMessage = "لا توجد حركة نقد للعميل في الفترة المحددة",
        )
    }

    // ------------------------------------------------------------------
    // فواتير العميل
    // ------------------------------------------------------------------
}
