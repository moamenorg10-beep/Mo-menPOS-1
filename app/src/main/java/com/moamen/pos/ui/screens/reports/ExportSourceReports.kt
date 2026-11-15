package com.moamen.pos.ui.screens.reports

import com.moamen.pos.data.FinancialSummary
import com.moamen.pos.data.PurchaseReturnEntry
import com.moamen.pos.data.model.Order
import com.moamen.pos.data.model.OrderStatus
import com.moamen.pos.data.model.PurchaseInvoice
import com.moamen.pos.data.model.ReturnTransaction
import com.moamen.pos.util.Money
import com.moamen.pos.util.PrinterConfigManager

/*
 * خطة صفحة الاستعلامات — المرحلة 8: جداول للصفوف الخمسة التي بقيت بعرضها القديم المنقول (تفاعلي: طباعة فاتورة،
 * تفاصيل، إلغاء). العرض التفاعلي يبقى كما هو، وهذه الجداول تغذّي «تصدير» الصف (طباعة حرارية، PDF، CSV، نص)
 * من القوائم نفسها المعروضة، فكل صف من الـ53 صار قابلًا للتصدير.
 */

/** ملخص الأرباح (الصف «تقارير الأرباح») كجدول بند/قيمة، بالأرقام نفسها التي تعرضها الشاشة (من FinancialSummary). */
object ProfitSummaryReport {
    const val TITLE = "تقارير الأرباح"

    fun build(
        summary: FinancialSummary,
        currencySymbol: String,
    ): ReportTable {
        fun heading(text: String) = ReportTableRow(listOf(text, ""), isEmphasized = true)

        fun line(
            label: String,
            value: String,
        ) = ReportTableRow(listOf(label, value))

        fun money(value: Long) = Money.format(value)
        val averageInvoice = if (summary.ordersCount > 0) summary.grossSales / summary.ordersCount else 0L

        val rows =
            listOf(
                heading("ملخص المبيعات والإيرادات"),
                line("عدد الفواتير", summary.ordersCount.toString()),
                line("إجمالي المبيعات", money(summary.grossSales)),
                line("إجمالي الخصومات", money(summary.discounts)),
                line("رسوم التوصيل", money(summary.deliveryFees)),
                line("الضريبة المحصلة", money(summary.tax)),
                line("الإيراد بدون ضريبة", money(summary.revenueWithoutTax)),
                line("متوسط الفاتورة", money(averageInvoice)),
                heading("الأرباح وتكلفة التشغيل"),
                line("تكلفة المواد", money(summary.foodCost)),
                line("إجمالي الربح التشغيلي", money(summary.grossProfit)),
                line("هامش الربح الإجمالي %", formatGrossMargin(summary.grossMargin)),
                line("المصروفات التشغيلية", money(summary.expensesTotal)),
                line("صافي الربح النهائي", money(summary.netProfit)),
                heading("المرتجعات والملغيات"),
                line("مرتجعات المبيعات", money(summary.totalRefunds)),
                line("فواتير مبيعات ملغاة", money(summary.cancelledSalesValue)),
                heading("المشتريات"),
                line("مشتريات التوريد", money(summary.purchasesTotal)),
                line("مرتجعات المشتريات", money(summary.purchaseReturnsTotal)),
                line("فواتير مشتريات ملغاة", money(summary.cancelledPurchasesValue)),
                heading("طرق الدفع والتوزيع"),
                line("مبيعات نقدية", money(summary.cashSales)),
                line("مبيعات بطاقة", money(summary.cardSales)),
                line("مبيعات إلكترونية / QR", money(summary.qrSales)),
                line("مبيعات آجلة", money(summary.creditSales)),
                heading("توزيع أنواع الطلبات"),
                line("صالة", summary.dineInCount.toString()),
                line("سفري", summary.takeawayCount.toString()),
                line("دليفري", summary.deliveryCount.toString()),
            )
        return ReportTable(
            title = TITLE,
            columns = listOf(ReportColumn("البند", 2f), ReportColumn("القيمة", 1f, ReportColumnAlign.END)),
            rows = rows,
            summary = listOf(ReportSummaryLine("صافي الربح النهائي", money(summary.netProfit))),
            notes = listOf("المبالغ بعملة: $currencySymbol"),
        )
    }
}

/** قوائم الفواتير والمرتجعات المعروضة في الصفوف القديمة، كجداول قابلة للتصدير. */
object LegacyListReports {
    private const val TOTAL_LABEL = "الإجمالي"

    private fun orderStatusLabel(status: String): String =
        when (status) {
            OrderStatus.CANCELLED -> "ملغاة"
            OrderStatus.REFUNDED -> "مرتجعة"
            OrderStatus.PARTIALLY_REFUNDED -> "مرتجعة جزئيًا"
            else -> "مكتملة"
        }

    private fun isPurchaseCancelled(invoice: PurchaseInvoice): Boolean = invoice.cancelledAt != null || invoice.paymentStatus.equals("CANCELLED", ignoreCase = true)

    private fun purchaseStatusLabel(invoice: PurchaseInvoice): String =
        when {
            isPurchaseCancelled(invoice) -> "ملغاة"
            invoice.paidAmount >= invoice.totalAmount -> "مدفوعة"
            invoice.paidAmount > 0L -> "مدفوعة جزئيًا"
            else -> "آجل"
        }

    /** «عرض فواتير المبيعات». الإجمالي يستثني الفواتير الملغاة (كما يفعل التقرير النصي القديم). */
    fun salesInvoices(
        orders: List<Order>,
        formats: ReportFormats = ReportFormats(),
    ): ReportTable {
        val rows =
            orders.map { order ->
                ReportTableRow(
                    listOf(
                        order.orderNumber,
                        formats.dateTime(order.createdAt),
                        order.customerName,
                        PrinterConfigManager.getPaymentName(order.paymentMethod),
                        Money.format(order.totalAmount),
                        orderStatusLabel(order.status),
                    ),
                )
            }
        val valid = orders.filter { it.status != OrderStatus.CANCELLED }
        return ReportTable(
            title = "عرض فواتير المبيعات",
            columns =
                listOf(
                    ReportColumn("رقم الفاتورة", 1.1f),
                    ReportColumn("التاريخ", 1.4f),
                    ReportColumn("العميل", 1.4f),
                    ReportColumn("الدفع", 1f),
                    ReportColumn("الإجمالي", 1f, ReportColumnAlign.END),
                    ReportColumn("الحالة", 0.9f),
                ),
            rows = rows,
            totals =
                ReportTableRow(
                    listOf(TOTAL_LABEL + " (" + valid.size + ")", "", "", "", Money.format(valid.sumOf { it.totalAmount }), ""),
                    isEmphasized = true,
                ),
            notes = listOf("الإجمالي يستثني الفواتير الملغاة."),
        )
    }

    /** «عرض فواتير المشتريات». الإجماليات تستثني الفواتير الملغاة. */
    fun purchaseInvoices(
        purchases: List<PurchaseInvoice>,
        formats: ReportFormats = ReportFormats(),
    ): ReportTable {
        val rows =
            purchases.map { invoice ->
                ReportTableRow(
                    listOf(
                        invoice.invoiceNumber,
                        formats.dateTime(invoice.createdAt),
                        invoice.supplierName,
                        Money.format(invoice.totalAmount),
                        Money.format(invoice.paidAmount),
                        purchaseStatusLabel(invoice),
                    ),
                )
            }
        val valid = purchases.filter { !isPurchaseCancelled(it) }
        return ReportTable(
            title = "عرض فواتير المشتريات",
            columns =
                listOf(
                    ReportColumn("رقم الفاتورة", 1.1f),
                    ReportColumn("التاريخ", 1.4f),
                    ReportColumn("المورد", 1.4f),
                    ReportColumn("الإجمالي", 1f, ReportColumnAlign.END),
                    ReportColumn("المدفوع", 1f, ReportColumnAlign.END),
                    ReportColumn("الحالة", 0.9f),
                ),
            rows = rows,
            totals =
                ReportTableRow(
                    listOf(
                        TOTAL_LABEL + " (" + valid.size + ")",
                        "",
                        "",
                        Money.format(valid.sumOf { it.totalAmount }),
                        Money.format(valid.sumOf { it.paidAmount }),
                        "",
                    ),
                    isEmphasized = true,
                ),
            notes = listOf("الإجماليات تستثني الفواتير الملغاة."),
        )
    }

    /** «تقرير بالفواتير المرتجع — مبيعات». */
    fun salesReturns(
        returns: List<ReturnTransaction>,
        formats: ReportFormats = ReportFormats(),
    ): ReportTable {
        val rows =
            returns.map { ret ->
                ReportTableRow(
                    listOf(
                        ret.returnNumber,
                        formats.dateTime(ret.createdAt),
                        ret.orderNumber,
                        ret.customerName,
                        Money.format(ret.totalRefundAmount),
                        ret.reason,
                    ),
                )
            }
        return ReportTable(
            title = "تقرير بالفواتير المرتجع — مبيعات",
            columns =
                listOf(
                    ReportColumn("رقم المرتجع", 1.1f),
                    ReportColumn("التاريخ", 1.4f),
                    ReportColumn("الفاتورة", 1f),
                    ReportColumn("العميل", 1.3f),
                    ReportColumn("القيمة", 1f, ReportColumnAlign.END),
                    ReportColumn("السبب", 1.3f),
                ),
            rows = rows,
            totals =
                ReportTableRow(
                    listOf(TOTAL_LABEL + " (" + returns.size + ")", "", "", "", Money.format(returns.sumOf { it.totalRefundAmount }), ""),
                    isEmphasized = true,
                ),
        )
    }

    /** «تقرير بالفواتير المرتجع — مشتريات». */
    fun purchaseReturns(
        returns: List<PurchaseReturnEntry>,
        formats: ReportFormats = ReportFormats(),
    ): ReportTable {
        val rows =
            returns.map { ret ->
                ReportTableRow(
                    listOf(
                        ret.returnNumber,
                        formats.dateTime(ret.timestamp),
                        ret.invoiceNumber,
                        ret.supplierName,
                        Money.format(ret.amount),
                        ret.reason,
                    ),
                )
            }
        return ReportTable(
            title = "تقرير بالفواتير المرتجع — مشتريات",
            columns =
                listOf(
                    ReportColumn("رقم المرتجع", 1.1f),
                    ReportColumn("التاريخ", 1.4f),
                    ReportColumn("فاتورة الشراء", 1f),
                    ReportColumn("المورد", 1.3f),
                    ReportColumn("القيمة", 1f, ReportColumnAlign.END),
                    ReportColumn("السبب", 1.3f),
                ),
            rows = rows,
            totals =
                ReportTableRow(
                    listOf(TOTAL_LABEL + " (" + returns.size + ")", "", "", "", Money.format(returns.sumOf { it.amount }), ""),
                    isEmphasized = true,
                ),
        )
    }
}
