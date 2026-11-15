package com.moamen.pos.ui.screens.reports

import com.moamen.pos.data.RefundCalculator
import com.moamen.pos.data.TaxReturnRaw
import com.moamen.pos.data.repository.ReportRepository
import com.moamen.pos.util.Money

/*
 * خطة صفحة الاستعلامات — المرحلة 7 (الإقرار الضريبي): مُنشئا التقريرين.
 * كل مُنشئ دالة خالصة تأخذ [TaxReturnRaw] وتُرجع [ReportTable]؛ فهي قابلة للاختبار بلا واجهة.
 *
 * الإقرار = ضريبة المبيعات (المخرجات) فقط: لا ضريبة على فواتير المشتريات في النظام (قيد ⚠️)، فضريبة المدخلات غير محتسبة،
 * وتظهر ملاحظة بذلك صريحة في كل تقرير حتى لو كانت الفترة فارغة.
 *  - «تقرير بالإقرار الضريبي»: ضريبة المبيعات = `summary.tax` (الفواتير غير الملغاة في الفترة)، موزَّعة على
 *    مبيعات خاضعة (عليها ضريبة) ومبيعات بلا ضريبة. الأساس = إجمالي الفاتورة ناقص ضريبتها (يشمل رسوم التوصيل كما في ملخص الأرباح).
 *  - «مع المرتجع»: يخصم مرتجعات المبيعات بتاريخ تنفيذها بنفس معادلة ملخص الأرباح ([RefundCalculator]):
 *    أساس المرتجع = `refundedRevenueWithoutTax` وضريبته = قيمة المرتجع ناقص أساسه. صافي الضريبة = `summary.tax` − ضريبة المرتجعات.
 * المبالغ بالقرش وتُنسَّق عبر Money.format فقط.
 */
object TaxReturnReports {
    /** صفوف هذه المرحلة (صفان). */
    val BUILT_IDS: Set<String> = setOf("tax_return", "tax_return_with_returns")

    const val PURCHASE_TAX_NOTE = "ضريبة المشتريات غير محتسبة: لا ضريبة على فواتير المشتريات في النظام، فالإقرار = ضريبة المبيعات فقط."

    private const val TOTAL_LABEL = "الإجمالي"
    private const val NET_LABEL = "صافي الإقرار"
    private const val TAXED_LABEL = "مبيعات خاضعة للضريبة"
    private const val EXEMPT_LABEL = "مبيعات بلا ضريبة"
    private const val RETURNS_LABEL = "يخصم: مرتجعات المبيعات"
    private const val NOT_COUNTED = "غير محتسبة"

    fun isBuilt(def: ReportDef): Boolean = def.id in BUILT_IDS

    /** أرقام الإقرار المحسوبة من [TaxReturnRaw] (مكشوفة للاختبار). */
    data class Figures(
        val ordersCount: Int,
        val grossSales: Long,
        val salesTax: Long,
        val taxedCount: Int,
        val taxedBase: Long,
        val exemptCount: Int,
        val exemptBase: Long,
        val returnsCount: Int,
        val totalRefunds: Long,
        val returnsBase: Long,
        val returnsTax: Long,
    ) {
        /** أساس المبيعات بلا ضريبة = إجمالي المبيعات − ضريبتها (= revenueWithoutTax في ملخص الأرباح). */
        val salesBase: Long get() = taxedBase + exemptBase
        val netTax: Long get() = salesTax - returnsTax
        val netBase: Long get() = salesBase - returnsBase
    }

    fun figures(raw: TaxReturnRaw): Figures {
        val sales = raw.sales
        // أساس المرتجع بنفس معادلة ملخص الأرباح؛ ضريبته = قيمة المرتجع − أساسه (صفر إن لم يوجد الطلب الأصلي)
        val returnsBase =
            raw.returns.sumOf { row ->
                val total = row.orderTotal
                if (total == null) {
                    row.refund
                } else {
                    RefundCalculator.calculateRefundAmountExcludingTax(
                        orderTotal = total,
                        deliveryFee = row.orderDeliveryFee ?: 0L,
                        tax = row.orderTax ?: 0L,
                        refundAmount = row.refund,
                    )
                }
            }
        val totalRefunds = raw.returns.sumOf { it.refund }
        return Figures(
            ordersCount = sales.ordersCount,
            grossSales = sales.grossSales,
            salesTax = sales.tax,
            taxedCount = raw.taxedSales.count,
            taxedBase = raw.taxedSales.total - sales.tax,
            exemptCount = sales.ordersCount - raw.taxedSales.count,
            exemptBase = sales.grossSales - raw.taxedSales.total,
            returnsCount = raw.returns.size,
            totalRefunds = totalRefunds,
            returnsBase = returnsBase,
            returnsTax = totalRefunds - returnsBase,
        )
    }

    /** يقرأ بيانات الصف من [dao] ويبني جدوله. */
    suspend fun build(
        request: ReportRequest,
        repository: ReportRepository,
    ): ReportTable {
        val def = request.def
        return when (def.id) {
            "tax_return" -> taxReturn(def, repository.loadTaxReturn(request.fromMillis, request.toMillis))
            "tax_return_with_returns" -> taxReturnWithReturns(def, repository.loadTaxReturn(request.fromMillis, request.toMillis))
            else -> ReportTables.pending(def)
        }
    }

    private fun columns(): List<ReportColumn> =
        listOf(
            ReportColumn("البند", 2.2f),
            ReportColumn("العدد", 0.8f, ReportColumnAlign.CENTER),
            ReportColumn("الأساس (بدون ضريبة)", 1.5f, ReportColumnAlign.END),
            ReportColumn("الضريبة", 1.2f, ReportColumnAlign.END),
        )

    private fun notes(
        def: ReportDef,
        vararg specific: String,
    ): List<String> {
        val list = mutableListOf(PURCHASE_TAX_NOTE)
        list.addAll(specific)
        def.limitationAr?.let { list.add("قيد البيانات: $it") }
        return list
    }

    private fun salesRows(f: Figures): List<ReportTableRow> =
        listOf(
            ReportTableRow(listOf(TAXED_LABEL, f.taxedCount.toString(), Money.format(f.taxedBase), Money.format(f.salesTax))),
            ReportTableRow(listOf(EXEMPT_LABEL, f.exemptCount.toString(), Money.format(f.exemptBase), Money.format(0L))),
        )

    /** الإقرار الضريبي: ضريبة مبيعات الفترة (الفواتير غير الملغاة) بلا خصم مرتجعات. */
    fun taxReturn(
        def: ReportDef,
        raw: TaxReturnRaw,
    ): ReportTable {
        val f = figures(raw)
        val notes =
            notes(
                def,
                "ضريبة المبيعات = ضريبة الفواتير غير الملغاة في الفترة (نفس ضريبة ملخص الأرباح)، والمرتجعات غير مخصومة: " +
                    "تظهر في «تقرير بالإقرار الضريبي مع المرتجع».",
                "الأساس = إجمالي الفاتورة ناقص ضريبتها، ويشمل رسوم التوصيل كما في ملخص الأرباح.",
            )
        val summary =
            listOf(
                ReportSummaryLine("عدد الفواتير", f.ordersCount.toString()),
                ReportSummaryLine("إجمالي المبيعات شامل الضريبة", Money.format(f.grossSales)),
                ReportSummaryLine("ضريبة المبيعات (المخرجات)", Money.format(f.salesTax)),
                ReportSummaryLine("ضريبة المشتريات (المدخلات)", NOT_COUNTED),
                ReportSummaryLine("الضريبة المستحقة (بدون مرتجع)", Money.format(f.salesTax)),
            )
        if (f.ordersCount == 0) {
            return ReportTable(
                title = def.titleAr,
                columns = columns(),
                summary = summary,
                notes = notes,
                emptyMessage = "لا توجد مبيعات في الفترة المحددة",
            )
        }
        return ReportTable(
            title = def.titleAr,
            columns = columns(),
            rows = salesRows(f),
            totals =
                ReportTableRow(
                    listOf(TOTAL_LABEL, f.ordersCount.toString(), Money.format(f.salesBase), Money.format(f.salesTax)),
                    isEmphasized = true,
                ),
            summary = summary,
            notes = notes,
        )
    }

    /** الإقرار الضريبي مع المرتجع: يخصم أساس المرتجعات وضريبتها، فيكون الصافي = ضريبة المبيعات − ضريبة المرتجعات. */
    fun taxReturnWithReturns(
        def: ReportDef,
        raw: TaxReturnRaw,
    ): ReportTable {
        val f = figures(raw)
        val notes =
            notes(
                def,
                "المرتجعات تُحتسب بتاريخ تنفيذها (كما في ملخص الأرباح)، فقد ترتبط بفواتير من فترات سابقة.",
                "أساس المرتجع وضريبته بنفس معادلة ملخص الأرباح: قيمة المرتجع موزَّعة بنسبة أساس الفاتورة وضريبتها (بعد استبعاد رسوم التوصيل).",
            )
        val summary =
            listOf(
                ReportSummaryLine("عدد الفواتير", f.ordersCount.toString()),
                ReportSummaryLine("عدد المرتجعات", f.returnsCount.toString()),
                ReportSummaryLine("ضريبة المبيعات (المخرجات)", Money.format(f.salesTax)),
                ReportSummaryLine("ضريبة المرتجعات", Money.format(f.returnsTax)),
                ReportSummaryLine("ضريبة المشتريات (المدخلات)", NOT_COUNTED),
                ReportSummaryLine("صافي الضريبة المستحقة", Money.format(f.netTax)),
            )
        if (f.ordersCount == 0 && f.returnsCount == 0) {
            return ReportTable(
                title = def.titleAr,
                columns = columns(),
                summary = summary,
                notes = notes,
                emptyMessage = "لا توجد مبيعات ولا مرتجعات في الفترة المحددة",
            )
        }
        val returnsRow =
            ReportTableRow(
                listOf(RETURNS_LABEL, f.returnsCount.toString(), Money.format(-f.returnsBase), Money.format(-f.returnsTax)),
            )
        return ReportTable(
            title = def.titleAr,
            columns = columns(),
            rows = salesRows(f) + returnsRow,
            totals =
                ReportTableRow(
                    listOf(NET_LABEL, "", Money.format(f.netBase), Money.format(f.netTax)),
                    isEmphasized = true,
                ),
            summary = summary,
            notes = notes,
        )
    }
}
