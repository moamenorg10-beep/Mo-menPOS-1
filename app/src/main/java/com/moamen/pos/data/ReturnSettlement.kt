package com.moamen.pos.data

import com.moamen.pos.data.model.ReturnTransaction

/**
 * تسوية المرتجع (المرحلة 7-د).
 *
 * الفاتورة الآجلة مكوّنة من جزأين: ما دفعه العميل فعلاً (نقد/بطاقة/محفظة) وما سُجِّل ديناً عليه (`creditAmount`).
 * عند المرتجع:
 * - **الدين الملغي** = الحصة التناسبية من الآجل التي تخص المرتجع. لم تُدفع أصلاً فلا تُرد كفلوس.
 * - **الاسترداد الفعلي (`settledAmount`)** = المرتجع − الدين الملغي. هو الذي يخرج من الدرج أو يُضاف لحساب العميل.
 *
 * رد الدين الملغي كفلوس **وإلغاؤه** كدين معاً يعطي العميل ضعف ما دفعه (إعفاء مزدوج).
 *
 * الحصة تُحسب بفرق تراكمي (نفس أسلوب النقاط) حتى لا يتراكم خطأ التقريب عبر المرتجعات المتعددة،
 * فمجموع الدين الملغي عبر كل مرتجعات الفاتورة يساوي حصتها الكاملة بالضبط.
 *
 * الدوال نقية (بلا قاعدة بيانات) كي تُختبر مباشرة، ويستعملها الـ DAO والشيفت والمطابقة بنفس المعادلة.
 */
object ReturnSettlement {
    private val CASH_METHODS = listOf("CASH", "نقدي", "نقد")
    private val CUSTOMER_CREDIT_METHODS = listOf("رصيد عميل", "CUSTOMER_CREDIT")

    /**
     * الدين الملغي بهذا المرتجع.
     * @param creditAmount الجزء الآجل من الفاتورة (لقطة الفاتورة)
     * @param totalAmount إجمالي الفاتورة
     * @param previouslyRefunded مجموع المرتجعات السابقة على هذا المرتجع (بقيمها الكاملة)
     * @param refundNow قيمة هذا المرتجع الكاملة
     */
    fun creditReversal(
        creditAmount: Long,
        totalAmount: Long,
        previouslyRefunded: Long,
        refundNow: Long,
    ): Long {
        if (creditAmount <= 0L || totalAmount <= 0L || refundNow <= 0L) return 0L
        val before =
            OrderPaymentSplit
                .proportion(creditAmount, previouslyRefunded, totalAmount)
                .coerceIn(0L, creditAmount)
        val after =
            OrderPaymentSplit
                .proportion(creditAmount, previouslyRefunded + refundNow, totalAmount)
                .coerceIn(0L, creditAmount)
        return (after - before).coerceIn(0L, refundNow)
    }

    /** الاسترداد الفعلي = قيمة المرتجع ناقص الدين الملغي فيه. */
    fun settledAmount(
        refundNow: Long,
        creditReversal: Long,
    ): Long = refundNow - creditReversal

    /** هل طريقة الاسترداد نقد يخرج من الدرج؟ */
    fun isCashRefund(refundMethod: String): Boolean = CASH_METHODS.any { it.equals(refundMethod, ignoreCase = true) }

    /** هل طريقة الاسترداد رصيد يُضاف لحساب العميل؟ */
    fun isCustomerCreditRefund(refundMethod: String): Boolean = CUSTOMER_CREDIT_METHODS.any { it.equals(refundMethod, ignoreCase = true) }

    /** النقد الفعلي الخارج من الدرج عبر المرتجعات النقدية (يقابل `cashReturns` في حساب الوردية). */
    fun cashRefundsOf(returns: List<ReturnTransaction>): Long = returns.filter { isCashRefund(it.refundMethod) }.sumOf { it.settledAmount }
}
