package com.moamen.pos.ui.screens.reports

import com.moamen.pos.data.CashierSalesRow
import com.moamen.pos.data.ItemSalesRow
import com.moamen.pos.data.OverrideRow
import com.moamen.pos.data.PaymentTypeSales
import com.moamen.pos.data.PromotionSalesRow
import com.moamen.pos.data.ShiftHandoverRow
import com.moamen.pos.data.repository.ReportRepository
import com.moamen.pos.util.Money
import com.moamen.pos.util.Qty

// أوزان عرض الأعمدة (الافتراضي 1، وعمود التفاصيل 2)
private const val W_NARROW = 0.7f
private const val W_SHORT = 0.8f
private const val W_NAME = 1.1f
private const val W_TIME = 1.2f
private const val W_CASHIER = 1.4f
private const val W_TITLE = 1.5f
private const val W_WIDE = 1.6f

/** معرّف الكاشير المختار في فلتر تقارير المبيعات؛ null = كل الكاشيرين. */
val ReportRequest.cashierId: Long? get() = params[ReportParam.USER]?.key?.toLongOrNull()

/** تقارير المرحلة 6 من خطة سد الفجوات. كل مُنشئ دالة خالصة. */
object SalesOpsReports {
    val BUILT_IDS: Set<String> =
        setOf(
            "sales_by_cashier",
            "sales_by_payment_type",
            "sales_by_product",
            "sales_by_category",
            "sales_promotions",
            "sales_overrides",
            "shift_handover",
        )

    fun isBuilt(def: ReportDef): Boolean = def.id in BUILT_IDS

    suspend fun build(
        request: ReportRequest,
        repository: ReportRepository,
        formats: ReportFormats = ReportFormats(),
    ): ReportTable {
        val def = request.def
        val from = request.fromMillis
        val to = request.toMillis
        val cashier = request.cashierId
        val text = formats.ops
        return when (def.id) {
            "sales_by_cashier" -> byCashier(def, repository.getSalesByCashier(from, to, cashier), text)
            "sales_by_payment_type" -> byPaymentType(def, repository.loadPaymentTypeSales(from, to, cashier), text)
            "sales_by_product" -> byItem(def, repository.getSalesByProduct(from, to, cashier), text.product, text)
            "sales_by_category" -> byItem(def, repository.getSalesByCategory(from, to, cashier), text.category, text)
            "sales_promotions" -> promotions(def, repository.getPromotionSales(from, to, cashier), text)
            "sales_overrides" -> overrides(def, repository.getOverrideRows(from, to, cashier), formats)
            "shift_handover" -> handovers(def, repository.getShiftHandovers(from, to), formats)
            else -> ReportTables.pending(def)
        }
    }

    private fun money(title: String) = ReportColumn(title, 1f, ReportColumnAlign.END)

    private fun table(
        def: ReportDef,
        columns: List<ReportColumn>,
        rows: List<List<String>>,
        totals: List<String>?,
        notes: List<String> = emptyList(),
    ): ReportTable =
        ReportTable(
            title = def.titleAr,
            columns = columns,
            rows = rows.map { ReportTableRow(it) },
            totals = if (rows.isEmpty()) null else totals?.let { ReportTableRow(it, isEmphasized = true) },
            notes = notes,
        )

    fun byCashier(
        def: ReportDef,
        data: List<CashierSalesRow>,
        text: OpsReportLabels,
    ): ReportTable =
        table(
            def,
            listOf(
                ReportColumn(text.cashier, W_CASHIER),
                ReportColumn(text.invoices, W_NARROW, ReportColumnAlign.CENTER),
                money(text.total),
                money(text.credit),
                money(text.discount),
            ),
            data.map {
                listOf(
                    it.name ?: text.unknown,
                    it.count.toString(),
                    Money.format(it.total),
                    Money.format(it.credit),
                    Money.format(it.discount),
                )
            },
            listOf(
                text.total,
                data.sumOf { it.count }.toString(),
                Money.format(data.sumOf { it.total }),
                Money.format(data.sumOf { it.credit }),
                Money.format(data.sumOf { it.discount }),
            ),
        )

    fun byPaymentType(
        def: ReportDef,
        data: PaymentTypeSales,
        text: OpsReportLabels,
    ): ReportTable {
        // أسطر الدفع بلقطة اسمها، وتُضم إليها مبالغ الفواتير القديمة على الأسماء الأساسية
        val amounts = linkedMapOf<String, Long>()
        data.lines.forEach { amounts.merge(it.name?.takeIf(String::isNotBlank) ?: text.unknown, it.amount, Long::plus) }
        listOf(text.cash to data.legacy.cash, text.card to data.legacy.card, text.wallet to data.legacy.qr)
            .filter { it.second != 0L }
            .forEach { amounts.merge(it.first, it.second, Long::plus) }
        val paid = amounts.values.sum()
        if (data.legacy.credit != 0L) amounts.merge(text.credit, data.legacy.credit, Long::plus)
        return table(
            def,
            listOf(ReportColumn(text.paymentType, W_WIDE), money(text.amount)),
            amounts.map { listOf(it.key, Money.format(it.value)) },
            listOf(text.total, Money.format(paid + data.legacy.credit)),
            notes = listOf(text.paymentsNote),
        )
    }

    fun byItem(
        def: ReportDef,
        data: List<ItemSalesRow>,
        nameTitle: String,
        text: OpsReportLabels,
    ): ReportTable =
        table(
            def,
            listOf(
                ReportColumn(nameTitle, W_WIDE),
                ReportColumn(text.quantity, W_SHORT, ReportColumnAlign.CENTER),
                money(text.discount),
                money(text.net),
            ),
            data.map {
                listOf(it.name ?: text.unknown, Qty.format(it.quantity), Money.format(it.discount), Money.format(it.amount))
            },
            listOf(
                text.total,
                Qty.format(data.sumOf { it.quantity }),
                Money.format(data.sumOf { it.discount }),
                Money.format(data.sumOf { it.amount }),
            ),
            notes = listOf(text.itemsNote),
        )

    fun promotions(
        def: ReportDef,
        data: List<PromotionSalesRow>,
        text: OpsReportLabels,
    ): ReportTable =
        table(
            def,
            listOf(
                ReportColumn(text.promotion, W_TITLE),
                ReportColumn(text.invoices, W_NARROW, ReportColumnAlign.CENTER),
                ReportColumn(text.quantity, W_NARROW, ReportColumnAlign.CENTER),
                money(text.discount),
                money(text.net),
            ),
            data.map {
                listOf(
                    it.name?.takeIf(String::isNotBlank) ?: text.unknown,
                    it.invoices.toString(),
                    Qty.format(it.quantity),
                    Money.format(it.discount),
                    Money.format(it.amount),
                )
            },
            listOf(
                text.total,
                "",
                Qty.format(data.sumOf { it.quantity }),
                Money.format(data.sumOf { it.discount }),
                Money.format(data.sumOf { it.amount }),
            ),
        )

    fun overrides(
        def: ReportDef,
        data: List<OverrideRow>,
        formats: ReportFormats,
    ): ReportTable {
        val text = formats.ops
        val names =
            mapOf(
                "MANAGER_OVERRIDE" to text.override,
                "MANAGER_OVERRIDE_DENIED" to text.overrideDenied,
                "PRICE_CHANGE" to text.priceChange,
                "TAX_EXEMPT" to text.taxExempt,
                "SALE_PRICE_EDIT" to text.salePriceEdit,
            )
        return table(
            def,
            listOf(
                ReportColumn(text.time, W_TIME),
                ReportColumn(text.action, 1f),
                ReportColumn(text.cashier, 1f),
                ReportColumn(text.details, 2f),
            ),
            data.map {
                listOf(
                    formats.dateTime(it.createdAt),
                    names[it.action] ?: it.action,
                    it.userName?.takeIf(String::isNotBlank) ?: text.unknown,
                    it.details.replace('\n', ' '),
                )
            },
            totals = null,
        )
    }

    fun handovers(
        def: ReportDef,
        data: List<ShiftHandoverRow>,
        formats: ReportFormats,
    ): ReportTable {
        val text = formats.ops
        return table(
            def,
            listOf(
                ReportColumn(text.shift, W_SHORT),
                ReportColumn(text.cashier, W_NAME),
                ReportColumn(text.closedAt, W_TIME),
                money(text.opening),
                money(text.expected),
                money(text.actual),
                money(text.difference),
            ),
            data.map {
                listOf(
                    it.shiftNumber,
                    it.cashierName,
                    it.endTime?.let(formats::dateTime).orEmpty(),
                    Money.format(it.openingCash),
                    Money.format(it.expectedCash),
                    it.actualCash?.let { cash -> Money.format(cash) }.orEmpty(),
                    Money.format(it.difference),
                )
            },
            listOf(text.total, "", "", "", "", "", Money.format(data.sumOf { it.difference })),
        )
    }
}
