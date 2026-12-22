package com.moamen.pos.data.pricing

import com.moamen.pos.data.model.CartItem
import com.moamen.pos.data.model.SavedPricing
import com.moamen.pos.domain.pricing.engine.PricingMath
import com.moamen.pos.domain.pricing.engine.PromotionRuleCodec
import com.moamen.pos.domain.pricing.engine.PromotionRules
import java.math.BigInteger

/**
 * بنود الفاتورة المحفوظة عند تعديلها: العرض أو الخصم لا يُلغى بانتهاء مدته أو تعديله، بل فقط إذا لم تعد شروطه
 * متحققة (الكمية لعروض الكمية، والعميل نفسه لخصم العميل). تُحسب دائماً من اللقطة المحفوظة، فإرجاع الكمية أو
 * العميل يعيد الخصم.
 */
internal object SavedLineRepricer {
    fun apply(
        cart: MutableList<CartItem>,
        customerId: Long?,
    ) {
        val saved = cart.indices.filter { cart[it].auto.saved != null }
        val promotions = promotionDiscounts(cart, saved)
        for (index in saved) {
            val item = cart[index]
            val snapshot = item.auto.saved ?: continue
            val promotion = promotions[index] ?: 0L
            val customer = if (snapshot.customerId == customerId) customerDiscount(item, snapshot) else 0L
            cart[index] =
                item.copy(
                    auto =
                        item.auto.copy(
                            promotionId = snapshot.promotionId.takeIf { promotion > 0L },
                            promotionName = if (promotion > 0L) snapshot.promotionName else "",
                            promotionRule = if (promotion > 0L) snapshot.promotionRule else "",
                            promotionDiscount = promotion,
                            customerDiscount = customer,
                        ),
                )
        }
    }

    private fun gross(
        item: CartItem,
    ): Long = PricingMath.amount(item.quantity, item.unitEffectivePrice)

    /** خصم العرض لكل بند محفوظ غير ملغي؛ كميات الصنف نفسه بنفس العرض تُفحص مجتمعة. */
    private fun promotionDiscounts(
        cart: List<CartItem>,
        saved: List<Int>,
    ): Map<Int, Long> {
        val result = HashMap<Int, Long>()
        saved
            .filter {
                !cart[it].isCancelled &&
                    cart[it]
                        .auto.saved
                        ?.promotionDiscount
                        .let { d -> d != null && d > 0L }
            }.groupBy {
                val item = cart[it]
                val snapshot = item.auto.saved
                listOf(item.product.id, snapshot?.promotionId, snapshot?.promotionRule)
            }.values
            .forEach { indices ->
                val first = cart[indices.first()]
                val snapshot = first.auto.saved ?: return@forEach
                val promotion =
                    PromotionRuleCodec.decode(snapshot.promotionId ?: 0L, snapshot.promotionName, snapshot.promotionRule)
                if (promotion == null) {
                    // بند بلا لقطة شرط: يبقى خصمه، ويتناسب معه إن نقصت قيمته
                    indices.forEach { index ->
                        val line = cart[index].auto.saved ?: return@forEach
                        result[index] = scaled(line.promotionDiscount, gross(cart[index]), line)
                    }
                } else {
                    val units =
                        indices.map { PromotionRules.Units(cart[it].quantity, cart[it].unitEffectivePrice, cart[it].addonsPrice) }
                    val shares = PromotionRules.shares(promotion, units)
                    indices.forEachIndexed { at, index -> result[index] = shares[at] }
                }
            }
        return result
    }

    private fun customerDiscount(
        item: CartItem,
        snapshot: SavedPricing,
    ): Long {
        val savedGross = PricingMath.amount(snapshot.quantity, snapshot.unitPrice)
        if (item.isCancelled || snapshot.customerDiscount <= 0L || savedGross <= 0L) return 0L
        // خصم العميل نسبة: يتبع قيمة البند زيادة ونقصاً
        return (BigInteger.valueOf(snapshot.customerDiscount) * BigInteger.valueOf(gross(item)) / BigInteger.valueOf(savedGross))
            .toLong()
    }

    private fun scaled(
        discount: Long,
        gross: Long,
        snapshot: SavedPricing,
    ): Long {
        val savedGross = PricingMath.amount(snapshot.quantity, snapshot.unitPrice)
        if (savedGross <= 0L || gross >= savedGross) return discount
        return (BigInteger.valueOf(discount) * BigInteger.valueOf(gross) / BigInteger.valueOf(savedGross)).toLong()
    }
}
