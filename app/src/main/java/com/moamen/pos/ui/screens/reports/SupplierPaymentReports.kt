package com.moamen.pos.ui.screens.reports

import com.moamen.pos.data.StatementEntryType
import com.moamen.pos.data.SupplierLedgerRaw
import com.moamen.pos.data.SupplierPaymentMovementRow
import com.moamen.pos.data.SupplierStatementEngine
import com.moamen.pos.data.model.PurchasePaymentType
import com.moamen.pos.ui.screens.reports.SupplierReports.BALANCE_NOTE
import com.moamen.pos.ui.screens.reports.SupplierReports.CASH_LABEL
import com.moamen.pos.ui.screens.reports.SupplierReports.NONE_LABEL
import com.moamen.pos.ui.screens.reports.SupplierReports.TOTAL_LABEL
import com.moamen.pos.ui.screens.reports.SupplierReports.limitNotes
import com.moamen.pos.ui.screens.reports.SupplierReports.paymentText
import com.moamen.pos.ui.screens.reports.SupplierReports.supplierLabel
import com.moamen.pos.ui.screens.reports.SupplierReports.totalWithCount
import com.moamen.pos.util.Money
import com.moamen.pos.util.Qty

internal object SupplierPaymentReports {
    fun supplierInvoicesTotal(
        def: ReportDef,
        raw: SupplierLedgerRaw,
        from: Long,
    ): ReportTable {
        val columns =
            listOf(
                ReportColumn("طريقة الدفع", 2f),
                ReportColumn("المبلغ", 1.2f, ReportColumnAlign.END),
            )
        val invoices = raw.invoices.filter { it.createdAt >= from }
        if (invoices.isEmpty()) return ReportTable(title = def.titleAr, columns = columns)

        val bankPaid = invoices.filter { isBank(it.paymentType) }.sumOf { it.paidAmount }
        val paid = invoices.sumOf { it.paidAmount }
        val cashPaid = paid - bankPaid
        val unpaid = invoices.sumOf { it.unpaidAmount }
        val total = invoices.sumOf { it.totalAmount }
        val count = invoices.size
        return ReportTable(
            title = def.titleAr,
            columns = columns,
            rows =
                listOf(
                    ReportTableRow(listOf(CASH_LABEL, Money.format(cashPaid))),
                    ReportTableRow(listOf("بنكي", Money.format(bankPaid))),
                    ReportTableRow(listOf("آجل", Money.format(unpaid))),
                ),
            totals = ReportTableRow(listOf(TOTAL_LABEL, Money.format(cashPaid + bankPaid + unpaid)), isEmphasized = true),
            summary =
                listOf(
                    ReportSummaryLine("عدد الفواتير", count.toString()),
                    ReportSummaryLine("إجمالي الفواتير", Money.format(total)),
                    ReportSummaryLine("المدفوع وقت الشراء", Money.format(paid)),
                    ReportSummaryLine("المتبقي (الآجل)", Money.format(unpaid)),
                    ReportSummaryLine("متوسط الفاتورة", Money.format(if (count > 0) total / count else 0L)),
                ),
            notes = listOf("الفواتير الملغاة مستبعدة والمرتجعات غير مخصومة. المدفوع يُوزَّع على نقدي وبنكي بحسب طريقة دفع الفاتورة."),
        )
    }

    private fun isBank(paymentType: String): Boolean = PurchasePaymentType.normalize(paymentType, PurchasePaymentType.CASH) == PurchasePaymentType.BANK

    // ------------------------------------------------------------------
    // سندات الصرف والقبض (مشتقة، بلا أرقام سندات)
    // ------------------------------------------------------------------

    private fun paymentText(
        reason: String,
        supplierName: String,
    ): String = SupplierStatementEngine.paymentNote(reason, supplierName).ifBlank { NONE_LABEL }

    /** سندات الصرف لمورد = دفعات السداد التي دفعناها له من الصندوق. */
    fun supplierPaymentVouchers(
        def: ReportDef,
        raw: SupplierLedgerRaw,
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
        val supplierName = raw.supplier?.name.orEmpty()
        val payments = raw.payments.filter { it.createdAt >= from }.sortedBy { it.createdAt }
        val notes =
            limitNotes(
                def,
                mutableListOf(
                    "كل صف = دفعة سداد دفعناها للمورد من الصندوق. المدفوع وقت الشراء داخل الفاتورة ليس سندًا مستقلًا (انظر تقرير الفواتير لمورد).",
                ),
            )
        if (payments.isEmpty()) return ReportTable(title = def.titleAr, columns = columns, notes = notes)
        return ReportTable(
            title = def.titleAr,
            columns = columns,
            rows =
                payments.map { p ->
                    ReportTableRow(
                        listOf(formats.dateTime(p.createdAt), CASH_LABEL, Money.format(p.amount), paymentText(p.reason, supplierName)),
                    )
                },
            totals =
                ReportTableRow(
                    listOf(totalWithCount(payments.size), "", Money.format(payments.sumOf { it.amount }), ""),
                    isEmphasized = true,
                ),
            notes = notes,
        )
    }

    /** سندات القبض لمورد = ما ردّه لنا نقدًا (مرتجعات رُدّت نقدًا، وفواتير مُلغاة كانت مدفوعة نقدًا). */
    fun supplierReceipts(
        def: ReportDef,
        raw: SupplierLedgerRaw,
        from: Long,
        formats: ReportFormats,
    ): ReportTable {
        val columns =
            listOf(
                ReportColumn("التاريخ", 1.5f),
                ReportColumn("البيان", 1.4f),
                ReportColumn("المرجع", 1.1f),
                ReportColumn("المبلغ", 1.1f, ReportColumnAlign.END),
            )

        class Receipt(
            val time: Long,
            val kind: String,
            val ref: String,
            val amount: Long,
        )
        val receipts = ArrayList<Receipt>()
        raw.returns.filter { it.createdAt >= from && !SupplierStatementEngine.isAccountRefund(it.refundMethod) }.forEach { r ->
            receipts.add(Receipt(r.createdAt, "رد مرتجع نقدًا", r.returnNumber, r.amount))
        }
        raw.cancelRefunds.filter { it.refundedAt >= from }.forEach { c ->
            receipts.add(Receipt(c.refundedAt, "رد فاتورة مُلغاة", c.invoiceNumber, c.amount))
        }
        receipts.sortBy { it.time }
        val notes =
            limitNotes(
                def,
                mutableListOf(
                    "كل صف = مبلغ ردّه المورد للصندوق نقدًا عن مرتجع أو عن فاتورة مُلغاة كانت مدفوعة نقدًا. " +
                        "المرتجع المخصوم من حساب المورد لا يُعدّ قبضًا ويظهر في كشف الحساب.",
                ),
            )
        if (receipts.isEmpty()) return ReportTable(title = def.titleAr, columns = columns, notes = notes)
        return ReportTable(
            title = def.titleAr,
            columns = columns,
            rows =
                receipts.map { r ->
                    ReportTableRow(listOf(formats.dateTime(r.time), r.kind, r.ref, Money.format(r.amount)))
                },
            totals =
                ReportTableRow(
                    listOf(totalWithCount(receipts.size), "", "", Money.format(receipts.sumOf { it.amount })),
                    isEmphasized = true,
                ),
            notes = notes,
        )
    }

    // ------------------------------------------------------------------
    // حركة التسديد لمورد
    // ------------------------------------------------------------------

    fun supplierSettlement(
        def: ReportDef,
        raw: SupplierLedgerRaw,
        from: Long,
        formats: ReportFormats,
    ): ReportTable {
        val st = SupplierStatementEngine.build(raw, from)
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
                            CASH_LABEL,
                            Money.format(e.decrease),
                            Money.format(e.balanceAfter + e.decrease),
                            Money.format(e.balanceAfter),
                        ),
                    )
                },
            totals =
                ReportTableRow(
                    listOf(totalWithCount(payments.size), "", Money.format(payments.sumOf { it.decrease }), "", ""),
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
    // إجمالي حسب الصنف لمورد
    // ------------------------------------------------------------------

    private class ItemAcc(
        val name: String,
        val unit: String,
    ) {
        var qty = 0L
        var total = 0L
    }

    fun supplierItemsTotal(
        def: ReportDef,
        raw: SupplierLedgerRaw,
    ): ReportTable {
        val columns =
            listOf(
                ReportColumn("الصنف", 2f),
                ReportColumn("الكمية", 1.2f, ReportColumnAlign.CENTER),
                ReportColumn("الإجمالي", 1.2f, ReportColumnAlign.END),
            )
        if (raw.items.isEmpty()) return ReportTable(title = def.titleAr, columns = columns)

        val byItem = LinkedHashMap<Long, ItemAcc>()
        raw.items.forEach { item ->
            val acc = byItem.getOrPut(item.stockItemId) { ItemAcc(item.itemName, item.unit) }
            acc.qty += item.quantity
            acc.total += item.totalCost
        }
        val items = byItem.values.sortedWith(compareByDescending<ItemAcc> { it.total }.thenBy { it.name })
        return ReportTable(
            title = def.titleAr,
            columns = columns,
            rows =
                items.map { a ->
                    ReportTableRow(listOf(a.name, Qty.format(a.qty, a.unit), Money.format(a.total)))
                },
            totals = ReportTableRow(listOf(TOTAL_LABEL, "", Money.format(items.sumOf { it.total })), isEmphasized = true),
            notes =
                listOf(
                    "بنود فواتير الفترة غير الملغاة فقط، والمرتجعات غير مخصومة. الإجمالي = تكلفة البند في الفاتورة. " +
                        "الكميات تُجمع بوحدة الصنف المسجَّلة.",
                ),
        )
    }

    // ------------------------------------------------------------------
    // حركة السداد للموردين
    // ------------------------------------------------------------------

    fun paymentsMovement(
        def: ReportDef,
        rows: List<SupplierPaymentMovementRow>,
        formats: ReportFormats,
    ): ReportTable {
        val columns =
            listOf(
                ReportColumn("التاريخ", 1.5f),
                ReportColumn("المورد", 1.6f),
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
                            supplierLabel(p.supplierName),
                            CASH_LABEL,
                            Money.format(p.amount),
                            paymentText(p.reason, p.supplierName),
                        ),
                    )
                },
            totals =
                ReportTableRow(
                    listOf(totalWithCount(rows.size), "", "", Money.format(rows.sumOf { it.amount }), ""),
                    isEmphasized = true,
                ),
            notes = listOf("كل صف = دفعة سداد لمورد من الصندوق، من الأقدم إلى الأحدث."),
        )
    }

    fun paymentsByMethod(
        def: ReportDef,
        rows: List<SupplierPaymentMovementRow>,
    ): ReportTable {
        val columns =
            listOf(
                ReportColumn("المورد", 2f),
                ReportColumn("الدفعات", 0.9f, ReportColumnAlign.CENTER),
                ReportColumn("نقدي", 1.1f, ReportColumnAlign.END),
                ReportColumn("الإجمالي", 1.1f, ReportColumnAlign.END),
            )
        val notes = limitNotes(def, mutableListOf("كل دفعات سداد الموردين تُسجَّل نقدية من الصندوق، فكل المبالغ في عمود «نقدي».")).toList()
        if (rows.isEmpty()) return ReportTable(title = def.titleAr, columns = columns, notes = notes)

        class Acc(
            val name: String,
        ) {
            var count = 0
            var total = 0L
        }
        val bySupplier = LinkedHashMap<Long, Acc>()
        rows.forEach { p ->
            val acc = bySupplier.getOrPut(p.supplierId) { Acc(p.supplierName) }
            acc.count += 1
            acc.total += p.amount
        }
        val suppliers = bySupplier.values.sortedWith(compareByDescending<Acc> { it.total }.thenBy { it.name })
        val total = suppliers.sumOf { it.total }
        return ReportTable(
            title = def.titleAr,
            columns = columns,
            rows =
                suppliers.map { a ->
                    ReportTableRow(listOf(supplierLabel(a.name), a.count.toString(), Money.format(a.total), Money.format(a.total)))
                },
            totals =
                ReportTableRow(
                    listOf(
                        totalWithCount(suppliers.size),
                        suppliers.sumOf { it.count }.toString(),
                        Money.format(total),
                        Money.format(total),
                    ),
                    isEmphasized = true,
                ),
            notes = notes,
        )
    }
}
