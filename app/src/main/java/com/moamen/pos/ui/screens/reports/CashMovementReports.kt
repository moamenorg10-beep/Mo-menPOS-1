package com.moamen.pos.ui.screens.reports

import com.moamen.pos.data.CardMovementKind
import com.moamen.pos.data.CardMovementRaw
import com.moamen.pos.data.CashMovementRaw
import com.moamen.pos.data.model.CashCategory
import com.moamen.pos.data.model.CashTxType
import com.moamen.pos.util.Money

// ------------------------------------------------------------------
// حركة الصندوق — نقدًا
// ------------------------------------------------------------------

/** تسمية نوع حركة الدرج من فئتها، ومن نص السبب للمصروفات (فئتها اليدوية المشتركة). */
internal fun CashExpenseReports.cashCategoryLabel(
    category: String,
    reason: String,
): String =
    when (category) {
        CashCategory.SALE -> {
            "مبيعات"
        }

        CashCategory.RETURN, CashCategory.SALE_CANCEL -> {
            "مرتجع / إلغاء فاتورة"
        }

        CashCategory.SHIFT_CLOSE -> {
            "إغلاق وردية"
        }

        CashCategory.OPENING_FLOAT -> {
            "عهدة افتتاحية"
        }

        CashCategory.SUPPLIER_PAYMENT -> {
            "سداد مورد"
        }

        CashCategory.CUSTOMER_PAYMENT -> {
            "سداد عميل"
        }

        CashCategory.PURCHASE_CANCEL -> {
            "إلغاء مشتريات"
        }

        CashCategory.PURCHASE_RETURN -> {
            "مرتجع مشتريات"
        }

        else -> {
            when {
                reason.startsWith(EXPENSE_REASON_PREFIX) -> "مصروف"
                reason.startsWith(EXPENSE_REVERSAL_REASON_PREFIX) -> "إلغاء مصروف"
                else -> "حركة يدوية"
            }
        }
    }

/**
 * دفتر الدرج النقدي في الفترة: الرصيد قبل الفترة (صافي كل الحركات السابقة) ثم كل حركة بوارد/صادر ورصيد جارٍ.
 * الوارد = حركات IN وSALE، والصادر = حركات OUT. المفتاح «إخفاء عمود الرصيد» يحذف العمود وصف الرصيد الافتتاحي
 * (يبقى الرصيدان في الملخص)، و«تفصيلي» يضيف عمود «بواسطة».
 */
internal fun CashExpenseReports.cashMovement(
    def: ReportDef,
    raw: CashMovementRaw,
    detailed: Boolean,
    hideBalance: Boolean,
    formats: ReportFormats,
): ReportTable {
    val columns =
        mutableListOf(
            ReportColumn("التاريخ", 1.5f),
            ReportColumn("النوع", 1.2f),
            ReportColumn("البيان", 2f),
            ReportColumn("وارد", 1.1f, ReportColumnAlign.END),
            ReportColumn("صادر", 1.1f, ReportColumnAlign.END),
        )
    if (!hideBalance) columns.add(ReportColumn("الرصيد", 1.2f, ReportColumnAlign.END))
    if (detailed) columns.add(ReportColumn("بواسطة", 1f))

    fun cells(
        date: String,
        type: String,
        note: String,
        incoming: String,
        outgoing: String,
        balanceText: String,
        by: String,
    ): List<String> {
        val c = mutableListOf(date, type, note, incoming, outgoing)
        if (!hideBalance) c.add(balanceText)
        if (detailed) c.add(by)
        return c
    }

    var balance = raw.openingBalance
    var totalIn = 0L
    var totalOut = 0L
    val rows = ArrayList<ReportTableRow>()
    if (!hideBalance) {
        rows.add(ReportTableRow(cells("", "رصيد ما قبل الفترة", "", "", "", Money.format(balance), ""), isEmphasized = true))
    }
    raw.movements.forEach { m ->
        val incoming = m.type != CashTxType.OUT
        if (incoming) {
            balance += m.amount
            totalIn += m.amount
        } else {
            balance -= m.amount
            totalOut += m.amount
        }
        rows.add(
            ReportTableRow(
                cells(
                    formats.dateTime(m.timestamp),
                    cashCategoryLabel(m.category, m.reason),
                    m.reason.trim().ifEmpty { NONE_LABEL },
                    if (incoming) Money.format(m.amount) else "",
                    if (incoming) "" else Money.format(m.amount),
                    Money.format(balance),
                    userText(m.userName),
                ),
            ),
        )
    }
    val closing = balance
    val summary =
        listOf(
            ReportSummaryLine("طريقة الدفع", ReportCashMethod.CASH.labelAr),
            ReportSummaryLine("الرصيد قبل الفترة", Money.format(raw.openingBalance)),
            ReportSummaryLine("إجمالي الوارد", Money.format(totalIn)),
            ReportSummaryLine("إجمالي الصادر", Money.format(totalOut)),
            ReportSummaryLine("صافي الحركة", Money.format(totalIn - totalOut)),
            ReportSummaryLine("رصيد نهاية الفترة", Money.format(closing)),
            ReportSummaryLine("عدد الحركات", raw.movements.size.toString()),
        )
    val notes =
        listOf(
            "كل حركات الدرج النقدي: وارد (إيداع، مبيعات نقدية، عهدة افتتاحية، سداد عملاء...) وصادر (سحب، مصروفات، مرتجعات نقدية، سداد موردين، إغلاق وردية...).",
            "الرصيد قبل الفترة = صافي كل الحركات السابقة لها، والرصيد الجاري يُحسب منه حركةً بحركة، وهو تراكمي على كل الورديات.",
            "المبيعات والمرتجعات بالبطاقة لا تمر بالدرج النقدي: اختر «بطاقة» في صف التقرير لعرض حركتها.",
        )
    if (raw.movements.isEmpty()) {
        return ReportTable(
            title = def.titleAr,
            columns = columns,
            summary = summary,
            notes = notes,
            emptyMessage = "لا توجد حركات صندوق في الفترة المحددة",
        )
    }
    return ReportTable(
        title = def.titleAr,
        columns = columns,
        rows = rows,
        totals =
            ReportTableRow(
                cells(
                    "$TOTAL_LABEL (${raw.movements.size})",
                    "",
                    "",
                    Money.format(totalIn),
                    Money.format(totalOut),
                    Money.format(closing),
                    "",
                ),
                isEmphasized = true,
            ),
        summary = summary,
        notes = notes,
    )
}

// ------------------------------------------------------------------
// حركة الصندوق — بطاقة (مشتقة)
// ------------------------------------------------------------------

internal fun CashExpenseReports.cardKindLabel(kind: String): String =
    when (kind) {
        CardMovementKind.SALE -> "مبيعات بالبطاقة"
        CardMovementKind.SALE_CANCEL -> "إلغاء فاتورة"
        CardMovementKind.CUSTOMER_PAYMENT -> "سداد عميل"
        CardMovementKind.RETURN_REFUND -> "مرتجع مردود"
        else -> kind.ifBlank { NONE_LABEL }
    }

/**
 * حركة البطاقة المشتقة في الفترة برصيد قبل الفترة ورصيد جارٍ: الوارد = الجزء المدفوع بالبطاقة من الفواتير + سداد العملاء بالبطاقة،
 * والصادر = إلغاء فواتير دُفع جزء منها بالبطاقة + مرتجعات رُدّ مبلغها الفعلي على البطاقة. المفتاحان كما في النقدي
 * (التفصيلي يضيف عمود «العميل»).
 */
internal fun CashExpenseReports.cardMovement(
    def: ReportDef,
    raw: CardMovementRaw,
    detailed: Boolean,
    hideBalance: Boolean,
    formats: ReportFormats,
): ReportTable {
    val columns =
        mutableListOf(
            ReportColumn("التاريخ", 1.5f),
            ReportColumn("النوع", 1.4f),
            ReportColumn("المرجع", 1.2f),
            ReportColumn("وارد", 1.1f, ReportColumnAlign.END),
            ReportColumn("صادر", 1.1f, ReportColumnAlign.END),
        )
    if (!hideBalance) columns.add(ReportColumn("الرصيد", 1.2f, ReportColumnAlign.END))
    if (detailed) columns.add(ReportColumn("العميل", 1.3f))

    fun cells(
        date: String,
        type: String,
        ref: String,
        incoming: String,
        outgoing: String,
        balanceText: String,
        party: String,
    ): List<String> {
        val c = mutableListOf(date, type, ref, incoming, outgoing)
        if (!hideBalance) c.add(balanceText)
        if (detailed) c.add(party)
        return c
    }

    var balance = raw.openingBalance
    var totalIn = 0L
    var totalOut = 0L
    val rows = ArrayList<ReportTableRow>()
    if (!hideBalance) {
        rows.add(ReportTableRow(cells("", "رصيد ما قبل الفترة", "", "", "", Money.format(balance), ""), isEmphasized = true))
    }
    raw.movements.forEach { m ->
        val incoming = CardMovementKind.isIncoming(m.kind)
        if (incoming) {
            balance += m.amount
            totalIn += m.amount
        } else {
            balance -= m.amount
            totalOut += m.amount
        }
        rows.add(
            ReportTableRow(
                cells(
                    formats.dateTime(m.timestamp),
                    cardKindLabel(m.kind),
                    m.number.trim().ifEmpty { NONE_LABEL },
                    if (incoming) Money.format(m.amount) else "",
                    if (incoming) "" else Money.format(m.amount),
                    Money.format(balance),
                    m.party.trim().ifEmpty { NONE_LABEL },
                ),
            ),
        )
    }
    val closing = balance
    val summary =
        listOf(
            ReportSummaryLine("طريقة الدفع", ReportCashMethod.CARD.labelAr),
            ReportSummaryLine("الرصيد قبل الفترة", Money.format(raw.openingBalance)),
            ReportSummaryLine("إجمالي الوارد", Money.format(totalIn)),
            ReportSummaryLine("إجمالي الصادر", Money.format(totalOut)),
            ReportSummaryLine("صافي الحركة", Money.format(totalIn - totalOut)),
            ReportSummaryLine("رصيد نهاية الفترة", Money.format(closing)),
            ReportSummaryLine("عدد الحركات", raw.movements.size.toString()),
        )
    val notes =
        listOf(
            "لا يوجد دفتر حركات للبطاقة، فتُشتق حركتها من الفواتير (الجزء المدفوع بالبطاقة) ودفعات سداد العملاء والمرتجعات المردودة على البطاقة.",
            "الإلغاء والمرتجع صادران، وتبقى الفاتورة الملغاة واردة بتاريخ إنشائها كما يبقى بيعها النقدي في الدرج.",
            "الرصيد صافي حركة البطاقة المشتقة منذ أول حركة، وليس رصيد حساب بنكي. المشتريات والمصروفات نقدية فلا تظهر هنا.",
        )
    if (raw.movements.isEmpty()) {
        return ReportTable(
            title = def.titleAr,
            columns = columns,
            summary = summary,
            notes = notes,
            emptyMessage = "لا توجد حركات بطاقة في الفترة المحددة",
        )
    }
    return ReportTable(
        title = def.titleAr,
        columns = columns,
        rows = rows,
        totals =
            ReportTableRow(
                cells(
                    "$TOTAL_LABEL (${raw.movements.size})",
                    "",
                    "",
                    Money.format(totalIn),
                    Money.format(totalOut),
                    Money.format(closing),
                    "",
                ),
                isEmphasized = true,
            ),
        summary = summary,
        notes = notes,
    )
}
