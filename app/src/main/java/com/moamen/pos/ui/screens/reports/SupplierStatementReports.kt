package com.moamen.pos.ui.screens.reports

import com.moamen.pos.data.StatementEntryType
import com.moamen.pos.data.SupplierInfoRow
import com.moamen.pos.data.SupplierLedgerRaw
import com.moamen.pos.data.SupplierStatementEngine
import com.moamen.pos.ui.screens.reports.SupplierReports.BALANCE_NOTE
import com.moamen.pos.ui.screens.reports.SupplierReports.CASH_LABEL
import com.moamen.pos.ui.screens.reports.SupplierReports.TOTAL_LABEL
import com.moamen.pos.ui.screens.reports.SupplierReports.limitNotes
import com.moamen.pos.ui.screens.reports.SupplierReports.paymentText
import com.moamen.pos.ui.screens.reports.SupplierReports.totalWithCount
import com.moamen.pos.util.Money
import com.moamen.pos.util.Qty

internal object SupplierStatementReports {
    fun supplierStatement(
        def: ReportDef,
        raw: SupplierLedgerRaw,
        supplier: SupplierInfoRow,
        from: Long,
        detailed: Boolean,
        hideBalance: Boolean,
        hideOpening: Boolean,
        showCash: Boolean,
        formats: ReportFormats,
    ): ReportTable {
        val st = SupplierStatementEngine.build(raw, from)
        val itemsByInvoice = raw.items.groupBy { it.invoiceId }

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
                    StatementEntryType.INVOICE -> {
                        if (e.affectsBalance) "فاتورة شراء" else "فاتورة مدفوعة بالكامل"
                    }

                    StatementEntryType.RETURN -> {
                        (if (e.affectsBalance) "مرتجع" else "مرتجع رُدّ نقدًا") +
                            (if (e.note.isNotBlank()) " — " + e.note.trim() else "")
                    }

                    StatementEntryType.PAYMENT -> {
                        "سداد" + (if (e.note.isNotBlank()) ": " + e.note else "")
                    }
                }
            // مدين = ما نقص من دين المورد (سداد، مرتجع على حسابه)، ودائن = مشتريات آجلة زادت الدين
            rows.add(
                ReportTableRow(
                    cells(
                        formats.dateTime(e.timestamp),
                        e.refNumber,
                        text,
                        Money.format(e.decrease),
                        Money.format(e.increase),
                        Money.format(e.balanceAfter),
                    ),
                ),
            )
            val invoiceId = e.invoiceId
            if (detailed && e.type == StatementEntryType.INVOICE && invoiceId != null) {
                itemsByInvoice[invoiceId].orEmpty().forEach { item ->
                    rows.add(
                        ReportTableRow(
                            cells(
                                "",
                                "",
                                "• ${item.itemName} × ${Qty.format(item.quantity, item.unit)} — ${Money.format(item.totalCost)}",
                                "",
                                "",
                                "",
                            ),
                        ),
                    )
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
                        Money.format(st.periodDecrease),
                        Money.format(st.periodIncrease),
                        Money.format(st.closingBalance),
                    ),
                    isEmphasized = true,
                )
            }

        val summary = ArrayList<ReportSummaryLine>()
        if (!hideOpening) summary.add(ReportSummaryLine("الرصيد قبل الفترة", Money.format(st.openingBalance)))
        summary.add(ReportSummaryLine("إجمالي المدين في الفترة (سداد ومرتجعات)", Money.format(st.periodDecrease)))
        summary.add(ReportSummaryLine("إجمالي الدائن في الفترة (مشتريات آجلة)", Money.format(st.periodIncrease)))
        summary.add(ReportSummaryLine("الرصيد في نهاية الفترة", Money.format(st.closingBalance)))
        summary.add(ReportSummaryLine("الرصيد الحالي المخزَّن للمورد", Money.format(supplier.storedBalance)))

        val notes =
            mutableListOf(
                BALANCE_NOTE,
                "الفاتورة الجزئية تظهر بجزئها غير المدفوع فقط في خانة الدائن؛ والمرتجع يظهر في خانة المدين إن خُصم من حساب المورد.",
                "الرصيد قبل الفترة يُحسب من الحركات السابقة (لا رصيد افتتاحي مخزَّن). ورصيد نهاية الفترة يساوي الرصيد المخزَّن إذا " +
                    "انتهت الفترة الآن ولم يُعدَّل الرصيد يدويًا.",
            )
        if (!showCash) {
            notes.add(
                "الفواتير المدفوعة بالكامل والمرتجعات المردودة نقدًا مخفية لأنها لا تمس الحساب؛ فعّل «إظهار الفواتير النقدية» لعرضها.",
            )
        }

        return ReportTable(
            title = def.titleAr,
            columns = columns,
            rows = rows,
            totals = totals,
            summary = summary,
            notes = notes,
            emptyMessage = "لا توجد حركات للمورد في الفترة المحددة",
        )
    }

    // ------------------------------------------------------------------
    // الرصيد الافتتاحي والنقد للمورد
    // ------------------------------------------------------------------

    private class CashMove(
        val time: Long,
        val kind: String,
        val text: String,
        val paid: Long,
        val received: Long,
    )

    fun openingCash(
        def: ReportDef,
        raw: SupplierLedgerRaw,
        from: Long,
        formats: ReportFormats,
    ): ReportTable {
        val st = SupplierStatementEngine.build(raw, from)
        val supplierName = raw.supplier?.name.orEmpty()
        val moves = ArrayList<CashMove>()
        raw.payments.filter { it.createdAt >= from }.forEach { p ->
            moves.add(CashMove(p.createdAt, "سداد", paymentText(p.reason, supplierName), paid = p.amount, received = 0L))
        }
        raw.returns.filter { it.createdAt >= from && !SupplierStatementEngine.isAccountRefund(it.refundMethod) }.forEach { r ->
            moves.add(
                CashMove(r.createdAt, "رد مرتجع", "مرتجع ${r.returnNumber} على فاتورة ${r.invoiceNumber}", paid = 0L, received = r.amount),
            )
        }
        raw.cancelRefunds.filter { it.refundedAt >= from }.forEach { c ->
            moves.add(
                CashMove(c.refundedAt, "إلغاء فاتورة", "رد مدفوع الفاتورة المُلغاة ${c.invoiceNumber}", paid = 0L, received = c.amount),
            )
        }
        moves.sortBy { it.time }

        val columns =
            listOf(
                ReportColumn("التاريخ", 1.5f),
                ReportColumn("النوع", 1f),
                ReportColumn("البيان", 2f),
                ReportColumn("مدفوع", 1f, ReportColumnAlign.END),
                ReportColumn("مقبوض", 1f, ReportColumnAlign.END),
            )
        val rows =
            moves.map { m ->
                ReportTableRow(
                    listOf(
                        formats.dateTime(m.time),
                        m.kind,
                        m.text,
                        if (m.paid > 0L) Money.format(m.paid) else "",
                        if (m.received > 0L) Money.format(m.received) else "",
                    ),
                )
            }
        val creditPurchases = st.entries.filter { it.type == StatementEntryType.INVOICE && it.affectsBalance }.sumOf { it.increase }
        val accountReturns = st.entries.filter { it.type == StatementEntryType.RETURN && it.affectsBalance }.sumOf { it.decrease }
        val paymentsTotal = st.entries.filter { it.type == StatementEntryType.PAYMENT }.sumOf { it.decrease }
        return ReportTable(
            title = def.titleAr,
            columns = columns,
            rows = rows,
            totals =
                if (rows.isEmpty()) {
                    null
                } else {
                    ReportTableRow(
                        listOf(TOTAL_LABEL, "", "", Money.format(moves.sumOf { it.paid }), Money.format(moves.sumOf { it.received })),
                        isEmphasized = true,
                    )
                },
            summary =
                listOf(
                    ReportSummaryLine("الرصيد قبل الفترة (من الحركات)", Money.format(st.openingBalance)),
                    ReportSummaryLine("مشتريات آجلة في الفترة", Money.format(creditPurchases)),
                    ReportSummaryLine("مرتجعات خُصمت من حساب المورد", Money.format(accountReturns)),
                    ReportSummaryLine("مسدَّد للمورد في الفترة", Money.format(paymentsTotal)),
                    ReportSummaryLine("الرصيد في نهاية الفترة", Money.format(st.closingBalance)),
                ),
            notes =
                limitNotes(
                    def,
                    mutableListOf(
                        BALANCE_NOTE,
                        "المدفوع = دفعات سداد المورد من الصندوق؛ المقبوض = ما ردّه المورد نقدًا عن مرتجعات أو فواتير مُلغاة " +
                            "(الراجع على حسابه لا يظهر هنا لأنه حركة رصيد وليس نقدًا).",
                        "المدفوع نقدًا وقت الشراء داخل الفاتورة لا يظهر هنا (انظر «تقرير بالفواتير لمورد»)، " +
                            "فقد يظهر رد نقدي لفاتورة مُلغاة دون مدفوع مقابل له.",
                    ),
                ),
            emptyMessage = "لا توجد حركة نقد للمورد في الفترة المحددة",
        )
    }

    // ------------------------------------------------------------------
    // فواتير المورد
    // ------------------------------------------------------------------

    fun supplierInvoices(
        def: ReportDef,
        raw: SupplierLedgerRaw,
        from: Long,
        formats: ReportFormats,
    ): ReportTable {
        val columns =
            listOf(
                ReportColumn("الفاتورة", 1.2f),
                ReportColumn("التاريخ", 1.5f),
                ReportColumn("الإجمالي", 1.1f, ReportColumnAlign.END),
                ReportColumn("المدفوع", 1.1f, ReportColumnAlign.END),
                ReportColumn("المتبقي", 1f, ReportColumnAlign.END),
            )
        val invoices = raw.invoices.filter { it.createdAt >= from }.sortedByDescending { it.createdAt }
        if (invoices.isEmpty()) return ReportTable(title = def.titleAr, columns = columns)
        return ReportTable(
            title = def.titleAr,
            columns = columns,
            rows =
                invoices.map { p ->
                    ReportTableRow(
                        listOf(
                            p.invoiceNumber,
                            formats.dateTime(p.createdAt),
                            Money.format(p.totalAmount),
                            Money.format(p.paidAmount),
                            Money.format(p.unpaidAmount),
                        ),
                    )
                },
            totals =
                ReportTableRow(
                    listOf(
                        totalWithCount(invoices.size),
                        "",
                        Money.format(invoices.sumOf { it.totalAmount }),
                        Money.format(invoices.sumOf { it.paidAmount }),
                        Money.format(invoices.sumOf { it.unpaidAmount }),
                    ),
                    isEmphasized = true,
                ),
            notes =
                listOf(
                    "الفواتير الملغاة مستبعدة (انظر تقرير الفواتير الملغاة). المتبقي = الإجمالي − المدفوع وقت الشراء، " +
                        "ولا يشمل ما سُدِّد لاحقًا ولا المرتجعات.",
                ),
        )
    }
}
