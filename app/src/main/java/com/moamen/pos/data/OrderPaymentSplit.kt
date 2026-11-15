package com.moamen.pos.data

import com.moamen.pos.data.model.Order
import com.moamen.pos.data.model.PaymentMethod

/**
 * توزيع مبلغ الفاتورة على طرق الدفع (بالقرش). مصدر الحقيقة الوحيد للوردية والتقارير والخزينة.
 *
 * للفواتير الجديدة: الحقول الأربعة المحفوظة في [Order] (مجموعها = الإجمالي).
 * للفواتير القديمة (مجموع الأجزاء = 0): يُنسب الإجمالي كله لطريقة الدفع المحفوظة (المنطق القديم).
 */
data class OrderPaymentSplit(
    val cash: Long,
    val card: Long,
    val qr: Long,
    val credit: Long,
) {
    val total: Long get() = cash + card + qr + credit

    companion object {
        const val METHOD_CASH = PaymentMethod.CASH
        const val METHOD_CARD = PaymentMethod.CARD
        const val METHOD_QR = PaymentMethod.QR
        const val METHOD_CREDIT = PaymentMethod.CREDIT
        const val METHOD_MIXED = PaymentMethod.MIXED

        private val CASH_NAMES = setOf("CASH", "نقدي", "نقد")
        private val CARD_NAMES = setOf("CARD", "بطاقة", "شبكة", "فيزا")

        fun isCashMethod(method: String): Boolean = CASH_NAMES.any { it.equals(method, ignoreCase = true) }

        fun isCardMethod(method: String): Boolean = CARD_NAMES.any { it.equals(method, ignoreCase = true) }

        /** الأجزاء المحفوظة على الفاتورة، مع الرجوع للمنطق القديم عندما تكون كلها صفراً. */
        fun of(order: Order): OrderPaymentSplit {
            val stored = order.cashPaid + order.cardPaid + order.qrPaid + order.creditAmount
            if (stored > 0L) {
                return OrderPaymentSplit(order.cashPaid, order.cardPaid, order.qrPaid, order.creditAmount)
            }
            val t = order.totalAmount
            return when {
                isCashMethod(order.paymentMethod) -> OrderPaymentSplit(t, 0L, 0L, 0L)
                isCardMethod(order.paymentMethod) -> OrderPaymentSplit(0L, t, 0L, 0L)
                else -> OrderPaymentSplit(0L, 0L, t, 0L)
            }
        }

        /** (part × num / den) بدقة كاملة بلا overflow، للتوزيع التناسبي بالقرش. */
        fun proportion(
            part: Long,
            num: Long,
            den: Long,
        ): Long {
            if (den <= 0L || part <= 0L || num <= 0L) return 0L
            return java.math.BigInteger
                .valueOf(part)
                .multiply(java.math.BigInteger.valueOf(num))
                .divide(java.math.BigInteger.valueOf(den))
                .toLong()
        }

        /** طريقة الدفع المشتقة من الأجزاء الفعلية: طريقة واحدة، أو «مختلط» إن تعددت. */
        fun deriveMethod(
            cash: Long,
            card: Long,
            qr: Long,
            credit: Long,
            fallback: String,
        ): String {
            val used =
                listOf(
                    METHOD_CASH to cash,
                    METHOD_CARD to card,
                    METHOD_QR to qr,
                    METHOD_CREDIT to credit,
                ).filter { it.second > 0L }
            return when (used.size) {
                0 -> fallback
                1 -> used.first().first
                else -> METHOD_MIXED
            }
        }
    }
}

/** اختصار: توزيع الدفع لهذه الفاتورة. */
fun Order.paymentSplit(): OrderPaymentSplit = OrderPaymentSplit.of(this)
