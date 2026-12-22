package com.moamen.pos.domain.pricing.engine

import java.time.ZoneId

/**
 * نماذج محرك التسعير الخالص (المرحلة 3 من خطة سد فجوات Aronium) — بلا Android ولا Room.
 * كل المبالغ `Long` بالقرش، والكميات بالميلي-وحدة (1000 = وحدة كاملة)، والنسب بالأجزاء من عشرة آلاف (10% = 1000).
 *
 * ترتيب القواعد الثابت في [PricingEngine]:
 * سعر العميل الأساسي (قائمة الأسعار) ثم العرض الأقوى للصنف ثم خصم العميل ثم الخصم اليدوي للبند ثم خصم الفاتورة.
 * المنتج أقوى من تصنيفه عند تعدد القواعد المنطبقة، وبين قواعد المستوى نفسه يفوز الأكبر خصماً ثم الأصغر معرّفاً.
 */

/** نوع هدف القاعدة: منتج بعينه أو تصنيف. */

/** [ALL] لخصومات العميل العامة (بلا منتج ولا تصنيف). */
enum class TargetKind { PRODUCT, CATEGORY, ALL }

data class PricingTarget(
    val kind: TargetKind,
    val id: Long,
) {
    companion object {
        fun product(id: Long) = PricingTarget(TargetKind.PRODUCT, id)

        fun category(id: Long) = PricingTarget(TargetKind.CATEGORY, id)

        fun all() = PricingTarget(TargetKind.ALL, 0L)
    }
}

/** أثر العرض على سعر الوحدة: نسبة خصم، أو سعر ثابت جديد للوحدة الكاملة (لا يرفع السعر أبداً). */
sealed interface PriceEffect {
    data class PercentOff(
        val basisPoints: Long,
    ) : PriceEffect

    data class FixedUnitPrice(
        val unitPrice: Long,
    ) : PriceEffect
}

/** شرط الكمية في العرض: على كل الوحدات عند بلوغ حد، أو «اشترِ كذا وخذ كذا» (الجزء المأخوذ هو المخفَّض). */
sealed interface QuantityRule {
    /** يُخفَّض كل ما في البند متى بلغت الكمية [minQtyMilli]. */
    data class AllUnits(
        val minQtyMilli: Long,
    ) : QuantityRule

    /** كل مجموعة كاملة من [buyQtyMilli] + [getQtyMilli] تُخفَّض منها [getQtyMilli] (اشترِ 2 والثالث مجاناً: 2000 و1000). */
    data class NextUnits(
        val buyQtyMilli: Long,
        val getQtyMilli: Long,
    ) : QuantityRule
}

data class Promotion(
    val id: Long,
    val name: String,
    val target: PricingTarget,
    val effect: PriceEffect,
    val schedule: PromotionSchedule = PromotionSchedule.ALWAYS,
    val quantityRule: QuantityRule? = null,
)

/** خصم عميل تلقائي على منتج أو تصنيف بنسبة (أجزاء من عشرة آلاف). */
data class CustomerDiscount(
    val target: PricingTarget,
    val percentBasisPoints: Long,
    val fromGroup: Boolean = false,
)

/** لقطة قائمة أسعار: سعر وحدة لكل منتج، و[allowPromotions] هل تُطبَّق العروض على بنودها. */
data class PriceListSnapshot(
    val id: Long,
    val unitPrices: Map<Long, Long>,
    val allowPromotions: Boolean = true,
)

data class CustomerPricing(
    val customerId: Long,
    val priceList: PriceListSnapshot? = null,
    val discounts: List<CustomerDiscount> = emptyList(),
)

/** خصم يدوي: نسبة (أجزاء من عشرة آلاف) أو مبلغ ثابت بالقرش؛ لا يتجاوز المتبقي أبداً. */
sealed interface ManualDiscount {
    data class Percent(
        val basisPoints: Long,
    ) : ManualDiscount

    data class Amount(
        val qirsh: Long,
    ) : ManualDiscount
}

/**
 * تعدد الخصومات الآلية للبند: تتراكم تتابعياً على المتبقي، أو يُطبَّق الأكبر فقط (عند التعادل يفوز العرض).
 * قرار المالك المعتمد: **الأكبر فقط** ([PricingContext.stacking] الافتراضي)؛ [ACCUMULATE] يبقى مدعوماً للاختبار ولأي تغيير لاحق.
 */
enum class DiscountStacking { ACCUMULATE, BEST_ONLY }

data class PricingLine(
    val lineId: Long,
    val productId: Long,
    val categoryId: Long?,
    val qtyMilli: Long,
    val listUnitPrice: Long,
    val manualDiscount: ManualDiscount? = null,
    /** ثمن الإضافات للوحدة، وهو داخل [listUnitPrice]. العرض بسعر ثابت لا يشمله. */
    val addonsUnitPrice: Long = 0L,
)

data class PricingContext(
    val nowMillis: Long,
    val zone: ZoneId,
    val promotions: List<Promotion> = emptyList(),
    val customer: CustomerPricing? = null,
    val stacking: DiscountStacking = DiscountStacking.BEST_ONLY,
    val orderDiscount: ManualDiscount? = null,
)

enum class ReasonKind { PRICE_LIST, PROMOTION, CUSTOMER_DISCOUNT, MANUAL, ORDER }

/** سبب تسعير واحد للشرح على الإيصال؛ [amount] بالقرش (موجب = تخفيض، وسالب لقائمة أسعار أغلى). */
data class PriceReason(
    val kind: ReasonKind,
    val refId: Long?,
    val amount: Long,
)

data class LineDiscounts(
    val promotion: Long = 0L,
    val customer: Long = 0L,
    val manual: Long = 0L,
    val order: Long = 0L,
) {
    val total: Long get() = promotion + customer + manual + order
}

data class PricedLine(
    val lineId: Long,
    val baseUnitPrice: Long,
    val grossAmount: Long,
    val discounts: LineDiscounts,
    val reasons: List<PriceReason>,
) {
    /** صافي البند بعد كل الخصومات، لا يقل عن صفر. */
    val netAmount: Long get() = (grossAmount - discounts.total).coerceAtLeast(0L)
}

data class PricingResult(
    val lines: List<PricedLine>,
) {
    val grossTotal: Long get() = lines.sumOf { it.grossAmount }
    val discountTotal: Long get() = lines.sumOf { it.discounts.total }
    val netTotal: Long get() = lines.sumOf { it.netAmount }
}
