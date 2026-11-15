package com.moamen.pos

import com.moamen.pos.data.StockAvailability
import com.moamen.pos.data.StockMath
import com.moamen.pos.data.model.CartItem
import com.moamen.pos.data.model.Product
import com.moamen.pos.util.Money
import com.moamen.pos.util.Qty
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** اختبارات وحدة نقية (بدون Android) لإصلاحات التدقيق. */
class AuditFixesTest {
    @Test
    fun applyDelta_floatResidueIsTreatedAsZero() {
        val result = StockMath.applyDelta(300L, -300L, allowNegative = false)
        assertNotNull(result)
        assertEquals(0L, result!!)
    }

    @Test
    fun applyDelta_realShortageIsStillRejected() {
        assertNull(StockMath.applyDelta(1000L, -1500L, allowNegative = false))
        assertEquals(-500L, StockMath.applyDelta(1000L, -1500L, allowNegative = true)!!)
    }

    @Test
    fun canFulfill_toleratesFloatResidueButNotRealShortage() {
        assertTrue(StockAvailability.canFulfill(mapOf(1L to 300L), mapOf(1L to 300L)))
        assertFalse(StockAvailability.canFulfill(mapOf(1L to 300L), mapOf(1L to 310L)))
    }

    @Test
    fun formatQty_handlesNonFiniteValuesWithoutCrashing() {
        assertEquals("0", Qty.format(0L))
        assertEquals("3", Qty.format(3000L))
        assertEquals("2.5", Qty.format(2500L))
    }

    @Test
    fun itemDiscount_isClampedBetweenZeroAndLineTotal() {
        val product = Product(id = 1, name = "Item", price = Money.fromPounds(10.0))

        val overPercent = CartItem(product, quantity = Qty.fromDouble(2.0), itemDiscountType = "PERCENTAGE", itemDiscountValue = 150.0)
        assertEquals(Money.fromPounds(20.0), overPercent.itemDiscountAmount)
        assertEquals(0L, overPercent.subtotal)

        val negativeFixed = CartItem(product, quantity = Qty.fromDouble(1.0), itemDiscountType = "FIXED", itemDiscountValue = -5.0)
        assertEquals(0L, negativeFixed.itemDiscountAmount)
        assertEquals(Money.fromPounds(10.0), negativeFixed.subtotal)

        val normal = CartItem(product, quantity = Qty.fromDouble(2.0), itemDiscountType = "PERCENTAGE", itemDiscountValue = 10.0)
        assertEquals(Money.fromPounds(2.0), normal.itemDiscountAmount)
    }
}
