package com.moamen.pos.domain.feature

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/** اختبارات سلامة سجل الوحدات (JUnit عادي بلا Android). */
class FeatureRegistryTest {
    private fun fullCatalog(f: (FeatureId) -> FeatureModule?) = FeatureId.entries.map { f(it) ?: FeatureModule(it, FeatureTier.BASIC) }

    private fun assertRejected(
        expectedPart: String,
        modules: List<FeatureModule>,
    ) {
        try {
            FeatureRegistry(modules)
            fail("Registry accepted an invalid module list")
        } catch (e: IllegalArgumentException) {
            assertTrue("message was: ${e.message}", e.message.orEmpty().contains(expectedPart))
        }
    }

    @Test
    fun defaultRegistryCoversEveryFeatureExactlyOnce() {
        val registry = FeatureRegistry.default
        assertEquals(FeatureId.entries.toSet(), registry.all.map { it.id }.toSet())
        assertEquals(FeatureId.entries.size, registry.all.size)
    }

    @Test
    fun defaultRegistryKeepsDocumentedDependencies() {
        val registry = FeatureRegistry.default
        assertEquals(setOf(FeatureId.TABLE_NUMBERS), registry[FeatureId.TABLE_MAP].dependsOn)
        assertEquals(setOf(FeatureId.PRINT_STATIONS), registry[FeatureId.A4_PRINTING].dependsOn)
        assertEquals(setOf(FeatureId.PRINT_STATIONS), registry[FeatureId.AUTO_DISCOVERY].dependsOn)
    }

    @Test
    fun approvedAdvancedPlanModulesAreAdvanced() {
        val registry = FeatureRegistry.default
        val advanced =
            setOf(
                FeatureId.RECIPES,
                FeatureId.SYNC,
                FeatureId.PRINT_STATIONS,
                FeatureId.KITCHEN_DISPLAY,
                FeatureId.TABLE_MAP,
                FeatureId.AUTO_BACKUP,
                FeatureId.CALLER_ID,
                FeatureId.PRICING_RULES,
            )
        advanced.forEach { assertEquals("$it", FeatureTier.ADVANCED, registry[it].tier) }
        assertEquals(FeatureTier.BASIC, registry[FeatureId.CREDIT_SALES].tier)
        assertEquals(FeatureTier.BASIC, registry[FeatureId.BATCH_TRACKING].tier)
    }

    @Test
    fun rejectsDuplicateIds() {
        val modules = fullCatalog { null } + FeatureModule(FeatureId.RECIPES, FeatureTier.BASIC)
        assertRejected("Duplicate", modules)
    }

    @Test
    fun rejectsMissingFeature() {
        val modules = fullCatalog { null }.filter { it.id != FeatureId.SYNC }
        assertRejected("without a module", modules)
    }

    @Test
    fun rejectsSelfDependency() {
        val modules =
            fullCatalog {
                if (it == FeatureId.RECIPES) FeatureModule(it, FeatureTier.BASIC, setOf(it)) else null
            }
        assertRejected("depends on itself", modules)
    }

    @Test
    fun rejectsDependencyCycle() {
        val modules =
            fullCatalog {
                when (it) {
                    FeatureId.TABLE_MAP -> FeatureModule(it, FeatureTier.BASIC, setOf(FeatureId.TABLE_NUMBERS))
                    FeatureId.TABLE_NUMBERS -> FeatureModule(it, FeatureTier.BASIC, setOf(FeatureId.TABLE_MAP))
                    else -> null
                }
            }
        assertRejected("cycle", modules)
    }

    @Test
    fun acceptsDiamondDependenciesWithoutFalseCycle() {
        val modules =
            fullCatalog {
                when (it) {
                    FeatureId.A4_PRINTING -> {
                        FeatureModule(it, FeatureTier.BASIC, setOf(FeatureId.PRINT_STATIONS))
                    }

                    FeatureId.AUTO_DISCOVERY -> {
                        FeatureModule(it, FeatureTier.BASIC, setOf(FeatureId.PRINT_STATIONS))
                    }

                    FeatureId.WAREHOUSE_PRINTING -> {
                        FeatureModule(it, FeatureTier.BASIC, setOf(FeatureId.A4_PRINTING, FeatureId.AUTO_DISCOVERY))
                    }

                    else -> {
                        null
                    }
                }
            }
        assertEquals(FeatureId.entries.size, FeatureRegistry(modules).all.size)
    }

    @Test
    fun rejectsATableOwnedByTwoModules() {
        val modules =
            fullCatalog {
                when (it) {
                    FeatureId.RECIPES -> FeatureModule(it, FeatureTier.BASIC, tables = setOf("recipes"))
                    FeatureId.SYNC -> FeatureModule(it, FeatureTier.BASIC, tables = setOf("recipes"))
                    else -> null
                }
            }
        assertRejected("owned by both", modules)
    }

    @Test
    fun rejectsATableThatIsBothCoreAndOwnedByAModule() {
        val modules = fullCatalog { if (it == FeatureId.RECIPES) FeatureModule(it, FeatureTier.BASIC, tables = setOf("orders")) else null }
        try {
            FeatureRegistry(modules, coreTables = setOf("orders"))
            fail("Registry accepted a table that is both core and module-owned")
        } catch (e: IllegalArgumentException) {
            assertTrue("message was: ${e.message}", e.message.orEmpty().contains("both core"))
        }
    }

    @Test
    fun rejectsARouteOwnedByTwoModules() {
        val modules =
            fullCatalog {
                when (it) {
                    FeatureId.RECIPES, FeatureId.KITCHEN_DISPLAY -> FeatureModule(it, FeatureTier.BASIC, routes = setOf("shared"))
                    else -> null
                }
            }
        assertRejected("Route 'shared'", modules)
    }

    @Test
    fun rejectsUnknownSectorsAndSectorsWithoutManagement() {
        val unknown =
            fullCatalog {
                if (it == FeatureId.RECIPES) FeatureModule(it, FeatureTier.BASIC, sectors = setOf("MOON"), sectorManaged = true) else null
            }
        assertRejected("unknown sectors", unknown)
        val unmanaged =
            fullCatalog {
                if (it == FeatureId.RECIPES) FeatureModule(it, FeatureTier.BASIC, sectors = setOf("BAKERY")) else null
            }
        assertRejected("not sector-managed", unmanaged)
    }

    @Test
    fun metadataRequirementRejectsAModuleWithoutASection() {
        val modules = fullCatalog { FeatureModule(it, FeatureTier.BASIC, section = FeatureSection.STOCK) }
        FeatureRegistry(modules, requireMetadata = true)
        try {
            FeatureRegistry(fullCatalog { null }, requireMetadata = true)
            fail("Registry accepted modules without a section")
        } catch (e: IllegalArgumentException) {
            assertTrue("message was: ${e.message}", e.message.orEmpty().contains("section"))
        }
    }

    @Test
    fun lookupsFindTheOwnerOfATableARouteAndASection() {
        val registry = FeatureRegistry.default
        assertEquals(FeatureId.RECIPES, registry.moduleOfTable("variant_recipes")?.id)
        assertEquals(FeatureId.SYNC, registry.moduleOfTable("sync_outbox")?.id)
        assertEquals(null, registry.moduleOfTable("orders"))
        assertEquals(FeatureId.KITCHEN_DISPLAY, registry.moduleOfRoute("kitchen_display")?.id)
        assertEquals(null, registry.moduleOfRoute("nowhere"))
        val printing = registry.inSection(FeatureSection.PRINTING).map { it.id }
        assertTrue(printing.containsAll(listOf(FeatureId.PRINT_STATIONS, FeatureId.A4_PRINTING)))
    }
}
