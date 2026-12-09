package com.moamen.pos.util

import com.moamen.pos.data.model.OrderType
import java.util.Date
import java.util.Locale

/** تنسيقات مشتركة بين بناة المستندات (نقية). الأرقام لاتينية دايماً عشان تتقري على أي طابعة. */
internal object PrintDocuments {
    /** نوع الطلب بصيغة فاتورة العميل. */
    fun orderTypeLabel(orderType: String): String =
        when (orderType) {
            OrderType.DELIVERY -> "دليفري (توصيل)"
            OrderType.TAKEAWAY -> "سفري"
            else -> "صالة"
        }

    /** تاريخ ووقت بصيغة `yyyy/MM/dd HH:mm`. */
    fun dateTime(millis: Long): String = AppDateFormatter("yyyy/MM/dd HH:mm", Locale.US).format(Date(millis))

    /** اسم طريقة الدفع للعرض. */
    fun paymentName(method: String): String =
        when (method.uppercase()) {
            "CASH", "نقدي", "نقد" -> "نقدي (كاش)"
            "CARD", "بطاقة", "فيزا" -> "بطاقة بنكية"
            "QR", "محفظة" -> "محفظة إلكترونية"
            else -> method
        }

    /** مبلغ بالقرش مع رمز العملة. */
    fun money(
        amount: Long,
        currencySymbol: String,
    ): String = "${Money.format(amount)} $currencySymbol"
}
