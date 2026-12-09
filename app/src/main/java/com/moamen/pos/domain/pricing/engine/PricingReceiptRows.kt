package com.moamen.pos.domain.pricing.engine

/**
 * نوع صف في ملخص الإيصال. العنوان العربي لكل نوع يُقرأ من strings.xml عند الطباعة،
 * أما اسم العرض فبيانات يكتبها المستخدم فيُطبع كما هو.
 */
enum class ReceiptRowKind { PROMOTION, CUSTOMER_DISCOUNT, MANUAL_DISCOUNT, ORDER_DISCOUNT, ROUNDING }

/**
 * صف للطباعة: [amount] بالقرش. الخصومات موجبة وتُطرح من الإجمالي،
 * وصف [ReceiptRowKind.ROUNDING] بإشارته: موجب = العميل يدفع أكثر، وسالب = يدفع أقل.
 */
data class ReceiptPricingRow(
    val kind: ReceiptRowKind,
    val name: String?,
    val amount: Long,
)

/**
 * صفوف ملخص الإيصال من نتيجة المحرك (المرحلة 3، خطوة 8): الخصم الآلي مفصّلاً باسم كل عرض ومنفصلاً عن
 * خصم العميل والخصم اليدوي وخصم الفاتورة، وبعدها سطر التقريب النقدي مستقلاً (لا يُدمج في الخصم ولا الضريبة).
 * ترتيب الصفوف ثابت: العروض بترتيب معرّفاتها، ثم العميل، ثم اليدوي، ثم الفاتورة، ثم التقريب؛ والصفر لا يُطبع.
 * مجموع صفوف الخصم يساوي [PricingResult.discountTotal] تماماً.
 */
object PricingReceiptRows {
    fun rows(
        result: PricingResult,
        promotionNames: Map<Long, String> = emptyMap(),
        roundingAdjustment: Long = 0L,
    ): List<ReceiptPricingRow> {
        val promotions =
            result.lines
                .flatMap { it.reasons }
                .filter { it.kind == ReasonKind.PROMOTION && it.refId != null }
                .groupBy { it.refId }
                .toSortedMap(compareBy { it })
                .map { (id, reasons) ->
                    ReceiptPricingRow(ReceiptRowKind.PROMOTION, id?.let { promotionNames[it] }, reasons.sumOf { it.amount })
                }
        val rest =
            listOf(
                ReceiptPricingRow(ReceiptRowKind.CUSTOMER_DISCOUNT, null, result.lines.sumOf { it.discounts.customer }),
                ReceiptPricingRow(ReceiptRowKind.MANUAL_DISCOUNT, null, result.lines.sumOf { it.discounts.manual }),
                ReceiptPricingRow(ReceiptRowKind.ORDER_DISCOUNT, null, result.lines.sumOf { it.discounts.order }),
                ReceiptPricingRow(ReceiptRowKind.ROUNDING, null, roundingAdjustment),
            )
        return (promotions + rest).filter { it.amount != 0L }
    }
}
