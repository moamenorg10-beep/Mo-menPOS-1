package com.moamen.pos.ui.screens.reports

import com.moamen.pos.data.DamagedReportRow
import com.moamen.pos.data.ProductMovementRaw
import com.moamen.pos.data.StockCategories
import com.moamen.pos.util.Money
import com.moamen.pos.util.Qty

/*
 * خطة صفحة الاستعلامات — المرحلة 5 (المخازن): مُنشئا «حركة منتج» و«المنتجات التالفة».
 * خرجا من InventoryReports لتقليص حجمه؛ تبقى الاستدعاءات عبر InventoryReports.productMovement / damaged كما هي.
 * الدالتان خالصتان: تأخذان صفوفًا محمّلة من المستودع وتُرجعان [ReportTable]. المبالغ بالقرش عبر Money.format والكميات عبر Qty.format.
 */
object InventoryMovementReports {
    // نفس ثوابت InventoryReports (لا نصوص عربية مكررة)
    private const val TOTAL_LABEL = InventoryReports.TOTAL_LABEL
    private const val NONE_LABEL = InventoryReports.NONE_LABEL

    // ------------------------------------------------------------------
    // حركة منتج
    // ------------------------------------------------------------------

    private fun movementTypeLabel(type: String): String =
        when (type) {
            "OPENING" -> "رصيد افتتاحي"
            "PURCHASE" -> "شراء"
            "SALE" -> "بيع"
            "RETURN" -> "مرتجع مبيعات"
            "CANCEL" -> "إلغاء فاتورة"
            "ADJUSTMENT" -> "تسوية جرد"
            "WASTE" -> "تالف"
            "PURCHASE_RETURN" -> "مرتجع مشتريات"
            else -> type.ifBlank { NONE_LABEL }
        }

    /**
     * دفتر حركة مادة في الفترة: الرصيد قبل الفترة (مجموع الحركات السابقة) ثم كل حركة بوارد/صادر ورصيد جارٍ.
     * إن امتدت الفترة إلى الآن فآخر رصيد = الرصيد الحالي المخزَّن للمادة (`stockQuantity`).
     */
    fun productMovement(
        def: ReportDef,
        raw: ProductMovementRaw,
        formats: ReportFormats,
    ): ReportTable {
        val item =
            raw.item ?: return ReportTable(
                title = def.titleAr,
                notes = listOf("المنتج المختار غير موجود."),
                emptyMessage = "المنتج غير موجود",
            )
        val unit = item.unit.trim()

        fun head(name: String) = if (unit.isEmpty()) name else "$name ($unit)"
        val columns =
            listOf(
                ReportColumn("التاريخ", 1.5f),
                ReportColumn("النوع", 1.1f),
                ReportColumn(head("وارد"), 1f, ReportColumnAlign.END),
                ReportColumn(head("صادر"), 1f, ReportColumnAlign.END),
                ReportColumn(head("الرصيد"), 1.1f, ReportColumnAlign.END),
                ReportColumn("تكلفة الوحدة", 1f, ReportColumnAlign.END),
                ReportColumn("البيان", 1.5f),
            )

        var balance = raw.openingQty
        var totalIn = 0L
        var totalOut = 0L
        val rows = ArrayList<ReportTableRow>()
        rows.add(ReportTableRow(listOf("", "رصيد ما قبل الفترة", "", "", Qty.format(balance), "", ""), isEmphasized = true))
        raw.movements.forEach { m ->
            balance += m.qtyDelta
            if (m.qtyDelta > 0L) totalIn += m.qtyDelta else totalOut += -m.qtyDelta
            val note =
                listOfNotNull(
                    m.note.trim().takeIf { it.isNotEmpty() },
                    m.userName
                        ?.trim()
                        ?.takeIf { it.isNotEmpty() }
                        ?.let { "بواسطة $it" },
                ).joinToString(" — ").ifEmpty { NONE_LABEL }
            rows.add(
                ReportTableRow(
                    listOf(
                        formats.dateTime(m.createdAt),
                        movementTypeLabel(m.type),
                        if (m.qtyDelta > 0L) Qty.format(m.qtyDelta) else "",
                        if (m.qtyDelta < 0L) Qty.format(-m.qtyDelta) else "",
                        Qty.format(balance),
                        Money.formatCost(m.unitCostMilli),
                        note,
                    ),
                ),
            )
        }
        val closing = balance
        val notes =
            mutableListOf(
                "الرصيد قبل الفترة = مجموع كل حركات المادة السابقة لها؛ والرصيد الجاري يُحسب منه حركةً بحركة.",
                "الوارد = شراء/افتتاحي/مرتجع/تسوية بالزيادة، والصادر = بيع/تالف/تسوية بالنقص.",
            )
        if (raw.movements.isEmpty()) notes.add("لا توجد حركات للمادة في الفترة المحددة.")
        if (closing != item.quantity) {
            notes.add("رصيد نهاية الفترة (${Qty.format(closing, unit)}) يختلف عن الرصيد الحالي لأن الفترة لا تمتد إلى الآن.")
        }
        return ReportTable(
            title = def.titleAr,
            columns = columns,
            rows = rows,
            totals =
                ReportTableRow(
                    listOf(
                        "$TOTAL_LABEL (${raw.movements.size})",
                        "",
                        Qty.format(totalIn),
                        Qty.format(totalOut),
                        Qty.format(closing),
                        "",
                        "",
                    ),
                    isEmphasized = true,
                ),
            summary =
                listOf(
                    ReportSummaryLine("المنتج", item.name),
                    ReportSummaryLine("التصنيف", StockCategories.label(item.category)),
                    ReportSummaryLine("الرصيد قبل الفترة", Qty.format(raw.openingQty, unit)),
                    ReportSummaryLine("إجمالي الوارد", Qty.format(totalIn, unit)),
                    ReportSummaryLine("إجمالي الصادر", Qty.format(totalOut, unit)),
                    ReportSummaryLine("رصيد نهاية الفترة", Qty.format(closing, unit)),
                    ReportSummaryLine("الرصيد الحالي", Qty.format(item.quantity, unit)),
                    ReportSummaryLine("قيمة الرصيد الحالي", Money.format(Money.costForQty(item.quantity, item.unitCostMilli))),
                ),
            notes = notes,
        )
    }

    // ------------------------------------------------------------------
    // المنتجات التالفة
    // ------------------------------------------------------------------

    /** حركات التالف (`WASTE`) في الفترة: الكمية وتكلفتها بتكلفة الوحدة وقت التسجيل، والسبب ومن سجّلها. */
    fun damaged(
        def: ReportDef,
        rows: List<DamagedReportRow>,
        formats: ReportFormats,
    ): ReportTable {
        val columns =
            listOf(
                ReportColumn("التاريخ", 1.5f),
                ReportColumn("المادة", 1.6f),
                ReportColumn("الكمية", 1.1f, ReportColumnAlign.END),
                ReportColumn("تكلفة الوحدة", 1f, ReportColumnAlign.END),
                ReportColumn("القيمة", 1f, ReportColumnAlign.END),
                ReportColumn("السبب", 1.5f),
                ReportColumn("بواسطة", 1f),
            )
        if (rows.isEmpty()) {
            return ReportTable(
                title = def.titleAr,
                columns = columns,
                emptyMessage = "لا توجد منتجات تالفة في الفترة المحددة",
            )
        }

        fun cost(r: DamagedReportRow) = Money.costForQty(-r.qtyDelta, r.unitCostMilli)
        val total = rows.sumOf { cost(it) }
        // تجميع القيمة بالمادة لملخص «الأكثر هدرًا»
        val byItem = rows.groupBy { it.itemName }.mapValues { (_, v) -> v.sumOf { cost(it) } }
        val worst = byItem.entries.maxWithOrNull(compareBy<Map.Entry<String, Long>> { it.value }.thenByDescending { it.key })
        val summary =
            mutableListOf(
                ReportSummaryLine("عدد حركات التالف", rows.size.toString()),
                ReportSummaryLine("عدد المواد", byItem.size.toString()),
                ReportSummaryLine("إجمالي قيمة التالف", Money.format(total)),
            )
        if (worst != null) summary.add(ReportSummaryLine("الأكثر هدرًا", "${worst.key} (${Money.format(worst.value)})"))
        return ReportTable(
            title = def.titleAr,
            columns = columns,
            rows =
                rows.map { r ->
                    ReportTableRow(
                        listOf(
                            formats.dateTime(r.createdAt),
                            r.itemName,
                            Qty.format(-r.qtyDelta, r.unit),
                            Money.formatCost(r.unitCostMilli),
                            Money.format(cost(r)),
                            r.note.trim().ifEmpty { NONE_LABEL },
                            r.userName?.trim()?.takeIf { it.isNotEmpty() } ?: NONE_LABEL,
                        ),
                    )
                },
            totals =
                ReportTableRow(
                    listOf("$TOTAL_LABEL (${rows.size})", "", "", "", Money.format(total), "", ""),
                    isEmphasized = true,
                ),
            summary = summary,
            notes = listOf("كل صف = تسجيل تالف من شاشة المخزون، والقيمة = الكمية × تكلفة الوحدة وقت التسجيل."),
        )
    }
}
