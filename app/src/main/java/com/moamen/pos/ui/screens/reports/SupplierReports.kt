package com.moamen.pos.ui.screens.reports

import com.moamen.pos.data.CancelledPurchaseRow
import com.moamen.pos.data.PurchasesReportRaw
import com.moamen.pos.data.SupplierLedgerRaw
import com.moamen.pos.data.SupplierPaymentMovementRow
import com.moamen.pos.data.SupplierRemainingRaw
import com.moamen.pos.data.SupplierRemainingRow
import com.moamen.pos.data.SupplierStatementEngine
import com.moamen.pos.data.repository.ReportRepository
import com.moamen.pos.util.Money
import com.moamen.pos.util.Qty

/*
 * خطة صفحة الاستعلامات — المرحلة 4 (المشتريات والموردون): مُنشئات التقارير الـ13.
 * كل مُنشئ دالة خالصة يقرأ عبر [ReportRepository] ويُرجع [ReportTable]؛ فهو قابل للاختبار بلا واجهة.
 * كشف الحساب والأرصدة تُحسب في [SupplierStatementEngine] وفق معادلة مطابقة الرصيد نفسها،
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

    internal const val TOTAL_LABEL = "الإجمالي"
    internal const val NONE_LABEL = "—"
    internal const val CASH_LABEL = "نقدي"
    internal const val BALANCE_NOTE = "الرصيد الموجب = على المتجر للمورد (دين)، والسالب = للمتجر عند المورد."

    fun isBuilt(def: ReportDef): Boolean = def.id in BUILT_IDS

    /** يقرأ بيانات الصف من [dao] ويبني جدوله. أي صف لم يُبنَ بعد يرجع الجدول المؤقت. */
    suspend fun build(
        request: ReportRequest,
        repository: ReportRepository,
        formats: ReportFormats = ReportFormats(),
    ): ReportTable {
        val def = request.def
        val from = request.fromMillis
        val to = request.toMillis
        return when (def.id) {
            "purchases_report" -> {
                purchasesReport(def, repository.loadPurchasesReport(from, to), formats)
            }

            "purchase_cancelled" -> {
                purchaseCancelled(def, repository.getCancelledPurchases(from, to), formats)
            }

            "suppliers_remaining" -> {
                suppliersRemaining(def, repository.loadSupplierRemaining(from, to))
            }

            "suppliers_payments_movement" -> {
                SupplierPaymentReports.paymentsMovement(def, repository.getSupplierPaymentRowsInRange(from, to), formats)
            }

            "suppliers_payments_by_method" -> {
                SupplierPaymentReports.paymentsByMethod(def, repository.getSupplierPaymentRowsInRange(from, to))
            }

            in SUPPLIER_IDS -> {
                val supplierId = supplierIdOf(request) ?: return needSupplier(def)
                supplierReport(request, repository.loadSupplierLedger(supplierId, from, to), formats)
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
    internal fun limitNotes(
        def: ReportDef,
        notes: MutableList<String>,
    ): MutableList<String> {
        def.limitationAr?.let { notes.add("قيد البيانات: $it") }
        return notes
    }

    internal fun totalWithCount(count: Int): String = "$TOTAL_LABEL ($count)"

    internal fun supplierLabel(name: String): String = name.trim().ifEmpty { NONE_LABEL }

    internal fun paymentText(
        reason: String,
        supplierName: String,
    ): String = SupplierStatementEngine.paymentNote(reason, supplierName).ifBlank { NONE_LABEL }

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
                SupplierStatementReports.supplierStatement(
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
                SupplierStatementReports.openingCash(def, raw, from, formats)
            }

            "supplier_invoices" -> {
                SupplierStatementReports.supplierInvoices(def, raw, from, formats)
            }

            "supplier_invoices_total" -> {
                SupplierPaymentReports.supplierInvoicesTotal(def, raw, from)
            }

            "supplier_payment_vouchers" -> {
                SupplierPaymentReports.supplierPaymentVouchers(def, raw, from, formats)
            }

            "supplier_receipts" -> {
                SupplierPaymentReports.supplierReceipts(def, raw, from, formats)
            }

            "supplier_settlement_movement" -> {
                SupplierPaymentReports.supplierSettlement(def, raw, from, formats)
            }

            "supplier_items_total" -> {
                SupplierPaymentReports.supplierItemsTotal(def, raw)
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
}
