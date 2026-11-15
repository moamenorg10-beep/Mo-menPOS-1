package com.moamen.pos.ui.screens.reports

import com.moamen.pos.data.CategoryNames
import com.moamen.pos.data.DamagedReportRow
import com.moamen.pos.data.ExpiryBatchRow
import com.moamen.pos.data.ProductMovementRaw
import com.moamen.pos.data.StockCategories
import com.moamen.pos.data.StocktakeRow
import com.moamen.pos.data.model.StockItem
import com.moamen.pos.data.repository.ReportRepository
import com.moamen.pos.util.Money
import com.moamen.pos.util.Qty
import java.math.BigDecimal
import java.math.RoundingMode
import java.util.GregorianCalendar
import java.util.TimeZone

/*
 * خطة صفحة الاستعلامات — المرحلة 5 (المخازن): مُنشئات التقارير الستة.
 * كل مُنشئ دالة خالصة تأخذ [ReportRepository] وتُرجع [ReportTable]؛ فهي قابلة للاختبار بلا واجهة.
 * الجرد (الثلاثة الأولى) بالأرصدة الحالية وقت فتح التقرير ولا يتأثر بالفترة؛ وكذلك «حسب تاريخ الانتهاء».
 * «حركة منتج» و«المنتجات التالفة» تتبعان الفترة. المبالغ بالقرش وتُنسَّق عبر Money.format فقط، والكميات عبر Qty.format.
 * «المنتج» هنا = مادة المخزون (`stock_items`)، وهي التي لها دفتر الحركات والدفعات.
 */
object InventoryReports {
    /** الصفوف التي لا تحتاج معاملًا. */
    private val GENERAL_IDS: Set<String> =
        setOf(
            "inventory_stocktake",
            "inventory_by_category",
            "products_by_expiry",
            "damaged_products",
        )

    /** الصفوف التي تُبنى بمعامل: تصنيف أو منتج. */
    private val PARAM_IDS: Set<String> = setOf("inventory_for_category", "product_movement")

    /** صفوف هذه المرحلة (6 صفوف). */
    val BUILT_IDS: Set<String> = GENERAL_IDS + PARAM_IDS

    /** مفتاح مفتاح التبديل في «جرد مخزني». */
    const val OPTION_SHOW_ALL = "show_zero_and_available"

    /** حدّ «قريبة الانتهاء» بالأيام. */
    const val NEAR_EXPIRY_DAYS = 30L

    internal const val TOTAL_LABEL = "الإجمالي"
    internal const val NONE_LABEL = "—"
    private const val DAY_MILLIS = 86_400_000.0

    fun isBuilt(def: ReportDef): Boolean = def.id in BUILT_IDS

    /** يقرأ بيانات الصف من [reportRepository] ويبني جدوله. [nowMillis] = «اليوم» لحساب أيام الانتهاء (يُحقن في الاختبار). */
    suspend fun build(
        request: ReportRequest,
        reportRepository: ReportRepository,
        formats: ReportFormats = ReportFormats(),
        nowMillis: Long = System.currentTimeMillis(),
    ): ReportTable {
        val def = request.def
        return when (def.id) {
            "inventory_stocktake" -> {
                stocktake(
                    def,
                    reportRepository.getStocktakeRows(),
                    showAll = request.isOptionOn(OPTION_SHOW_ALL),
                )
            }

            "inventory_by_category" -> {
                byCategory(def, reportRepository.getStocktakeRows())
            }

            "inventory_for_category" -> {
                val category = request.params[ReportParam.CATEGORY] ?: return needCategory(def)
                forCategory(def, reportRepository.getStocktakeRows(), category.key)
            }

            "products_by_expiry" -> {
                expiry(def, reportRepository.getExpiryBatchRows(), formats, nowMillis)
            }

            "product_movement" -> {
                val itemId = request.params[ReportParam.PRODUCT]?.key?.toLongOrNull() ?: return needProduct(def)
                productMovement(def, reportRepository.loadProductMovement(itemId, request.fromMillis, request.toMillis), formats)
            }

            "damaged_products" -> {
                damaged(def, reportRepository.getDamagedRows(request.fromMillis, request.toMillis), formats)
            }

            else -> {
                ReportTables.pending(def)
            }
        }
    }

    private fun needCategory(def: ReportDef): ReportTable =
        ReportTable(
            title = def.titleAr,
            notes = listOf("اختر تصنيفًا لعرض هذا التقرير."),
            emptyMessage = "لم يُختر تصنيف",
        )

    private fun needProduct(def: ReportDef): ReportTable =
        ReportTable(
            title = def.titleAr,
            notes = listOf("اختر منتجًا لعرض هذا التقرير."),
            emptyMessage = "لم يُختر منتج",
        )

    private fun stockValue(row: StocktakeRow): Long = Money.costForQty(row.quantity, row.unitCostMilli)

    /**
     * قيمة المخزون الحالي كما تظهر في ملخص الأرباح: المواد غير المحذوفة منطقيًا فقط، والقيمة = الكمية × تكلفة الوحدة.
     * تطابق «إجمالي قيمة الجرد» في جرد المخزن (الذي يستبعد المحذوف في استعلامه)، فلا يختلف الرقمان.
     */
    fun stockValuation(items: List<StockItem>): Long =
        items
            .filter { it.deletedAt == null }
            .sumOf { Money.costForQty(it.stockQuantity, it.costPerUnitMilli) }

    private fun isDepleted(row: StocktakeRow): Boolean = row.quantity <= 0L

    private fun isLow(row: StocktakeRow): Boolean = row.quantity > 0L && row.quantity <= row.minStockAlert

    private fun statusOf(row: StocktakeRow): String =
        when {
            isDepleted(row) -> "منتهي"
            isLow(row) -> "منخفض"
            else -> "متوفر"
        }

    /** نسبة مئوية بخانة عشرية واحدة (BigDecimal، تقريب HALF_UP) بلا تنسيق عائم خام. */
    private fun percent(
        part: Long,
        whole: Long,
    ): String =
        if (whole <= 0L) {
            "0.0%"
        } else {
            BigDecimal
                .valueOf(part)
                .multiply(BigDecimal(100))
                .divide(BigDecimal.valueOf(whole), 1, RoundingMode.HALF_UP)
                .toPlainString() + "%"
        }

    // ------------------------------------------------------------------
    // الجرد المخزني
    // ------------------------------------------------------------------

    private fun stocktakeColumns(withStatus: Boolean): List<ReportColumn> {
        val c =
            mutableListOf(
                ReportColumn("المادة", 1.8f),
                ReportColumn("التصنيف", 1.1f),
                ReportColumn("الكمية", 1.1f, ReportColumnAlign.END),
                ReportColumn("تكلفة الوحدة", 1f, ReportColumnAlign.END),
                ReportColumn("القيمة", 1.1f, ReportColumnAlign.END),
            )
        if (withStatus) c.add(ReportColumn("الحالة", 0.9f, ReportColumnAlign.CENTER))
        return c
    }

    private fun stocktakeRowCells(
        row: StocktakeRow,
        withStatus: Boolean,
    ): List<String> {
        val c =
            mutableListOf(
                row.name,
                StockCategories.label(row.category),
                Qty.format(row.quantity, row.unit),
                Money.formatCost(row.unitCostMilli),
                Money.format(stockValue(row)),
            )
        if (withStatus) c.add(statusOf(row))
        return c
    }

    private fun stocktakeTotals(
        rows: List<StocktakeRow>,
        withStatus: Boolean,
    ): ReportTableRow {
        val c = mutableListOf("$TOTAL_LABEL (${rows.size})", "", "", "", Money.format(rows.sumOf { stockValue(it) }))
        if (withStatus) c.add("")
        return ReportTableRow(c, isEmphasized = true)
    }

    /**
     * جرد كل المواد بأرصدتها الحالية. المفتاح «إظهار الكميات المنتهية/المتوفرة»: مطفأ (الافتراضي) = المواد المتوفرة فقط
     * (كميتها أكبر من صفر)، ومشغَّل = المتوفرة والمنتهية معًا مع عمود «الحالة».
     * ملخص «إجمالي قيمة الجرد» دائمًا على كل المواد، فيطابق قيمة المخزون في ملخص الأرباح أيًّا كان المفتاح.
     */
    fun stocktake(
        def: ReportDef,
        all: List<StocktakeRow>,
        showAll: Boolean,
    ): ReportTable {
        val shown = if (showAll) all else all.filter { !isDepleted(it) }
        val hidden = all.size - shown.size
        val columns = stocktakeColumns(withStatus = showAll)
        val notes =
            mutableListOf(
                "الجرد بالأرصدة الحالية وقت فتح التقرير ولا يتأثر بالفترة المحددة.",
                "القيمة = الكمية × تكلفة الوحدة (المتوسط المرجّح).",
            )
        if (hidden > 0) notes.add("مخفي $hidden مادة منتهية الكمية؛ فعّل «إظهار الكميات المنتهية/المتوفرة» لعرضها.")
        val summary =
            listOf(
                ReportSummaryLine("عدد المواد", all.size.toString()),
                ReportSummaryLine("إجمالي قيمة الجرد", Money.format(all.sumOf { stockValue(it) })),
                ReportSummaryLine("مواد منتهية", all.count { isDepleted(it) }.toString()),
                ReportSummaryLine("مواد منخفضة (دون حد التنبيه)", all.count { isLow(it) }.toString()),
            )
        if (shown.isEmpty()) {
            return ReportTable(
                title = def.titleAr,
                columns = columns,
                summary = summary,
                notes = notes,
                emptyMessage = if (all.isEmpty()) "لا توجد مواد في المخزون" else "لا توجد مواد متوفرة",
            )
        }
        return ReportTable(
            title = def.titleAr,
            columns = columns,
            rows = shown.map { ReportTableRow(stocktakeRowCells(it, showAll)) },
            totals = stocktakeTotals(shown, showAll),
            summary = summary,
            notes = notes,
        )
    }

    /** الجرد مجمَّعًا بالتصنيف (كل المواد حتى المنتهية)، و«بدون تصنيف» في الآخر. */
    fun byCategory(
        def: ReportDef,
        all: List<StocktakeRow>,
    ): ReportTable {
        val columns =
            listOf(
                ReportColumn("التصنيف", 1.8f),
                ReportColumn("المواد", 0.8f, ReportColumnAlign.CENTER),
                ReportColumn("منتهية", 0.8f, ReportColumnAlign.CENTER),
                ReportColumn("منخفضة", 0.8f, ReportColumnAlign.CENTER),
                ReportColumn("القيمة", 1.2f, ReportColumnAlign.END),
                ReportColumn("النسبة", 0.8f, ReportColumnAlign.END),
            )
        val notes =
            listOf(
                "الجرد بالأرصدة الحالية وقت فتح التقرير ولا يتأثر بالفترة المحددة.",
                "تُجمَّع المواد بالتصنيف بلا حساسية لحالة الأحرف. «بدون تصنيف» = مواد بلا تصنيف مسجَّل.",
            )
        if (all.isEmpty()) {
            return ReportTable(
                title = def.titleAr,
                columns = columns,
                notes = notes,
                emptyMessage = "لا توجد مواد في المخزون",
            )
        }

        val groups = LinkedHashMap<String, MutableList<StocktakeRow>>()
        all.forEach { r -> groups.getOrPut(CategoryNames.key(StockCategories.clean(r.category))) { mutableListOf() }.add(r) }
        val ordered =
            groups.entries.sortedWith(
                compareBy<Map.Entry<String, MutableList<StocktakeRow>>> { it.key.isEmpty() }.thenBy { it.key },
            )
        val grandTotal = all.sumOf { stockValue(it) }
        val rows =
            ordered.map { (_, items) ->
                val value = items.sumOf { stockValue(it) }
                ReportTableRow(
                    listOf(
                        StockCategories.label(StockCategories.clean(items.first().category)),
                        items.size.toString(),
                        items.count { isDepleted(it) }.toString(),
                        items.count { isLow(it) }.toString(),
                        Money.format(value),
                        percent(value, grandTotal),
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
                        "$TOTAL_LABEL (${ordered.size})",
                        all.size.toString(),
                        all.count { isDepleted(it) }.toString(),
                        all.count { isLow(it) }.toString(),
                        Money.format(grandTotal),
                        percent(grandTotal, grandTotal),
                    ),
                    isEmphasized = true,
                ),
            summary =
                listOf(
                    ReportSummaryLine("عدد التصنيفات", ordered.count { it.key.isNotEmpty() }.toString()),
                    ReportSummaryLine("إجمالي قيمة الجرد", Money.format(grandTotal)),
                ),
            notes = notes,
        )
    }

    /** جرد مواد تصنيف واحد ([categoryKey] فارغ = «بدون تصنيف»)، كل المواد مع عمود «الحالة». */
    fun forCategory(
        def: ReportDef,
        all: List<StocktakeRow>,
        categoryKey: String,
    ): ReportTable {
        val label = StockCategories.label(StockCategories.clean(categoryKey))
        val items = all.filter { StockCategories.matches(it.category, categoryKey) }
        val columns = stocktakeColumns(withStatus = true)
        val notes = listOf("الجرد بالأرصدة الحالية وقت فتح التقرير ولا يتأثر بالفترة المحددة.")
        val summary =
            listOf(
                ReportSummaryLine("التصنيف", label),
                ReportSummaryLine("عدد المواد", items.size.toString()),
                ReportSummaryLine("قيمة جرد التصنيف", Money.format(items.sumOf { stockValue(it) })),
                ReportSummaryLine("مواد منتهية", items.count { isDepleted(it) }.toString()),
            )
        if (items.isEmpty()) {
            return ReportTable(
                title = def.titleAr,
                columns = columns,
                summary = summary.take(2),
                notes = notes,
                emptyMessage = "لا توجد مواد في تصنيف «$label»",
            )
        }
        return ReportTable(
            title = def.titleAr,
            columns = columns,
            rows = items.map { ReportTableRow(stocktakeRowCells(it, true)) },
            totals = stocktakeTotals(items, true),
            summary = summary,
            notes = notes,
        )
    }

    // ------------------------------------------------------------------
    // المنتجات حسب تاريخ الانتهاء
    // ------------------------------------------------------------------

    /** بداية يوم تاريخ yyyy-MM-dd في [zone]، أو null إن كان غير صالح. */
    internal fun expiryDayStart(
        date: String,
        zone: TimeZone,
    ): Long? {
        val parts = date.trim().split("-")
        if (parts.size != 3) return null
        val y = parts[0].toIntOrNull() ?: return null
        val m = parts[1].toIntOrNull() ?: return null
        val d = parts[2].toIntOrNull() ?: return null
        return try {
            val cal = GregorianCalendar(zone)
            cal.isLenient = false
            cal.clear()
            cal.set(y, m - 1, d)
            cal.timeInMillis
        } catch (e: IllegalArgumentException) {
            null
        }
    }

    private enum class ExpiryState(
        val labelAr: String,
    ) {
        EXPIRED("منتهية الصلاحية"),
        TODAY("تنتهي اليوم"),
        NEAR("قريبة الانتهاء"),
        OK("سارية"),
    }

    private fun expiryState(daysLeft: Long): ExpiryState =
        when {
            daysLeft < 0 -> ExpiryState.EXPIRED
            daysLeft == 0L -> ExpiryState.TODAY
            daysLeft <= NEAR_EXPIRY_DAYS -> ExpiryState.NEAR
            else -> ExpiryState.OK
        }

    private fun daysText(daysLeft: Long): String =
        when {
            daysLeft < 0 -> "منذ ${-daysLeft} يوم"
            daysLeft == 0L -> "اليوم"
            else -> "$daysLeft يوم"
        }

    /**
     * دفعات المواد ذات تتبع الدفعات التي بقي منها رصيد، الأقرب انتهاءً أولًا (المنتهية الصلاحية أعلى القائمة).
     * أيام المتبقي تُحسب من «اليوم» [nowMillis] (يوم محلي)؛ والدفعات بلا تاريخ انتهاء تُعدّ في الملاحظات ولا تُعرض.
     */
    fun expiry(
        def: ReportDef,
        batches: List<ExpiryBatchRow>,
        formats: ReportFormats,
        nowMillis: Long,
    ): ReportTable {
        val columns =
            listOf(
                ReportColumn("المادة", 1.6f),
                ReportColumn("الدفعة", 1f),
                ReportColumn("تاريخ الانتهاء", 1.1f),
                ReportColumn("المتبقي", 0.9f, ReportColumnAlign.CENTER),
                ReportColumn("الكمية", 1.1f, ReportColumnAlign.END),
                ReportColumn("القيمة", 1f, ReportColumnAlign.END),
                ReportColumn("الحالة", 1.1f, ReportColumnAlign.CENTER),
            )
        val today = formats.startOfDay(nowMillis)

        class Dated(
            val batch: ExpiryBatchRow,
            val daysLeft: Long,
        )

        val dated = ArrayList<Dated>()
        var undated = 0
        batches.forEach { b ->
            val start = expiryDayStart(b.expiryDate, formats.zone)
            if (start == null) {
                undated += 1
            } else {
                dated.add(Dated(b, Math.round((start - today) / DAY_MILLIS)))
            }
        }
        val sorted = dated.sortedWith(compareBy<Dated> { it.daysLeft }.thenBy { it.batch.itemName }.thenBy { it.batch.batchId })

        val notes =
            mutableListOf(
                "تُعرض دفعات المواد ذات تتبع الدفعات التي بقي منها رصيد فقط، بالأرصدة الحالية ودون تأثر بالفترة المحددة.",
                "«قريبة الانتهاء» = خلال $NEAR_EXPIRY_DAYS يومًا. المرجع: اليوم ${formats.day(nowMillis)}.",
            )
        if (undated > 0) notes.add("$undated دفعة بلا تاريخ انتهاء صالح غير معروضة.")
        if (sorted.isEmpty()) {
            return ReportTable(
                title = def.titleAr,
                columns = columns,
                notes = notes,
                emptyMessage = "لا توجد دفعات بتاريخ انتهاء",
            )
        }

        fun value(d: Dated) = Money.costForQty(d.batch.quantity, d.batch.unitCostMilli)

        fun summaryFor(state: ExpiryState): ReportSummaryLine {
            val items = sorted.filter { expiryState(it.daysLeft) == state }
            return ReportSummaryLine("${state.labelAr} (${items.size})", Money.format(items.sumOf { value(it) }))
        }
        return ReportTable(
            title = def.titleAr,
            columns = columns,
            rows =
                sorted.map { d ->
                    val b = d.batch
                    ReportTableRow(
                        listOf(
                            b.itemName,
                            b.batchNumber.trim().ifEmpty { NONE_LABEL },
                            b.expiryDate.trim(),
                            daysText(d.daysLeft),
                            Qty.format(b.quantity, b.unit),
                            Money.format(value(d)),
                            expiryState(d.daysLeft).labelAr,
                        ),
                    )
                },
            totals =
                ReportTableRow(
                    listOf("$TOTAL_LABEL (${sorted.size})", "", "", "", "", Money.format(sorted.sumOf { value(it) }), ""),
                    isEmphasized = true,
                ),
            summary = ExpiryState.values().map { summaryFor(it) },
            notes = notes,
        )
    }

    // «حركة منتج» و«المنتجات التالفة» في InventoryMovementReports (تقسيم الملف)؛ التفويض يُبقي الواجهة كما هي.
    fun productMovement(
        def: ReportDef,
        raw: ProductMovementRaw,
        formats: ReportFormats,
    ): ReportTable = InventoryMovementReports.productMovement(def, raw, formats)

    fun damaged(
        def: ReportDef,
        rows: List<DamagedReportRow>,
        formats: ReportFormats,
    ): ReportTable = InventoryMovementReports.damaged(def, rows, formats)
}
