package com.moamen.pos.ui.screens.reports

import com.moamen.pos.data.CancelledPurchaseRow
import com.moamen.pos.data.PurchasesReportRaw
import com.moamen.pos.data.StatementEntryType
import com.moamen.pos.data.SupplierInfoRow
import com.moamen.pos.data.SupplierLedgerRaw
import com.moamen.pos.data.SupplierPaymentMovementRow
import com.moamen.pos.data.SupplierRemainingRaw
import com.moamen.pos.data.SupplierRemainingRow
import com.moamen.pos.data.SupplierStatementEngine
import com.moamen.pos.data.dao.ReportDao
import com.moamen.pos.data.model.PurchasePaymentType
import com.moamen.pos.util.Money
import com.moamen.pos.util.Qty

/*
 * خطة صفحة الاستعلامات — المرحلة 4 (المشتريات والموردون): مُنشئات التقارير الـ13.
 * كل مُنشئ دالة خالصة تأخذ صفوف [ReportDao] وتُرجع [ReportTable]؛ فهي قابلة للاختبار بلا واجهة.
 * كشف الحساب والأرصدة تُحسب في [SupplierStatementEngine] (بنفس معادلة ReconciliationDao.reconcileSupplierBalances)،
 * والمبالغ بالقرش وتُنسَّق عبر Money.format فقط. رصيد المورد موقَّع: موجب = على المتجر للمورد (دين)، سالب = للمتجر عنده.
 *
 * صفّا «عرض فواتير المشتريات» و«تقرير بالفواتير المرتجع — مشتريات» يبقيان على عرضهما التفاعلي المنقول من الصفحة القديمة
 * (legacyView: تفاصيل الفاتورة، طباعة، إلغاء...) ولا يُستبدلان بجدول مسطّح، كما في صفوف المبيعات في المرحلة 2.
 */
object SupplierReports {
    /** الصفوف التي لا تحتاج اختيار مورد. */
    private val GENERAL_IDS: Set<String> =
        setOf(
            "purchases_report",
            "purchase_cancelled",
            "suppliers_remaining",
            "suppliers_payments_movement",
            "suppliers_payments_by_method",
        )

    /** الصفوف التي تُبنى لمورد مختار (معامل SUPPLIER). */
    private val SUPPLIER_IDS: Set<String> =
        setOf(
            "supplier_statement",
            "supplier_opening_cash",
            "supplier_invoices",
            "supplier_invoices_total",
            "supplier_payment_vouchers",
            "supplier_receipts",
            "supplier_settlement_movement",
            "supplier_items_total",
        )

    /** صفوف هذه المرحلة التي تُبنى كجداول (13 صفًا)؛ والصفان الباقيان قديمان منقولان. */
    val BUILT_IDS: Set<String> = GENERAL_IDS + SUPPLIER_IDS

    private const val TOTAL_LABEL = "الإجمالي"
    private const val NONE_LABEL = "—"
    private const val CASH_LABEL = "نقدي"
    private const val BALANCE_NOTE = "الرصيد الموجب = على المتجر للمورد (دين)، والسالب = للمتجر عند المورد."

    fun isBuilt(def: ReportDef): Boolean = def.id in BUILT_IDS

    /** يقرأ بيانات الصف من [dao] ويبني جدوله. أي صف لم يُبنَ بعد يرجع الجدول المؤقت. */
    suspend fun build(
        request: ReportRequest,
        dao: ReportDao,
        formats: ReportFormats = ReportFormats(),
    ): ReportTable {
        val def = request.def
        val from = request.fromMillis
        val to = request.toMillis
        return when (def.id) {
            "purchases_report" -> {
                purchasesReport(def, dao.loadPurchasesReport(from, to), formats)
            }

            "purchase_cancelled" -> {
                purchaseCancelled(def, dao.getCancelledPurchases(from, to), formats)
            }

            "suppliers_remaining" -> {
                suppliersRemaining(def, dao.loadSupplierRemaining(from, to))
            }

            "suppliers_payments_movement" -> {
                paymentsMovement(def, dao.getSupplierPaymentRowsInRange(from, to), formats)
            }

            "suppliers_payments_by_method" -> {
                paymentsByMethod(def, dao.getSupplierPaymentRowsInRange(from, to))
            }

            in SUPPLIER_IDS -> {
                val supplierId = supplierIdOf(request) ?: return needSupplier(def)
                supplierReport(request, dao.loadSupplierLedger(supplierId, from, to), formats)
            }

            else -> {
                ReportTables.pending(def)
            }
        }
    }

    private fun supplierIdOf(request: ReportRequest): Long? = request.params[ReportParam.SUPPLIER]?.key?.toLongOrNull()

    private fun needSupplier(def: ReportDef): ReportTable =
        ReportTable(
            title = def.titleAr,
            notes = listOf("اختر موردًا لعرض هذا التقرير."),
            emptyMessage = "لم يُختر مورد",
        )

    private fun supplierNotFound(def: ReportDef): ReportTable =
        ReportTable(
            title = def.titleAr,
            notes = listOf("المورد المختار غير موجود."),
            emptyMessage = "المورد غير موجود",
        )

    /** يضيف قيد البيانات (للصفوف ⚠️) إلى الملاحظات. */
    private fun limitNotes(
        def: ReportDef,
        notes: MutableList<String>,
    ): MutableList<String> {
        def.limitationAr?.let { notes.add("قيد البيانات: $it") }
        return notes
    }

    private fun totalWithCount(count: Int): String = "$TOTAL_LABEL ($count)"

    private fun supplierLabel(name: String): String = name.trim().ifEmpty { NONE_LABEL }

    private fun supplierReport(
        request: ReportRequest,
        raw: SupplierLedgerRaw,
        formats: ReportFormats,
    ): ReportTable {
        val def = request.def
        val supplier = raw.supplier ?: return supplierNotFound(def)
        val from = request.fromMillis
        return when (def.id) {
            "supplier_statement" -> {
                supplierStatement(
                    def,
                    raw,
                    supplier,
                    from,
                    detailed = request.isOptionOn("detailed"),
                    hideBalance = request.isOptionOn("hide_balance_column"),
                    hideOpening = request.isOptionOn("hide_opening_balance"),
                    showCash = request.isOptionOn("show_cash_invoices"),
                    formats = formats,
                )
            }

            "supplier_opening_cash" -> {
                openingCash(def, raw, from, formats)
            }

            "supplier_invoices" -> {
                supplierInvoices(def, raw, from, formats)
            }

            "supplier_invoices_total" -> {
                supplierInvoicesTotal(def, raw, from)
            }

            "supplier_payment_vouchers" -> {
                supplierPaymentVouchers(def, raw, from, formats)
            }

            "supplier_receipts" -> {
                supplierReceipts(def, raw, from, formats)
            }

            "supplier_settlement_movement" -> {
                supplierSettlement(def, raw, from, formats)
            }

            "supplier_items_total" -> {
                supplierItemsTotal(def, raw)
            }

            else -> {
                ReportTables.pending(def)
            }
        }
    }

    // ------------------------------------------------------------------
    // المشتريات
    // ------------------------------------------------------------------

    /**
     * مشتريات الفترة يومًا بيوم: عدد الفواتير والإجمالي والمدفوع والآجل، ومرتجعات المشتريات بتاريخ تنفيذها، والصافي بعدها.
     * الفواتير الملغاة مستبعدة (انظر «تقرير بفواتير المشتريات التي تم إلغاؤها»).
     */
    fun purchasesReport(
        def: ReportDef,
        raw: PurchasesReportRaw,
        formats: ReportFormats,
    ): ReportTable {
        class Acc {
            var count = 0
            var total = 0L
            var paid = 0L
            var returns = 0L
        }
        val byDay = java.util.TreeMap<Long, Acc>()
        raw.purchases.forEach { b ->
            val a = byDay.getOrPut(formats.startOfDay(b.bucketStart)) { Acc() }
            a.count += b.count
            a.total += b.total
            a.paid += b.paid
        }
        raw.returns.forEach { r ->
            byDay.getOrPut(formats.startOfDay(r.bucketStart)) { Acc() }.returns += r.amount
        }
        val columns =
            listOf(
                ReportColumn("التاريخ", 1.5f),
                ReportColumn("الفواتير", 0.8f, ReportColumnAlign.CENTER),
                ReportColumn("الإجمالي", 1.2f, ReportColumnAlign.END),
                ReportColumn("المدفوع", 1.1f, ReportColumnAlign.END),
                ReportColumn("الآجل", 1f, ReportColumnAlign.END),
                ReportColumn("المرتجعات", 1.1f, ReportColumnAlign.END),
                ReportColumn("الصافي", 1.1f, ReportColumnAlign.END),
            )
        if (byDay.isEmpty()) return ReportTable(title = def.titleAr, columns = columns)

        val rows =
            byDay.map { (dayStart, a) ->
                ReportTableRow(
                    listOf(
                        formats.day(dayStart),
                        a.count.toString(),
                        Money.format(a.total),
                        Money.format(a.paid),
                        Money.format(a.total - a.paid),
                        Money.format(a.returns),
                        Money.format(a.total - a.returns),
                    ),
                )
            }
        val count = raw.purchases.sumOf { it.count }
        val total = raw.purchases.sumOf { it.total }
        val paid = raw.purchases.sumOf { it.paid }
        val cashPaid = raw.purchases.sumOf { it.cashPaid }
        val bankPaid = raw.purchases.sumOf { it.bankPaid }
        val returns = raw.returns.sumOf { it.amount }
        return ReportTable(
            title = def.titleAr,
            columns = columns,
            rows = rows,
            totals =
                ReportTableRow(
                    listOf(
                        TOTAL_LABEL,
                        count.toString(),
                        Money.format(total),
                        Money.format(paid),
                        Money.format(total - paid),
                        Money.format(returns),
                        Money.format(total - returns),
                    ),
                    isEmphasized = true,
                ),
            summary =
                listOf(
                    ReportSummaryLine("عدد الفواتير", count.toString()),
                    ReportSummaryLine("إجمالي المشتريات", Money.format(total)),
                    ReportSummaryLine("المدفوع نقدًا", Money.format(cashPaid)),
                    ReportSummaryLine("المدفوع بنكيًا", Money.format(bankPaid)),
                    ReportSummaryLine("الآجل (غير المدفوع)", Money.format(total - paid)),
                    ReportSummaryLine("مرتجعات المشتريات (${raw.returns.sumOf { it.count }})", Money.format(returns)),
                    ReportSummaryLine("صافي المشتريات بعد المرتجعات", Money.format(total - returns)),
                    ReportSummaryLine("متوسط الفاتورة", Money.format(if (count > 0) total / count else 0L)),
                ),
            notes =
                listOf(
                    "الفواتير الملغاة مستبعدة. المرتجعات تُحسب بتاريخ تنفيذها (وليس تاريخ فاتورة التوريد)، " +
                        "فقد تظهر في يوم ليس فيه فواتير.",
                    "الآجل = الإجمالي − المدفوع وقت الشراء، ولا يُخصم منه ما سُدِّد لاحقًا (انظر كشف حساب المورد).",
                ),
        )
    }

    fun purchaseCancelled(
        def: ReportDef,
        invoices: List<CancelledPurchaseRow>,
        formats: ReportFormats,
    ): ReportTable {
        val columns =
            listOf(
                ReportColumn("الفاتورة", 1.1f),
                ReportColumn("التاريخ", 1.4f),
                ReportColumn("المورد", 1.2f),
                ReportColumn("القيمة", 1f, ReportColumnAlign.END),
                ReportColumn("السبب", 1.6f),
                ReportColumn("بواسطة", 1f),
            )
        if (invoices.isEmpty()) return ReportTable(title = def.titleAr, columns = columns)
        val rows =
            invoices.map { p ->
                val reason = p.cancelReason?.trim()?.takeIf { it.isNotEmpty() } ?: NONE_LABEL
                val reasonCell = if (p.cancelledAt != null) reason + "\n(" + formats.dateTime(p.cancelledAt) + ")" else reason
                ReportTableRow(
                    listOf(
                        p.invoiceNumber,
                        formats.dateTime(p.createdAt),
                        supplierLabel(p.supplierName),
                        Money.format(p.totalAmount),
                        reasonCell,
                        p.cancelledByName?.takeIf { it.isNotBlank() } ?: NONE_LABEL,
                    ),
                )
            }
        return ReportTable(
            title = def.titleAr,
            columns = columns,
            rows = rows,
            totals =
                ReportTableRow(
                    listOf(totalWithCount(invoices.size), "", "", Money.format(invoices.sumOf { it.totalAmount }), "", ""),
                    isEmphasized = true,
                ),
            notes =
                listOf(
                    "التاريخ = تاريخ إنشاء الفاتورة، وعليه يُحسب إجمالي الملغاة في ملخص الأرباح. وقت الإلغاء بين قوسين تحت السبب.",
                    "الإلغاء يردّ المبلغ المدفوع نقدًا إلى الصندوق ويُسقط المتبقي من حساب المورد.",
                ),
        )
    }

    // ------------------------------------------------------------------
    // المتبقي للموردين
    // ------------------------------------------------------------------

    /** أرصدة الموردين غير الصفرية (الأعلى دينًا أولًا) مع ملخص الذمم وفواتير الفترة غير المسددة. */
    fun suppliersRemaining(
        def: ReportDef,
        raw: SupplierRemainingRaw,
    ): ReportTable {
        val columns =
            listOf(
                ReportColumn("المورد", 2f),
                ReportColumn("الهاتف", 1.4f),
                ReportColumn("الرصيد", 1.2f, ReportColumnAlign.END),
            )
        val withBalance =
            raw.suppliers
                .filter { it.balance != 0L }
                .sortedWith(compareByDescending<SupplierRemainingRow> { it.balance }.thenBy { it.name })
        val owed = raw.suppliers.filter { it.balance > 0L }.sumOf { it.balance }
        val owedByThem = raw.suppliers.filter { it.balance < 0L }.sumOf { -it.balance }

        val rows =
            withBalance.map { s ->
                ReportTableRow(listOf(s.name, s.phone.ifBlank { NONE_LABEL }, Money.format(s.balance)))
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
                        listOf(totalWithCount(withBalance.size), "", Money.format(withBalance.sumOf { it.balance })),
                        isEmphasized = true,
                    )
                },
            summary =
                listOf(
                    ReportSummaryLine("إجمالي الموردين المسجلين بالنظام", "${raw.suppliers.size} مورد"),
                    ReportSummaryLine("إجمالي المستحق للموردين", Money.format(owed)),
                    ReportSummaryLine("إجمالي أرصدتنا عند الموردين", Money.format(owedByThem)),
                    ReportSummaryLine("صافي المستحق", Money.format(owed - owedByThem)),
                    ReportSummaryLine("فواتير الفترة التي بقي منها غير مدفوع", "${raw.periodUnpaidInvoices} فاتورة"),
                    ReportSummaryLine("المتبقي من فواتير الفترة", Money.format(raw.periodUnpaidAmount)),
                ),
            notes =
                listOf(
                    BALANCE_NOTE,
                    "الأرصدة هي الرصيد المخزَّن الحالي لكل مورد (لا تتأثر بالفترة)؛ الفترة تخص فواتير المشتريات غير المسددة في الملخص فقط.",
                ),
            emptyMessage = "لا توجد مبالغ متبقية لأي مورد",
        )
    }

    // ------------------------------------------------------------------
    // كشف حساب مورد
    // ------------------------------------------------------------------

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
