package com.moamen.pos.ui.viewmodel

import com.moamen.pos.data.model.Order
import com.moamen.pos.data.model.OrderStatus
import com.moamen.pos.data.model.OrderType
import com.moamen.pos.util.AppDateFormatter
import com.moamen.pos.util.AppSettings
import com.moamen.pos.util.Money
import com.moamen.pos.util.PrinterConfigManager
import java.util.Date
import java.util.Locale

/**
 * نصوص التقارير القابلة للطباعة أو المشاركة (دوال خالصة لا تمس قاعدة البيانات).
 *
 * لا يعرف شيئاً عن الـViewModel، ولا يحمل قيماً افتراضية للمعاملات
 * (القيم الافتراضية تبقى في الواجهة العامة لـ[PosViewModel]).
 *
 * @param appSettings تُستدعى وقت إنشاء التقرير لقراءة إعدادات التطبيق الحالية (اسم المتجر ورمز العملة).
 */
internal class ReportOperations(
    private val appSettings: () -> AppSettings,
) {
    fun generateFilteredOrdersReportText(
        filteredOrders: List<Order>,
        fromDateStr: String,
        toDateStr: String,
        fromTimeStr: String,
        toTimeStr: String,
        statusFilter: String,
        typeFilter: String,
    ): String {
        val appSet = appSettings()
        val sdf = AppDateFormatter("yyyy/MM/dd HH:mm", Locale.forLanguageTag("ar"))
        val dateNow = sdf.format(Date())

        val validOrders = filteredOrders.filter { it.status != OrderStatus.CANCELLED }
        val totalAmount = validOrders.sumOf { it.totalAmount }
        val totalTax = validOrders.sumOf { it.taxAmount }
        val totalDelivery = validOrders.sumOf { it.deliveryFee }
        val totalDiscounts = validOrders.sumOf { it.discountAmount }
        val completedCount = filteredOrders.count { it.status == OrderStatus.COMPLETED }
        val cancelledCount = filteredOrders.count { it.status == OrderStatus.CANCELLED }

        val sb = StringBuilder()
        sb.append("--------------------------------\n")
        sb.append("   ${appSet.storeName}\n")
        sb.append("--------------------------------\n")
        sb.append("تقرير الاستعلامات وسجل الفواتير\n")
        sb.append("تاريخ التقرير: $dateNow\n")
        sb.append("الفترة: $fromDateStr إلى $toDateStr ($fromTimeStr - $toTimeStr)\n")
        sb.append("الحالة: $statusFilter | النوع: $typeFilter\n")
        sb.append("--------------------------------\n")
        sb.append("عدد الفواتير الكلي: ${filteredOrders.size}\n")
        sb.append("فواتير مكتملة: $completedCount | ملغاة: $cancelledCount\n")
        sb.append("إجمالي المبيعات الصافية: ${Money.format(totalAmount)} ${appSet.currencySymbol}\n")
        sb.append("إجمالي رسوم التوصيل: ${Money.format(totalDelivery)} ${appSet.currencySymbol}\n")
        sb.append("إجمالي الضريبة: ${Money.format(totalTax)} ${appSet.currencySymbol}\n")
        sb.append("إجمالي الخصومات: ${Money.format(totalDiscounts)} ${appSet.currencySymbol}\n")
        sb.append("--------------------------------\n")
        sb.append("بيان الفواتير المستعلم عنها:\n")
        filteredOrders.take(60).forEach { order ->
            val oDate = sdf.format(Date(order.createdAt))
            val statusText =
                when (order.status) {
                    OrderStatus.COMPLETED -> "مكتملة"
                    OrderStatus.CANCELLED -> "ملغاة"
                    else -> order.status
                }
            val typeText =
                when (order.orderType) {
                    OrderType.DELIVERY -> "دليفري"
                    OrderType.TAKEAWAY -> "سفري"
                    else -> "صالة"
                }
            sb.append("#${order.orderNumber} | $oDate\n")
            sb.append("  العميل: ${order.customerName} (${order.customerPhone.ifBlank { "بدون هاتف" }})\n")
            sb.append("  النوع: $typeText | الحالة: $statusText\n")
            sb.append(
                "  المبلغ: ${Money.format(
                    order.totalAmount,
                )} ${appSet.currencySymbol} (${PrinterConfigManager.getPaymentName(order.paymentMethod)})\n",
            )
            sb.append("--------------------------------\n")
        }
        sb.append("   شكراً لتعاملكم معنا - نعتز بخدمتكم\n")
        sb.append("--------------------------------\n")
        return sb.toString()
    }
}
