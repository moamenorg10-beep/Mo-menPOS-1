package com.moamen.pos.domain.feature

import com.moamen.pos.util.AppSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** قوالب القطاعات: كل قطاع يفعّل وحداته ويعطّل بقية الوحدات التي يملكها القالب، ولا يمسّ ما سواها. */
class SectorModulesTest {
    private fun applied(
        sector: String,
        base: AppSettings = AppSettings(),
    ) = base.withSectorModules(sector)

    private fun AppSettings.on(id: FeatureId) = storeSwitch(id, syncLinked = false)

    @Test
    fun restaurantEnablesTheFoodServiceModulesOnly() {
        val s = applied("RESTAURANT")
        val expected =
            setOf(
                FeatureId.RECIPES,
                FeatureId.TABLE_NUMBERS,
                FeatureId.KITCHEN_BATCHES,
                FeatureId.KITCHEN_DISPLAY,
                FeatureId.PRINT_STATIONS,
            )
        SectorModules.managed.forEach { assertEquals("$it", it in expected, s.on(it)) }
    }

    @Test
    fun otherSectorsEnableOnlyTheirOwnModule() {
        assertEquals(setOf(FeatureId.RECIPES), SectorModules.managed.filter { applied("BAKERY").on(it) }.toSet())
        assertEquals(setOf(FeatureId.WEIGHT_SALES), SectorModules.managed.filter { applied("SUPERMARKET").on(it) }.toSet())
        assertEquals(setOf(FeatureId.BATCH_TRACKING), SectorModules.managed.filter { applied("PHARMACY").on(it) }.toSet())
    }

    @Test
    fun retailElectronicsGeneralAndUnknownEnableNoManagedModule() {
        listOf("RETAIL", "ELECTRONICS", "GENERAL", "SOMETHING_ELSE").forEach { sector ->
            SectorModules.managed.forEach { assertFalse("$sector $it", applied(sector).on(it)) }
        }
    }

    @Test
    fun sectorNameIsCaseInsensitive() {
        assertEquals(SectorModules.forSector("RESTAURANT"), SectorModules.forSector("restaurant"))
    }

    @Test
    fun switchingSectorTurnsTheOldSectorsModulesOff() {
        val pharmacy = applied("PHARMACY")
        assertTrue(pharmacy.on(FeatureId.BATCH_TRACKING))
        val restaurant = applied("RESTAURANT", pharmacy)
        assertFalse(restaurant.on(FeatureId.BATCH_TRACKING))
        assertTrue(restaurant.on(FeatureId.RECIPES))
    }

    @Test
    fun presetsNeverTouchCreditLoyaltyOrInfrastructureChoices() {
        val custom =
            AppSettings(
                enableCreditSales = false,
                enableLoyaltyPoints = false,
                enableTableMap = true,
                enableA4Printing = true,
                enableWarehousePrinting = true,
                enableAutoDiscovery = true,
                autoBackupEnabled = true,
                enableCallerId = false,
            )
        SectorModules.managed.forEach { assertTrue("$it", it !in setOf(FeatureId.CREDIT_SALES, FeatureId.LOYALTY_POINTS)) }
        listOf("RESTAURANT", "PHARMACY", "SUPERMARKET", "GENERAL").forEach { sector ->
            val s = applied(sector, custom)
            assertFalse(s.on(FeatureId.CREDIT_SALES))
            assertFalse(s.on(FeatureId.LOYALTY_POINTS))
            assertTrue(s.on(FeatureId.TABLE_MAP))
            assertTrue(s.on(FeatureId.A4_PRINTING))
            assertTrue(s.on(FeatureId.WAREHOUSE_PRINTING))
            assertTrue(s.on(FeatureId.AUTO_DISCOVERY))
            assertTrue(s.on(FeatureId.AUTO_BACKUP))
            assertFalse(s.on(FeatureId.CALLER_ID))
        }
    }

    @Test
    fun withStoreSwitchIsTheInverseOfStoreSwitchForEveryModule() {
        FeatureId.entries.filter { it != FeatureId.SYNC }.forEach { id ->
            assertTrue("$id on", AppSettings().withStoreSwitch(id, false).withStoreSwitch(id, true).on(id))
            assertFalse("$id off", AppSettings().withStoreSwitch(id, true).withStoreSwitch(id, false).on(id))
        }
        assertEquals(AppSettings(), AppSettings().withStoreSwitch(FeatureId.SYNC, true))
    }
}
