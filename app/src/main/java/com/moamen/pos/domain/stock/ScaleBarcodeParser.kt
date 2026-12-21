package com.moamen.pos.domain.stock

import java.math.BigInteger

/** هل رقم الميزان وزناً أم سعراً. */
enum class ScaleValueKind { WEIGHT, PRICE }

/**
 * إعداد باركود الميزان لكل متجر (المرحلة 5د): بادئات الميزان من [prefixFrom] إلى [prefixTo] (مثل 20 إلى 29)،
 * وعدد خانات رمز المنتج [pluDigits] والقيمة [valueDigits]، ونوع القيمة. التنسيق EAN-13:
 * بادئة (خانتان) + رمز المنتج + القيمة + رقم فحص، فمجموع الخانات يجب أن يكون 13.
 * القيمة وزن بالجرام (= ميلي-وحدة للكيلو) أو سعر بالقرش.
 */
data class ScaleBarcodeConfig(
    val prefixFrom: Int = DEFAULT_PREFIX_FROM,
    val prefixTo: Int = DEFAULT_PREFIX_TO,
    val pluDigits: Int = DEFAULT_PLU_DIGITS,
    val valueDigits: Int = DEFAULT_VALUE_DIGITS,
    val valueKind: ScaleValueKind = ScaleValueKind.WEIGHT,
) {
    init {
        require(ScaleBarcodeParser.PREFIX_DIGITS + pluDigits + valueDigits + 1 == ScaleBarcodeParser.EAN13_LENGTH) {
            "prefix + plu + value + check digit must be 13 digits"
        }
    }

    companion object {
        const val DEFAULT_PREFIX_FROM = 20
        const val DEFAULT_PREFIX_TO = 29
        const val DEFAULT_PLU_DIGITS = 5
        const val DEFAULT_VALUE_DIGITS = 5
        const val MIN_PLU_DIGITS = 4
        const val MAX_PLU_DIGITS = 6
        const val MAX_PREFIX = 99

        /** عدد خانات القيمة بعد البادئة ورمز المنتج ورقم الفحص: مجموع الخانات ثابت 13. */
        fun valueDigitsFor(pluDigits: Int): Int = ScaleBarcodeParser.EAN13_LENGTH - ScaleBarcodeParser.PREFIX_DIGITS - 1 - pluDigits

        /**
         * إعداد من قيم المتجر المخزَّنة، مصحَّحة بدل أن تُرفض: البادئتان ضمن 0 إلى 99 وتُرتَّبان (الأصغر أولاً)،
         * وخانات رمز المنتج بين [MIN_PLU_DIGITS] و[MAX_PLU_DIGITS] فتبقى للقيمة 4 خانات على الأقل.
         */
        fun fromSettings(
            prefixFrom: Int,
            prefixTo: Int,
            pluDigits: Int,
            carriesPrice: Boolean,
        ): ScaleBarcodeConfig {
            val plu = pluDigits.coerceIn(MIN_PLU_DIGITS, MAX_PLU_DIGITS)
            return ScaleBarcodeConfig(
                prefixFrom = minOf(prefixFrom, prefixTo).coerceIn(0, MAX_PREFIX),
                prefixTo = maxOf(prefixFrom, prefixTo).coerceIn(0, MAX_PREFIX),
                pluDigits = plu,
                valueDigits = valueDigitsFor(plu),
                valueKind = if (carriesPrice) ScaleValueKind.PRICE else ScaleValueKind.WEIGHT,
            )
        }
    }
}

sealed interface ScaleParse {
    /** باركود ميزان صحيح: [plu] برموزه كما قُرئ (بأصفاره) و[value] الرقم الصحيح للقيمة (جرام أو قرش حسب [kind]). */
    data class Item(
        val plu: String,
        val kind: ScaleValueKind,
        val value: Long,
    ) : ScaleParse

    /** ليس باركود ميزان بهذا الإعداد (طول أو أحرف أو بادئة)، فيُعامل كباركود منتج عادي. */
    data object NotScale : ScaleParse

    /** بادئة الميزان صحيحة لكن رقم الفحص خاطئ: قراءة تالفة لا تُضاف للسلة. */
    data object BadCheckDigit : ScaleParse
}

/** تحليل باركود الميزان بدالة خالصة، وحساب الكمية بالميلي-وحدة بلا خطأ تقريب (نصف لأعلى مرة واحدة). */
object ScaleBarcodeParser {
    const val PREFIX_DIGITS = 2
    const val EAN13_LENGTH = 13

    private const val ODD_WEIGHT = 1
    private const val EVEN_WEIGHT = 3
    private const val CHECK_MODULUS = 10
    private const val MILLI = 1000L

    fun parse(
        barcode: String,
        config: ScaleBarcodeConfig = ScaleBarcodeConfig(),
    ): ScaleParse {
        val code = barcode.trim()
        val shaped = code.length == EAN13_LENGTH && code.all { it in '0'..'9' }
        val prefix = if (shaped) code.take(PREFIX_DIGITS).toInt() else -1
        return when {
            !shaped || prefix !in config.prefixFrom..config.prefixTo -> {
                ScaleParse.NotScale
            }

            !hasValidCheckDigit(code) -> {
                ScaleParse.BadCheckDigit
            }

            else -> {
                val pluEnd = PREFIX_DIGITS + config.pluDigits
                val value = code.substring(pluEnd, pluEnd + config.valueDigits).toLong()
                ScaleParse.Item(code.substring(PREFIX_DIGITS, pluEnd), config.valueKind, value)
            }
        }
    }

    /** رقم الفحص في EAN-13: الخانات الفردية بوزن 1 والزوجية بوزن 3 والمتمم لعشرة. يُفترض 13 رقماً. */
    fun hasValidCheckDigit(ean13: String): Boolean {
        val sum =
            (0 until EAN13_LENGTH - 1).sumOf { index ->
                (ean13[index] - '0') * (if (index % 2 == 0) ODD_WEIGHT else EVEN_WEIGHT)
            }
        val expected = (CHECK_MODULUS - sum % CHECK_MODULUS) % CHECK_MODULUS
        return expected == ean13[EAN13_LENGTH - 1] - '0'
    }

    /**
     * الكمية بالميلي-وحدة: للوزن هي القيمة نفسها (جرام)، ولسعر تُقسم القيمة على [unitPriceQirsh] لسعر الوحدة الكاملة.
     * سعر وحدة غير موجب يعطي صفراً فلا تُضاف كمية خاطئة.
     */
    fun quantityMilli(
        item: ScaleParse.Item,
        unitPriceQirsh: Long,
    ): Long =
        when (item.kind) {
            ScaleValueKind.WEIGHT -> item.value
            ScaleValueKind.PRICE -> if (unitPriceQirsh <= 0L) 0L else divideHalfUp(item.value * MILLI, unitPriceQirsh)
        }

    /** مطابقة رمز الميزان بالمخزَّن في المنتج متجاهلةً الأصفار البادئة من الجهتين. */
    fun pluMatches(
        scanned: String,
        stored: String,
    ): Boolean = normalizePlu(scanned) == normalizePlu(stored)

    /** رمز المنتج بلا أصفار بادئة (الصورة المخزَّنة في `products.scalePlu`)؛ كله أصفار يصير "0". */
    fun normalizePlu(plu: String): String = plu.trim().trimStart('0').ifEmpty { "0" }

    private fun divideHalfUp(
        numerator: Long,
        divisor: Long,
    ): Long {
        val two = BigInteger.valueOf(2L)
        val div = BigInteger.valueOf(divisor)
        return BigInteger
            .valueOf(numerator)
            .multiply(two)
            .add(div)
            .divide(div.multiply(two))
            .toLong()
    }
}
