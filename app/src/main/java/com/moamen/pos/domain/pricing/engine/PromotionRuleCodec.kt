package com.moamen.pos.domain.pricing.engine

import com.moamen.pos.data.model.PromotionRuleKinds

private const val ALL = "ALL"
private const val NEXT = "NEXT"
private const val NONE = "NONE"
private const val PARTS = 4
private const val NUMBERS_PART = 3

/**
 * لقطة شرط العرض وأثره كما طُبِّق وقت البيع (تُحفظ مع بند الفاتورة)، حتى يُعاد فحص الشرط عند تعديل الفاتورة
 * ولو انتهى العرض أو عُدِّل أو حُذف. الصيغة: `الأثر;قيمته;وضع الكمية;الحد أو الشراء:المأخوذ`.
 */
object PromotionRuleCodec {
    fun encode(promotion: Promotion): String {
        val (kind, value) =
            when (val effect = promotion.effect) {
                is PriceEffect.PercentOff -> PromotionRuleKinds.PERCENT to effect.basisPoints
                is PriceEffect.FixedUnitPrice -> PromotionRuleKinds.FIXED to effect.unitPrice
            }
        val rule =
            when (val quantity = promotion.quantityRule) {
                null -> "$NONE;0"
                is QuantityRule.AllUnits -> "$ALL;${quantity.minQtyMilli}"
                is QuantityRule.NextUnits -> "$NEXT;${quantity.buyQtyMilli}:${quantity.getQtyMilli}"
            }
        return "$kind;$value;$rule"
    }

    /** null لنص فارغ أو تالف. العرض الناتج بلا جدول زمني: المطلوب فحص شرط الكمية فقط. */
    fun decode(
        id: Long,
        name: String,
        text: String,
    ): Promotion? {
        val parts = text.split(';')
        val value = parts.takeIf { it.size == PARTS }?.get(1)?.toLongOrNull()
        val effect =
            when {
                value == null -> null
                parts[0] == PromotionRuleKinds.PERCENT -> PriceEffect.PercentOff(value)
                parts[0] == PromotionRuleKinds.FIXED -> PriceEffect.FixedUnitPrice(value)
                else -> null
            } ?: return null
        val numbers = parts[NUMBERS_PART].split(':').mapNotNull { it.toLongOrNull() }
        val rule =
            when {
                parts[2] == NONE -> null
                parts[2] == ALL && numbers.size == 1 -> QuantityRule.AllUnits(numbers[0])
                parts[2] == NEXT && numbers.size == 2 -> QuantityRule.NextUnits(numbers[0], numbers[1])
                else -> null
            }
        val badRule = rule == null && parts[2] != NONE
        return if (badRule) null else Promotion(id, name, PricingTarget.all(), effect, quantityRule = rule)
    }
}
