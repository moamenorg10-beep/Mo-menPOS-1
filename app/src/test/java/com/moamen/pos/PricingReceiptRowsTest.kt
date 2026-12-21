package com.moamen.pos

import com.moamen.pos.domain.pricing.engine.CustomerDiscount
import com.moamen.pos.domain.pricing.engine.CustomerPricing
import com.moamen.pos.domain.pricing.engine.DiscountStacking
import com.moamen.pos.domain.pricing.engine.ManualDiscount
import com.moamen.pos.domain.pricing.engine.PriceEffect
import com.moamen.pos.domain.pricing.engine.PricingContext
import com.moamen.pos.domain.pricing.engine.PricingEngine
import com.moamen.pos.domain.pricing.engine.PricingLine
import com.moamen.pos.domain.pricing.engine.PricingReceiptRows
import com.moamen.pos.domain.pricing.engine.PricingTarget
import com.moamen.pos.domain.pricing.engine.Promotion
import com.moamen.pos.domain.pricing.engine.ReceiptPricingRow
import com.moamen.pos.domain.pricing.engine.ReceiptRowKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId

/** صفوف ملخص الإيصال (المرحلة 3، خطوة 8): الخصم الآلي منفصل عن اليدوي، والتقريب سطر مستقل. */
class PricingReceiptRowsTest {
    private val zone = ZoneId.of("Africa/Cairo")

    private fun promo(
        id: Long,
        product: Long,
        bp: Long,
    ) = Promotion(id, "p$id", PricingTarget.product(product), PriceEffect.PercentOff(bp))

    private fun line(
        id: Long,
        product: Long,
        unit: Long,
        manual: ManualDiscount? = null,
    ) = PricingLine(id, product, null, 1000L, unit, manual)

    private fun price(
        lines: List<PricingLine>,
        promotions: List<Promotion> = emptyList(),
        customer: CustomerPricing? = null,
        order: ManualDiscount? = null,
    ) = PricingEngine.price(lines, PricingContext(0L, zone, promotions, customer, DiscountStacking.ACCUMULATE, order))

    @Test
    fun aPlainInvoiceHasNoRows() {
        assertTrue(PricingReceiptRows.rows(price(listOf(line(1L, 1L, 1000L)))).isEmpty())
    }

    @Test
    fun promotionsAreListedByNameAndMergedAcrossLines() {
        val lines = listOf(line(1L, 1L, 1000L), line(2L, 1L, 2000L), line(3L, 2L, 1000L))
        val result = price(lines, listOf(promo(7L, 1L, 1000L), promo(3L, 2L, 5000L)))
        val rows = PricingReceiptRows.rows(result, mapOf(7L to "Weekend", 3L to "Half"))
        assertEquals(
            listOf(
                ReceiptPricingRow(ReceiptRowKind.PROMOTION, "Half", 500L),
                ReceiptPricingRow(ReceiptRowKind.PROMOTION, "Weekend", 300L),
            ),
            rows,
        )
    }

    @Test
    fun anUnknownPromotionNameStaysNullInsteadOfFailing() {
        val rows = PricingReceiptRows.rows(price(listOf(line(1L, 1L, 1000L)), listOf(promo(9L, 1L, 1000L))))
        assertEquals(ReceiptPricingRow(ReceiptRowKind.PROMOTION, null, 100L), rows.single())
    }

    @Test
    fun automaticDiscountsStayApartFromManualAndOrderDiscounts() {
        val customer = CustomerPricing(1L, discounts = listOf(CustomerDiscount(PricingTarget.product(1L), 1000L)))
        val result =
            price(
                listOf(line(1L, 1L, 10_000L, manual = ManualDiscount.Amount(500L))),
                listOf(promo(1L, 1L, 1000L)),
                customer,
                ManualDiscount.Amount(100L),
            )
        val rows = PricingReceiptRows.rows(result, mapOf(1L to "Offer"))
        assertEquals(
            listOf(
                ReceiptPricingRow(ReceiptRowKind.PROMOTION, "Offer", 1000L),
                ReceiptPricingRow(ReceiptRowKind.CUSTOMER_DISCOUNT, null, 900L),
                ReceiptPricingRow(ReceiptRowKind.MANUAL_DISCOUNT, null, 500L),
                ReceiptPricingRow(ReceiptRowKind.ORDER_DISCOUNT, null, 100L),
            ),
            rows,
        )
    }

    @Test
    fun roundingIsItsOwnLastRowWithItsSignAndZeroIsHidden() {
        val result = price(listOf(line(1L, 1L, 1000L)), listOf(promo(1L, 1L, 1000L)))
        val negative = PricingReceiptRows.rows(result, roundingAdjustment = -3L).last()
        assertEquals(ReceiptPricingRow(ReceiptRowKind.ROUNDING, null, -3L), negative)
        assertEquals(ReceiptRowKind.ROUNDING, PricingReceiptRows.rows(result, roundingAdjustment = 2L).last().kind)
        assertTrue(PricingReceiptRows.rows(result, roundingAdjustment = 0L).none { it.kind == ReceiptRowKind.ROUNDING })
    }

    @Test
    fun discountRowsAlwaysSumToTheEngineDiscountTotal() {
        val customer = CustomerPricing(1L, discounts = listOf(CustomerDiscount(PricingTarget.product(2L), 1500L)))
        val result =
            price(
                listOf(line(1L, 1L, 333L), line(2L, 2L, 777L, ManualDiscount.Percent(1000L)), line(3L, 3L, 1234L)),
                listOf(promo(1L, 1L, 1250L), promo(2L, 3L, 3333L)),
                customer,
                ManualDiscount.Percent(500L),
            )
        val discountRows = PricingReceiptRows.rows(result, roundingAdjustment = 7L).filter { it.kind != ReceiptRowKind.ROUNDING }
        assertEquals(result.discountTotal, discountRows.sumOf { it.amount })
    }
}
