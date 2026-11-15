package com.moamen.pos.ui.screens.reports

import com.moamen.pos.data.CustomerBalanceCheck
import com.moamen.pos.data.CustomerInfoRow
import com.moamen.pos.data.CustomerItemRow
import com.moamen.pos.data.CustomerLedgerRaw
import com.moamen.pos.data.CustomerOrderRow
import com.moamen.pos.data.CustomerPaymentMovementRow
import com.moamen.pos.data.CustomerReceivableRow
import com.moamen.pos.data.CustomerReceivablesRaw
import com.moamen.pos.data.CustomerStatementEngine
import com.moamen.pos.data.OrderPaymentSplit
import com.moamen.pos.data.ReturnSettlement
import com.moamen.pos.data.StatementEntryType
import com.moamen.pos.data.dao.ReconciliationDao
import com.moamen.pos.data.dao.ReportDao
import com.moamen.pos.util.Money
import com.moamen.pos.util.Qty

/*
 * خطة صفحة الاستعلامات — المرحلة 3 (العملاء): مُنشئات التقارير الـ13.
 * كل مُنشئ دالة خالصة تأخذ صفوف [ReportDao] وتُرجع [ReportTable]؛ فهي قابلة للاختبار بلا واجهة.
 * كشف الحساب والأرصدة تُحسب في [CustomerStatementEngine] (بنفس معادلة ReconciliationDao)، والمبالغ بالقرش وتُنسَّق عبر Money.format فقط.
 * رصيد العميل موقَّع: موجب = عليه (دين)، سالب = له.
 */
object CustomerReports {
    /** الصفوف التي لا تحتاج اختيار عميل. */
    private val GENERAL_IDS: Set<String> =
        setOf(
            "customers_receivables",
            "customers_payments_movement",
            "customers_payments_by_method",
        )

    /** الصفوف التي تُبنى لعميل مختار (معامل CUSTOMER). */
    private val CUSTOMER_IDS: Set<String> =
        setOf(
            "customer_statement",
            "customer_reconciliation",
            "customer_opening_cash",
            "customer_invoices",
            "customer_invoices_total",
            "customer_returns",
            "customer_receipts",
            "customer_payment_vouchers",
            "customer_settlement_movement",
            "customer_items_total",
        )

    /** كل صفوف هذه المرحلة (13 صفًا). */
    val BUILT_IDS: Set<String> = GENERAL_IDS + CUSTOMER_IDS

    private const val TOTAL_LABEL = "الإجمالي"
    private const val NONE_LABEL = "—"
    private const val BALANCE_NOTE = "الرصيد الموجب = على العميل (دين)، والسالب = له."

    fun isBuilt(def: ReportDef): Boolean = def.id in BUILT_IDS

    /** يقرأ بيانات الصف من [dao] و[reconciliation] ويبني جدوله. أي صف لم يُبنَ بعد يرجع الجدول المؤقت. */
    suspend fun build(
        request: ReportRequest,
        dao: ReportDao,
        reconciliation: ReconciliationDao,
        formats: ReportFormats = ReportFormats(),
    ): ReportTable {
        val def = request.def
        val from = request.fromMillis
        val to = request.toMillis
        return when (def.id) {
            "customers_receivables" -> {
                receivables(def, dao.loadCustomerReceivables(from, to))
            }

            "customers_payments_movement" -> {
                paymentsMovement(def, dao.getCustomerPaymentRowsInRange(from, to), formats)
            }

            "customers_payments_by_method" -> {
                paymentsByMethod(def, dao.getCustomerPaymentRowsInRange(from, to))
            }

            "customer_reconciliation" -> {
                val customerId = customerIdOf(request) ?: return needCustomer(def)
                // المطابقة على كل الحركات منذ البداية لا على الفترة، لأنها تقارن الرصيد المخزَّن الحالي بما تقوله الحركات
                val raw = dao.loadCustomerLedger(customerId, 0L, Long.MAX_VALUE)
                val check = reconciliation.reconcileCustomerBalances().firstOrNull { it.customerId == customerId }
                reconciliationReport(def, raw, check)
            }

            in CUSTOMER_IDS -> {
                val customerId = customerIdOf(request) ?: return needCustomer(def)
                customerReport(request, dao.loadCustomerLedger(customerId, from, to), formats)
            }

            else -> {
                ReportTables.pending(def)
            }
        }
    }

    private fun customerIdOf(request: ReportRequest): Long? = request.params[ReportParam.CUSTOMER]?.key?.toLongOrNull()

    private fun needCustomer(def: ReportDef): ReportTable =
        ReportTable(
            title = def.titleAr,
            notes = listOf("اختر عميلًا لعرض هذا التقرير."),
            emptyMessage = "لم يُختر عميل",
        )

    private fun customerNotFound(def: ReportDef): ReportTable =
        ReportTable(
            title = def.titleAr,
            notes = listOf("العميل المختار غير موجود."),
            emptyMessage = "العميل غير موجود",
        )

    /** يضيف قيد البيانات (للصفوف ⚠️) إلى الملاحظات. */
    private fun limitNotes(
        def: ReportDef,
        notes: MutableList<String>,
    ): MutableList<String> {
        def.limitationAr?.let { notes.add("قيد البيانات: $it") }
        return notes
    }

    private fun customerReport(
        request: ReportRequest,
        raw: CustomerLedgerRaw,
        formats: ReportFormats,
    ): ReportTable {
        val def = request.def
        val customer = raw.customer ?: return customerNotFound(def)
        val from = request.fromMillis
        return when (def.id) {
            "customer_statement" -> {
                customerStatement(
                    def,
                    raw,
                    customer,
                    from,
                    detailed = request.isOptionOn("detailed"),
                    hideBalance = request.isOptionOn("hide_balance_column"),
                    hideOpening = request.isOptionOn("hide_opening_balance"),
                    showCash = request.isOptionOn("show_cash_invoices"),
                    formats = formats,
                )
            }

            "customer_opening_cash" -> {
                openingCash(def, raw, from, formats)
            }

            "customer_invoices" -> {
                customerInvoices(def, raw, from, formats)
            }

            "customer_invoices_total" -> {
                customerInvoicesTotal(def, raw, from)
            }

            "customer_returns" -> {
                customerReturns(def, raw, from, formats)
            }

            "customer_receipts" -> {
                customerReceipts(def, raw, from, formats)
            }

            "customer_payment_vouchers" -> {
                customerPaymentVouchers(def, raw, from, formats)
            }

            "customer_settlement_movement" -> {
                customerSettlement(def, raw, from, formats)
            }

            "customer_items_total" -> {
                customerItemsTotal(def, raw)
            }

            else -> {
                ReportTables.pending(def)
            }
        }
    }

    // ------------------------------------------------------------------
    // ذمم العملاء
    // ------------------------------------------------------------------

    /**
     * أرصدة العملاء غير الصفرية (الأعلى دينًا أولًا) + إحصائيات العملاء التي كان يعرضها التبويب القديم
     * (عدد العملاء، نقاط الولاء، الفواتير المرتبطة بعملاء مسجلين في الفترة).
     */
    fun receivables(
        def: ReportDef,
        raw: CustomerReceivablesRaw,
    ): ReportTable {
        val columns =
            listOf(
                ReportColumn("العميل", 2f),
                ReportColumn("الهاتف", 1.4f),
                ReportColumn("الرصيد", 1.2f, ReportColumnAlign.END),
            )
        val withBalance =
            raw.customers
                .filter { it.balance != 0L }
                .sortedWith(compareByDescending<CustomerReceivableRow> { it.balance }.thenBy { it.name })
        val owed = raw.customers.filter { it.balance > 0L }.sumOf { it.balance }
        val owedToCustomers = raw.customers.filter { it.balance < 0L }.sumOf { -it.balance }

        val rows =
            withBalance.map { c ->
                ReportTableRow(listOf(c.name, c.phone.ifBlank { NONE_LABEL }, Money.format(c.balance)))
            }
        return ReportTable(
            title = def.titleAr,
            columns = columns,
            rows = rows,
            totals =
                if (rows.isEmpty()) {
                    null
                } else {
                    ReportTableRow(
                        listOf("$TOTAL_LABEL (${withBalance.size})", "", Money.format(withBalance.sumOf { it.balance })),
                        isEmphasized = true,
                    )
                },
            summary =
                listOf(
                    ReportSummaryLine("إجمالي العملاء المسجلين بالنظام", "${raw.customers.size} عميل"),
                    ReportSummaryLine("إجمالي رصيد نقاط الولاء للعملاء", "${raw.customers.sumOf { it.points }} نقطة"),
                    ReportSummaryLine("فواتير مرتبطة بعملاء مسجلين بالفترة", "${raw.linkedOrders} فاتورة"),
                    ReportSummaryLine("إجمالي الذمم على العملاء", Money.format(owed)),
                    ReportSummaryLine("إجمالي أرصدة العملاء لنا (لهم)", Money.format(owedToCustomers)),
                    ReportSummaryLine("صافي الذمم", Money.format(owed - owedToCustomers)),
                ),
            notes =
                listOf(
                    BALANCE_NOTE,
                    "الأرصدة هي الرصيد المخزَّن الحالي لكل عميل (لا تتأثر بالفترة)؛ الفترة تخص الفواتير المرتبطة فقط.",
                ),
            emptyMessage = "لا توجد أرصدة آجلة على أي عميل",
        )
    }

    // ------------------------------------------------------------------
    // كشف حساب عميل
    // ------------------------------------------------------------------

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
                    methodLabel(p.method) + (if (p.note.isNotBlank()) " — " + p.note.trim() else ""),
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
    private fun methodKind(method: String): Int =
        when {
            OrderPaymentSplit.isCashMethod(method) -> 0
            OrderPaymentSplit.isCardMethod(method) -> 1
            else -> 2
        }

    private fun methodLabel(method: String): String =
        when (methodKind(method)) {
            0 -> "نقدي"
            1 -> "بطاقة"
            else -> method.trim().ifEmpty { "QR" }
        }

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
                            methodLabel(p.method),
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
            byCustomer.getOrPut(p.customerId) { Acc(p.customerName) }.byKind[methodKind(p.method)] += p.amount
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
