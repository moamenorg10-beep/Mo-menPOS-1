package com.moamen.pos.domain.permission

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DiscountPolicyTest {
    private val holdsAll: (ActionPermission) -> Boolean = { true }
    private val holdsNone: (ActionPermission) -> Boolean = { false }

    @Test
    fun noLimitNeverExceeds() {
        assertFalse(DiscountPolicy.exceedsLimit(discountAmount = 10_000, baseAmount = 10_000, limitPercent = 0))
        assertFalse(DiscountPolicy.exceedsLimit(discountAmount = 10_000, baseAmount = 10_000, limitPercent = -5))
    }

    @Test
    fun exactlyAtTheLimitIsAllowedAndOneQirshOverIsNot() {
        // 20% من 10000 قرش = 2000
        assertFalse(DiscountPolicy.exceedsLimit(2_000, 10_000, 20))
        assertTrue(DiscountPolicy.exceedsLimit(2_001, 10_000, 20))
    }

    @Test
    fun fractionalPercentRoundsUpSoAnExcessIsNeverMissed() {
        // 3 قروش من 1000 = 0.3% ← 30 جزءاً من 10000 بالضبط؛ 1 قرش من 3 قروش = 33.34%
        assertEquals(30L, DiscountPolicy.discountBasisPoints(3, 1_000))
        assertEquals(3_334L, DiscountPolicy.discountBasisPoints(1, 3))
        assertTrue(DiscountPolicy.exceedsLimit(1, 3, 33))
        assertFalse(DiscountPolicy.exceedsLimit(1, 3, 34))
    }

    @Test
    fun discountIsCappedAtTheBaseAndEmptyBasesAreZero() {
        assertEquals(10_000L, DiscountPolicy.discountBasisPoints(50_000, 10_000))
        assertEquals(0L, DiscountPolicy.discountBasisPoints(500, 0))
        assertEquals(0L, DiscountPolicy.discountBasisPoints(500, -10))
        assertEquals(0L, DiscountPolicy.discountBasisPoints(0, 1_000))
        assertEquals(0L, DiscountPolicy.discountBasisPoints(-5, 1_000))
    }

    @Test
    fun hugeAmountsDoNotOverflow() {
        val base = 4_000_000_000_000L // أربعون مليار جنيه بالقرش
        assertEquals(5_000L, DiscountPolicy.discountBasisPoints(base / 2, base))
    }

    @Test
    fun cashierWithoutDiscountPermissionNeedsApply() {
        assertEquals(
            setOf(ActionPermission.DISCOUNT_APPLY),
            DiscountPolicy.required(isRemoval = false, exceedsLimit = false, holds = holdsNone),
        )
    }

    @Test
    fun overLimitNeedsBothWhenNeitherIsHeldAndOnlyTheLimitWhenApplyIsHeld() {
        assertEquals(
            setOf(ActionPermission.DISCOUNT_APPLY, ActionPermission.DISCOUNT_LIMIT_OVERRIDE),
            DiscountPolicy.required(false, true, holdsNone),
        )
        val onlyApply: (ActionPermission) -> Boolean = { it == ActionPermission.DISCOUNT_APPLY }
        assertEquals(setOf(ActionPermission.DISCOUNT_LIMIT_OVERRIDE), DiscountPolicy.required(false, true, onlyApply))
        assertEquals(emptySet<ActionPermission>(), DiscountPolicy.required(false, true, holdsAll))
        assertEquals(emptySet<ActionPermission>(), DiscountPolicy.required(false, false, onlyApply))
    }

    @Test
    fun removingADiscountNeedsNothing() {
        assertEquals(emptySet<ActionPermission>(), DiscountPolicy.required(true, true, holdsNone))
    }
}
