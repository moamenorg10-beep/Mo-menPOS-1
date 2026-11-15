package com.moamen.pos.ui.screens.reports

import com.moamen.pos.data.CustomerLedgerRaw
import com.moamen.pos.data.CustomerReceivableRow
import com.moamen.pos.data.CustomerReceivablesRaw
import com.moamen.pos.data.repository.ReportRepository
import com.moamen.pos.util.Money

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

    fun isBuilt(def: ReportDef): Boolean = def.id in BUILT_IDS

    /** يقرأ بيانات الصف عبر [repository] ويبني جدوله. أي صف لم يُبنَ بعد يرجع الجدول المؤقت. */
    suspend fun build(
        request: ReportRequest,
        repository: ReportRepository,
        formats: ReportFormats = ReportFormats(),
    ): ReportTable {
        val def = request.def
        val from = request.fromMillis
        val to = request.toMillis
        return when (def.id) {
            "customers_receivables" -> {
                receivables(def, repository.loadCustomerReceivables(from, to))
            }

            "customers_payments_movement" -> {
                CustomerPaymentReports.paymentsMovement(def, repository.getCustomerPaymentRowsInRange(from, to), formats)
            }

            "customers_payments_by_method" -> {
                CustomerPaymentReports.paymentsByMethod(def, repository.getCustomerPaymentRowsInRange(from, to))
            }

            "customer_reconciliation" -> {
                customerIdOf(request)?.let { customerId ->
                    // المطابقة على كل الحركات منذ البداية لا على الفترة، لأنها تقارن الرصيد المخزَّن الحالي بما تقوله الحركات
                    val raw = repository.loadCustomerLedger(customerId, 0L, Long.MAX_VALUE)
                    val check = repository.reconcileCustomerBalances().firstOrNull { it.customerId == customerId }
                    CustomerStatementReports.reconciliationReport(def, raw, check)
                } ?: needCustomer(def)
            }

            in CUSTOMER_IDS -> {
                customerIdOf(request)?.let { customerId ->
                    customerReport(request, repository.loadCustomerLedger(customerId, from, to), formats)
                } ?: needCustomer(def)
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
                CustomerStatementReports.customerStatement(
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
                CustomerStatementReports.openingCash(def, raw, from, formats)
            }

            "customer_invoices" -> {
                CustomerInvoiceReports.customerInvoices(def, raw, from, formats)
            }

            "customer_invoices_total" -> {
                CustomerInvoiceReports.customerInvoicesTotal(def, raw, from)
            }

            "customer_returns" -> {
                CustomerTransactionReports.customerReturns(def, raw, from, formats)
            }

            "customer_receipts" -> {
                CustomerTransactionReports.customerReceipts(def, raw, from, formats)
            }

            "customer_payment_vouchers" -> {
                CustomerTransactionReports.customerPaymentVouchers(def, raw, from, formats)
            }

            "customer_settlement_movement" -> {
                CustomerTransactionReports.customerSettlement(def, raw, from, formats)
            }

            "customer_items_total" -> {
                CustomerTransactionReports.customerItemsTotal(def, raw)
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
}
