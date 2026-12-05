package com.moamen.pos.domain.pricing

import java.math.BigInteger

/**
 * محرك الضريبة الخالص: يحسب الفاتورة كلها (خصم السطر ← حصة خصم الفاتورة ← الضريبة) بأعداد صحيحة فقط.
 *
 * الضمانات (مفروضة بالاختبارات، وتفاصيلها في `docs/TAX_MODEL.md`):
 * - مجموع ضريبة السطور = ضريبة الفاتورة بالقرش في كل التركيبات (شامل/غير شامل، خصم، نسب متعددة، أي أسلوب تقريب).
 * - مجموع حصص خصم الفاتورة على السطور = الخصم بالقرش، وحصة أي سطر لا تتجاوز قيمته.
 * - الدالة خالصة: نفس المدخلات تعطي دائماً نفس الناتج.
 */
object TaxCalculator {
    private const val BP_BASE = 10_000L
    private const val MILLI = 1_000L

    fun calculate(
        lines: List<TaxLineInput>,
        orderDiscount: Long,
        exempt: Boolean,
        roundingMode: String,
    ): TaxInvoiceResult {
        val afterItemDiscount = lines.map { (it.grossAmount - it.discountAmount).coerceAtLeast(0L) }
        val discount = orderDiscount.coerceIn(0L, afterItemDiscount.sum())
        val shares = allocate(discount, afterItemDiscount)
        val values = afterItemDiscount.indices.map { (afterItemDiscount[it] - shares[it]).coerceAtLeast(0L) }

        val taxes = computeTaxes(lines, values, TaxRoundingModes.normalize(roundingMode))
        val results =
            lines.indices.map { i ->
                val line = lines[i]
                val embedded = line.priceIncludesTax
                val charged = if (exempt) 0L else taxes[i]
                TaxLineResult(
                    grossAmount = line.grossAmount,
                    discountAmount = line.discountAmount,
                    orderDiscountShare = shares[i],
                    netAmount = if (embedded) values[i] - taxes[i] else values[i],
                    taxAmount = charged,
                    rate = if (exempt) TaxRateSpec.NONE else line.rate,
                    priceIncludesTax = embedded,
                )
            }
        return TaxInvoiceResult(
            lines = results,
            itemsGross = lines.sumOf { it.grossAmount },
            itemDiscounts = lines.sumOf { it.discountAmount },
            orderDiscount = discount,
            netTotal = results.sumOf { it.netAmount },
            taxTotal = results.sumOf { it.taxAmount },
            breakdown =
                breakdown(
                    results.map { TaxSnapshotLine(it.rate.name, it.rate.kind, it.rate.value, it.netAmount, it.taxAmount) },
                ),
        )
    }

    /** ضريبة كل سطر (قبل الإعفاء) بحسب أسلوب التقريب. النسبة تتبع الأسلوب، والمبلغ الثابت دائماً لكل سطر. */
    private fun computeTaxes(
        lines: List<TaxLineInput>,
        values: List<Long>,
        roundingMode: String,
    ): List<Long> {
        val taxes = LongArray(lines.size)
        val percentGroups = LinkedHashMap<Pair<Long, Boolean>, MutableList<Int>>()
        for (i in lines.indices) {
            val line = lines[i]
            if (values[i] <= 0L) continue
            when {
                line.rate.isZero -> Unit
                line.rate.kind == TaxKinds.FIXED -> taxes[i] = fixedTax(line, values[i])
                roundingMode == TaxRoundingModes.PER_LINE -> taxes[i] = percentTax(values[i], line.rate.value, line.priceIncludesTax)
                else -> percentGroups.getOrPut(line.rate.value to line.priceIncludesTax) { mutableListOf() }.add(i)
            }
        }
        for ((key, indexes) in percentGroups) {
            val groupValue = indexes.sumOf { values[it] }
            val groupTax = percentTax(groupValue, key.first, key.second)
            val split = allocate(groupTax, indexes.map { values[it] })
            indexes.forEachIndexed { n, i -> taxes[i] = split[n] }
        }
        return taxes.toList()
    }

    /** ضريبة نسبة على قيمة: غير شامل = قيمة × النسبة، وشامل = القيمة − القيمة ÷ (1 + النسبة). */
    internal fun percentTax(
        value: Long,
        basisPoints: Long,
        inclusive: Boolean,
    ): Long {
        if (value <= 0L || basisPoints <= 0L) return 0L
        return if (inclusive) {
            value - mulDivRound(value, BP_BASE, BP_BASE + basisPoints)
        } else {
            mulDivRound(value, basisPoints, BP_BASE)
        }
    }

    /** مبلغ ثابت للوحدة: قرش × الكمية ÷ 1000 (مقرّب). في السعر الشامل لا تتجاوز الضريبة قيمة السطر. */
    private fun fixedTax(
        line: TaxLineInput,
        value: Long,
    ): Long {
        val tax = mulDivRound(line.rate.value, line.quantityMilli.coerceAtLeast(0L), MILLI)
        return if (line.priceIncludesTax) minOf(tax, value) else tax
    }

    /**
     * توزيع [total] على [weights] بطريقة أكبر باقٍ: الأرضية لكل سطر ثم الوحدات المتبقية للأكبر باقياً
     * (وعند التساوي للأحدث ترتيباً). المجموع يساوي [total] تماماً، وكل حصة بين أرضيتها وسقفها فلا تكون سالبة.
     * أوزان مجموعها صفر توزَّع بالتساوي.
     */
    internal fun allocate(
        total: Long,
        weights: List<Long>,
    ): List<Long> {
        val clean = weights.map { it.coerceAtLeast(0L) }
        return when {
            clean.isEmpty() -> emptyList()
            total <= 0L -> clean.map { 0L }
            clean.all { it == 0L } -> evenSplit(total, clean.size)
            else -> proportionalSplit(total, clean)
        }
    }

    private fun evenSplit(
        total: Long,
        count: Int,
    ): List<Long> {
        val base = total / count
        val extra = (total % count).toInt()
        return (0 until count).map { base + if (it < extra) 1L else 0L }
    }

    private fun proportionalSplit(
        total: Long,
        weights: List<Long>,
    ): List<Long> {
        val sum = weights.fold(BigInteger.ZERO) { acc, w -> acc + BigInteger.valueOf(w) }
        val bigTotal = BigInteger.valueOf(total)
        val floors = LongArray(weights.size)
        val remainders = Array<BigInteger>(weights.size) { BigInteger.ZERO }
        var allocated = 0L
        weights.forEachIndexed { i, w ->
            val parts = (bigTotal * BigInteger.valueOf(w)).divideAndRemainder(sum)
            floors[i] = parts[0].toLong()
            remainders[i] = parts[1]
            allocated += floors[i]
        }
        val order =
            weights.indices.sortedWith(
                Comparator { a, b ->
                    val byRemainder = remainders[b].compareTo(remainders[a])
                    if (byRemainder != 0) byRemainder else b.compareTo(a)
                },
            )
        var leftover = total - allocated
        for (i in order) {
            if (leftover <= 0L) break
            floors[i] += 1L
            leftover -= 1L
        }
        return floors.toList()
    }

    /** (a × b) ÷ c بتقريب نصف لأعلى لأعداد غير سالبة، بلا فيض. */
    internal fun mulDivRound(
        a: Long,
        b: Long,
        c: Long,
    ): Long {
        if (a <= 0L || b <= 0L || c <= 0L) return 0L
        val product = BigInteger.valueOf(a) * BigInteger.valueOf(b)
        val half = BigInteger.valueOf(c).shiftRight(1)
        return ((product + half) / BigInteger.valueOf(c)).toLong()
    }

    /** يجمع لقطات السطور حسب (الاسم، النوع، القيمة) بترتيب أول ظهور. */
    fun breakdown(lines: Iterable<TaxSnapshotLine>): List<TaxBreakdownRow> {
        val groups = LinkedHashMap<Triple<String, String, Long>, LongArray>()
        for (line in lines) {
            val acc = groups.getOrPut(Triple(line.name, line.kind, line.value)) { LongArray(2) }
            acc[0] += line.netAmount
            acc[1] += line.taxAmount
        }
        return groups.map { (key, acc) -> TaxBreakdownRow(key.first, key.second, key.third, acc[0], acc[1]) }
    }
}
