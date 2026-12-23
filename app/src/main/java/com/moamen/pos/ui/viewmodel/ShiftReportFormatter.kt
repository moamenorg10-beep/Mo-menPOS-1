package com.moamen.pos.ui.viewmodel

import com.moamen.pos.data.model.Shift
import com.moamen.pos.data.model.ShiftLiveStats
import com.moamen.pos.data.model.ShiftStatus
import com.moamen.pos.util.AppDateFormatter
import com.moamen.pos.util.DocSize
import com.moamen.pos.util.Money
import com.moamen.pos.util.PrintDocument
import com.moamen.pos.util.RuleKind
import com.moamen.pos.util.printDocument

/** صف في تقرير الوردية. التقرير بيتبني مرة واحدة كصفوف، ومنها النص (معاينة ومشاركة) والمستند (طباعة صورة). */
internal sealed interface ShiftReportRow {
    /** عنوان في النص بيتوسّط بمسافات [pad]، وفي الطباعة [big] لاسم المتجر. */
    data class Title(
        val text: String,
        val pad: Int,
        val big: Boolean = false,
    ) : ShiftReportRow

    data class Rule(
        val double: Boolean,
    ) : ShiftReportRow

    data class Section(
        val text: String,
    ) : ShiftReportRow

    /** بند تحت قسم: `  • label: value`، أو من غير نقطة لو [bullet] خطأ. */
    data class Item(
        val label: String,
        val value: String,
        val bullet: Boolean = true,
    ) : ShiftReportRow

    data class Line(
        val label: String,
        val value: String,
    ) : ShiftReportRow

    data class Note(
        val text: String,
    ) : ShiftReportRow

    data class Signature(
        val label: String,
    ) : ShiftReportRow
}

/** تقرير وردية (X أو Z): صفوف + تحويل لنص وتحويل لمستند طباعة. */
internal class ShiftReport(
    val rows: List<ShiftReportRow>,
) {
    fun toText(): String =
        buildString {
            for (row in rows) {
                appendLine(
                    when (row) {
                        is ShiftReportRow.Title -> " ".repeat(row.pad) + row.text + " ".repeat(row.pad)
                        is ShiftReportRow.Rule -> if (row.double) EQUALS else DASHES
                        is ShiftReportRow.Section -> "${row.text}:"
                        is ShiftReportRow.Item -> (if (row.bullet) "  • " else "  ") + "${row.label}: ${row.value}"
                        is ShiftReportRow.Line -> "${row.label}: ${row.value}"
                        is ShiftReportRow.Note -> row.text
                        is ShiftReportRow.Signature -> "${row.label}: ...................."
                    },
                )
            }
        }

    fun toDocument(): PrintDocument =
        printDocument {
            for (row in rows) {
                when (row) {
                    is ShiftReportRow.Title -> {
                        center(row.text, if (row.big) DocSize.LARGE else DocSize.NORMAL, bold = true)
                    }

                    is ShiftReportRow.Rule -> {
                        rule(if (row.double) RuleKind.DOUBLE else RuleKind.THIN)
                    }

                    is ShiftReportRow.Section -> {
                        text("${row.text}:", bold = true)
                    }

                    is ShiftReportRow.Item -> {
                        pair(row.label, row.value, inset = ITEM_INSET)
                    }

                    is ShiftReportRow.Line -> {
                        pair(row.label, row.value)
                    }

                    is ShiftReportRow.Note -> {
                        center(row.text, bold = true)
                    }

                    is ShiftReportRow.Signature -> {
                        gap(SIGNATURE_GAP)
                        rule(RuleKind.DASHED)
                        center(row.label, DocSize.SMALL, bold = true)
                    }
                }
            }
            gap(FOOTER_GAP)
        }

    private companion object {
        const val EQUALS = "================================"
        const val DASHES = "--------------------------------"
        const val ITEM_INSET = 14
        const val SIGNATURE_GAP = 26
        const val FOOTER_GAP = 12
    }
}

/**
 * تقارير الوردية (X منتصف الوردية وZ الإغلاق النهائي) كدوال خالصة:
 * تستقبل كل ما تحتاجه كمعاملات فلا تقرأ حالة من أي مكان، فيسهل اختبارها.
 * [zReport] و[xReport] نص المعاينة والمشاركة، و[zDocument] و[xDocument] نفس التقرير كمستند للطباعة بالصورة.
 *
 * @param store اسم المتجر كما يظهر في رأس التقرير.
 * @param curr رمز العملة.
 */
internal object ShiftReportFormatter {
    fun zReport(
        shift: Shift,
        stats: ShiftLiveStats?,
        store: String,
        curr: String,
        extra: ZExtra? = null,
    ): String = zRows(shift, stats, store, curr, extra).toText()

    fun xReport(
        shift: Shift,
        stats: ShiftLiveStats,
        store: String,
        curr: String,
    ): String = xRows(shift, stats, store, curr).toText()

    fun zDocument(
        shift: Shift,
        stats: ShiftLiveStats?,
        store: String,
        curr: String,
        extra: ZExtra? = null,
    ): PrintDocument = zRows(shift, stats, store, curr, extra).toDocument()

    fun xDocument(
        shift: Shift,
        stats: ShiftLiveStats,
        store: String,
        curr: String,
    ): PrintDocument = xRows(shift, stats, store, curr).toDocument()

    private fun dateTime12(millis: Long): String {
        val formatter = AppDateFormatter("yyyy/MM/dd hh:mm a", java.util.Locale.US)
        return formatter.format(java.util.Date(millis))
    }

    private fun dateTime24(millis: Long): String = AppDateFormatter("yyyy/MM/dd HH:mm", java.util.Locale.US).format(java.util.Date(millis))

    @Suppress("LongMethod", "CyclomaticComplexMethod") // بناء مستند التقرير Z بحالاته المتفرعة في دالة واحدة
    private fun zRows(
        shift: Shift,
        stats: ShiftLiveStats?,
        store: String,
        curr: String,
        extra: ZExtra?,
    ): ShiftReport {
        val startFormatted = dateTime12(shift.startTime)
        val endFormatted = dateTime12(shift.endTime ?: System.currentTimeMillis())

        val totalSales = shift.totalSales.takeIf { it > 0L } ?: stats?.currentTotalSales ?: 0L
        val cashSales = shift.totalCashSales.takeIf { it > 0L } ?: stats?.currentCashSales ?: 0L
        val cardSales = shift.totalCardSales.takeIf { it > 0L } ?: stats?.currentCardSales ?: 0L
        val qrSales = shift.totalQrSales.takeIf { it > 0L } ?: stats?.currentQrSales ?: 0L
        val returns = shift.totalReturns.takeIf { it > 0L } ?: stats?.currentReturns ?: 0L
        val expenses = shift.totalExpenses.takeIf { it > 0L } ?: stats?.currentExpenses ?: 0L
        val expected = shift.expectedCash.takeIf { it > 0L } ?: stats?.currentExpectedCash ?: 0L
        val actual = shift.actualCash ?: expected
        val diff = shift.cashDifference
        val orderCount = shift.orderCount.takeIf { it > 0 } ?: stats?.currentOrdersCount ?: 0

        val diffLabel =
            when {
                diff > 0L -> "زيادة في الصندوق (+${Money.format(diff)} $curr)"
                diff < 0L -> "عجز في الصندوق (${Money.format(diff)} $curr)"
                else -> "مطابق تماماً (0.00 $curr)"
            }

        return ShiftReport(
            buildList {
                add(ShiftReportRow.Rule(double = true))
                add(ShiftReportRow.Title(store, pad = 8, big = true))
                add(ShiftReportRow.Title("تقرير الإغلاق النهائي (Z-REPORT)", pad = 3))
                add(ShiftReportRow.Rule(double = true))
                add(ShiftReportRow.Line("رقم الوردية", "${shift.shiftNumber}"))
                add(ShiftReportRow.Line("اسم الكاشير", shift.cashierName))
                add(ShiftReportRow.Line("بداية الوردية", startFormatted))
                add(ShiftReportRow.Line("نهاية الوردية", endFormatted))
                add(ShiftReportRow.Line("حالة الوردية", if (shift.status == ShiftStatus.OPEN) "مفتوحة" else "مغلقة ومقفلة"))
                add(ShiftReportRow.Rule(double = false))
                add(ShiftReportRow.Section("إحصائيات المبيعات"))
                add(ShiftReportRow.Item("عدد الفواتير", "$orderCount فاتورة"))
                add(ShiftReportRow.Item("مبيعات نقدية", "${Money.format(cashSales)} $curr"))
                add(ShiftReportRow.Item("مبيعات شبكة/فيزا", "${Money.format(cardSales)} $curr"))
                if (qrSales > 0L) add(ShiftReportRow.Item("مبيعات محافظ/إلكتروني", "${Money.format(qrSales)} $curr"))
                stats?.takeIf { it.currentRounding != 0L }?.let {
                    add(ShiftReportRow.Item(it.roundingLabel, "${Money.format(it.currentRounding)} $curr"))
                }
                add(ShiftReportRow.Item("إجمالي المبيعات", "${Money.format(totalSales)} $curr"))
                add(ShiftReportRow.Rule(double = false))
                add(ShiftReportRow.Section("المرتجعات والمصروفات"))
                add(ShiftReportRow.Item("المرتجعات المستردة", "${Money.format(returns)} $curr"))
                add(ShiftReportRow.Item("المصروفات النثرية", "${Money.format(expenses)} $curr"))
                extra?.let { addAll(zDetailRows(it, curr)) }
                add(ShiftReportRow.Rule(double = false))
                add(ShiftReportRow.Section("حركة وجرد الصندوق والخزينة"))
                add(ShiftReportRow.Item("عهدة البداية الافتتاحية", "${Money.format(shift.openingCash)} $curr"))
                add(ShiftReportRow.Item("النقدية المتوقعة بالدرج", "${Money.format(expected)} $curr"))
                add(ShiftReportRow.Item("العد الفعلي للكاشير", "${Money.format(actual)} $curr"))
                add(ShiftReportRow.Rule(double = false))
                add(ShiftReportRow.Section("الفرق والتسوية"))
                add(ShiftReportRow.Item("النتيجة", diffLabel, bullet = false))
                if (shift.closingNotes.isNotBlank()) add(ShiftReportRow.Line("ملاحظات الإغلاق", shift.closingNotes))
                add(ShiftReportRow.Rule(double = true))
                add(ShiftReportRow.Signature("توقيع الكاشير"))
                add(ShiftReportRow.Signature("توقيع المشرف"))
                add(ShiftReportRow.Line("تم استخراج التقرير", dateTime24(System.currentTimeMillis())))
                add(ShiftReportRow.Rule(double = true))
            },
        )
    }

    private fun xRows(
        shift: Shift,
        stats: ShiftLiveStats,
        store: String,
        curr: String,
    ): ShiftReport =
        ShiftReport(
            buildList {
                add(ShiftReportRow.Rule(double = true))
                add(ShiftReportRow.Title(store, pad = 8, big = true))
                add(ShiftReportRow.Title("تقرير منتصف الوردية (X-REPORT)", pad = 3))
                add(ShiftReportRow.Rule(double = true))
                add(ShiftReportRow.Line("رقم الوردية", "${shift.shiftNumber}"))
                add(ShiftReportRow.Line("الكاشير", shift.cashierName))
                add(ShiftReportRow.Line("وقت البدء", dateTime12(shift.startTime)))
                add(ShiftReportRow.Line("وقت الجرد", dateTime12(System.currentTimeMillis())))
                add(ShiftReportRow.Line("مدة العمل", stats.durationFormatted))
                add(ShiftReportRow.Rule(double = false))
                add(ShiftReportRow.Section("المبيعات اللحظية"))
                add(ShiftReportRow.Item("عدد الفواتير", "${stats.currentOrdersCount}"))
                add(ShiftReportRow.Item("مبيعات نقدية", "${Money.format(stats.currentCashSales)} $curr"))
                add(ShiftReportRow.Item("مبيعات شبكة", "${Money.format(stats.currentCardSales)} $curr"))
                add(ShiftReportRow.Item("مبيعات آجلة", "${Money.format(stats.currentCreditSales)} $curr"))
                if (stats.currentRounding != 0L) {
                    add(ShiftReportRow.Item(stats.roundingLabel, "${Money.format(stats.currentRounding)} $curr"))
                }
                add(ShiftReportRow.Item("إجمالي المبيعات", "${Money.format(stats.currentTotalSales)} $curr"))
                add(ShiftReportRow.Rule(double = false))
                add(ShiftReportRow.Section("الدرج والمصروفات اللحظية"))
                add(ShiftReportRow.Item("عهدة البداية", "${Money.format(shift.openingCash)} $curr"))
                add(ShiftReportRow.Item("المصروفات", "${Money.format(stats.currentExpenses)} $curr"))
                add(ShiftReportRow.Item("المرتجعات", "${Money.format(stats.currentReturns)} $curr"))
                add(ShiftReportRow.Item("الكاش المتوقع حالياً", "${Money.format(stats.currentExpectedCash)} $curr"))
                add(ShiftReportRow.Rule(double = true))
                add(ShiftReportRow.Note("ملاحظة: هذا تقرير قراءة فقط (X-Report)"))
                add(ShiftReportRow.Note("ولا يقوم بإغلاق الوردية أو تصفير الحسابات"))
                add(ShiftReportRow.Rule(double = true))
            },
        )
}
