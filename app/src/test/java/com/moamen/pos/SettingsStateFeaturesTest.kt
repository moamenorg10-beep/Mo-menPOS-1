package com.moamen.pos

import com.moamen.pos.domain.feature.FeatureAccess
import com.moamen.pos.domain.feature.FeatureId
import com.moamen.pos.domain.feature.LicensePlan
import com.moamen.pos.ui.viewmodel.SettingsState
import com.moamen.pos.util.AppSettings
import com.moamen.pos.util.PrinterSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** بوابة الوحدات داخل [SettingsState] المشتركة: تتبع الإعدادات والخطة فوراً، والافتراضي لا يغيّر سلوك المتاجر. */
class SettingsStateFeaturesTest {
    private fun state(settings: AppSettings = AppSettings()) = SettingsState(settings, PrinterSettings())

    @Test
    fun defaultPlanIsAdvancedSoNoStoreLosesAModule() {
        val state = state()
        assertEquals(LicensePlan.ADVANCED, state.licensePlan.value)
        assertTrue(state.features.isOn(FeatureId.RECIPES))
    }

    @Test
    fun gateFollowsSettingsChangesWithoutRebuilding() {
        val state = state()
        assertTrue(state.features.isOn(FeatureId.RECIPES))
        state.appSettings.value = state.appSettings.value.copy(enableRecipes = false)
        assertEquals(FeatureAccess.OFF, state.features.access(FeatureId.RECIPES))
    }

    @Test
    fun gateFollowsPlanChanges() {
        val state = state()
        state.licensePlan.value = LicensePlan.BASIC
        assertEquals(FeatureAccess.READ_ONLY, state.features.access(FeatureId.RECIPES))
        assertTrue(state.features.isVisible(FeatureId.RECIPES))
        assertFalse(state.features.isOn(FeatureId.RECIPES))
    }

    @Test
    fun snapshotOverloadAnswersForTheGivenSettingsNotTheCurrentOnes() {
        val state = state()
        val off = state.appSettings.value.copy(enableRecipes = false)
        assertFalse(state.features.isVisible(FeatureId.RECIPES, off))
        assertTrue(state.features.isOn(FeatureId.RECIPES))
    }

    @Test
    fun syncFollowsTheLinkFlag() {
        val state = state()
        assertFalse(state.features.isOn(FeatureId.SYNC))
        state.syncLinked.value = true
        assertTrue(state.features.isOn(FeatureId.SYNC))
    }
}
