package com.moamen.pos

import com.moamen.pos.domain.pricing.engine.CustomerDiscount
import com.moamen.pos.domain.pricing.engine.CustomerPricing
import com.moamen.pos.domain.pricing.engine.DiscountStacking
import com.moamen.pos.domain.pricing.engine.ManualDiscount
import com.moamen.pos.domain.pricing.engine.PriceEffect
import com.moamen.pos.domain.pricing.engine.PriceListSnapshot
import com.moamen.pos.domain.pricing.engine.PricingContext
import com.moamen.pos.domain.pricing.engine.PricingEngine
import com.moamen.pos.domain.pricing.engine.PricingLine
import com.moamen.pos.domain.pricing.engine.PricingTarget
import com.moamen.pos.domain.pricing.engine.Promotion
import com.moamen.pos.domain.pricing.engine.PromotionSchedule
import com.moamen.pos.domain.pricing.engine.QuantityRule
import com.moamen.pos.domain.pricing.engine.ReasonKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.random.Random

/** أمثلة رقمية لمحرك التسعير (المرحلة 3): الترتيب الثابت للقواعد، وحدود التقريب، وتعدد الخصومات. */
class PricingEngineTest {
    private val cairo = ZoneId.of("Africa/Cairo")

    // الأربعاء 9 ديسمبر 2026
    private fun at(
        hour: Int,
        minute: Int = 0,
        day: Int = 9,
    ): Long = ZonedDateTime.of(2026, 12, day, hour, minute, 0, 0, cairo).toInstant().toEpochMilli()

    @Suppress("LongParameterList") // مساعد اختبار: كل معامل له قيمة افتراضية ليبقى كل اختبار قصيراً
    private fun line(
        id: Long = 1L,
        product: Long = 1L,
        category: Long? = null,
        qty: Long = 1000L,
        unit: Long = 1000L,
        manual: ManualDiscount? = null,
    ) = PricingLine(id, product, category, qty, unit, manual)

    private fun context(
        vararg promotions: Promotion,
        customer: CustomerPricing? = null,
        stacking: DiscountStacking = DiscountStacking.ACCUMULATE,
        order: ManualDiscount? = null,
    ) = PricingContext(at(10), cairo, promotions.toList(), customer, stacking, order)

    private fun percent(
        id: Long,
        target: PricingTarget,
        bp: Long,
        rule: QuantityRule? = null,
        schedule: PromotionSchedule = PromotionSchedule.ALWAYS,
    ) = Promotion(id, "p$id", target, PriceEffect.PercentOff(bp), schedule, rule)

    private fun priceOne(
        line: PricingLine,
        context: PricingContext,
    ) = PricingEngine.price(listOf(line), context).lines.single()

    @Test
    fun plainLineHasNoDiscountAndNoReasons() {
        val priced = priceOne(line(qty = 1500L, unit = 1000L), context())
        assertEquals(1500L, priced.grossAmount)
        assertEquals(1500L, priced.netAmount)
        assertTrue(priced.reasons.isEmpty())
    }

    @Test
    fun grossRoundsHalfUpOncePerLine() {
        assertEquals(416L, priceOne(line(qty = 333L, unit = 1250L), context()).grossAmount)
        assertEquals(1L, priceOne(line(qty = 1L, unit = 500L), context()).grossAmount)
        assertEquals(0L, priceOne(line(qty = 1L, unit = 499L), context()).grossAmount)
    }

    @Test
    fun percentPromotionTakesItsShareOfTheLine() {
        val promo = percent(1L, PricingTarget.product(1L), 1000L)
        val priced = priceOne(line(qty = 2000L, unit = 1000L), context(promo))
        assertEquals(200L, priced.discounts.promotion)
        assertEquals(1800L, priced.netAmount)
        assertEquals(ReasonKind.PROMOTION, priced.reasons.single().kind)
    }

    @Test
    fun fixedUnitPricePromotionDiscountsOnlyTheDifference() {
        val promo = Promotion(1L, "fixed", PricingTarget.product(1L), PriceEffect.FixedUnitPrice(800L))
        assertEquals(500L, priceOne(line(qty = 2500L, unit = 1000L), context(promo)).discounts.promotion)
        val above = Promotion(2L, "above", PricingTarget.product(1L), PriceEffect.FixedUnitPrice(1200L))
        assertEquals(0L, priceOne(line(), context(above)).discounts.promotion)
    }

    @Test
    fun productPromotionBeatsCategoryPromotionEvenWhenSmaller() {
        val product = percent(1L, PricingTarget.product(1L), 500L)
        val category = percent(2L, PricingTarget.category(9L), 3000L)
        val priced = priceOne(line(category = 9L, unit = 10_000L), context(product, category))
        assertEquals(500L, priced.discounts.promotion)
        assertEquals(1L, priced.reasons.single().refId)
    }

    @Test
    fun categoryPromotionAppliesWhenTheProductPromotionDoesNotQualify() {
        val product = percent(1L, PricingTarget.product(1L), 500L, rule = QuantityRule.AllUnits(5000L))
        val category = percent(2L, PricingTarget.category(9L), 3000L)
        val priced = priceOne(line(category = 9L, unit = 10_000L), context(product, category))
        assertEquals(3000L, priced.discounts.promotion)
    }

    @Test
    fun strongestWinsInTheSameLevelAndTiesGoToTheLowestId() {
        val ten = percent(5L, PricingTarget.category(9L), 1000L)
        val twenty = percent(7L, PricingTarget.category(9L), 2000L)
        assertEquals(2000L, priceOne(line(category = 9L, unit = 10_000L), context(ten, twenty)).discounts.promotion)
        val tieHigh = percent(8L, PricingTarget.category(9L), 1000L)
        val tieLow = percent(3L, PricingTarget.category(9L), 1000L)
        assertEquals(3L, priceOne(line(category = 9L, unit = 10_000L), context(tieHigh, tieLow)).reasons.single().refId)
    }

    @Test
    fun allUnitsRuleNeedsTheMinimumQuantity() {
        val promo = percent(1L, PricingTarget.product(1L), 1000L, rule = QuantityRule.AllUnits(3000L))
        assertEquals(0L, priceOne(line(qty = 2999L, unit = 1000L), context(promo)).discounts.promotion)
        assertEquals(300L, priceOne(line(qty = 3000L, unit = 1000L), context(promo)).discounts.promotion)
    }

    @Test
    fun buyTwoGetTheThirdFreeDiscountsWholeGroupsOnly() {
        val promo = percent(1L, PricingTarget.product(1L), 10_000L, rule = QuantityRule.NextUnits(2000L, 1000L))
        val ctx = context(promo)
        assertEquals(0L, priceOne(line(qty = 2500L, unit = 900L), ctx).discounts.promotion)
        assertEquals(900L, priceOne(line(qty = 3000L, unit = 900L), ctx).discounts.promotion)
        assertEquals(900L, priceOne(line(qty = 5999L, unit = 900L), ctx).discounts.promotion)
        assertEquals(1800L, priceOne(line(qty = 6000L, unit = 900L), ctx).discounts.promotion)
    }

    @Test
    fun quantityOfferIsRecomputedFromTheCurrentCartEveryTime() {
        val promo = percent(1L, PricingTarget.product(1L), 10_000L, rule = QuantityRule.NextUnits(2000L, 1000L))
        val ctx = context(promo)
        assertEquals(900L, priceOne(line(qty = 3000L, unit = 900L), ctx).discounts.promotion)
        assertEquals(0L, priceOne(line(qty = 2000L, unit = 900L), ctx).discounts.promotion)
    }

    @Test
    fun promotionOutsideItsScheduleIsIgnored() {
        val morning = PromotionSchedule(dailyStartMinute = 8 * 60, dailyEndMinute = 12 * 60)
        val evening = PromotionSchedule(dailyStartMinute = 18 * 60, dailyEndMinute = 22 * 60)
        val active = percent(1L, PricingTarget.product(1L), 1000L, schedule = morning)
        val inactive = percent(2L, PricingTarget.product(1L), 5000L, schedule = evening)
        assertEquals(100L, priceOne(line(), context(active, inactive)).discounts.promotion)
    }

    @Test
    fun priceListReplacesTheBasePriceAndCanBlockPromotions() {
        val promo = percent(1L, PricingTarget.product(1L), 1000L)
        val blocked = CustomerPricing(1L, PriceListSnapshot(5L, mapOf(1L to 800L), allowPromotions = false))
        val pricedBlocked = priceOne(line(unit = 1000L), context(promo, customer = blocked))
        assertEquals(800L, pricedBlocked.grossAmount)
        assertEquals(0L, pricedBlocked.discounts.total)
        assertEquals(ReasonKind.PRICE_LIST, pricedBlocked.reasons.single().kind)
        assertEquals(200L, pricedBlocked.reasons.single().amount)
        val allowed = CustomerPricing(1L, PriceListSnapshot(5L, mapOf(1L to 800L), allowPromotions = true))
        assertEquals(80L, priceOne(line(unit = 1000L), context(promo, customer = allowed)).discounts.promotion)
    }

    @Test
    fun priceListWithoutThisProductLeavesTheBasePriceAndPromotions() {
        val promo = percent(1L, PricingTarget.product(1L), 1000L)
        val customer = CustomerPricing(1L, PriceListSnapshot(5L, mapOf(2L to 1L), allowPromotions = false))
        val priced = priceOne(line(unit = 1000L), context(promo, customer = customer))
        assertEquals(1000L, priced.grossAmount)
        assertEquals(100L, priced.discounts.promotion)
    }

    @Test
    fun customerProductDiscountBeatsTheCategoryDiscount() {
        val customer =
            CustomerPricing(
                1L,
                discounts =
                    listOf(
                        CustomerDiscount(PricingTarget.product(1L), 500L),
                        CustomerDiscount(PricingTarget.category(9L), 2000L),
                    ),
            )
        val priced = priceOne(line(category = 9L, unit = 10_000L), context(customer = customer))
        assertEquals(500L, priced.discounts.customer)
        assertEquals(ReasonKind.CUSTOMER_DISCOUNT, priced.reasons.single().kind)
    }

    @Test
    fun accumulateStacksTheCustomerDiscountOnTheRemainder() {
        val promo = percent(1L, PricingTarget.product(1L), 1000L)
        val customer = CustomerPricing(1L, discounts = listOf(CustomerDiscount(PricingTarget.product(1L), 2000L)))
        val priced = priceOne(line(unit = 10_000L), context(promo, customer = customer))
        assertEquals(1000L, priced.discounts.promotion)
        assertEquals(1800L, priced.discounts.customer)
        assertEquals(7200L, priced.netAmount)
    }

    @Test
    fun bestOnlyKeepsTheLargerAutomaticDiscountAndTiesFavourThePromotion() {
        val promo = percent(1L, PricingTarget.product(1L), 1000L)
        val bigger = CustomerPricing(1L, discounts = listOf(CustomerDiscount(PricingTarget.product(1L), 2000L)))
        val larger = priceOne(line(unit = 10_000L), context(promo, customer = bigger, stacking = DiscountStacking.BEST_ONLY))
        assertEquals(0L, larger.discounts.promotion)
        assertEquals(2000L, larger.discounts.customer)
        val same = CustomerPricing(1L, discounts = listOf(CustomerDiscount(PricingTarget.product(1L), 1000L)))
        val tie = priceOne(line(unit = 10_000L), context(promo, customer = same, stacking = DiscountStacking.BEST_ONLY))
        assertEquals(1000L, tie.discounts.promotion)
        assertEquals(0L, tie.discounts.customer)
    }

    @Test
    fun manualDiscountComesAfterAutomaticOnesAndNeverExceedsTheRemainder() {
        val promo = percent(1L, PricingTarget.product(1L), 1000L)
        val percentManual = priceOne(line(unit = 10_000L, manual = ManualDiscount.Percent(1000L)), context(promo))
        assertEquals(900L, percentManual.discounts.manual)
        val hugeAmount = priceOne(line(unit = 10_000L, manual = ManualDiscount.Amount(99_999L)), context(promo))
        assertEquals(9000L, hugeAmount.discounts.manual)
        assertEquals(0L, hugeAmount.netAmount)
    }

    @Test
    fun orderDiscountIsSplitExactlyAcrossLines() {
        val lines = listOf(line(1L, 1L, unit = 333L), line(2L, 2L, unit = 333L), line(3L, 3L, unit = 334L))
        val result = PricingEngine.price(lines, context(order = ManualDiscount.Amount(100L)))
        assertEquals(100L, result.lines.sumOf { it.discounts.order })
        assertEquals(900L, result.netTotal)
        assertTrue(result.lines.all { it.netAmount >= 0L })
        assertTrue(result.lines.all { it.reasons.any { r -> r.kind == ReasonKind.ORDER } })
    }

    @Test
    fun percentOrderDiscountUsesTheTotalAfterLineDiscounts() {
        val promo = percent(1L, PricingTarget.product(1L), 1000L)
        val lines = listOf(line(1L, 1L, unit = 1000L), line(2L, 2L, unit = 1000L))
        val result = PricingEngine.price(lines, context(promo, order = ManualDiscount.Percent(1000L)))
        // الصافي قبل خصم الفاتورة 900 + 1000 = 1900، وعشرته 190
        assertEquals(190L, result.lines.sumOf { it.discounts.order })
        assertEquals(1710L, result.netTotal)
    }

    @Test
    fun orderDiscountAmountNeverExceedsTheInvoice() {
        val result = PricingEngine.price(listOf(line(unit = 500L)), context(order = ManualDiscount.Amount(99_999L)))
        assertEquals(
            500L,
            result.lines
                .single()
                .discounts.order,
        )
        assertEquals(0L, result.netTotal)
    }

    @Test
    fun sameInputsAlwaysGiveTheSameResult() {
        val promo = percent(1L, PricingTarget.product(1L), 1250L, rule = QuantityRule.NextUnits(2000L, 1000L))
        val lines = listOf(line(1L, 1L, qty = 7000L, unit = 777L), line(2L, 2L, qty = 1234L, unit = 4321L))
        val ctx = context(promo, order = ManualDiscount.Percent(333L))
        assertEquals(PricingEngine.price(lines, ctx), PricingEngine.price(lines, ctx))
    }

    @Test
    fun randomizedInvariantsHoldForAnyCombination() {
        val random = Random(20261209)
        repeat(300) {
            val promos =
                List(random.nextInt(0, 4)) { i ->
                    val rule =
                        when (random.nextInt(3)) {
                            0 -> null
                            1 -> QuantityRule.AllUnits(random.nextLong(0, 4000))
                            else -> QuantityRule.NextUnits(random.nextLong(0, 3000), random.nextLong(0, 2000))
                        }
                    val effect =
                        if (random.nextBoolean()) {
                            PriceEffect.PercentOff(random.nextLong(0, 12_000))
                        } else {
                            PriceEffect.FixedUnitPrice(random.nextLong(0, 3000))
                        }
                    val target =
                        if (random.nextBoolean()) {
                            PricingTarget.product(random.nextLong(1, 4))
                        } else {
                            PricingTarget.category(random.nextLong(1, 3))
                        }
                    Promotion(i + 1L, "r$i", target, effect, PromotionSchedule.ALWAYS, rule)
                }
            val lines =
                List(random.nextInt(1, 6)) { i ->
                    val manual = if (random.nextBoolean()) ManualDiscount.Percent(random.nextLong(0, 12_000)) else null
                    val product = random.nextLong(1, 4)
                    val category = random.nextLong(1, 3)
                    PricingLine(i + 1L, product, category, random.nextLong(1, 9000), random.nextLong(0, 5000), manual)
                }
            val customer = CustomerPricing(1L, discounts = listOf(CustomerDiscount(PricingTarget.category(1L), random.nextLong(0, 12_000))))
            val mode = if (random.nextBoolean()) DiscountStacking.ACCUMULATE else DiscountStacking.BEST_ONLY
            val order = ManualDiscount.Amount(random.nextLong(0, 20_000))
            val result = PricingEngine.price(lines, PricingContext(at(10), cairo, promos, customer, mode, order))
            assertTrue(result.lines.all { it.netAmount >= 0L && it.discounts.total <= it.grossAmount })
            assertEquals(result.grossTotal - result.discountTotal, result.netTotal)
        }
    }

    @Test
    fun theDefaultContextAppliesOnlyTheLargestAutomaticDiscount() {
        val promo = percent(1L, PricingTarget.product(1L), 1000L)
        val customer = CustomerPricing(1L, discounts = listOf(CustomerDiscount(PricingTarget.product(1L), 2000L)))
        val priced = priceOne(line(unit = 10_000L), PricingContext(at(10), cairo, listOf(promo), customer))
        assertEquals(0L, priced.discounts.promotion)
        assertEquals(2000L, priced.discounts.customer)
        assertEquals(8000L, priced.netAmount)
    }

    @Test
    fun quantityOfferCombinesDifferentPricesAndDiscountsTheCheapestUnit() {
        val offer = percent(1, PricingTarget.product(1), 10_000, QuantityRule.NextUnits(2000, 1000))
        val lines = listOf(line(id = 1, qty = 2000, unit = 5000), line(id = 2, unit = 3000))
        val priced = PricingEngine.price(lines, context(offer)).lines
        assertEquals(listOf(0L, 3000L), priced.map { it.discounts.promotion })
    }

    @Test
    fun fixedPriceOfferStillChargesTheAddons() {
        val offer = Promotion(1, "p", PricingTarget.category(7), PriceEffect.FixedUnitPrice(4000))
        val withAddons = line(category = 7, unit = 8000).copy(addonsUnitPrice = 2000)
        assertEquals(6000L, priceOne(withAddons, context(offer)).netAmount)
    }

    @Test
    fun percentOfferDoesNotDiscountTheAddons() {
        val promo = percent(1L, PricingTarget.product(1L), 5000L)
        val withAddons = line(unit = 10_000L).copy(addonsUnitPrice = 2000L)
        assertEquals(4000L, priceOne(withAddons, context(promo)).discounts.promotion)
    }

    @Test
    fun freeUnitOfferStillChargesItsAddons() {
        val promo = percent(1L, PricingTarget.product(1L), 10_000L, rule = QuantityRule.NextUnits(2000L, 1000L))
        val withAddons = line(qty = 3000L, unit = 10_000L).copy(addonsUnitPrice = 2000L)
        val priced = priceOne(withAddons, context(promo))
        assertEquals(8000L, priced.discounts.promotion)
        assertEquals(22_000L, priced.netAmount)
    }
}
