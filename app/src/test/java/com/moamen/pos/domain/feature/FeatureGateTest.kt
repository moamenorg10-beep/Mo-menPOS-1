package com.moamen.pos.domain.feature

import com.moamen.pos.util.AppSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** اختبارات [FeatureGate]: ربط الإعدادات بالوحدات، وأن الخطة المتقدمة لا تغيّر سلوك المتاجر الحالية. */
class FeatureGateTest {
    /** إعدادات كل مفاتيح الوحدات فيها مغلقة. */
    private val allOff =
        AppSettings(
            enableRecipes = false,
            enableBatchTracking = false,
            enableWeightSales = false,
            enableCreditSales = false,
            enableLoyaltyPoints = false,
            enableTableNumbers = false,
            enableTableMap = false,
            enableKitchenBatches = false,
            enableKitchenDisplay = false,
            enableMultiPrintStations = false,
            enableA4Printing = false,
            enableWarehousePrinting = false,
            enableAutoDiscovery = false,
            autoBackupEnabled = false,
        )

    /** نسخة من [allOff] يفتح فيها مفتاح الوحدة [id] وحده. */
    private fun onlyOn(id: FeatureId): AppSettings =
        when (id) {
            FeatureId.RECIPES -> allOff.copy(enableRecipes = true)
            FeatureId.BATCH_TRACKING -> allOff.copy(enableBatchTracking = true)
            FeatureId.WEIGHT_SALES -> allOff.copy(enableWeightSales = true)
            FeatureId.CREDIT_SALES -> allOff.copy(enableCreditSales = true)
            FeatureId.LOYALTY_POINTS -> allOff.copy(enableLoyaltyPoints = true)
            FeatureId.TABLE_NUMBERS -> allOff.copy(enableTableNumbers = true)
            FeatureId.TABLE_MAP -> allOff.copy(enableTableMap = true)
            FeatureId.KITCHEN_BATCHES -> allOff.copy(enableKitchenBatches = true)
            FeatureId.KITCHEN_DISPLAY -> allOff.copy(enableKitchenDisplay = true)
            FeatureId.PRINT_STATIONS -> allOff.copy(enableMultiPrintStations = true)
            FeatureId.A4_PRINTING -> allOff.copy(enableA4Printing = true)
            FeatureId.WAREHOUSE_PRINTING -> allOff.copy(enableWarehousePrinting = true)
            FeatureId.AUTO_DISCOVERY -> allOff.copy(enableAutoDiscovery = true)
            FeatureId.AUTO_BACKUP -> allOff.copy(autoBackupEnabled = true)
            FeatureId.SYNC -> allOff
        }

    private fun gate(
        settings: AppSettings,
        plan: LicensePlan = LicensePlan.ADVANCED,
        syncLinked: Boolean = false,
    ) = FeatureGate({ settings }, { plan }, { syncLinked })

    @Test
    fun everySwitchMapsToItsOwnFeature() {
        FeatureId.entries.filter { it != FeatureId.SYNC }.forEach { id ->
            val settings = onlyOn(id)
            FeatureId.entries.forEach { other ->
                assertEquals("$id vs $other", other == id, settings.storeSwitch(other, syncLinked = false))
            }
        }
    }

    @Test
    fun syncSwitchFollowsTheLinkNotTheSettings() {
        assertFalse(allOff.storeSwitch(FeatureId.SYNC, syncLinked = false))
        assertTrue(allOff.storeSwitch(FeatureId.SYNC, syncLinked = true))
        assertFalse(gate(allOff, syncLinked = false).isOn(FeatureId.SYNC))
        assertTrue(gate(allOff, syncLinked = true).isOn(FeatureId.SYNC))
    }

    @Test
    fun advancedPlanKeepsCurrentBehaviourForDefaultSettings() {
        val defaults = AppSettings()
        val gate = gate(defaults)
        FeatureId.entries.filter { it != FeatureId.SYNC }.forEach { id ->
            val raw = defaults.storeSwitch(id, syncLinked = false)
            val dependenciesOn = FeatureRegistry.default[id].dependsOn.all { defaults.storeSwitch(it, syncLinked = false) }
            assertEquals("$id", raw && dependenciesOn, gate.isOn(id))
        }
    }

    @Test
    fun tableMapIsOffWithoutTableNumbersEvenIfItsOwnSwitchIsOn() {
        val settings = allOff.copy(enableTableMap = true)
        assertEquals(FeatureAccess.OFF, gate(settings).access(FeatureId.TABLE_MAP))
        val both = settings.copy(enableTableNumbers = true)
        assertEquals(FeatureAccess.ON, gate(both).access(FeatureId.TABLE_MAP))
    }

    @Test
    fun basicPlanMakesEnabledAdvancedModulesReadOnlyAndKeepsBasicOnes() {
        val settings = allOff.copy(enableRecipes = true, enableCreditSales = true)
        val gate = gate(settings, plan = LicensePlan.BASIC)
        assertEquals(FeatureAccess.READ_ONLY, gate.access(FeatureId.RECIPES))
        assertTrue(gate.isVisible(FeatureId.RECIPES))
        assertFalse(gate.isOn(FeatureId.RECIPES))
        assertTrue(gate.isOn(FeatureId.CREDIT_SALES))
    }

    @Test
    fun gateReadsSettingsAndPlanOnEveryCall() {
        var settings = allOff
        var plan = LicensePlan.ADVANCED
        val gate = FeatureGate({ settings }, { plan }, { false })
        assertEquals(FeatureAccess.OFF, gate.access(FeatureId.RECIPES))
        settings = allOff.copy(enableRecipes = true)
        assertEquals(FeatureAccess.ON, gate.access(FeatureId.RECIPES))
        plan = LicensePlan.BASIC
        assertEquals(FeatureAccess.READ_ONLY, gate.access(FeatureId.RECIPES))
    }

    @Test
    fun batchTrackingIsABasicModuleSoItStaysOnInBasicPlanAndFollowsItsSwitch() {
        val on = allOff.copy(enableBatchTracking = true)
        LicensePlan.entries.forEach { plan ->
            assertEquals("$plan", FeatureAccess.ON, gate(on, plan).access(FeatureId.BATCH_TRACKING))
            assertEquals("$plan", FeatureAccess.OFF, gate(allOff, plan).access(FeatureId.BATCH_TRACKING))
        }
    }

    @Test
    fun snapshotOverloadDecidesBatchTrackingForTheRenderedSettings() {
        val gate = gate(allOff.copy(enableBatchTracking = true))
        assertFalse(gate.isVisible(FeatureId.BATCH_TRACKING, allOff))
        assertTrue(gate.isOn(FeatureId.BATCH_TRACKING, allOff.copy(enableBatchTracking = true)))
    }

    @Test
    fun weightSalesIsABasicModuleThatFollowsItsSwitchOnEveryPlan() {
        LicensePlan.entries.forEach { plan ->
            assertEquals("$plan", FeatureAccess.ON, gate(onlyOn(FeatureId.WEIGHT_SALES), plan).access(FeatureId.WEIGHT_SALES))
            assertEquals("$plan", FeatureAccess.OFF, gate(allOff, plan).access(FeatureId.WEIGHT_SALES))
        }
    }

    @Test
    fun creditSalesAndLoyaltyAreBasicModulesThatFollowTheirOwnSwitchOnEveryPlan() {
        listOf(FeatureId.CREDIT_SALES, FeatureId.LOYALTY_POINTS).forEach { id ->
            LicensePlan.entries.forEach { plan ->
                assertEquals("$id $plan", FeatureAccess.ON, gate(onlyOn(id), plan).access(id))
                assertEquals("$id $plan", FeatureAccess.OFF, gate(allOff, plan).access(id))
            }
        }
    }

    @Test
    fun planInclusionIsReportedSeparatelyFromTheStoreSwitch() {
        val basic = gate(allOff, plan = LicensePlan.BASIC)
        assertFalse(basic.isIncludedInPlan(FeatureId.RECIPES))
        assertTrue(basic.isIncludedInPlan(FeatureId.CREDIT_SALES))
        assertTrue(gate(allOff, plan = LicensePlan.TRIAL).isIncludedInPlan(FeatureId.RECIPES))
        assertTrue(gate(allOff, plan = LicensePlan.ADVANCED).isIncludedInPlan(FeatureId.SYNC))
    }
}
