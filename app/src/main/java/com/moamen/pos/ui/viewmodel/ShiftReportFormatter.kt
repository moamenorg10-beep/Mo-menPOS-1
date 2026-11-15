package com.moamen.pos.ui.viewmodel

import com.moamen.pos.data.model.Shift
import com.moamen.pos.data.model.ShiftLiveStats
import com.moamen.pos.data.model.ShiftStatus
import com.moamen.pos.util.AppDateFormatter
import com.moamen.pos.util.Money

/**
 * نصوص تقارير الوردية (X منتصف الوردية وZ الإغلاق النهائي) كدوال خالصة:
 * تستقبل كل ما تحتاجه كمعاملات فلا تقرأ حالة من أي مكان، فيسهل اختبارها.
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
    ): String {
        val startFormatted = AppDateFormatter("yyyy/MM/dd hh:mm a", java.util.Locale.US).format(java.util.Date(shift.startTime))
        val endFormatted =
            if (shift.endTime != null) {
                AppDateFormatter("yyyy/MM/dd hh:mm a", java.util.Locale.US).format(java.util.Date(shift.endTime))
            } else {
                AppDateFormatter("yyyy/MM/dd hh:mm a", java.util.Locale.US).format(java.util.Date())
            }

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

        return buildString {
            appendLine("================================")
            appendLine("        $store        ")
            appendLine("   تقرير الإغلاق النهائي (Z-REPORT)   ")
            appendLine("================================")
            appendLine("رقم الوردية: ${shift.shiftNumber}")
            appendLine("اسم الكاشير: ${shift.cashierName}")
            appendLine("بداية الوردية: $startFormatted")
            appendLine("نهاية الوردية: $endFormatted")
            appendLine("حالة الوردية: ${if (shift.status == ShiftStatus.OPEN) "مفتوحة" else "مغلقة ومقفلة"}")
            appendLine("--------------------------------")
            appendLine("إحصائيات المبيعات:")
            appendLine("  • عدد الفواتير: $orderCount فاتورة")
            appendLine("  • مبيعات نقدية: ${Money.format(cashSales)} $curr")
            appendLine("  • مبيعات شبكة/فيزا: ${Money.format(cardSales)} $curr")
            if (qrSales > 0L) {
                appendLine("  • مبيعات محافظ/إلكتروني: ${Money.format(qrSales)} $curr")
            }
            appendLine("  • إجمالي المبيعات: ${Money.format(totalSales)} $curr")
            appendLine("--------------------------------")
            appendLine("المرتجعات والمصروفات:")
            appendLine("  • المرتجعات المستردة: ${Money.format(returns)} $curr")
            appendLine("  • المصروفات النثرية: ${Money.format(expenses)} $curr")
            appendLine("--------------------------------")
            appendLine("حركة وجرد الصندوق والخزينة:")
            appendLine("  • عهدة البداية الافتتاحية: ${Money.format(shift.openingCash)} $curr")
            appendLine("  • النقدية المتوقعة بالدرج: ${Money.format(expected)} $curr")
            appendLine("  • العد الفعلي للكاشير:    ${Money.format(actual)} $curr")
            appendLine("--------------------------------")
            appendLine("الفرق والتسوية:")
            appendLine("  النتيجة: $diffLabel")
            if (shift.closingNotes.isNotBlank()) {
                appendLine("ملاحظات الإغلاق: ${shift.closingNotes}")
            }
            appendLine("================================")
            appendLine("توقيع الكاشير: ....................")
            appendLine("توقيع المشرف : ....................")
            appendLine(
                "تم استخراج التقرير: ${AppDateFormatter("yyyy/MM/dd HH:mm", java.util.Locale.US).format(java.util.Date())}",
            )
            appendLine("================================")
        }
    }

    fun xReport(
        shift: Shift,
        stats: ShiftLiveStats,
        store: String,
        curr: String,
    ): String {
        val startFormatted = AppDateFormatter("yyyy/MM/dd hh:mm a", java.util.Locale.US).format(java.util.Date(shift.startTime))
        val nowFormatted = AppDateFormatter("yyyy/MM/dd hh:mm a", java.util.Locale.US).format(java.util.Date())

        return buildString {
            appendLine("================================")
            appendLine("        $store        ")
            appendLine("   تقرير منتصف الوردية (X-REPORT)   ")
            appendLine("================================")
            appendLine("رقم الوردية: ${shift.shiftNumber}")
            appendLine("الكاشير: ${shift.cashierName}")
            appendLine("وقت البدء: $startFormatted")
            appendLine("وقت الجرد: $nowFormatted")
            appendLine("مدة العمل: ${stats.durationFormatted}")
            appendLine("--------------------------------")
            appendLine("المبيعات اللحظية:")
            appendLine("  • عدد الفواتير: ${stats.currentOrdersCount}")
            appendLine("  • مبيعات نقدية: ${Money.format(stats.currentCashSales)} $curr")
            appendLine("  • مبيعات شبكة: ${Money.format(stats.currentCardSales)} $curr")
            appendLine("  • مبيعات آجلة: ${Money.format(stats.currentCreditSales)} $curr")
            appendLine("  • إجمالي المبيعات: ${Money.format(stats.currentTotalSales)} $curr")
            appendLine("--------------------------------")
            appendLine("الدرج والمصروفات اللحظية:")
            appendLine("  • عهدة البداية: ${Money.format(shift.openingCash)} $curr")
            appendLine("  • المصروفات: ${Money.format(stats.currentExpenses)} $curr")
            appendLine("  • المرتجعات: ${Money.format(stats.currentReturns)} $curr")
            appendLine("  • الكاش المتوقع حالياً: ${Money.format(stats.currentExpectedCash)} $curr")
            appendLine("================================")
            appendLine("ملاحظة: هذا تقرير قراءة فقط (X-Report)")
            appendLine("ولا يقوم بإغلاق الوردية أو تصفير الحسابات")
            appendLine("================================")
        }
    }
}
