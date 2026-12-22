package com.moamen.pos.domain.payments

/** مبلغ (بالقرش) على نوع دفع أضافه المتجر. */
data class CustomPayment(
    val typeId: Long,
    val amount: Long,
)

/** ما يلزم من نوع الدفع للتوزيع. [systemKey] غير فارغ للأنواع الأساسية. */
data class PaymentTypeInfo(
    val id: Long,
    val name: String,
    val kind: String,
    val systemKey: String?,
    val isActive: Boolean,
)

/** سطر دفع جاهز للحفظ (لقطة الاسم والنوع وقت البيع). */
data class PaymentLine(
    val typeId: Long,
    val name: String,
    val kind: String,
    val amount: Long,
)

/**
 * يبني أسطر `order_payments` من خانات الفاتورة الثلاث (نقدي/بطاقة/محفظة) والأنواع المخصصة (المرحلة 4أ).
 * المبلغ المخصص **جزء من خانة نوعه المحاسبي** لا زيادة عليها، فيبقى مجموع الأسطر = الإجمالي ناقص الآجل.
 * يرجع null عند عدم الاتساق: نوع مجهول أو موقوف أو أساسي أو آجل، أو مبلغ غير موجب، أو أكبر من خانته.
 */
object PaymentLines {
    const val KIND_CASH = "CASH"
    const val KIND_CARD = "CARD"
    const val KIND_WALLET = "WALLET"
    const val KIND_CREDIT = "CREDIT"
    const val KEY_CASH = "CASH"
    const val KEY_CARD = "CARD"
    const val KEY_QR = "QR"

    /** خانة الفاتورة التي يُحسب فيها النوع: كل ما ليس نقداً ولا بطاقة يُجمع في المحفظة. */
    fun bucketKey(kind: String): String =
        when (kind) {
            KIND_CASH -> KEY_CASH
            KIND_CARD -> KEY_CARD
            else -> KEY_QR
        }

    fun build(
        types: List<PaymentTypeInfo>,
        cash: Long,
        card: Long,
        qr: Long,
        custom: List<CustomPayment>,
    ): List<PaymentLine>? {
        val byId = types.associateBy { it.id }
        val remaining = mutableMapOf(KEY_CASH to cash, KEY_CARD to card, KEY_QR to qr)
        val lines = mutableListOf<PaymentLine>()
        var valid = custom.map { it.typeId }.toSet().size == custom.size
        for (payment in custom) {
            val type = byId[payment.typeId]?.takeIf { it.isActive && it.systemKey == null && it.kind != KIND_CREDIT }
            if (type == null || payment.amount <= 0L) {
                valid = false
            } else {
                val key = bucketKey(type.kind)
                remaining[key] = remaining.getValue(key) - payment.amount
                lines += PaymentLine(type.id, type.name, type.kind, payment.amount)
            }
        }
        for ((key, amount) in remaining) {
            val type = types.firstOrNull { it.systemKey == key }
            if (amount < 0L || (amount > 0L && type == null)) {
                valid = false
            } else if (amount > 0L && type != null) {
                lines += PaymentLine(type.id, type.name, type.kind, amount)
            }
        }
        return if (valid) lines else null
    }
}
