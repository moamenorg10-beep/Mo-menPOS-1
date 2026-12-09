package com.moamen.pos.domain.pricing.engine

import java.math.BigInteger

/**
 * حساب صحيح بلا عائم لمحرك التسعير: كل المبالغ `Long` بالقرش، والكميات بالميلي-وحدة، والنسب بالأجزاء من عشرة آلاف.
 * الضرب يتم بـ [BigInteger] فلا يحدث فيض حتى مع كميات وأسعار كبيرة، والتقريب نصف لأعلى مرة واحدة في كل نتيجة.
 */
internal object PricingMath {
    const val MILLI = 1000L
    const val BASIS_POINTS = 10_000L

    private val TWO: BigInteger = BigInteger.valueOf(2L)

    /** `(a × b) ÷ divisor` بتقريب نصف لأعلى؛ أي معامل غير موجب يعطي صفراً. */
    fun mulDivHalfUp(
        a: Long,
        b: Long,
        divisor: Long,
    ): Long = mulDivHalfUp(a, b, 1L, divisor)

    /** `(a × b × c) ÷ divisor` بتقريب نصف لأعلى؛ أي معامل غير موجب يعطي صفراً. */
    fun mulDivHalfUp(
        a: Long,
        b: Long,
        c: Long,
        divisor: Long,
    ): Long {
        require(divisor > 0L) { "divisor must be positive" }
        if (a <= 0L || b <= 0L || c <= 0L) return 0L
        val numerator = BigInteger.valueOf(a).multiply(BigInteger.valueOf(b)).multiply(BigInteger.valueOf(c))
        val div = BigInteger.valueOf(divisor)
        // floor((2n + d) / 2d) == round-half-up(n / d)
        return numerator
            .multiply(TWO)
            .add(div)
            .divide(div.multiply(TWO))
            .toLong()
    }

    /** مبلغ كمية بسعر وحدة كاملة (1000 ميلي-وحدة). */
    fun amount(
        qtyMilli: Long,
        unitPrice: Long,
    ): Long = mulDivHalfUp(qtyMilli, unitPrice, MILLI)

    /** نسبة (أجزاء من عشرة آلاف) من مبلغ، والنسبة تُقيَّد بين 0 و100%. */
    fun percentOf(
        amount: Long,
        basisPoints: Long,
    ): Long = mulDivHalfUp(amount, basisPoints.coerceIn(0L, BASIS_POINTS), BASIS_POINTS)

    /**
     * يوزّع [total] على [weights] بالتناسب بطريقة أكبر باقٍ، فيتطابق مجموع الحصص مع [total] تماماً بلا فرق تقريب.
     * أوزان غير موجبة تأخذ صفراً، وعند التعادل في الباقي تسبق الحصة ذات الفهرس الأصغر (نتيجة حتمية).
     * الشرط: `total` لا يتجاوز مجموع الأوزان وإلا تجاوزت الحصص أوزانها.
     */
    fun allocate(
        total: Long,
        weights: List<Long>,
    ): List<Long> {
        val sum = weights.sumOf { it.coerceAtLeast(0L) }
        if (total <= 0L || sum <= 0L) return List(weights.size) { 0L }
        val sumBig = BigInteger.valueOf(sum)
        val shares = LongArray(weights.size)
        val remainders = LongArray(weights.size)
        weights.forEachIndexed { index, weight ->
            val parts = BigInteger.valueOf(total).multiply(BigInteger.valueOf(weight.coerceAtLeast(0L))).divideAndRemainder(sumBig)
            shares[index] = parts[0].toLong()
            remainders[index] = parts[1].toLong()
        }
        var left = total - shares.sum()
        val byRemainder = weights.indices.sortedWith(compareByDescending<Int> { remainders[it] }.thenBy { it })
        for (index in byRemainder) {
            if (left <= 0L) break
            shares[index] += 1L
            left--
        }
        return shares.toList()
    }
}
