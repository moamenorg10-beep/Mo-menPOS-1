package com.moamen.pos.data.pricing

import com.moamen.pos.data.model.CustomerDiscountEntity
import com.moamen.pos.data.model.PriceListEntity
import com.moamen.pos.data.model.PriceListItemEntity
import com.moamen.pos.data.model.PromotionEffectKinds
import com.moamen.pos.data.model.PromotionEntity
import com.moamen.pos.data.model.PromotionItemEntity
import com.moamen.pos.data.model.PromotionQuantityModes
import com.moamen.pos.domain.pricing.engine.CustomerDiscount
import com.moamen.pos.domain.pricing.engine.PriceEffect
import com.moamen.pos.domain.pricing.engine.PriceListSnapshot
import com.moamen.pos.domain.pricing.engine.PricingTarget
import com.moamen.pos.domain.pricing.engine.Promotion
import com.moamen.pos.domain.pricing.engine.PromotionSchedule
import com.moamen.pos.domain.pricing.engine.QuantityRule

/** يحوّل صفوف جداول التسعير إلى نماذج المحرك، ويتجاهل المحذوف والمعطّل والصف غير الصالح. */
object PricingRuleMapper {
    fun promotions(
        headers: List<PromotionEntity>,
        items: List<PromotionItemEntity>,
    ): List<Promotion> {
        val active = headers.filter { it.isActive && it.deletedAt == null }.associateBy { it.id }
        return items.filter { it.deletedAt == null }.mapNotNull { item ->
            active[item.promotionId]?.let { promotion(it, item) }
        }
    }

    /** null إن كانت القائمة محذوفة أو معطّلة. عند تكرار المنتج يفوز أحدث تعديل. */
    fun priceList(
        list: PriceListEntity,
        items: List<PriceListItemEntity>,
    ): PriceListSnapshot? {
        if (!list.isActive || list.deletedAt != null) return null
        val prices =
            items
                .filter { it.priceListId == list.id && it.deletedAt == null }
                .sortedWith(compareBy<PriceListItemEntity> { it.updatedAt }.thenBy { it.uuid })
                .associate { it.productId to it.unitPrice }
        return PriceListSnapshot(list.id, prices, list.allowPromotions)
    }

    fun customerDiscounts(
        rows: List<CustomerDiscountEntity>,
        customerId: Long,
        groupId: Long?,
    ): List<CustomerDiscount> =
        rows.filter { it.isActive && it.deletedAt == null }.mapNotNull { row ->
            val own = row.customerId == customerId
            val viaGroup = !own && groupId != null && row.groupId == groupId
            val productId = row.productId
            val categoryId = row.categoryId
            val target =
                when {
                    productId != null -> PricingTarget.product(productId)
                    categoryId != null -> PricingTarget.category(categoryId)
                    else -> PricingTarget.all()
                }
            if (own || viaGroup) CustomerDiscount(target, row.percentBasisPoints, viaGroup) else null
        }

    private fun promotion(
        header: PromotionEntity,
        item: PromotionItemEntity,
    ): Promotion? {
        val productId = item.productId
        val categoryId = item.categoryId
        val target =
            when {
                productId != null && categoryId == null -> PricingTarget.product(productId)
                categoryId != null && productId == null -> PricingTarget.category(categoryId)
                else -> null
            }
        val effect =
            when (item.effectKind) {
                PromotionEffectKinds.PERCENT -> PriceEffect.PercentOff(item.effectValue)
                PromotionEffectKinds.FIXED_PRICE -> PriceEffect.FixedUnitPrice(item.effectValue)
                else -> null
            }
        val rule = quantityRule(item)
        val knownMode =
            item.quantityMode == PromotionQuantityModes.NONE || rule != null
        if (target == null || effect == null || !knownMode) return null
        val schedule =
            PromotionSchedule(header.startAt, header.endAt, header.daysMask, header.dailyStartMinute, header.dailyEndMinute)
        return Promotion(header.id, header.name, target, effect, schedule, rule)
    }

    private fun quantityRule(item: PromotionItemEntity) =
        when (item.quantityMode) {
            PromotionQuantityModes.NONE -> null
            PromotionQuantityModes.ALL_UNITS -> QuantityRule.AllUnits(item.minQtyMilli)
            PromotionQuantityModes.NEXT_UNITS -> QuantityRule.NextUnits(item.buyQtyMilli, item.getQtyMilli)
            else -> null
        }
}
