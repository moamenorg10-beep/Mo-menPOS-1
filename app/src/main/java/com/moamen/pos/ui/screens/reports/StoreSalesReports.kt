package com.moamen.pos.ui.screens.reports

import com.moamen.pos.data.StoreMovementRaw
import com.moamen.pos.data.repository.ReportRepository
import com.moamen.pos.util.AppDateFormatter
import com.moamen.pos.util.Money
import java.util.Date
import java.util.GregorianCalendar
import java.util.Locale
import java.util.TimeZone

/*
 * خطة صفحة الاستعلامات — المرحلة 2 (المتجر والمبيعات): مُنشئات التقارير.
 * كل مُنشئ دالة خالصة يقرأ عبر [ReportRepository] ويُرجع [ReportTable]؛ فهو قابل للاختبار بلا واجهة.
 * المبالغ بالقرش وتُنسَّق عبر Money.format فقط. الأيام تُحسب بالمنطقة الزمنية في [ReportFormats] (الافتراضية: جهاز المستخدم).
 *
 * الصفوف الثلاثة ذات العرض التفاعلي المنقول من الصفحة القديمة (تقارير الأرباح، عرض فواتير المبيعات، الفواتير المرتجعة)
 * تبقى على عرضها القديم (legacyView) لأنها تحوي إجراءات (طباعة، تفاصيل الفاتورة، إعادة الطباعة).
 */

/** تنسيق التواريخ للتقارير (أرقام لاتينية مثل Money.format) ومساعدات حدود اليوم والشهر. */
class ReportFormats(
    val zone: TimeZone = TimeZone.getDefault(),
    val taxLabels: TaxReturnLabels = TaxReturnLabels(),
    /** اسما (خصم العروض، خصم العملاء) في ملخص تقرير الخصومات؛ null = بلا تفصيل. */
    val discountSourceLabels: Pair<String, String>? = null,
    /** عنوان عمود المتبقي في تقرير الآجل؛ null = بلا العمود. */
    val remainingLabel: String? = null,
    /** نصوص تقارير المرحلة 6 (من strings.xml). */
    val ops: OpsReportLabels = OpsReportLabels(),
) {
    internal val dayFormat = AppDateFormatter("yyyy/MM/dd", Locale.US, zone)
    internal val shortDayFormat = AppDateFormatter("MM/dd", Locale.US, zone)
    internal val monthFormat = AppDateFormatter("yyyy/MM", Locale.US, zone)
    internal val dateTimeFormat = AppDateFormatter("yyyy/MM/dd HH:mm", Locale.US, zone)

    fun day(millis: Long): String = dayFormat.format(Date(millis))

    fun shortDay(millis: Long): String = shortDayFormat.format(Date(millis))

    fun month(millis: Long): String = monthFormat.format(Date(millis))

    fun dateTime(millis: Long): String = dateTimeFormat.format(Date(millis))

    /** بداية اليوم المحلي (تقويم ميلادي صريح كي لا يتأثر بلغة الجهاز). */
    fun startOfDay(millis: Long): Long {
        val cal = GregorianCalendar(zone)
        cal.timeInMillis = millis
        cal.set(java.util.Calendar.HOUR_OF_DAY, 0)
        cal.set(java.util.Calendar.MINUTE, 0)
        cal.set(java.util.Calendar.SECOND, 0)
        cal.set(java.util.Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    /** بداية الشهر المحلي. */
    fun startOfMonth(millis: Long): Long {
        val cal = GregorianCalendar(zone)
        cal.timeInMillis = startOfDay(millis)
        cal.set(java.util.Calendar.DAY_OF_MONTH, 1)
        return cal.timeInMillis
    }
}

/** يوم واحد في تقرير حركة المتجر. المشتريات صافية بعد مرتجعات المشتريات. */
data class StoreMovementDay(
    val dayStart: Long,
    val sales: Long,
    val returns: Long,
    val purchases: Long,
    val expenses: Long,
) {
    /** صافي حركة المتجر = المبيعات − المرتجعات − المشتريات − المصروفات. */
    val net: Long get() = sales - returns - purchases - expenses
}

/** حصة صنف من ضريبة الفواتير الموزَّعة على بنودها. */
data class ItemTaxShare(
    val productId: Long,
    val productName: String,
    val quantity: Long,
    val net: Long,
    val tax: Long,
)

object SalesStoreReports {
    /** الصفوف التي تُبنى في هذه المرحلة كجداول (الباقي: عرض قديم منقول أو مؤقت لمرحلته). */
    val BUILT_IDS: Set<String> =
        setOf(
            "store_movement",
            "store_movement_chart",
            "sales_report",
            "sales_discounts",
            "sales_credit_invoices",
            "sales_cancelled",
            "tax_by_item",
            "tax_by_customer",
        )

    /** أقصى عدد أيام يُرسم يوميًا؛ ما فوقه يُجمَّع في أشهر. */
    const val MAX_CHART_DAYS = 31

    internal const val COLOR_SALES = 0xFF2E7D32L
    internal const val COLOR_PURCHASES = 0xFFEF6C00L
    internal const val COLOR_EXPENSES = 0xFFC62828L
    internal const val COLOR_NET = 0xFF1565C0L

    internal const val WALK_IN_CUSTOMER = "عميل نقدي عام"
    internal const val TOTAL_LABEL = "الإجمالي"
    internal const val NONE_LABEL = "—"

    fun isBuilt(def: ReportDef): Boolean = def.id in BUILT_IDS

    /** يقرأ بيانات الصف من [repository] ويبني جدوله. أي صف لم يُبنَ بعد يرجع الجدول المؤقت. */
    suspend fun build(
        request: ReportRequest,
        repository: ReportRepository,
        formats: ReportFormats = ReportFormats(),
    ): ReportTable {
        val def = request.def
        val from = request.fromMillis
        val to = request.toMillis
        val cashier = request.cashierId
        return when (def.id) {
            "store_movement" -> {
                storeMovement(def, repository.loadStoreMovement(from, to), formats)
            }

            "store_movement_chart" -> {
                storeMovementChart(def, repository.loadStoreMovement(from, to), formats)
            }

            "sales_report" -> {
                salesReport(def, repository.getSalesBuckets(from, to, cashier), formats)
            }

            "sales_discounts" -> {
                salesDiscounts(def, repository.getDiscountOrders(from, to, cashier), formats)
            }

            "sales_credit_invoices" -> {
                val remaining =
                    repository
                        .loadLedgers(null)
                        .values
                        .flatMap { it.state.remaining.entries }
                        .associate { it.key to it.value }
                salesCreditInvoices(def, repository.getCreditOrders(from, to, cashier), formats, remaining)
            }

            "sales_cancelled" -> {
                salesCancelled(def, repository.getCancelledOrders(from, to, cashier), formats)
            }

            "tax_by_item" -> {
                repository.loadTaxByItem(from, to, cashier).let { taxByItem(def, it.rows, it.salesTax) }
            }

            "tax_by_customer" -> {
                taxByCustomer(def, repository.getTaxByCustomer(from, to, cashier))
            }

            else -> {
                ReportTables.pending(def)
            }
        }
    }

    // ------------------------------------------------------------------
    // المتجر
    // ------------------------------------------------------------------

    /** أيام الفترة التي فيها حركة، من الأقدم، بعد إسناد كل دلو زمني إلى يومه المحلي. */
    fun storeMovementDays(
        raw: StoreMovementRaw,
        formats: ReportFormats,
    ): List<StoreMovementDay> {
        class Acc {
            var sales = 0L
            var returns = 0L
            var purchases = 0L
            var expenses = 0L
        }
        val byDay = java.util.TreeMap<Long, Acc>()

        fun acc(bucketStart: Long): Acc = byDay.getOrPut(formats.startOfDay(bucketStart)) { Acc() }
        raw.sales.forEach { acc(it.bucketStart).sales += it.gross }
        raw.salesReturns.forEach { acc(it.bucketStart).returns += it.amount }
        raw.purchases.forEach { acc(it.bucketStart).purchases += it.amount }
        raw.purchaseReturns.forEach { acc(it.bucketStart).purchases -= it.amount }
        raw.expenses.forEach { acc(it.bucketStart).expenses += it.amount }
        return byDay.map { (dayStart, a) -> StoreMovementDay(dayStart, a.sales, a.returns, a.purchases, a.expenses) }
    }

    fun storeMovement(
        def: ReportDef,
        raw: StoreMovementRaw,
        formats: ReportFormats,
    ): ReportTable {
        val days = storeMovementDays(raw, formats)
        val columns =
            listOf(
                ReportColumn("التاريخ", 1.5f),
                ReportColumn("المبيعات", 1.1f, ReportColumnAlign.END),
                ReportColumn("المرتجعات", 1.1f, ReportColumnAlign.END),
                ReportColumn("المشتريات", 1.1f, ReportColumnAlign.END),
                ReportColumn("المصروفات", 1.1f, ReportColumnAlign.END),
                ReportColumn("الصافي", 1.1f, ReportColumnAlign.END),
            )
        val rows =
            days.map { d ->
                ReportTableRow(
                    listOf(
                        formats.day(d.dayStart),
                        Money.format(d.sales),
                        Money.format(d.returns),
                        Money.format(d.purchases),
                        Money.format(d.expenses),
                        Money.format(d.net),
                    ),
                )
            }
        val totals =
            if (days.isEmpty()) {
                null
            } else {
                ReportTableRow(
                    listOf(
                        TOTAL_LABEL,
                        Money.format(days.sumOf { it.sales }),
                        Money.format(days.sumOf { it.returns }),
                        Money.format(days.sumOf { it.purchases }),
                        Money.format(days.sumOf { it.expenses }),
                        Money.format(days.sumOf { it.net }),
                    ),
                    isEmphasized = true,
                )
            }
        return ReportTable(
            title = def.titleAr,
            columns = columns,
            rows = rows,
            totals = totals,
            notes = if (days.isEmpty()) emptyList() else MOVEMENT_NOTES,
        )
    }

    fun storeMovementChart(
        def: ReportDef,
        raw: StoreMovementRaw,
        formats: ReportFormats,
    ): ReportTable {
        val days = storeMovementDays(raw, formats)
        if (days.isEmpty()) return ReportTable(title = def.titleAr)

        val byMonth = days.size > MAX_CHART_DAYS
        val groups: List<Pair<String, List<StoreMovementDay>>> =
            if (byMonth) {
                days
                    .groupBy { formats.startOfMonth(it.dayStart) }
                    .entries
                    .sortedBy { it.key }
                    .map { formats.month(it.key) to it.value }
            } else {
                days.map { formats.shortDay(it.dayStart) to listOf(it) }
            }
        val chart =
            ReportChart(
                labels = groups.map { it.first },
                series =
                    listOf(
                        ReportChartSeries("المبيعات", COLOR_SALES, groups.map { g -> g.second.sumOf { it.sales } }),
                        ReportChartSeries("المشتريات", COLOR_PURCHASES, groups.map { g -> g.second.sumOf { it.purchases } }),
                        ReportChartSeries("المصروفات", COLOR_EXPENSES, groups.map { g -> g.second.sumOf { it.expenses } }),
                        ReportChartSeries("الصافي", COLOR_NET, groups.map { g -> g.second.sumOf { it.net } }, asLine = true),
                    ),
            )
        val notes =
            if (byMonth) {
                MOVEMENT_NOTES + "الفترة تتجاوز $MAX_CHART_DAYS يومًا فجُمّعت الأعمدة بالأشهر."
            } else {
                MOVEMENT_NOTES
            }
        return ReportTable(
            title = def.titleAr,
            summary =
                listOf(
                    ReportSummaryLine("عدد الأيام ذات الحركة", days.size.toString()),
                    ReportSummaryLine("إجمالي المبيعات", Money.format(days.sumOf { it.sales })),
                    ReportSummaryLine("إجمالي المرتجعات", Money.format(days.sumOf { it.returns })),
                    ReportSummaryLine("صافي المشتريات", Money.format(days.sumOf { it.purchases })),
                    ReportSummaryLine("إجمالي المصروفات", Money.format(days.sumOf { it.expenses })),
                    ReportSummaryLine("صافي حركة المتجر", Money.format(days.sumOf { it.net })),
                ),
            chart = chart,
            notes = notes,
        )
    }

    internal val MOVEMENT_NOTES =
        listOf(
            "المبيعات بعد استبعاد الفواتير الملغاة، والمشتريات صافية بعد مرتجعات المشتريات.",
            "صافي الحركة = المبيعات − المرتجعات − المشتريات − المصروفات.",
        )

    internal fun totalWithCount(count: Int): String = "$TOTAL_LABEL ($count)"

    internal fun customerLabel(name: String): String = name.trim().ifEmpty { WALK_IN_CUSTOMER }
}
