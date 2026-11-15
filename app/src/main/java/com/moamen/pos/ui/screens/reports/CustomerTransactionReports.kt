package com.moamen.pos.ui.screens.reports

import com.moamen.pos.data.CustomerLedgerRaw
import com.moamen.pos.data.CustomerStatementEngine
import com.moamen.pos.data.OrderPaymentSplit
import com.moamen.pos.data.ReturnSettlement
import com.moamen.pos.data.StatementEntryType
import com.moamen.pos.util.Money
import com.moamen.pos.util.Qty

object CustomerTransactionReports {
    fun customerReturns(
        def: ReportDef,
        raw: CustomerLedgerRaw,
        from: Long,
        formats: ReportFormats,
    ): ReportTable {
        val columns =
            listOf(
                ReportColumn("المرتجع", 1.1f),
                ReportColumn("الفاتورة", 1.1f),
                ReportColumn("التاريخ", 1.5f),
                ReportColumn("القيمة", 1f, ReportColumnAlign.END),
                ReportColumn("طريقة الرد", 1f),
                ReportColumn("السبب", 1.4f),
            )
        val returns = raw.returns.filter { it.createdAt >= from }.sortedByDescending { it.createdAt }
        if (returns.isEmpty()) return ReportTable(title = def.titleAr, columns = columns)
        return ReportTable(
            title = def.titleAr,
            columns = columns,
            rows =
                returns.map { r ->
                    ReportTableRow(
                        listOf(
                            r.returnNumber,
                            r.orderNumber,
                            formats.dateTime(r.createdAt),
                            Money.format(r.refundAmount),
                            r.refundMethod,
                            r.reason.ifBlank { NONE_LABEL },
                        ),
                    )
                },
            totals =
                ReportTableRow(
                    listOf("$TOTAL_LABEL (${returns.size})", "", "", Money.format(returns.sumOf { it.refundAmount }), "", ""),
                    isEmphasized = true,
                ),
            notes =
                listOf(
                    "القيمة = قيمة المرتجع الكاملة؛ وما يُرد فعليًا أقل منها إن كان على الفاتورة دين آجل يُلغى بنسبة المرتجع.",
                ),
        )
    }

    // ------------------------------------------------------------------
    // سندات القبض والصرف (مشتقة، بلا أرقام سندات)
    // ------------------------------------------------------------------

    fun customerReceipts(
        def: ReportDef,
        raw: CustomerLedgerRaw,
        from: Long,
        formats: ReportFormats,
    ): ReportTable {
        val columns =
            listOf(
                ReportColumn("التاريخ", 1.5f),
                ReportColumn("الطريقة", 1f),
                ReportColumn("المبلغ", 1.1f, ReportColumnAlign.END),
                ReportColumn("البيان", 2f),
            )
        val payments = raw.payments.filter { it.createdAt >= from }.sortedBy { it.createdAt }
        if (payments.isEmpty()) {
            return ReportTable(title = def.titleAr, columns = columns, notes = limitNotes(def, mutableListOf()))
        }
        return ReportTable(
            title = def.titleAr,
            columns = columns,
            rows =
                payments.map { p ->
                    ReportTableRow(
                        listOf(formats.dateTime(p.createdAt), methodLabel(p.method), Money.format(p.amount), p.note.ifBlank { NONE_LABEL }),
                    )
                },
            totals =
                ReportTableRow(
                    listOf("$TOTAL_LABEL (${payments.size})", "", Money.format(payments.sumOf { it.amount }), ""),
                    isEmphasized = true,
                ),
            notes =
                limitNotes(
                    def,
                    mutableListOf("كل صف = دفعة سداد استلمناها من العميل؛ والمدفوع نقدًا منها مسجَّل أيضًا في حركة الصندوق."),
                ),
        )
    }

    fun customerPaymentVouchers(
        def: ReportDef,
        raw: CustomerLedgerRaw,
        from: Long,
        formats: ReportFormats,
    ): ReportTable {
        val columns =
            listOf(
                ReportColumn("التاريخ", 1.5f),
                ReportColumn("المرتجع", 1.1f),
                ReportColumn("الفاتورة", 1.1f),
                ReportColumn("الطريقة", 1f),
                ReportColumn("المبلغ", 1.1f, ReportColumnAlign.END),
            )
        val refunds =
            raw.returns
                .filter {
                    it.createdAt >= from && it.settledAmount > 0L && !ReturnSettlement.isCustomerCreditRefund(it.refundMethod)
                }.sortedBy { it.createdAt }
        val notes =
            limitNotes(
                def,
                mutableListOf(
                    "كل صف = مبلغ ردّه المتجر للعميل (نقدًا أو بطاقة) عن مرتجع. الراجع على حساب العميل لا يُعدّ صرفًا، ويظهر في كشف الحساب.",
                ),
            )
        if (refunds.isEmpty()) return ReportTable(title = def.titleAr, columns = columns, notes = notes)
        return ReportTable(
            title = def.titleAr,
            columns = columns,
            rows =
                refunds.map { r ->
                    ReportTableRow(
                        listOf(formats.dateTime(r.createdAt), r.returnNumber, r.orderNumber, r.refundMethod, Money.format(r.settledAmount)),
                    )
                },
            totals =
                ReportTableRow(
                    listOf("$TOTAL_LABEL (${refunds.size})", "", "", "", Money.format(refunds.sumOf { it.settledAmount })),
                    isEmphasized = true,
                ),
            notes = notes,
        )
    }

    // ------------------------------------------------------------------
    // حركة التسديد لعميل
    // ------------------------------------------------------------------

    fun customerSettlement(
        def: ReportDef,
        raw: CustomerLedgerRaw,
        from: Long,
        formats: ReportFormats,
    ): ReportTable {
        val st = CustomerStatementEngine.build(raw, from)
        val columns =
            listOf(
                ReportColumn("التاريخ", 1.5f),
                ReportColumn("الطريقة", 1f),
                ReportColumn("المسدَّد", 1.1f, ReportColumnAlign.END),
                ReportColumn("الرصيد قبل", 1.1f, ReportColumnAlign.END),
                ReportColumn("الرصيد بعد", 1.1f, ReportColumnAlign.END),
            )
        val payments = st.entries.filter { it.type == StatementEntryType.PAYMENT }
        if (payments.isEmpty()) return ReportTable(title = def.titleAr, columns = columns)
        return ReportTable(
            title = def.titleAr,
            columns = columns,
            rows =
                payments.map { e ->
                    ReportTableRow(
                        listOf(
                            formats.dateTime(e.timestamp),
                            methodLabel(e.note.substringBefore(" — ")),
                            Money.format(e.credit),
                            Money.format(e.balanceAfter + e.credit),
                            Money.format(e.balanceAfter),
                        ),
                    )
                },
            totals =
                ReportTableRow(
                    listOf("$TOTAL_LABEL (${payments.size})", "", Money.format(payments.sumOf { it.credit }), "", ""),
                    isEmphasized = true,
                ),
            summary =
                listOf(
                    ReportSummaryLine("الرصيد قبل الفترة", Money.format(st.openingBalance)),
                    ReportSummaryLine("الرصيد في نهاية الفترة", Money.format(st.closingBalance)),
                ),
            notes = listOf(BALANCE_NOTE, "الرصيد قبل/بعد يتبع ترتيب الحركات كلها (فواتير ومرتجعات وسداد) وليس السداد وحده."),
        )
    }

    // ------------------------------------------------------------------
    // إجمالي حسب الصنف لعميل
    // ------------------------------------------------------------------

    private class ItemAcc(
        val name: String,
    ) {
        var qty = 0L
        var gross = 0L
        var discount = 0L
        var net = 0L
    }

    fun customerItemsTotal(
        def: ReportDef,
        raw: CustomerLedgerRaw,
    ): ReportTable {
        val columns =
            listOf(
                ReportColumn("الصنف", 2f),
                ReportColumn("الكمية", 1f, ReportColumnAlign.CENTER),
                ReportColumn("الإجمالي", 1.2f, ReportColumnAlign.END),
                ReportColumn("الخصم", 1f, ReportColumnAlign.END),
                ReportColumn("الصافي", 1.2f, ReportColumnAlign.END),
            )
        if (raw.items.isEmpty()) return ReportTable(title = def.titleAr, columns = columns)

        val byProduct = LinkedHashMap<Long, ItemAcc>()
        raw.items.forEach { item ->
            val gross = Money.multiplyPriceByQty(item.unitPrice, item.quantity)
            val acc = byProduct.getOrPut(item.productId) { ItemAcc(item.productName) }
            acc.qty += item.quantity
            acc.gross += gross
            acc.discount += item.discountAmount
            acc.net += (gross - item.discountAmount).coerceAtLeast(0L)
        }
        val items = byProduct.values.sortedWith(compareByDescending<ItemAcc> { it.net }.thenBy { it.name })
        return ReportTable(
            title = def.titleAr,
            columns = columns,
            rows =
                items.map { a ->
                    ReportTableRow(listOf(a.name, Qty.format(a.qty), Money.format(a.gross), Money.format(a.discount), Money.format(a.net)))
                },
            totals =
                ReportTableRow(
                    listOf(
                        TOTAL_LABEL,
                        "",
                        Money.format(items.sumOf { it.gross }),
                        Money.format(items.sumOf { it.discount }),
                        Money.format(items.sumOf { it.net }),
                    ),
                    isEmphasized = true,
                ),
            notes =
                listOf(
                    "بنود الفواتير غير الملغاة فقط والمرتجعات غير مخصومة. الصافي = الكمية × السعر − خصم البند؛ " +
                        "خصم الفاتورة والضريبة ورسوم التوصيل خارجه.",
                ),
        )
    }

    // ------------------------------------------------------------------
    // حركة السداد للعملاء
    // ------------------------------------------------------------------

    /** 0 = نقدي، 1 = بطاقة، 2 = غير ذلك (يُحسب QR كما في الفواتير). */
    internal fun methodKind(method: String): Int =
        when {
            OrderPaymentSplit.isCashMethod(method) -> 0
            OrderPaymentSplit.isCardMethod(method) -> 1
            else -> 2
        }

    internal fun methodLabel(method: String): String =
        when (methodKind(method)) {
            0 -> "نقدي"
            1 -> "بطاقة"
            else -> method.trim().ifEmpty { "QR" }
        }
}
