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
    ): Selected? =
        best(
            applicable(line, context)
                .map { Selected(it, discountFor(it, line.qtyMilli, unitPrice, line.addonsUnitPrice)) },
        )

    /** العروض السارية الآن والمستهدِفة للبند. */
    fun applicable(
        line: PricingLine,
        context: PricingContext,
    ): List<Promotion> = context.promotions.filter { matches(it.target, line) && it.schedule.isActive(context.nowMillis, context.zone) }

    /** عرض المنتج يسبق عرض تصنيفه، ثم الأكبر خصماً، وعند التعادل الأصغر معرّفاً. */
    fun best(candidates: List<Selected>): Selected? {
        val positive = candidates.filter { it.discount > 0L }
        val pool = positive.filter { it.promotion.target.kind == TargetKind.PRODUCT }.ifEmpty { positive }
        return pool.maxWithOrNull(compareBy<Selected> { it.discount }.thenByDescending { it.promotion.id })
    }

    /** كمية من صنف واحد بسعر وحدة (شامل الإضافات) وثمن إضافاتها. */
    data class Units(
        val qtyMilli: Long,
        val unitPrice: Long,
        val addonsPrice: Long,
    )

    /**
     * حصة كل بند من عرض على صنف واحد: الكميات تتجمع ولو اختلف السعر (أحجام أو إضافات مختلفة)،
     * وفي «اشترِ وخذ» تُخفَّض الوحدات الأرخص أولاً.
     */
    fun shares(
        promotion: Promotion,
        units: List<Units>,
    ): List<Long> {
        var remaining = discountedQty(promotion.quantityRule, units.sumOf { it.qtyMilli })
        val result = MutableList(units.size) { 0L }
        units.indices
            .groupBy { units[it].unitPrice to units[it].addonsPrice }
            .entries
            .sortedWith(compareBy({ it.key.first - it.key.second }, { it.key.second }))
            .forEach { (price, indices) ->
                val taken = minOf(remaining, indices.sumOf { units[it].qtyMilli })
                remaining -= taken
                val discount = valueOf(promotion.effect, taken, price.first, price.second)
                val split = PricingMath.allocate(discount, indices.map { PricingMath.amount(units[it].qtyMilli, price.first) })
                indices.forEachIndexed { at, index -> result[index] = split[at] }
            }
        return result
    }

    /** خصم العميل يسبق خصم مجموعته، ثم المنتج فالتصنيف فالعام، ثم الأكبر نسبة؛ صفر إن لم يوجد. */
    fun bestCustomerPercent(
        line: PricingLine,
        customer: CustomerPricing?,
    ): Long {
        val matching = customer?.discounts.orEmpty().filter { matches(it.target, line) && it.percentBasisPoints > 0L }
        val precedence =
            compareBy<CustomerDiscount> { !it.fromGroup }
                .thenByDescending { it.target.kind.ordinal }
                .thenBy { it.percentBasisPoints }
        return (matching.maxWithOrNull(precedence)?.percentBasisPoints ?: 0L).coerceAtMost(PricingMath.BASIS_POINTS)
    }

    fun matches(
        target: PricingTarget,
        line: PricingLine,
    ): Boolean =
        when (target.kind) {
            TargetKind.PRODUCT -> target.id == line.productId
            TargetKind.CATEGORY -> line.categoryId != null && target.id == line.categoryId
            TargetKind.ALL -> true
        }

    /** قيمة خصم العرض على [qtyMilli] بسعر وحدة [unitPrice]؛ صفر إن لم يتحقق شرط الكمية. */
    fun discountFor(
        promotion: Promotion,
        qtyMilli: Long,
        unitPrice: Long,
        addonsPrice: Long = 0L,
    ): Long = valueOf(promotion.effect, discountedQty(promotion.quantityRule, qtyMilli), unitPrice, addonsPrice)

    private fun valueOf(
        effect: PriceEffect,
        qty: Long,
        unitPrice: Long,
        addonsPrice: Long,
    ): Long =
        when (effect) {
            is PriceEffect.PercentOff -> {
                val base = (unitPrice - addonsPrice).coerceAtLeast(0L)
                PricingMath.mulDivHalfUp(qty, base, effect.basisPoints.coerceIn(0L, PricingMath.BASIS_POINTS), MILLI_TIMES_BASIS)
            }

            is PriceEffect.FixedUnitPrice -> {
                val saved = (unitPrice - addonsPrice - effect.unitPrice).coerceAtLeast(0L)
                PricingMath.mulDivHalfUp(qty, saved, PricingMath.MILLI)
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
