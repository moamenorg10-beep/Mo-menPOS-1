package com.moamen.pos.domain.pricing.engine

/** اختيار العرض الأقوى وخصم العميل الأنسب لبند. دوال خالصة؛ الوقت يأتي من [PricingContext]. */
internal object PromotionRules {
    private const val MILLI_TIMES_BASIS = PricingMath.MILLI * PricingMath.BASIS_POINTS

    /** عرض منطبق مع قيمة خصمه على البند بالقرش. */
    data class Selected(
        val promotion: Promotion,
        val discount: Long,
    )

    /**
     * العرض الأقوى على بند: المنطبقة فقط (فترة وأيام ونافذة وهدف وشرط كمية بقيمة خصم موجبة)،
     * وعروض المنتج تسبق عروض تصنيفه، ثم الأكبر خصماً، وعند التعادل الأصغر معرّفاً.
     */
    fun strongest(
        line: PricingLine,
        unitPrice: Long,
        context: PricingContext,
    ): Selected? {
        val applicable =
            context.promotions
                .filter { matches(it.target, line) && it.schedule.isActive(context.nowMillis, context.zone) }
                .map { Selected(it, discountFor(it, line.qtyMilli, unitPrice)) }
                .filter { it.discount > 0L }
        val pool = applicable.filter { it.promotion.target.kind == TargetKind.PRODUCT }.ifEmpty { applicable }
        return pool.maxWithOrNull(compareBy<Selected> { it.discount }.thenByDescending { it.promotion.id })
    }

    /** أنسب نسبة خصم عميل للبند: خصم المنتج يسبق خصم تصنيفه، ثم الأكبر نسبة؛ صفر إن لم يوجد. */
    fun bestCustomerPercent(
        line: PricingLine,
        customer: CustomerPricing?,
    ): Long {
        val matching = customer?.discounts.orEmpty().filter { matches(it.target, line) && it.percentBasisPoints > 0L }
        val pool = matching.filter { it.target.kind == TargetKind.PRODUCT }.ifEmpty { matching }
        return (pool.maxOfOrNull { it.percentBasisPoints } ?: 0L).coerceAtMost(PricingMath.BASIS_POINTS)
    }

    fun matches(
        target: PricingTarget,
        line: PricingLine,
    ): Boolean =
        when (target.kind) {
            TargetKind.PRODUCT -> target.id == line.productId
            TargetKind.CATEGORY -> line.categoryId != null && target.id == line.categoryId
        }

    /** قيمة خصم العرض على [qtyMilli] بسعر وحدة [unitPrice]؛ صفر إن لم يتحقق شرط الكمية. */
    fun discountFor(
        promotion: Promotion,
        qtyMilli: Long,
        unitPrice: Long,
    ): Long {
        val qty = discountedQty(promotion.quantityRule, qtyMilli)
        return when (val effect = promotion.effect) {
            is PriceEffect.PercentOff -> {
                PricingMath.mulDivHalfUp(qty, unitPrice, effect.basisPoints.coerceIn(0L, PricingMath.BASIS_POINTS), MILLI_TIMES_BASIS)
            }

            is PriceEffect.FixedUnitPrice -> {
                PricingMath.mulDivHalfUp(qty, (unitPrice - effect.unitPrice).coerceAtLeast(0L), PricingMath.MILLI)
            }
        }
    }

    private fun discountedQty(
        rule: QuantityRule?,
        qtyMilli: Long,
    ): Long =
        when (rule) {
            null -> qtyMilli
            is QuantityRule.AllUnits -> if (qtyMilli >= rule.minQtyMilli) qtyMilli else 0L
            is QuantityRule.NextUnits -> nextUnitsQty(rule, qtyMilli)
        }

    private fun nextUnitsQty(
        rule: QuantityRule.NextUnits,
        qtyMilli: Long,
    ): Long {
        val group = rule.buyQtyMilli + rule.getQtyMilli
        val valid = rule.buyQtyMilli >= 0L && rule.getQtyMilli > 0L && group > 0L
        return if (valid) (qtyMilli / group) * rule.getQtyMilli else 0L
    }
}
