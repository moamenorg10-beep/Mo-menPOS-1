package com.moamen.pos.domain.pricing

import com.moamen.pos.data.model.TaxKindValues

/**
 * نماذج الضريبة الخالصة (بلا Android ولا Room) — المرحلة 1 من خطة سد فجوات Aronium.
 * القواعد والأمثلة الرقمية في `docs/TAX_MODEL.md`. كل المبالغ `Long` بالقرش والكميات بالميلي-وحدة.
 */

/** نوع الضريبة: نسبة (النسبة بالأجزاء من عشرة آلاف: 14% = 1400) أو مبلغ ثابت للوحدة بالقرش. */
object TaxKinds {
    const val PERCENT = TaxKindValues.PERCENT
    const val FIXED = TaxKindValues.FIXED

    /** كل الأنواع الصالحة (لقواعد القاعدة). */
    val ALL: Set<String> = setOf(PERCENT, FIXED)

    /** أقصى نسبة مسموحة: 100% = 10000 جزء من عشرة آلاف (نفس حد النسبة العامة القديمة). */
    const val MAX_PERCENT_BP = 10_000L

    fun isValid(kind: String): Boolean = kind == PERCENT || kind == FIXED

    /** قيمة صالحة للنوع: النسبة بين 0 و100%، والمبلغ الثابت غير سالب. */
    fun isValidValue(
        kind: String,
        value: Long,
    ): Boolean =
        when (kind) {
            PERCENT -> value in 0L..MAX_PERCENT_BP
            FIXED -> value >= 0L
            else -> false
        }
}

/** أسلوب التقريب: ضريبة كل نسبة على مجموع الفاتورة (الافتراضي، يطابق السلوك القديم) أو لكل بند على حدة. */
object TaxRoundingModes {
    const val PER_INVOICE = "PER_INVOICE"
    const val PER_LINE = "PER_LINE"

    fun normalize(value: String?): String = if (value == PER_LINE) PER_LINE else PER_INVOICE
}

/**
 * وصف نسبة ضريبة وقت الحساب. [value] = أجزاء من عشرة آلاف لنوع [TaxKinds.PERCENT]،
 * أو قرش لكل وحدة (1000 ميلي-وحدة) لنوع [TaxKinds.FIXED].
 */
data class TaxRateSpec(
    val id: Long,
    val name: String,
    val kind: String,
    val value: Long,
) {
    val isZero: Boolean get() = value == 0L

    companion object {
        private const val BASIS_POINTS_PER_PERCENT = 100.0

        /** بلا ضريبة (الضريبة معطّلة أو الفاتورة معفاة). */
        val NONE = TaxRateSpec(0L, "", TaxKinds.PERCENT, 0L)

        /** نسبة مئوية عشرية (14.0) إلى أجزاء من عشرة آلاف (1400) بتقريب نصف لأعلى؛ غير المحدودة تصير 0. */
        fun percentToBasisPoints(percent: Double): Long {
            if (!percent.isFinite() || percent <= 0.0) return 0L
            return java.math.BigDecimal
                .valueOf(percent)
                .movePointRight(2)
                .setScale(0, java.math.RoundingMode.HALF_UP)
                .toLong()
                .coerceIn(0L, TaxKinds.MAX_PERCENT_BP)
        }

        fun basisPointsToPercent(basisPoints: Long): Double = basisPoints / BASIS_POINTS_PER_PERCENT

        /** نسبة للعرض بلا كسر زائد: 1400 ← "14"، و1450 ← "14.5". */
        fun formatPercent(basisPoints: Long): String =
            java.math.BigDecimal
                .valueOf(basisPoints, 2)
                .stripTrailingZeros()
                .toPlainString()
    }
}

/**
 * مدخل سطر الحساب. [grossAmount] = السعر × الكمية قبل أي خصم، و[discountAmount] خصم السطر المحسوب مسبقاً.
 * [priceIncludesTax] يعني أن السعر المُدخل شامل الضريبة (تُستخرج منه لا تُضاف عليه).
 */
data class TaxLineInput(
    val grossAmount: Long,
    val discountAmount: Long,
    val quantityMilli: Long,
    val rate: TaxRateSpec,
    val priceIncludesTax: Boolean,
)

/**
 * ناتج سطر. [netAmount] = قيمة السطر بدون ضريبة بعد خصم السطر وحصته من خصم الفاتورة، والسطر الكلي = [totalAmount].
 * [rate] هو اللقطة الفعلية المطبّقة ([TaxRateSpec.NONE] عند الإعفاء أو تعطيل الضريبة).
 */
data class TaxLineResult(
    val grossAmount: Long,
    val discountAmount: Long,
    val orderDiscountShare: Long,
    val netAmount: Long,
    val taxAmount: Long,
    val rate: TaxRateSpec,
    val priceIncludesTax: Boolean,
) {
    val totalAmount: Long get() = netAmount + taxAmount
}

/** صف في تفصيل الضريبة حسب النسبة (للإيصال والتقارير). */
data class TaxBreakdownRow(
    val name: String,
    val kind: String,
    val value: Long,
    val netAmount: Long,
    val taxAmount: Long,
)

/** ناتج الفاتورة. [netTotal] + [taxTotal] = إجمالي البنود قبل رسوم التوصيل. */
data class TaxInvoiceResult(
    val lines: List<TaxLineResult>,
    val itemsGross: Long,
    val itemDiscounts: Long,
    val orderDiscount: Long,
    val netTotal: Long,
    val taxTotal: Long,
    val breakdown: List<TaxBreakdownRow>,
) {
    val total: Long get() = netTotal + taxTotal
}

/** مدخل تجميع تفصيل الضريبة من لقطات محفوظة (بنود فاتورة، أو بنود مرتجع). */
data class TaxSnapshotLine(
    val name: String,
    val kind: String,
    val value: Long,
    val netAmount: Long,
    val taxAmount: Long,
)
