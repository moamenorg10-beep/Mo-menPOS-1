package com.moamen.pos.data.pricing

import com.moamen.pos.data.model.AutoPricing
import com.moamen.pos.data.model.CartItem
import com.moamen.pos.data.model.Customer
import com.moamen.pos.data.model.CustomerDiscountEntity
import com.moamen.pos.data.model.PriceListEntity
import com.moamen.pos.data.model.PriceListItemEntity
import com.moamen.pos.data.model.PromotionEntity
import com.moamen.pos.data.model.PromotionItemEntity
import com.moamen.pos.domain.pricing.engine.CustomerPricing
import com.moamen.pos.domain.pricing.engine.PricingContext
import com.moamen.pos.domain.pricing.engine.PricingEngine
import com.moamen.pos.domain.pricing.engine.PricingLine
import com.moamen.pos.domain.pricing.engine.Promotion
import com.moamen.pos.domain.pricing.engine.PromotionRuleCodec
import com.moamen.pos.domain.pricing.engine.PromotionRules
import com.moamen.pos.domain.pricing.engine.ReasonKind
import java.time.ZoneId

/** صفوف قواعد التسعير كما هي في القاعدة. */
data class PricingRules(
    val promotions: List<PromotionEntity> = emptyList(),
    val promotionItems: List<PromotionItemEntity> = emptyList(),
    val discounts: List<CustomerDiscountEntity> = emptyList(),
    val priceLists: List<PriceListEntity> = emptyList(),
    val priceListItems: List<PriceListItemEntity> = emptyList(),
)

/** يعيد حساب [CartItem.auto] لكل بند من القواعد. دالة خالصة، ونتيجتها لا تتغير بإعادة تطبيقها. */

/** ظروف التسعير: العميل والوقت ونوع البيع. */
data class RepriceContext(
    val customer: Customer?,
    val nowMillis: Long,
    val zone: ZoneId,
    /** بيع بالجملة: سعر الجملة المسجل على المنتج يسبق قائمة العميل؛ ومن بلا سعر جملة يبقى كما هو. */
    val wholesale: Boolean = false,
)

object CartRepricer {
    fun reprice(
        cart: List<CartItem>,
        rules: PricingRules,
        request: RepriceContext,
    ): List<CartItem> {
        val customer = request.customer
        val promotions = PricingRuleMapper.promotions(rules.promotions, rules.promotionItems)
        val priceList =
            rules.priceLists
                .firstOrNull { it.id == customer?.priceListId }
                ?.let { PricingRuleMapper.priceList(it, rules.priceListItems) }
        val pricing =
            customer?.let {
                CustomerPricing(it.id, discounts = PricingRuleMapper.customerDiscounts(rules.discounts, it.id, it.groupId))
            }
        val context = PricingContext(request.nowMillis, request.zone, promotions, pricing)
        // بنود الفاتورة المحفوظة تُحسب من لقطتها؛ والملغي والمعدَّل سعره بلا تسعير آلي
        val result =
            cart
                .map { item -> withListPrice(item, priceList?.unitPrices, request.wholesale) }
                .toMutableList()
        SavedLineRepricer.apply(result, customer?.id)
        // تُسعَّر البنود معاً حتى تتجمع كميات الصنف الموزعة على أكثر من سطر في عروض الكمية
        result.indices
            .filter { index ->
                val item = result[index]
                item.auto.saved == null && !item.isCancelled && item.manualUnitPrice == null
            }.groupBy { result[it].auto.listUnitPrice == null || priceList?.allowPromotions != false }
            .forEach { (allowPromotions, indices) ->
                val used = if (allowPromotions) context else context.copy(promotions = emptyList())
                applyEngine(result, indices, used, promotions)
            }
        return result
    }

    private fun withListPrice(
        item: CartItem,
        listPrices: Map<Long, Long>?,
        wholesale: Boolean,
    ): CartItem {
        if (item.auto.saved != null) return savedLine(item, wholesale)
        val wholesalePrice = if (wholesale) wholesalePriceOf(item) else null
        // سعر القائمة لا يخص المتغيرات: لكل متغير سعره
        val listed = wholesalePrice ?: listPrices?.get(item.product.id).takeIf { item.variant == null }
        val excluded = item.isCancelled || item.manualUnitPrice != null
        return item.copy(auto = if (excluded) AutoPricing() else AutoPricing(listUnitPrice = listed))
    }

    /** سعر الجملة المسجل على المتغير نفسه، أو على المنتج لو من غير متغير. من غيره يفضل السعر العادي. */
    private fun wholesalePriceOf(item: CartItem): Long? {
        val variant = item.variant
        val price = if (variant != null) variant.wholesalePrice else item.product.wholesalePrice
        return price?.takeIf { it > 0L }
    }

    /** بند فاتورة محفوظة: زر الجملة يطبّق سعر الجملة، وإطفاؤه يرجّع السعر المحفوظ. السعر المعدَّل يدوياً ثابت. */
    private fun savedLine(
        item: CartItem,
        wholesale: Boolean,
    ): CartItem {
        val saved = item.auto.saved
        val base = saved?.baseUnitPrice
        if (base == null || item.isCancelled || saved.originalUnitPrice > 0L) return item
        val price = if (wholesale) wholesalePriceOf(item) else null
        return item.copy(auto = item.auto.copy(listUnitPrice = price ?: base))
    }

    private fun applyEngine(
        result: MutableList<CartItem>,
        indices: List<Int>,
        context: PricingContext,
        promotions: List<Promotion>,
    ) {
        val lines =
            indices.map { index ->
                val item = result[index]
                PricingLine(
                    lineId = index.toLong(),
                    productId = item.product.id,
                    categoryId = item.product.categoryId,
                    qtyMilli = item.quantity,
                    listUnitPrice = item.unitEffectivePrice,
                    addonsUnitPrice = item.addonsPrice,
                )
            }
        for (priced in PricingEngine.price(lines, context).lines) {
            val index = priced.lineId.toInt()
            val promotionId = priced.reasons.firstOrNull { it.kind == ReasonKind.PROMOTION }?.refId
            val applied =
                promotions.firstOrNull {
                    it.id == promotionId && PromotionRules.matches(it.target, lines.first { l -> l.lineId == priced.lineId })
                }
            result[index] =
                result[index].copy(
                    auto =
                        result[index].auto.copy(
                            promotionId = promotionId,
                            promotionName = applied?.name.orEmpty(),
                            promotionRule = applied?.let(PromotionRuleCodec::encode).orEmpty(),
                            promotionDiscount = priced.discounts.promotion,
                            customerDiscount = priced.discounts.customer,
                        ),
                )
        }
    }
}
