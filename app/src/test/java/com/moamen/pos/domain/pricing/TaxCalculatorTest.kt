package com.moamen.pos.domain.pricing

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random

/**
 * أمثلة `docs/TAX_MODEL.md` كاملة كاختبارات، واختبار خصائص على مساواة المجاميع.
 * الأسعار بالقرش: 10000 = 100.00.
 */
class TaxCalculatorTest {
    private val vat14 = TaxRateSpec(1L, "VAT", TaxKinds.PERCENT, 1400L)
    private val vat5 = TaxRateSpec(2L, "REDUCED", TaxKinds.PERCENT, 500L)
    private val zero = TaxRateSpec(3L, "EXEMPT", TaxKinds.PERCENT, 0L)
    private val levy = TaxRateSpec(4L, "LEVY", TaxKinds.FIXED, 250L)

    private fun line(
        price: Long,
        qtyMilli: Long = 1000L,
        discount: Long = 0L,
        rate: TaxRateSpec = vat14,
        inclusive: Boolean = false,
    ) = TaxLineInput(
        grossAmount = TaxCalculator.mulDivRound(price, qtyMilli, 1000L),
        discountAmount = discount,
        quantityMilli = qtyMilli,
        rate = rate,
        priceIncludesTax = inclusive,
    )

    private fun calc(
        lines: List<TaxLineInput>,
        orderDiscount: Long = 0L,
        exempt: Boolean = false,
        mode: String = TaxRoundingModes.PER_INVOICE,
    ) = TaxCalculator.calculate(lines, orderDiscount, exempt, mode)

    // مثال 1: سعر غير شامل بنسبة واحدة (يطابق السلوك القديم)
    @Test
    fun exclusiveSingleRateMatchesLegacy() {
        val r = calc(listOf(line(10000L)))
        assertEquals(10000L, r.netTotal)
        assertEquals(1400L, r.taxTotal)
        assertEquals(11400L, r.total)
    }

    // مثال 2: سعر شامل: 11400 شامل 14% = 10000 صافي + 1400 ضريبة
    @Test
    fun inclusivePriceExtractsTax() {
        val r = calc(listOf(line(11400L, inclusive = true)))
        assertEquals(10000L, r.netTotal)
        assertEquals(1400L, r.taxTotal)
        assertEquals(11400L, r.total)
    }

    // مثال 3: نسب مختلطة في فاتورة واحدة + معفى
    @Test
    fun mixedRatesAndExemptItem() {
        val r = calc(listOf(line(10000L), line(20000L, rate = vat5), line(5000L, rate = zero)))
        assertEquals(35000L, r.netTotal)
        assertEquals(1400L + 1000L + 0L, r.taxTotal)
        assertEquals(3, r.breakdown.size)
        assertEquals(listOf(1400L, 1000L, 0L), r.breakdown.map { it.taxAmount })
    }

    // مثال 4: خصم الصنف قبل الضريبة
    @Test
    fun itemDiscountReducesTaxBase() {
        val r = calc(listOf(line(10000L, discount = 2000L)))
        assertEquals(8000L, r.netTotal)
        assertEquals(1120L, r.taxTotal)
    }

    // مثال 5: خصم الفاتورة يوزَّع على البنود بنسبة قيمتها ثم الضريبة
    @Test
    fun orderDiscountAllocatedProportionally() {
        val r = calc(listOf(line(10000L), line(30000L, rate = vat5)), orderDiscount = 4000L)
        assertEquals(listOf(1000L, 3000L), r.lines.map { it.orderDiscountShare })
        assertEquals(listOf(9000L, 27000L), r.lines.map { it.netAmount })
        assertEquals(listOf(1260L, 1350L), r.lines.map { it.taxAmount })
        assertEquals(36000L, r.netTotal)
        assertEquals(2610L, r.taxTotal)
    }

    // مثال 6: تقريب الفاتورة (مجموع كل نسبة) مقابل التقريب لكل بند
    @Test
    fun perInvoiceVsPerLineRounding() {
        // ثلاثة بنود 0.33 بنسبة 14%: لكل بند 4.62 قرش -> 5 قروش، ومجموعها 15؛ للفاتورة 99*14% = 13.86 -> 14
        val lines = List(3) { line(33L) }
        val perInvoice = calc(lines, mode = TaxRoundingModes.PER_INVOICE)
        val perLine = calc(lines, mode = TaxRoundingModes.PER_LINE)
        assertEquals(14L, perInvoice.taxTotal)
        assertEquals(15L, perLine.taxTotal)
        assertEquals(perInvoice.taxTotal, perInvoice.lines.sumOf { it.taxAmount })
        assertEquals(perLine.taxTotal, perLine.lines.sumOf { it.taxAmount })
    }

    // مثال 7: مبلغ ثابت للوحدة (يُضرب في الكمية ولا يتأثر بالخصم)
    @Test
    fun fixedAmountPerUnit() {
        val r = calc(listOf(line(10000L, qtyMilli = 3000L, rate = levy, discount = 1000L)))
        assertEquals(29000L, r.netTotal)
        assertEquals(750L, r.taxTotal)
    }

    // مثال 8: كمية كسرية بالميلي-وحدة (وزن)
    @Test
    fun fractionalQuantity() {
        val r = calc(listOf(line(8000L, qtyMilli = 1250L)))
        assertEquals(10000L, r.netTotal)
        assertEquals(1400L, r.taxTotal)
    }

    // مثال 9: إعفاء الفاتورة: السعر غير الشامل بلا ضريبة، والشامل يتحول إلى صافي
    @Test
    fun exemptInvoice() {
        val exclusive = calc(listOf(line(10000L)), exempt = true)
        assertEquals(10000L, exclusive.total)
        assertEquals(0L, exclusive.taxTotal)
        val inclusive = calc(listOf(line(11400L, inclusive = true)), exempt = true)
        assertEquals(10000L, inclusive.total)
        assertEquals(0L, inclusive.taxTotal)
        assertEquals(TaxRateSpec.NONE, inclusive.lines.single().rate)
    }

    // مثال 10: خصم يتجاوز السعر لا يعطي قيماً سالبة
    @Test
    fun discountBeyondPriceNeverNegative() {
        val r = calc(listOf(line(5000L, discount = 9000L)))
        assertEquals(0L, r.netTotal)
        assertEquals(0L, r.taxTotal)
        val r2 = calc(listOf(line(5000L)), orderDiscount = 999999L)
        assertEquals(0L, r2.total)
    }

    // مثال 11: سعر شامل مع خصم فاتورة
    @Test
    fun inclusiveWithOrderDiscount() {
        val r = calc(listOf(line(11400L, inclusive = true), line(5700L, inclusive = true, rate = vat5)), orderDiscount = 1000L)
        assertEquals(r.lines.sumOf { it.totalAmount }, 17100L - 1000L)
        assertEquals(r.taxTotal, r.lines.sumOf { it.taxAmount })
    }

    @Test
    fun allocateUsesLargestRemainderAndNeverNegative() {
        // 5 وحدات على 10 أوزان متساوية: التعادل للأحدث ترتيباً، فتذهب لآخر خمسة سطور ولا حصة سالبة
        val split = TaxCalculator.allocate(5L, List(10) { 1L })
        assertEquals(listOf(0L, 0L, 0L, 0L, 0L, 1L, 1L, 1L, 1L, 1L), split)
        assertEquals(5L, split.sum())
        assertTrue(split.all { it in 0L..1L })
        assertEquals(listOf(2L, 2L, 1L), TaxCalculator.allocate(5L, listOf(0L, 0L, 0L)).let { listOf(it[0], it[1], it[2]) })
        assertEquals(listOf(0L, 0L), TaxCalculator.allocate(0L, listOf(5L, 5L)))
    }

    @Test
    fun refundIsCumulativeAndExactAcrossPartialReturns() {
        // بند: صافي 10001 وضريبة 1400 لكمية 3000، يُرجَع على ثلاث دفعات
        var net = 0L
        var tax = 0L
        var returned = 0L
        repeat(3) {
            val share = TaxRefundCalculator.lineRefund(10001L, 1400L, 3000L, returned, 1000L)
            net += share.netAmount
            tax += share.taxAmount
            returned += 1000L
        }
        assertEquals(10001L, net)
        assertEquals(1400L, tax)
        assertEquals(TaxRefundShare(0L, 0L), TaxRefundCalculator.lineRefund(100L, 14L, 1000L, 1000L, 500L))
    }

    @Test
    fun refundUsesSnapshotNotCurrentRate() {
        // ضريبة البند 1400 وقت البيع؛ المرتجع الكامل يستردها كما هي بغض النظر عن أي نسبة جديدة
        val share = TaxRefundCalculator.lineRefund(10000L, 1400L, 2000L, 0L, 2000L)
        assertEquals(1400L, share.taxAmount)
        assertEquals(11400L, share.totalAmount)
    }

    @Test
    fun breakdownGroupsByRate() {
        val rows =
            TaxCalculator.breakdown(
                listOf(
                    TaxSnapshotLine("A", TaxKinds.PERCENT, 1400L, 100L, 14L),
                    TaxSnapshotLine("B", TaxKinds.PERCENT, 500L, 200L, 10L),
                    TaxSnapshotLine("A", TaxKinds.PERCENT, 1400L, 300L, 42L),
                ),
            )
        assertEquals(2, rows.size)
        assertEquals(400L, rows[0].netAmount)
        assertEquals(56L, rows[0].taxAmount)
    }

    @Test
    fun rateConversion() {
        assertEquals(1400L, TaxRateSpec.percentToBasisPoints(14.0))
        assertEquals(1410L, TaxRateSpec.percentToBasisPoints(14.1))
        assertEquals(0L, TaxRateSpec.percentToBasisPoints(Double.NaN))
        assertEquals(10000L, TaxRateSpec.percentToBasisPoints(250.0))
    }

    @Test
    fun catalogResolution() {
        val catalog = TaxCatalog(listOf(vat14, vat5), vat14)
        assertEquals(vat14, catalog.resolve(2L, multiRate = false))
        assertEquals(vat5, catalog.resolve(2L, multiRate = true))
        assertEquals(vat14, catalog.resolve(99L, multiRate = true))
        assertEquals(vat14, catalog.resolve(null, multiRate = true))
        val off = TaxContext(catalog, enabled = false, multiRate = true)
        assertEquals(TaxRateSpec.NONE, off.rateFor(2L))
        assertEquals(false, TaxContext(catalog, multiRate = false).includesTax(true))
        assertEquals(true, TaxContext(catalog, multiRate = true).includesTax(true))
    }

    /** خاصية: لكل تركيبة عشوائية، مجموع ضريبة البنود = ضريبة الفاتورة، والمجاميع متسقة، ولا قيم سالبة. */
    @Test
    fun propertyTotalsAlwaysEqual() {
        val random = Random(20261203L)
        val rates = listOf(vat14, vat5, zero, levy, TaxRateSpec(5L, "ODD", TaxKinds.PERCENT, 725L))
        repeat(4000) {
            val count = 1 + random.nextInt(8)
            val lines =
                List(count) {
                    val price = random.nextInt(200_000).toLong()
                    val qty = (1 + random.nextInt(9000)).toLong()
                    val gross = TaxCalculator.mulDivRound(price, qty, 1000L)
                    val discount = if (random.nextBoolean()) random.nextInt((gross + 1).toInt().coerceAtLeast(1)).toLong() else 0L
                    TaxLineInput(gross, discount, qty, rates[random.nextInt(rates.size)], random.nextBoolean())
                }
            val orderDiscount = if (random.nextBoolean()) random.nextInt(300_000).toLong() else 0L
            val exempt = random.nextInt(5) == 0
            val mode = if (random.nextBoolean()) TaxRoundingModes.PER_INVOICE else TaxRoundingModes.PER_LINE
            val r = TaxCalculator.calculate(lines, orderDiscount, exempt, mode)

            assertEquals(r.taxTotal, r.lines.sumOf { it.taxAmount })
            assertEquals(r.taxTotal, r.breakdown.sumOf { it.taxAmount })
            assertEquals(r.netTotal, r.breakdown.sumOf { it.netAmount })
            assertEquals(r.orderDiscount, r.lines.sumOf { it.orderDiscountShare })
            assertTrue(r.lines.all { it.netAmount >= 0L && it.taxAmount >= 0L && it.orderDiscountShare >= 0L })
            val afterDiscounts = lines.sumOf { (it.grossAmount - it.discountAmount).coerceAtLeast(0L) } - r.orderDiscount
            // غير شامل: الصافي = قيمة السطور بعد الخصم؛ الإجمالي = الصافي + الضريبة
            assertEquals(r.netTotal + r.taxTotal, r.total)
            if (lines.none { it.priceIncludesTax }) assertEquals(afterDiscounts, r.netTotal)
            // شامل بلا إعفاء: ما يدفعه العميل = قيمة السطور بعد الخصم (الضريبة مستخرجة منها لا مضافة)
            if (!exempt && lines.all { it.priceIncludesTax && it.rate.kind == TaxKinds.PERCENT }) assertEquals(afterDiscounts, r.total)
            if (exempt) assertEquals(0L, r.taxTotal)
        }
    }

    /** خاصية: بنسبة واحدة وغير شامل، أسلوب الفاتورة يطابق الحساب القديم round(taxable × rate). */
    @Test
    fun propertyLegacyEquivalenceSingleRate() {
        val random = Random(7L)
        repeat(2000) {
            val lines =
                List(1 + random.nextInt(6)) {
                    val gross = random.nextInt(100_000).toLong()
                    TaxLineInput(gross, 0L, 1000L, vat14, false)
                }
            val discount = random.nextInt(50_000).toLong()
            val taxable = (lines.sumOf { it.grossAmount } - discount).coerceAtLeast(0L)
            val legacyTax = PricingCalculator.calculateTax(taxable, 14.0)
            val r = TaxCalculator.calculate(lines, discount, false, TaxRoundingModes.PER_INVOICE)
            assertEquals(legacyTax, r.taxTotal)
            assertEquals(taxable + legacyTax, r.total)
        }
    }
}
