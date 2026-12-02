package com.moamen.pos.domain.feature

import org.junit.Assert.assertEquals
import org.junit.Test

/** تحويل رمز الترخيص إلى خطة: القديم والمجهول متقدمان كي لا يخسر عميل قديم شيئاً. */
class LicensePlansTest {
    @Test
    fun basicCodeGivesBasicRegardlessOfCaseAndSpaces() {
        assertEquals(LicensePlan.BASIC, LicensePlans.fromCode("basic"))
        assertEquals(LicensePlan.BASIC, LicensePlans.fromCode(" Basic "))
    }

    @Test
    fun advancedAndLegacyProCodesGiveAdvanced() {
        assertEquals(LicensePlan.ADVANCED, LicensePlans.fromCode("advanced"))
        assertEquals(LicensePlan.ADVANCED, LicensePlans.fromCode("pro"))
        assertEquals(LicensePlan.ADVANCED, LicensePlans.fromCode(""))
        assertEquals(LicensePlan.ADVANCED, LicensePlans.fromCode(null))
    }

    @Test
    fun trialWinsOverAnyCode() {
        assertEquals(LicensePlan.TRIAL, LicensePlans.resolve(isTrial = true, isPaid = false, planCode = null))
        assertEquals(LicensePlan.TRIAL, LicensePlans.resolve(isTrial = true, isPaid = true, planCode = "basic"))
    }

    @Test
    fun paidKeyFollowsItsCode() {
        assertEquals(LicensePlan.BASIC, LicensePlans.resolve(isTrial = false, isPaid = true, planCode = "basic"))
        assertEquals(LicensePlan.ADVANCED, LicensePlans.resolve(isTrial = false, isPaid = true, planCode = "pro"))
    }

    @Test
    fun noValidLicenseFallsBackToBasicNeverToAdvanced() {
        assertEquals(LicensePlan.BASIC, LicensePlans.resolve(isTrial = false, isPaid = false, planCode = "advanced"))
    }
}
