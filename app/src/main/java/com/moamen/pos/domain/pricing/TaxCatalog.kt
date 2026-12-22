package com.moamen.pos.domain.pricing

import com.moamen.pos.domain.pricing.engine.RoundingDirection

/**
 * فهرس النسب المتاحة وقت الحساب + النسبة الافتراضية. المصدر الوحيد للنسب جدول `tax_rates`؛ والفهرس نسخة خالصة منه.
 *
 * قاعدة الحل ([resolve]): إن لم تكن النسب المتعددة مفعّلة فكل بند بالنسبة الافتراضية وسعره غير شامل (يطابق السلوك القديم تماماً)،
 * وإلا فنسبة المنتج إن وُجدت في الفهرس، وإلا (بلا نسبة أو نسبة محذوفة) الافتراضية.
 */
class TaxCatalog(
    rates: List<TaxRateSpec>,
    val defaultRate: TaxRateSpec,
) {
    private val byId: Map<Long, TaxRateSpec> = rates.associateBy { it.id }
    val rates: List<TaxRateSpec> = rates

    fun resolve(
        taxRateId: Long?,
        multiRate: Boolean,
    ): TaxRateSpec {
        if (!multiRate || taxRateId == null) return defaultRate
        return byId[taxRateId] ?: defaultRate
    }

    companion object {
        /** فهرس بنسبة عامة واحدة (قبل أن يُنشأ جدول النسب أو في الاختبارات): الاسم فارغ والمعرّف صفر. */
        fun singleRate(percent: Double): TaxCatalog {
            val rate = TaxRateSpec(0L, "", TaxKinds.PERCENT, TaxRateSpec.percentToBasisPoints(percent))
            return TaxCatalog(emptyList(), rate)
        }
    }
}

/**
 * سياق حساب الضريبة للفاتورة: الفهرس وحالة الضريبة والنسب المتعددة وأسلوب التقريب وإعفاء الفاتورة.
 * [enabled] = false يعني بلا ضريبة (مفتاح الضريبة في الإعدادات)، فكل البنود بلقطة [TaxRateSpec.NONE].
 */
data class TaxContext(
    val catalog: TaxCatalog,
    val enabled: Boolean = true,
    val multiRate: Boolean = false,
    val roundingMode: String = TaxRoundingModes.PER_INVOICE,
    val exempt: Boolean = false,
    /** خطوة تقريب المستحق بالقرش (0 = معطّل) واتجاهه (المرحلة 4ج). */
    val roundingStep: Long = 0L,
    val roundingDirection: RoundingDirection = RoundingDirection.NEAREST,
) {
    fun rateFor(taxRateId: Long?): TaxRateSpec = if (enabled) catalog.resolve(taxRateId, multiRate) else TaxRateSpec.NONE

    fun includesTax(priceIncludesTax: Boolean): Boolean = enabled && multiRate && priceIncludesTax
}
