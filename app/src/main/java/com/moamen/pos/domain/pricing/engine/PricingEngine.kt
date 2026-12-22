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
        val bases = lines.map { basePrice(it, context.customer?.priceList) }
        val promotions = promotionsFor(lines, bases, context)
        val priced = lines.indices.map { priceLine(lines[it], bases[it], promotions[it], context) }
        val nets = priced.map { it.netAmount }
        val orderDiscount = manualAmount(nets.sum(), context.orderDiscount)
        val shares = PricingMath.allocate(orderDiscount, nets)
        return PricingResult(priced.mapIndexed { index, line -> withOrderShare(line, shares[index]) })
    }

    /**
     * العرض المختار لكل بند. عرض الكمية يُحسب على مجموع كميات الصنف في كل السطور ولو اختلف سعرها،
     * وباقي العروض تُحسب لكل سطر، ويُطبَّق الأنفع منهما على الصنف.
     */
    private fun promotionsFor(
        lines: List<PricingLine>,
        bases: List<BasePrice>,
        context: PricingContext,
    ): List<PromotionRules.Selected?> {
        val result = MutableList<PromotionRules.Selected?>(lines.size) { null }
        lines.indices
            .filter { bases[it].promotionsAllowed }
            .groupBy { lines[it].productId to lines[it].categoryId }
            .values
            .forEach { indices ->
                val perLine =
                    indices.map { index ->
                        val plain = context.promotions.filter { it.quantityRule == null }
                        PromotionRules.strongest(lines[index], bases[index].unitPrice, context.copy(promotions = plain))
                    }
                val grouped = quantityOffer(indices.map { lines[it] }, indices.map { bases[it].unitPrice }, context)
                val chosen = if (grouped != null && beats(grouped.first, perLine.filterNotNull())) grouped.second else perLine
                indices.forEachIndexed { at, index -> result[index] = chosen[at] }
            }
        return result
    }

    /** أقوى عرض كمية على سطور الصنف: إجماليه، وحصة كل سطر منه. */
    private fun quantityOffer(
        lines: List<PricingLine>,
        unitPrices: List<Long>,
        context: PricingContext,
    ): Pair<PromotionRules.Selected, List<PromotionRules.Selected>>? {
        val units = lines.indices.map { PromotionRules.Units(lines[it].qtyMilli, unitPrices[it], lines[it].addonsUnitPrice) }
        val shares =
            PromotionRules
                .applicable(lines.first(), context)
                .filter { it.quantityRule != null }
                .associateWith { PromotionRules.shares(it, units) }
        val winner = PromotionRules.best(shares.map { PromotionRules.Selected(it.key, it.value.sum()) }) ?: return null
        return winner to shares.getValue(winner.promotion).map { winner.copy(discount = it) }
    }

    private fun beats(
        grouped: PromotionRules.Selected,
        perLine: List<PromotionRules.Selected>,
    ): Boolean {
        val total = PromotionRules.Selected(grouped.promotion, perLine.sumOf { it.discount })
        val productLevel = perLine.any { it.promotion.target.kind == TargetKind.PRODUCT }
        val groupedIsProduct = grouped.promotion.target.kind == TargetKind.PRODUCT
        return when {
            perLine.isEmpty() -> true
            productLevel != groupedIsProduct -> groupedIsProduct
            grouped.discount != total.discount -> grouped.discount > total.discount
            else -> grouped.promotion.id < perLine.minOf { it.promotion.id }
        }
    }

    private fun priceLine(
        line: PricingLine,
        base: BasePrice,
        promo: PromotionRules.Selected?,
        context: PricingContext,
    ): PricedLine {
        val gross = PricingMath.amount(line.qtyMilli, base.unitPrice)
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
