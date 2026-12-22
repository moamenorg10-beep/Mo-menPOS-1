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
            enableScaleBarcode = false,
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
            enableCallerId = false,
            enablePricingRules = false,
        )

    /** لكل وحدة دالة تفتح مفتاحها وحده في الإعدادات؛ المزامنة ليست حقلاً فتبقى الإعدادات كما هي. */
    private val switchOn: Map<FeatureId, (AppSettings) -> AppSettings> =
        mapOf(
            FeatureId.RECIPES to { it.copy(enableRecipes = true) },
            FeatureId.BATCH_TRACKING to { it.copy(enableBatchTracking = true) },
            FeatureId.WEIGHT_SALES to { it.copy(enableWeightSales = true) },
            FeatureId.SCALE_BARCODE to { it.copy(enableScaleBarcode = true) },
            FeatureId.STOCK_COUNT to { it.copy(enableStockCount = true) },
            FeatureId.REORDER to { it.copy(enableReorder = true) },
            FeatureId.NESTED_CATEGORIES to { it.copy(enableNestedCategories = true) },
            FeatureId.MULTI_BARCODES to { it.copy(enableMultiBarcodes = true) },
            FeatureId.CREDIT_SALES to { it.copy(enableCreditSales = true) },
            FeatureId.LOYALTY_POINTS to { it.copy(enableLoyaltyPoints = true) },
            FeatureId.TABLE_NUMBERS to { it.copy(enableTableNumbers = true) },
            FeatureId.TABLE_MAP to { it.copy(enableTableMap = true) },
            FeatureId.KITCHEN_BATCHES to { it.copy(enableKitchenBatches = true) },
            FeatureId.KITCHEN_DISPLAY to { it.copy(enableKitchenDisplay = true) },
            FeatureId.PRINT_STATIONS to { it.copy(enableMultiPrintStations = true) },
            FeatureId.A4_PRINTING to { it.copy(enableA4Printing = true) },
            FeatureId.WAREHOUSE_PRINTING to { it.copy(enableWarehousePrinting = true) },
            FeatureId.AUTO_DISCOVERY to { it.copy(enableAutoDiscovery = true) },
            FeatureId.AUTO_BACKUP to { it.copy(autoBackupEnabled = true) },
            FeatureId.CALLER_ID to { it.copy(enableCallerId = true) },
            FeatureId.PRICING_RULES to { it.copy(enablePricingRules = true) },
            FeatureId.SYNC to { it },
        )

    /** نسخة من [allOff] يفتح فيها مفتاح الوحدة [id] وحده (يفشل الاختبار إن غابت وحدة عن الجدول). */
    private fun onlyOn(id: FeatureId): AppSettings = switchOn.getValue(id)(allOff)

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
    fun callerIdIsAnAdvancedModuleOnByDefaultThatTheBasicPlanBlocks() {
        assertTrue(AppSettings().enableCallerId)
        assertTrue(gate(AppSettings(), LicensePlan.ADVANCED).isOn(FeatureId.CALLER_ID))
        assertTrue(gate(AppSettings(), LicensePlan.TRIAL).isOn(FeatureId.CALLER_ID))
        val basic = gate(AppSettings(), LicensePlan.BASIC)
        assertFalse(basic.isIncludedInPlan(FeatureId.CALLER_ID))
        assertFalse(basic.isOn(FeatureId.CALLER_ID))
        assertFalse(gate(allOff, LicensePlan.ADVANCED).isOn(FeatureId.CALLER_ID))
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
