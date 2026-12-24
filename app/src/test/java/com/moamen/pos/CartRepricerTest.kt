package com.moamen.pos

import com.moamen.pos.data.model.AutoPricing
import com.moamen.pos.data.model.CartItem
import com.moamen.pos.data.model.DiscountType
import com.moamen.pos.data.model.Product
import com.moamen.pos.data.model.ProductVariant
import com.moamen.pos.data.model.PromotionEntity
import com.moamen.pos.data.model.PromotionItemEntity
import com.moamen.pos.data.model.PromotionQuantityModes
import com.moamen.pos.data.model.SavedPricing
import com.moamen.pos.data.pricing.CartRepricer
import com.moamen.pos.data.pricing.PricingRules
import com.moamen.pos.data.pricing.RepriceContext
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.ZoneId

class CartRepricerTest {
    private val rules =
        PricingRules(
            promotions = listOf(PromotionEntity(id = 1, name = "p")),
            promotionItems = listOf(PromotionItemEntity(promotionId = 1, productId = 5, effectValue = 1000)),
        )
    private val item =
        CartItem(
            product = Product(id = 5, name = "x", price = 10_000),
            quantity = 2000,
            itemDiscountType = DiscountType.PERCENTAGE,
            itemDiscountValue = 50.0,
        )

    private fun at(wholesale: Boolean = false) = RepriceContext(null, 0L, ZoneId.of("UTC"), wholesale)

    private fun reprice(cart: List<CartItem>) = CartRepricer.reprice(cart, rules, at())

    @Test
    fun manualDiscountAppliesAfterPromotionAndRepricingIsStable() {
        val once = reprice(listOf(item))
        // 20000 - عرض 2000 = 18000، ثم 50% يدوي = 9000
        assertEquals(9_000L, once.single().subtotal)
        assertEquals(2_000L, once.single().toOrderItem(1).promotionDiscountAmount)
        assertEquals(once, reprice(once))
    }

    @Test
    fun savedOfferStaysOnlyWhileItsQuantityConditionHolds() {
        // «اشترِ 2 والثالث مجاناً» حُفظ على 3 وحدات ثم انتهى العرض
        val rule = "PERCENT;10000;NEXT;2000:1000"
        val saved = SavedPricing(3000, 3_000, 1L, "p", rule, 3_000, 0, null, 0)
        val item =
            CartItem(
                product = Product(id = 5, name = "x", price = 4_000),
                quantity = 3000,
                auto = AutoPricing(listUnitPrice = 3_000, saved = saved),
            )

        fun edited(quantity: Long) = CartRepricer.reprice(listOf(item.copy(quantity = quantity)), PricingRules(), at()).single()

        assertEquals(6_000L, edited(3000).subtotal)
        assertEquals(6_000L, edited(2000).subtotal)
        assertEquals(0L, edited(2000).auto.promotionDiscount)
        assertEquals(12_000L, edited(6000).subtotal)
    }

    @Test
    fun quantityOfferCountsTheSameItemAcrossLines() {
        val offer =
            PricingRules(
                promotions = listOf(PromotionEntity(id = 1, name = "p")),
                promotionItems =
                    listOf(
                        PromotionItemEntity(
                            promotionId = 1,
                            productId = 5,
                            effectValue = 10_000,
                            quantityMode = PromotionQuantityModes.NEXT_UNITS,
                            buyQtyMilli = 2000,
                            getQtyMilli = 1000,
                        ),
                    ),
            )
        val product = Product(id = 5, name = "x", price = 3_000)
        val cart = listOf(CartItem(product = product, quantity = 2000), CartItem(product = product, quantity = 1000))
        val priced = CartRepricer.reprice(cart, offer, at())
        assertEquals(6_000L, priced.sumOf { it.subtotal })
    }

    @Test
    fun wholesaleUsesTheProductWholesalePriceOnlyWhenOn() {
        val cart = listOf(CartItem(product = Product(id = 7, name = "y", price = 5_000, wholesalePrice = 4_000), quantity = 1000))

        fun total(on: Boolean) = CartRepricer.reprice(cart, PricingRules(), at(on)).single().subtotal

        assertEquals(4_000L, total(true))
        assertEquals(5_000L, total(false))
    }

    @Test
    fun variantUsesOnlyItsOwnWholesalePrice() {
        val product = Product(id = 7, name = "y", price = 5_000, wholesalePrice = 4_000)

        fun total(
            wholesale: Long?,
            on: Boolean = true,
        ): Long {
            val variant =
                ProductVariant(
                    id = 1,
                    productId = 7,
                    name = "L",
                    combinationKey = "L",
                    price = 8_000,
                    wholesalePrice = wholesale,
                )
            val cart = listOf(CartItem(product = product, variant = variant, quantity = 1000))
            return CartRepricer.reprice(cart, PricingRules(), at(on)).single().subtotal
        }

        assertEquals(6_000L, total(wholesale = 6_000))
        assertEquals(8_000L, total(wholesale = null))
        assertEquals(8_000L, total(wholesale = 6_000, on = false))
    }

    @Test
    fun wholesaleRepricesSavedLinesAndTurningItOffRestoresTheSavedPrice() {
        val product = Product(id = 7, name = "y", price = 5_000, wholesalePrice = 4_000)

        fun line(originalUnitPrice: Long): CartItem {
            val saved = SavedPricing(1000, 4_500, null, "", "", 0, 0, null, originalUnitPrice, baseUnitPrice = 4_500)
            return CartItem(product = product, quantity = 1000, auto = AutoPricing(listUnitPrice = 4_500, saved = saved))
        }

        fun run(
            item: CartItem,
            on: Boolean,
        ) = CartRepricer.reprice(listOf(item), PricingRules(), at(on)).single()

        val wholesale = run(line(originalUnitPrice = 0), on = true)
        assertEquals(4_000L, wholesale.subtotal)
        assertEquals(4_500L, run(wholesale, on = false).subtotal)
        // السعر المعدَّل يدوياً لا يتغير
        assertEquals(4_500L, run(line(originalUnitPrice = 5_000), on = true).subtotal)
    }
}
