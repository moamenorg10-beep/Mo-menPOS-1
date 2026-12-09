package com.moamen.pos.domain.pricing.engine

/**
 * محرك التسعير الخالص: يستقبل بنود السلة وسياق البيع ويعيد كل بند مع أسباب تسعيره.
 * نفس المدخلات تعطي دائماً نفس النتيجة (لا قراءة للساعة ولا حالة)، والمجاميع بالقرش بلا فرق تقريب:
 * مجموع الصافي = مجموع الإجمالي − مجموع الخصومات، وحصص خصم الفاتورة يساوي مجموعها الخصم تماماً.
 */
object PricingEngine {
    private data class BasePrice(
        val unitPrice: Long,
        val promotionsAllowed: Boolean,
        val reason: PriceReason?,
    )

    fun price(
        lines: List<PricingLine>,
        context: PricingContext,
    ): PricingResult {
        val priced = lines.map { priceLine(it, context) }
        val nets = priced.map { it.netAmount }
        val orderDiscount = manualAmount(nets.sum(), context.orderDiscount)
        val shares = PricingMath.allocate(orderDiscount, nets)
        return PricingResult(priced.mapIndexed { index, line -> withOrderShare(line, shares[index]) })
    }

    private fun priceLine(
        line: PricingLine,
        context: PricingContext,
    ): PricedLine {
        val base = basePrice(line, context.customer?.priceList)
        val gross = PricingMath.amount(line.qtyMilli, base.unitPrice)
        val promo = if (base.promotionsAllowed) PromotionRules.strongest(line, base.unitPrice, context) else null
        val customerBp = PromotionRules.bestCustomerPercent(line, context.customer)
        val stacked = stack(gross, promo?.discount ?: 0L, customerBp, context.stacking)
        val manual = manualAmount(gross - stacked.promotion - stacked.customer, line.manualDiscount)
        val reasons =
            listOfNotNull(
                base.reason,
                promo?.takeIf { stacked.promotion > 0L }?.let { PriceReason(ReasonKind.PROMOTION, it.promotion.id, stacked.promotion) },
                reasonIfPositive(ReasonKind.CUSTOMER_DISCOUNT, context.customer?.customerId, stacked.customer),
                reasonIfPositive(ReasonKind.MANUAL, null, manual),
            )
        return PricedLine(line.lineId, base.unitPrice, gross, stacked.copy(manual = manual), reasons)
    }

    private fun basePrice(
        line: PricingLine,
        priceList: PriceListSnapshot?,
    ): BasePrice {
        val listed = priceList?.unitPrices?.get(line.productId)
        if (priceList == null || listed == null) return BasePrice(line.listUnitPrice.coerceAtLeast(0L), true, null)
        val unit = listed.coerceAtLeast(0L)
        val delta = PricingMath.amount(line.qtyMilli, line.listUnitPrice) - PricingMath.amount(line.qtyMilli, unit)
        return BasePrice(unit, priceList.allowPromotions, PriceReason(ReasonKind.PRICE_LIST, priceList.id, delta))
    }

    /** يطبّق سياسة تعدد الخصومات الآلية (عرض + خصم عميل) على البند؛ الناتج لا يتجاوز [gross] أبداً. */
    private fun stack(
        gross: Long,
        promotion: Long,
        customerBasisPoints: Long,
        mode: DiscountStacking,
    ): LineDiscounts {
        val promo = promotion.coerceIn(0L, gross)
        return when (mode) {
            DiscountStacking.ACCUMULATE -> {
                LineDiscounts(promotion = promo, customer = PricingMath.percentOf(gross - promo, customerBasisPoints))
            }

            DiscountStacking.BEST_ONLY -> {
                val customer = PricingMath.percentOf(gross, customerBasisPoints)
                if (customer > promo) LineDiscounts(customer = customer) else LineDiscounts(promotion = promo)
            }
        }
    }

    /** مبلغ الخصم اليدوي من [remaining]؛ لا يتجاوزه ولا يقل عن صفر. */
    private fun manualAmount(
        remaining: Long,
        discount: ManualDiscount?,
    ): Long {
        val room = remaining.coerceAtLeast(0L)
        return when (discount) {
            null -> 0L
            is ManualDiscount.Percent -> PricingMath.percentOf(room, discount.basisPoints)
            is ManualDiscount.Amount -> discount.qirsh.coerceIn(0L, room)
        }
    }

    private fun reasonIfPositive(
        kind: ReasonKind,
        refId: Long?,
        amount: Long,
    ): PriceReason? = if (amount > 0L) PriceReason(kind, refId, amount) else null

    private fun withOrderShare(
        line: PricedLine,
        share: Long,
    ): PricedLine =
        if (share <= 0L) {
            line
        } else {
            line.copy(discounts = line.discounts.copy(order = share), reasons = line.reasons + PriceReason(ReasonKind.ORDER, null, share))
        }
}
