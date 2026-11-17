package com.moamen.pos.ui.screens.reports

import com.moamen.pos.data.CardMovementKind
import com.moamen.pos.data.CategoryNames
import com.moamen.pos.data.ExpenseReportRow
import com.moamen.pos.data.repository.ReportRepository
import com.moamen.pos.util.Money
import java.math.BigDecimal
import java.math.RoundingMode

/*
 * خطة صفحة الاستعلامات — المرحلة 6 (الصندوق والمصروفات): مُنشئات التقارير الستة.
 * كل مُنشئ دالة خالصة تأخذ [ReportRepository] وتُرجع [ReportTable]؛ فهي قابلة للاختبار بلا واجهة.
 *
 * «حركة الصندوق» لها وجهان بحسب خيار نقدًا / بطاقة (بلا «شيك»):
 *  - نقدًا: دفتر الدرج `cash_transactions` كما هو، برصيد قبل الفترة ورصيد جارٍ.
 *  - بطاقة: لا يوجد دفتر حركات للبطاقة، فتُشتق حركتها من الفواتير ودفعات العملاء والمرتجعات (انظر [CardMovementKind]).
 * مفتاحا الصف: «تفصيلي» (يضيف عمود «بواسطة» للنقدي وعمود «العميل» للبطاقة) و«إخفاء عمود الرصيد».
 *
 * تقارير المصروفات الخمسة تُبنى من قائمة مصروفات الفترة نفسها ([ReportRepository.getExpenseReportRows]) فيتطابق مجموعها
 * مع expensesTotal في ملخص الأرباح. «الحساب» = تصنيف المصروف (`category`) و«البيان» = عنوانه (`title`).
 * كل مصروف يُسحب من الدرج النقدي فور تسجيله، ولا تُخزَّن له طريقة دفع، فالتقرير بطريقة الدفع كله «نقدي» (قيد ⚠️).
 * المبالغ بالقرش وتُنسَّق عبر Money.format فقط.
 */
object CashExpenseReports {
    internal val EXPENSE_IDS: Set<String> =
        setOf(
            "expenses_report",
            "expenses_by_account",
            "expenses_for_account",
            "expenses_by_statement",
            "expenses_by_payment_method",
        )

    /** صفوف هذه المرحلة (6 صفوف). */
    val BUILT_IDS: Set<String> = setOf("cash_movement") + EXPENSE_IDS

    /** مفتاحا «حركة الصندوق». */
    const val OPTION_DETAILED = "detailed"
    const val OPTION_HIDE_BALANCE = "hide_balance_column"

    internal const val TOTAL_LABEL = "الإجمالي"
    internal const val NONE_LABEL = "—"
    internal const val NO_ACCOUNT_LABEL = "بدون حساب"
    internal const val CASH_PAYMENT_LABEL = "نقدي"

    // نصوص حركات الدرج التي يكتبها ExpenseCashDao (تُستعمل لتمييز المصروف عن باقي الحركات اليدوية)
    internal const val EXPENSE_REASON_PREFIX = "سحب مصروف:"
    internal const val EXPENSE_REVERSAL_REASON_PREFIX = "إلغاء مصروف:"

    fun isBuilt(def: ReportDef): Boolean = def.id in BUILT_IDS

    /** يقرأ بيانات الصف من [reportRepository] ويبني جدوله. */
    suspend fun build(
        request: ReportRequest,
        reportRepository: ReportRepository,
        formats: ReportFormats = ReportFormats(),
    ): ReportTable {
        val def = request.def
        val from = request.fromMillis
        val to = request.toMillis
        return when (def.id) {
            "cash_movement" -> {
                val detailed = request.isOptionOn(OPTION_DETAILED)
                val hideBalance = request.isOptionOn(OPTION_HIDE_BALANCE)
                when (request.cashMethod ?: ReportCashMethod.CASH) {
                    ReportCashMethod.CASH -> {
                        cashMovement(def, reportRepository.loadCashMovement(from, to), detailed, hideBalance, formats)
                    }

                    ReportCashMethod.CARD -> {
                        cardMovement(def, reportRepository.loadCardMovement(from, to), detailed, hideBalance, formats)
                    }
                }
            }

            "expenses_report" -> {
                expensesList(def, reportRepository.getExpenseReportRows(from, to), formats)
            }

            "expenses_by_account" -> {
                byAccount(def, reportRepository.getExpenseReportRows(from, to))
            }

            "expenses_for_account" -> {
                val account = request.params[ReportParam.ACCOUNT] ?: return needAccount(def)
                forAccount(def, reportRepository.getExpenseReportRows(from, to), account.key, formats)
            }

            "expenses_by_statement" -> {
                byStatement(def, reportRepository.getExpenseReportRows(from, to))
            }

            "expenses_by_payment_method" -> {
                byPaymentMethod(def, reportRepository.getExpenseReportRows(from, to))
            }

            else -> {
                ReportTables.pending(def)
            }
        }
    }

    internal fun needAccount(def: ReportDef): ReportTable =
        ReportTable(
            title = def.titleAr,
            notes = listOf("اختر حسابًا لعرض هذا التقرير."),
            emptyMessage = "لم يُختر حساب",
        )

    /** يضيف قيد البيانات (للصفوف ⚠️) إلى الملاحظات. */
    internal fun limitNotes(
        def: ReportDef,
        notes: MutableList<String>,
    ): MutableList<String> {
        def.limitationAr?.let { notes.add("قيد البيانات: $it") }
        return notes
    }

    /** نسبة مئوية بخانة عشرية واحدة (BigDecimal، تقريب HALF_UP) بلا تنسيق عائم خام. */
    internal fun percent(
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

    internal fun userText(name: String?): String = name?.trim()?.takeIf { it.isNotEmpty() } ?: NONE_LABEL

    // ------------------------------------------------------------------
    // المصروفات
    // ------------------------------------------------------------------

    internal fun accountLabel(row: ExpenseReportRow): String = CategoryNames.clean(row.category).ifEmpty { NO_ACCOUNT_LABEL }

    internal fun statementLabel(row: ExpenseReportRow): String = CategoryNames.clean(row.title).ifEmpty { NONE_LABEL }

    internal class ExpenseGroup(
        val label: String,
        var count: Int = 0,
        var total: Long = 0L,
    )

    /** يجمّع المصروفات بمفتاح غير حساس لحالة الأحرف والمسافات؛ الأعلى إجمالًا أولًا ثم الاسم. تسمية المجموعة = أول اسم ورد فيها. */
    internal fun group(
        rows: List<ExpenseReportRow>,
        keyOf: (ExpenseReportRow) -> String,
        labelOf: (ExpenseReportRow) -> String,
    ): List<ExpenseGroup> {
        val map = LinkedHashMap<String, ExpenseGroup>()
        rows.forEach { r ->
            val g = map.getOrPut(keyOf(r)) { ExpenseGroup(labelOf(r)) }
            g.count += 1
            g.total += r.amount
        }
        return map.values.sortedWith(compareByDescending<ExpenseGroup> { it.total }.thenBy { it.label })
    }

    /** كل مصروفات الفترة من الأقدم: التاريخ، البيان، الحساب، المبلغ، المورد، من سجّله، الملاحظات. */
    fun expensesList(
        def: ReportDef,
        rows: List<ExpenseReportRow>,
        formats: ReportFormats,
    ): ReportTable {
        val columns =
            listOf(
                ReportColumn("التاريخ", 1.4f),
                ReportColumn("البيان", 1.7f),
                ReportColumn("الحساب", 1.2f),
                ReportColumn("المبلغ", 1f, ReportColumnAlign.END),
                ReportColumn("المورد", 1.1f),
                ReportColumn("بواسطة", 1f),
                ReportColumn("ملاحظات", 1.4f),
            )
        if (rows.isEmpty()) {
            return ReportTable(title = def.titleAr, columns = columns, emptyMessage = "لا توجد مصروفات في الفترة المحددة")
        }
        val total = rows.sumOf { it.amount }
        val accounts = rows.map { CategoryNames.key(it.category) }.distinct().size
        val top = group(rows, { CategoryNames.key(it.category) }, { accountLabel(it) }).first()
        return ReportTable(
            title = def.titleAr,
            columns = columns,
            rows =
                rows.map { r ->
                    ReportTableRow(
                        listOf(
                            formats.dateTime(r.date),
                            statementLabel(r),
                            accountLabel(r),
                            Money.format(r.amount),
                            r.supplierName?.trim()?.takeIf { it.isNotEmpty() } ?: NONE_LABEL,
                            userText(r.userName),
                            r.notes.trim().ifEmpty { NONE_LABEL },
                        ),
                    )
                },
            totals =
                ReportTableRow(
                    listOf("$TOTAL_LABEL (${rows.size})", "", "", Money.format(total), "", "", ""),
                    isEmphasized = true,
                ),
            summary =
                listOf(
                    ReportSummaryLine("عدد المصروفات", rows.size.toString()),
                    ReportSummaryLine("عدد الحسابات", accounts.toString()),
                    ReportSummaryLine("إجمالي المصروفات", Money.format(total)),
                    ReportSummaryLine("الأعلى إنفاقًا", "${top.label} (${Money.format(top.total)})"),
                ),
            notes =
                listOf(
                    "كل صف = مصروف مسجَّل من شاشة المصروفات، من الأقدم إلى الأحدث؛ وإجماليه = مصروفات الفترة في ملخص الأرباح.",
                ),
        )
    }

    internal fun groupedTable(
        def: ReportDef,
        firstColumn: String,
        groups: List<ExpenseGroup>,
        rowsCount: Int,
        extraSummary: List<ReportSummaryLine>,
        notes: List<String>,
    ): ReportTable {
        val columns =
            listOf(
                ReportColumn(firstColumn, 2f),
                ReportColumn("العدد", 0.8f, ReportColumnAlign.CENTER),
                ReportColumn("الإجمالي", 1.2f, ReportColumnAlign.END),
                ReportColumn("النسبة", 0.8f, ReportColumnAlign.END),
            )
        if (groups.isEmpty()) {
            return ReportTable(title = def.titleAr, columns = columns, notes = notes, emptyMessage = "لا توجد مصروفات في الفترة المحددة")
        }
        val total = groups.sumOf { it.total }
        return ReportTable(
            title = def.titleAr,
            columns = columns,
            rows =
                groups.map { g ->
                    ReportTableRow(listOf(g.label, g.count.toString(), Money.format(g.total), percent(g.total, total)))
                },
            totals =
                ReportTableRow(
                    listOf("$TOTAL_LABEL (${groups.size})", rowsCount.toString(), Money.format(total), percent(total, total)),
                    isEmphasized = true,
                ),
            summary =
                extraSummary +
                    listOf(
                        ReportSummaryLine("عدد المصروفات", rowsCount.toString()),
                        ReportSummaryLine("إجمالي المصروفات", Money.format(total)),
                    ),
            notes = notes,
        )
    }

    /** المصروفات مجمَّعة بالحساب (تصنيف المصروف): العدد والإجمالي والنسبة، الأعلى إنفاقًا أولًا. */
    fun byAccount(
        def: ReportDef,
        rows: List<ExpenseReportRow>,
    ): ReportTable {
        val groups = group(rows, { CategoryNames.key(it.category) }, { accountLabel(it) })
        return groupedTable(
            def,
            "الحساب",
            groups,
            rows.size,
            extraSummary = listOf(ReportSummaryLine("عدد الحسابات", groups.size.toString())),
            notes = listOf("الحساب = تصنيف المصروف، ويُجمَّع بلا حساسية لحالة الأحرف ولا للمسافات الزائدة."),
        )
    }

    /** المصروفات مجمَّعة بالبيان (عنوان المصروف): العدد والإجمالي والنسبة، الأعلى إنفاقًا أولًا. */
    fun byStatement(
        def: ReportDef,
        rows: List<ExpenseReportRow>,
    ): ReportTable {
        val groups = group(rows, { CategoryNames.key(it.title) }, { statementLabel(it) })
        return groupedTable(
            def,
            "البيان",
            groups,
            rows.size,
            extraSummary = listOf(ReportSummaryLine("عدد البيانات", groups.size.toString())),
            notes = listOf("البيان = عنوان المصروف، ويُجمَّع بلا حساسية لحالة الأحرف ولا للمسافات الزائدة."),
        )
    }

    /** مصروفات حساب واحد ([accountKey] = اسم الحساب؛ المقارنة غير حساسة للحالة)، من الأقدم. */
    fun forAccount(
        def: ReportDef,
        rows: List<ExpenseReportRow>,
        accountKey: String,
        formats: ReportFormats,
    ): ReportTable {
        val key = CategoryNames.key(accountKey)
        val items = rows.filter { CategoryNames.key(it.category) == key }
        val label = items.firstOrNull()?.let { accountLabel(it) } ?: CategoryNames.clean(accountKey).ifEmpty { NO_ACCOUNT_LABEL }
        val columns =
            listOf(
                ReportColumn("التاريخ", 1.5f),
                ReportColumn("البيان", 2f),
                ReportColumn("المبلغ", 1.1f, ReportColumnAlign.END),
                ReportColumn("بواسطة", 1f),
                ReportColumn("ملاحظات", 1.5f),
            )
        val total = items.sumOf { it.amount }
        val summary =
            listOf(
                ReportSummaryLine("الحساب", label),
                ReportSummaryLine("عدد المصروفات", items.size.toString()),
                ReportSummaryLine("إجمالي المصروفات", Money.format(total)),
            )
        if (items.isEmpty()) {
            return ReportTable(
                title = def.titleAr,
                columns = columns,
                summary = summary,
                emptyMessage = "لا توجد مصروفات على حساب «$label» في الفترة المحددة",
            )
        }
        return ReportTable(
            title = def.titleAr,
            columns = columns,
            rows =
                items.map { r ->
                    ReportTableRow(
                        listOf(
                            formats.dateTime(r.date),
                            statementLabel(r),
                            Money.format(r.amount),
                            userText(r.userName),
                            r.notes.trim().ifEmpty { NONE_LABEL },
                        ),
                    )
                },
            totals =
                ReportTableRow(
                    listOf("$TOTAL_LABEL (${items.size})", "", Money.format(total), "", ""),
                    isEmphasized = true,
                ),
            summary = summary,
            notes = listOf("مصروفات الحساب المختار فقط، من الأقدم إلى الأحدث."),
        )
    }

    /** المصروفات بطريقة الدفع: كلها «نقدي» لأن كل مصروف يُسحب من الدرج النقدي ولا تُخزَّن له طريقة دفع (قيد ⚠️). */
    fun byPaymentMethod(
        def: ReportDef,
        rows: List<ExpenseReportRow>,
    ): ReportTable {
        val groups =
            if (rows.isEmpty()) {
                emptyList<ExpenseGroup>()
            } else {
                listOf(
                    ExpenseGroup(
                        CASH_PAYMENT_LABEL,
                        rows.size,
                        rows.sumOf {
                            it.amount
                        },
                    ),
                )
            }
        return groupedTable(
            def,
            "طريقة الدفع",
            groups,
            rows.size,
            extraSummary = emptyList(),
            notes = limitNotes(def, mutableListOf()),
        )
    }
}
