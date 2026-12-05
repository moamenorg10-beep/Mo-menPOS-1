package com.moamen.pos.domain.pricing

import com.moamen.pos.data.model.CartItem
import com.moamen.pos.data.model.DiscountType
import com.moamen.pos.data.model.Product
import com.moamen.pos.util.Money
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** CartPricing هو مصدر إجمالي السلة الوحيد: يطابق الحساب القديم عند نسبة واحدة ويطبّق النسب المتعددة والإعفاء. */
class CartPricingTest {
    private val vat = TaxRateSpec(1L, "VAT", TaxKinds.PERCENT, 1400L)
    private val reduced = TaxRateSpec(2L, "REDUCED", TaxKinds.PERCENT, 500L)
    private val catalog = TaxCatalog(listOf(vat, reduced), vat)

    private fun item(
        price: Long,
        qtyMilli: Long = 1000L,
        taxRateId: Long? = null,
        includes: Boolean = false,
    ) = CartItem(Product(name = "p$price", price = price, taxRateId = taxRateId, priceIncludesTax = includes), quantity = qtyMilli)

    @Test
    fun singleRateMatchesLegacyFormulaToTheQirsh() {
        val cart = listOf(item(10000L), item(5050L, 1500L), item(333L, 3000L))
        val itemsSubtotal = cart.sumOf { it.subtotal }
        for (pct in listOf(0.0, 5.0, 10.0)) {
            val discount = Money.percentageDiscount(itemsSubtotal, pct)
            val taxable = itemsSubtotal - discount
            val legacyTax = Money.calculateTax(taxable, 14.0)
            val totals =
                CartPricing.price(cart, DiscountType.PERCENTAGE, pct, 1500L, TaxContext(TaxCatalog.singleRate(14.0)))
            assertEquals(legacyTax, totals.taxAmount)
            assertEquals(taxable + legacyTax + 1500L, totals.total)
            assertEquals(discount, totals.orderDiscount)
            assertEquals(totals.taxAmount, totals.invoice.lines.sumOf { it.taxAmount })
        }
    }

    @Test
    fun productRatesAndInclusivePricesAreIgnoredWhenMultiRateIsOff() {
        val cart = listOf(item(10000L, taxRateId = 2L, includes = true))
        val off = CartPricing.price(cart, DiscountType.NONE, 0.0, 0L, TaxContext(catalog, multiRate = false))
        assertEquals(1400L, off.taxAmount)
        assertEquals(11400L, off.total)
    }

    @Test
    fun multiRateUsesProductRateAndInclusivePrice() {
        val cart = listOf(item(10000L), item(20000L, taxRateId = 2L), item(11400L, includes = true))
        val totals = CartPricing.price(cart, DiscountType.NONE, 0.0, 0L, TaxContext(catalog, multiRate = true))
        // 14% على 10000 = 1400، و5% على 20000 = 1000، والشامل 11400 يستخرج منه 1400
        assertEquals(3800L, totals.taxAmount)
        assertEquals(43800L, totals.total)
        assertEquals(totals.total, totals.invoice.lines.sumOf { it.totalAmount } + totals.deliveryFee)
    }

    @Test
    fun exemptionRemovesTaxAndInclusivePriceDropsToNet() {
        val cart = listOf(item(10000L), item(11400L, includes = true))
        val totals = CartPricing.price(cart, DiscountType.NONE, 0.0, 700L, TaxContext(catalog, multiRate = true, exempt = true))
        assertEquals(0L, totals.taxAmount)
        assertEquals(10000L + 10000L + 700L, totals.total)
        assertTrue(totals.invoice.lines.all { it.rate == TaxRateSpec.NONE })
    }

    @Test
    fun disabledTaxGivesZeroTax() {
        val disabled = TaxContext(catalog, enabled = false, multiRate = true)
        val totals = CartPricing.price(listOf(item(10000L)), DiscountType.NONE, 0.0, 0L, disabled)
        assertEquals(0L, totals.taxAmount)
        assertEquals(10000L, totals.total)
    }

    @Test
    fun deliveryIsOutsideTaxAndOrderDiscountIsCappedAtItems() {
        val totals = CartPricing.price(listOf(item(10000L)), DiscountType.FIXED, 500.0, 2500L, TaxContext(catalog))
        assertEquals(10000L, totals.orderDiscount)
        assertEquals(0L, totals.taxAmount)
        assertEquals(2500L, totals.total)
    }
}
