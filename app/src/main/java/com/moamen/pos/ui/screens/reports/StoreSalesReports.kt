package com.moamen.pos.ui.screens.reports

import com.moamen.pos.data.CancelledOrderRow
import com.moamen.pos.data.CreditOrderRow
import com.moamen.pos.data.CustomerTaxRow
import com.moamen.pos.data.DiscountOrderRow
import com.moamen.pos.data.SalesBucketRow
import com.moamen.pos.data.StoreMovementRaw
import com.moamen.pos.data.TaxItemRow
import com.moamen.pos.data.repository.ReportRepository
import com.moamen.pos.util.AppDateFormatter
import com.moamen.pos.util.Money
import com.moamen.pos.util.Qty
import java.math.BigInteger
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
) {
    private val dayFormat = AppDateFormatter("yyyy/MM/dd", Locale.US, zone)
    private val shortDayFormat = AppDateFormatter("MM/dd", Locale.US, zone)
    private val monthFormat = AppDateFormatter("yyyy/MM", Locale.US, zone)
    private val dateTimeFormat = AppDateFormatter("yyyy/MM/dd HH:mm", Locale.US, zone)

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

    private const val COLOR_SALES = 0xFF2E7D32L
    private const val COLOR_PURCHASES = 0xFFEF6C00L
    private const val COLOR_EXPENSES = 0xFFC62828L
    private const val COLOR_NET = 0xFF1565C0L

    private const val WALK_IN_CUSTOMER = "عميل نقدي عام"
    private const val TOTAL_LABEL = "الإجمالي"
    private const val NONE_LABEL = "—"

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
        return when (def.id) {
            "store_movement" -> storeMovement(def, repository.loadStoreMovement(from, to), formats)
            "store_movement_chart" -> storeMovementChart(def, repository.loadStoreMovement(from, to), formats)
            "sales_report" -> salesReport(def, repository.getSalesBuckets(from, to), formats)
            "sales_discounts" -> salesDiscounts(def, repository.getDiscountOrders(from, to), formats)
            "sales_credit_invoices" -> salesCreditInvoices(def, repository.getCreditOrders(from, to), formats)
            "sales_cancelled" -> salesCancelled(def, repository.getCancelledOrders(from, to), formats)
            "tax_by_item" -> repository.loadTaxByItem(from, to).let { taxByItem(def, it.rows, it.salesTax) }
            "tax_by_customer" -> taxByCustomer(def, repository.getTaxByCustomer(from, to))
            else -> ReportTables.pending(def)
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

    private val MOVEMENT_NOTES =
        listOf(
            "المبيعات بعد استبعاد الفواتير الملغاة، والمشتريات صافية بعد مرتجعات المشتريات.",
            "صافي الحركة = المبيعات − المرتجعات − المشتريات − المصروفات.",
        )

    // ------------------------------------------------------------------
    // المبيعات
    // ------------------------------------------------------------------

    fun salesReport(
        def: ReportDef,
        buckets: List<SalesBucketRow>,
        formats: ReportFormats,
    ): ReportTable {
        class Acc {
            var count = 0
            var gross = 0L
            var cash = 0L
            var card = 0L
            var qr = 0L
            var credit = 0L
        }
        val byDay = java.util.TreeMap<Long, Acc>()
        buckets.forEach { b ->
            val a = byDay.getOrPut(formats.startOfDay(b.bucketStart)) { Acc() }
            a.count += b.count
            a.gross += b.gross
            a.cash += b.cash
            a.card += b.card
            a.qr += b.qr
            a.credit += b.credit
        }
        val columns =
            listOf(
                ReportColumn("التاريخ", 1.5f),
                ReportColumn("الفواتير", 0.8f, ReportColumnAlign.CENTER),
                ReportColumn("الإجمالي", 1.2f, ReportColumnAlign.END),
                ReportColumn("نقدي", 1f, ReportColumnAlign.END),
                ReportColumn("بطاقة", 1f, ReportColumnAlign.END),
                ReportColumn("QR", 1f, ReportColumnAlign.END),
                ReportColumn("آجل", 1f, ReportColumnAlign.END),
            )
        val rows =
            byDay.map { (dayStart, a) ->
                ReportTableRow(
                    listOf(
                        formats.day(dayStart),
                        a.count.toString(),
                        Money.format(a.gross),
                        Money.format(a.cash),
                        Money.format(a.card),
                        Money.format(a.qr),
                        Money.format(a.credit),
                    ),
                )
            }
        if (rows.isEmpty()) return ReportTable(title = def.titleAr, columns = columns)

        val count = buckets.sumOf { it.count }
        val gross = buckets.sumOf { it.gross }
        val tax = buckets.sumOf { it.tax }
        val delivery = buckets.sumOf { it.delivery }
        return ReportTable(
            title = def.titleAr,
            columns = columns,
            rows = rows,
            totals =
                ReportTableRow(
                    listOf(
                        TOTAL_LABEL,
                        count.toString(),
                        Money.format(gross),
                        Money.format(buckets.sumOf { it.cash }),
                        Money.format(buckets.sumOf { it.card }),
                        Money.format(buckets.sumOf { it.qr }),
                        Money.format(buckets.sumOf { it.credit }),
                    ),
                    isEmphasized = true,
                ),
            summary =
                listOf(
                    ReportSummaryLine("عدد الفواتير", count.toString()),
                    ReportSummaryLine("إجمالي المبيعات (شامل الضريبة)", Money.format(gross)),
                    ReportSummaryLine("ضريبة القيمة المضافة", Money.format(tax)),
                    ReportSummaryLine("رسوم التوصيل", Money.format(delivery)),
                    ReportSummaryLine("صافي المبيعات (بدون الضريبة)", Money.format(gross - tax)),
                    ReportSummaryLine("متوسط الفاتورة", Money.format(if (count > 0) gross / count else 0L)),
                ),
            notes = listOf("الفواتير الملغاة مستبعدة. المرتجعات لا تُخصم هنا (انظر تقرير الفواتير المرتجعة)."),
        )
    }

    fun salesDiscounts(
        def: ReportDef,
        orders: List<DiscountOrderRow>,
        formats: ReportFormats,
    ): ReportTable {
        val columns =
            listOf(
                ReportColumn("الفاتورة", 1.1f),
                ReportColumn("التاريخ", 1.4f),
                ReportColumn("العميل", 1.3f),
                ReportColumn("خصم الفاتورة", 1f, ReportColumnAlign.END),
                ReportColumn("خصم البنود", 1f, ReportColumnAlign.END),
                ReportColumn("الإجمالي", 1f, ReportColumnAlign.END),
            )
        if (orders.isEmpty()) return ReportTable(title = def.titleAr, columns = columns)
        val rows =
            orders.map { o ->
                ReportTableRow(
                    listOf(
                        o.orderNumber,
                        formats.dateTime(o.createdAt),
                        customerLabel(o.customerName),
                        Money.format(o.orderDiscount),
                        Money.format(o.itemDiscount),
                        Money.format(o.orderDiscount + o.itemDiscount),
                    ),
                )
            }
        val orderTotal = orders.sumOf { it.orderDiscount }
        val itemTotal = orders.sumOf { it.itemDiscount }
        return ReportTable(
            title = def.titleAr,
            columns = columns,
            rows = rows,
            totals =
                ReportTableRow(
                    listOf(
                        totalWithCount(orders.size),
                        "",
                        "",
                        Money.format(orderTotal),
                        Money.format(itemTotal),
                        Money.format(orderTotal + itemTotal),
                    ),
                    isEmphasized = true,
                ),
            notes = listOf("الفواتير الملغاة مستبعدة. الرقم بين قوسين في صف الإجماليات هو عدد الفواتير."),
        )
    }

    fun salesCreditInvoices(
        def: ReportDef,
        orders: List<CreditOrderRow>,
        formats: ReportFormats,
    ): ReportTable {
        val columns =
            listOf(
                ReportColumn("الفاتورة", 1.1f),
                ReportColumn("التاريخ", 1.5f),
                ReportColumn("العميل", 1.4f),
                ReportColumn("إجمالي الفاتورة", 1.1f, ReportColumnAlign.END),
                ReportColumn("الآجل", 1f, ReportColumnAlign.END),
            )
        if (orders.isEmpty()) return ReportTable(title = def.titleAr, columns = columns)
        val rows =
            orders.map { o ->
                ReportTableRow(
                    listOf(
                        o.orderNumber,
                        formats.dateTime(o.createdAt),
                        customerLabel(o.customerName),
                        Money.format(o.totalAmount),
                        Money.format(o.creditAmount),
                    ),
                )
            }
        return ReportTable(
            title = def.titleAr,
            columns = columns,
            rows = rows,
            totals =
                ReportTableRow(
                    listOf(
                        totalWithCount(orders.size),
                        "",
                        "",
                        Money.format(orders.sumOf { it.totalAmount }),
                        Money.format(orders.sumOf { it.creditAmount }),
                    ),
                    isEmphasized = true,
                ),
            notes = listOf("الآجل = الجزء غير المدفوع وقت البيع، ولا يُخصم منه ما سُدِّد لاحقًا (انظر كشف حساب العميل)."),
        )
    }

    fun salesCancelled(
        def: ReportDef,
        orders: List<CancelledOrderRow>,
        formats: ReportFormats,
    ): ReportTable {
        val columns =
            listOf(
                ReportColumn("الفاتورة", 1.1f),
                ReportColumn("التاريخ", 1.4f),
                ReportColumn("العميل", 1.2f),
                ReportColumn("القيمة", 1f, ReportColumnAlign.END),
                ReportColumn("السبب", 1.6f),
                ReportColumn("بواسطة", 1f),
            )
        if (orders.isEmpty()) return ReportTable(title = def.titleAr, columns = columns)
        val rows =
            orders.map { o ->
                val reason = o.cancelReason?.trim()?.takeIf { it.isNotEmpty() } ?: NONE_LABEL
                val reasonCell = if (o.cancelledAt != null) reason + "\n(" + formats.dateTime(o.cancelledAt) + ")" else reason
                ReportTableRow(
                    listOf(
                        o.orderNumber,
                        formats.dateTime(o.createdAt),
                        customerLabel(o.customerName),
                        Money.format(o.totalAmount),
                        reasonCell,
                        o.cancelledByName?.takeIf { it.isNotBlank() } ?: NONE_LABEL,
                    ),
                )
            }
        return ReportTable(
            title = def.titleAr,
            columns = columns,
            rows = rows,
            totals =
                ReportTableRow(
                    listOf(totalWithCount(orders.size), "", "", Money.format(orders.sumOf { it.totalAmount }), "", ""),
                    isEmphasized = true,
                ),
            notes = listOf("التاريخ = تاريخ إنشاء الفاتورة، وعليه يُحسب إجمالي الملغاة في ملخص الأرباح. وقت الإلغاء بين قوسين تحت السبب."),
        )
    }

    // ------------------------------------------------------------------
    // الضرائب
    // ------------------------------------------------------------------

    /**
     * يوزّع ضريبة كل فاتورة على بنودها بنسبة قيمة البند بعد خصمه (الكمية × السعر − خصم البند)، ثم يجمع بحسب الصنف.
     * القسمة بالتقريب للأسفل وآخر بند يأخذ الباقي، فمجموع حصص الفاتورة = ضريبتها بالقرش بلا فرق تقريب.
     * فاتورة قيم بنودها صفر تُوزَّع ضريبتها بالتساوي.
     */
    fun allocateItemTax(rows: List<TaxItemRow>): List<ItemTaxShare> {
        class Acc(
            val name: String,
        ) {
            var qty = 0L
            var net = 0L
            var tax = 0L
        }
        val byProduct = LinkedHashMap<Long, Acc>()
        rows.groupBy { it.orderId }.values.forEach { group ->
            val tax = group.first().orderTax
            val nets = group.map { (Money.multiplyPriceByQty(it.unitPrice, it.quantity) - it.discountAmount).coerceAtLeast(0L) }
            val sumNet = nets.sum()
            var allocated = 0L
            group.forEachIndexed { index, row ->
                val share =
                    when {
                        index == group.lastIndex -> {
                            tax - allocated
                        }

                        sumNet > 0L -> {
                            BigInteger
                                .valueOf(tax)
                                .multiply(BigInteger.valueOf(nets[index]))
                                .divide(BigInteger.valueOf(sumNet))
                                .toLong()
                        }

                        else -> {
                            tax / group.size
                        }
                    }
                allocated += share
                val acc = byProduct.getOrPut(row.productId) { Acc(row.productName) }
                acc.qty += row.quantity
                acc.net += nets[index]
                acc.tax += share
            }
        }
        return byProduct
            .map { (id, a) -> ItemTaxShare(id, a.name, a.qty, a.net, a.tax) }
            .sortedWith(compareByDescending<ItemTaxShare> { it.tax }.thenBy { it.productName })
    }

    fun taxByItem(
        def: ReportDef,
        rows: List<TaxItemRow>,
        salesTax: Long,
    ): ReportTable {
        val columns =
            listOf(
                ReportColumn("الصنف", 2f),
                ReportColumn("الكمية", 1f, ReportColumnAlign.CENTER),
                ReportColumn("المبيعات", 1.2f, ReportColumnAlign.END),
                ReportColumn("الضريبة", 1.2f, ReportColumnAlign.END),
            )
        val notes =
            mutableListOf(
                "الضريبة موزّعة على بنود كل فاتورة بنسبة قيمة البند بعد خصمه؛ خصم الفاتورة ورسوم التوصيل خارج أساس التوزيع.",
            )
        def.limitationAr?.let { notes.add("قيد البيانات: $it") }

        val shares = allocateItemTax(rows)
        val unallocated = salesTax - shares.sumOf { it.tax }
        if (shares.isEmpty() && unallocated <= 0L) return ReportTable(title = def.titleAr, columns = columns)

        val tableRows =
            shares
                .map { s ->
                    ReportTableRow(listOf(s.productName, Qty.format(s.quantity), Money.format(s.net), Money.format(s.tax)))
                }.toMutableList()
        if (unallocated > 0L) {
            tableRows.add(ReportTableRow(listOf("ضريبة غير مرتبطة ببنود", "", "", Money.format(unallocated))))
        }
        return ReportTable(
            title = def.titleAr,
            columns = columns,
            rows = tableRows,
            totals =
                ReportTableRow(
                    listOf(
                        TOTAL_LABEL,
                        "",
                        Money.format(shares.sumOf { it.net }),
                        Money.format(shares.sumOf { it.tax } + maxOf(unallocated, 0L)),
                    ),
                    isEmphasized = true,
                ),
            notes = notes,
        )
    }

    fun taxByCustomer(
        def: ReportDef,
        rows: List<CustomerTaxRow>,
    ): ReportTable {
        val columns =
            listOf(
                ReportColumn("العميل", 2f),
                ReportColumn("الفواتير", 0.9f, ReportColumnAlign.CENTER),
                ReportColumn("المبيعات", 1.2f, ReportColumnAlign.END),
                ReportColumn("الضريبة", 1.2f, ReportColumnAlign.END),
            )
        if (rows.isEmpty()) return ReportTable(title = def.titleAr, columns = columns)
        return ReportTable(
            title = def.titleAr,
            columns = columns,
            rows =
                rows.map { r ->
                    ReportTableRow(
                        listOf(customerLabel(r.customerName), r.ordersCount.toString(), Money.format(r.total), Money.format(r.tax)),
                    )
                },
            totals =
                ReportTableRow(
                    listOf(
                        TOTAL_LABEL,
                        rows.sumOf { it.ordersCount }.toString(),
                        Money.format(rows.sumOf { it.total }),
                        Money.format(rows.sumOf { it.tax }),
                    ),
                    isEmphasized = true,
                ),
            notes =
                listOf(
                    "العملاء الذين لهم ضريبة في الفترة فقط، من فواتير المبيعات غير الملغاة. المرتجعات غير مخصومة " +
                        "(تظهر في «تقرير بالإقرار الضريبي مع المرتجع»).",
                ),
        )
    }

    private fun totalWithCount(count: Int): String = "$TOTAL_LABEL ($count)"

    private fun customerLabel(name: String): String = name.trim().ifEmpty { WALK_IN_CUSTOMER }
}
