package com.moamen.pos.domain.feature

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** اختبارات حساب وصول المتجر إلى الوحدات: مفتاح المتجر + الاعتماديات + خطة الترخيص. */
class FeatureResolverTest {
    private val resolver = FeatureResolver()

    private fun enabled(vararg ids: FeatureId): (FeatureId) -> Boolean {
        val set = ids.toSet()
        return { it in set }
    }

    private val allOn: (FeatureId) -> Boolean = { true }
    private val allOff: (FeatureId) -> Boolean = { false }

    @Test
    fun storeSwitchOffMeansOffOnEveryPlan() {
        LicensePlan.entries.forEach { plan ->
            assertEquals(FeatureAccess.OFF, resolver.access(FeatureId.RECIPES, plan, allOff))
        }
    }

    @Test
    fun trialAndAdvancedOpenAdvancedModules() {
        listOf(LicensePlan.TRIAL, LicensePlan.ADVANCED).forEach { plan ->
            assertEquals(FeatureAccess.ON, resolver.access(FeatureId.RECIPES, plan, allOn))
            assertEquals(FeatureAccess.ON, resolver.access(FeatureId.SYNC, plan, allOn))
        }
    }

    @Test
    fun basicPlanKeepsBasicModulesOn() {
        assertEquals(FeatureAccess.ON, resolver.access(FeatureId.CREDIT_SALES, LicensePlan.BASIC, allOn))
        assertEquals(FeatureAccess.ON, resolver.access(FeatureId.BATCH_TRACKING, LicensePlan.BASIC, allOn))
    }

    @Test
    fun basicPlanTurnsEnabledAdvancedModulesIntoReadOnly() {
        assertEquals(FeatureAccess.READ_ONLY, resolver.access(FeatureId.RECIPES, LicensePlan.BASIC, allOn))
        assertEquals(FeatureAccess.READ_ONLY, resolver.access(FeatureId.PRINT_STATIONS, LicensePlan.BASIC, allOn))
    }

    @Test
    fun readOnlyModuleStaysVisibleButNotOn() {
        assertFalse(resolver.isOn(FeatureId.RECIPES, LicensePlan.BASIC, allOn))
        assertTrue(resolver.isVisible(FeatureId.RECIPES, LicensePlan.BASIC, allOn))
        assertFalse(resolver.isVisible(FeatureId.RECIPES, LicensePlan.BASIC, allOff))
    }

    @Test
    fun dependentIsOffWhenItsDependencyIsOff() {
        val flags = enabled(FeatureId.TABLE_MAP)
        assertEquals(FeatureAccess.OFF, resolver.access(FeatureId.TABLE_MAP, LicensePlan.ADVANCED, flags))
    }

    @Test
    fun dependentWorksWhenDependencyIsOn() {
        val flags = enabled(FeatureId.TABLE_MAP, FeatureId.TABLE_NUMBERS)
        assertEquals(FeatureAccess.ON, resolver.access(FeatureId.TABLE_MAP, LicensePlan.ADVANCED, flags))
    }

    @Test
    fun weakestAccessInTheChainWins() {
        val flags = enabled(FeatureId.A4_PRINTING, FeatureId.PRINT_STATIONS)
        assertEquals(FeatureAccess.READ_ONLY, resolver.access(FeatureId.A4_PRINTING, LicensePlan.BASIC, flags))
        assertEquals(FeatureAccess.ON, resolver.access(FeatureId.A4_PRINTING, LicensePlan.TRIAL, flags))
    }

    @Test
    fun everyFeatureResolvesOnEveryPlanWithoutErrors() {
        LicensePlan.entries.forEach { plan ->
            FeatureId.entries.forEach { id ->
                resolver.access(id, plan, allOn)
                resolver.access(id, plan, allOff)
            }
        }
    }

    @Test
    fun planInclusionMatrix() {
        assertTrue(LicensePlan.TRIAL.includes(FeatureTier.ADVANCED))
        assertTrue(LicensePlan.ADVANCED.includes(FeatureTier.ADVANCED))
        assertFalse(LicensePlan.BASIC.includes(FeatureTier.ADVANCED))
        LicensePlan.entries.forEach { assertTrue(it.includes(FeatureTier.BASIC)) }
    }
}
