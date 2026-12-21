package com.moamen.pos

import com.moamen.pos.domain.stock.OutOfStockDecision
import com.moamen.pos.domain.stock.OutOfStockPolicy
import com.moamen.pos.domain.stock.OutOfStockRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** البيع عند نفاد الرصيد (المرحلة 5ب): ثلاث حالات، والسلوك السابق عند عدم الاختيار. */
class OutOfStockRuleTest {
    private fun decide(
        stored: String,
        enforced: Boolean,
        legacy: Boolean = false,
        authorized: Boolean = false,
    ) = OutOfStockRule.decide(stored, enforced, legacy) { authorized }

    @Test
    fun allowSellsForEveryone() {
        assertEquals(OutOfStockDecision(allowed = true, usesPermission = false), decide("allow", enforced = true))
        assertEquals(OutOfStockDecision(allowed = true, usesPermission = false), decide("allow", enforced = false))
    }

    @Test
    fun blockStopsEveryoneEvenAnAuthorizedManager() {
        assertEquals(OutOfStockDecision(allowed = false, usesPermission = false), decide("block", enforced = true, authorized = true))
        assertEquals(OutOfStockDecision(allowed = false, usesPermission = false), decide("block", enforced = false, legacy = true))
    }

    @Test
    fun overrideDependsOnThePermissionOrALiveGrant() {
        assertTrue(decide("override", enforced = true, authorized = true).allowed)
        assertFalse(decide("override", enforced = true, authorized = false).allowed)
        assertTrue(decide("override", enforced = true).usesPermission)
    }

    @Test
    fun theAuthorizationIsNotAskedUnlessTheOverridePolicyApplies() {
        var asked = 0
        OutOfStockRule.decide("allow", true, false) { asked++ > 0 }
        OutOfStockRule.decide("block", true, false) { asked++ > 0 }
        OutOfStockRule.decide("override", false, false) { asked++ > 0 }
        assertEquals(0, asked)
    }

    @Test
    fun unsetPolicyKeepsThePreviousBehaviour() {
        // مع الصلاحيات: الصلاحية هي القاعدة (كما كان)
        assertTrue(decide("", enforced = true, authorized = true).allowed)
        assertFalse(decide("", enforced = true, authorized = false).allowed)
        // بدونها: المفتاح القديم
        assertTrue(decide("", enforced = false, legacy = true).allowed)
        assertFalse(decide("", enforced = false, legacy = false).allowed)
    }

    @Test
    fun overrideWithoutPermissionsFallsBackToTheLegacySwitch() {
        assertEquals(OutOfStockPolicy.ALLOW, OutOfStockRule.effective("override", false, true))
        assertEquals(OutOfStockPolicy.BLOCK, OutOfStockRule.effective("override", false, false))
        assertEquals(OutOfStockPolicy.MANAGER_OVERRIDE, OutOfStockRule.effective("", true, true))
    }

    @Test
    fun unknownKeysAreTreatedAsUnset() {
        assertNull(OutOfStockPolicy.fromKey("whatever"))
        assertNull(OutOfStockPolicy.fromKey(""))
        assertEquals(OutOfStockPolicy.BLOCK, OutOfStockPolicy.fromKey("block"))
    }
}
