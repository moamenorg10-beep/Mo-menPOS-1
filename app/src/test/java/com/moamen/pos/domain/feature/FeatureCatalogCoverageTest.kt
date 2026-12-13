package com.moamen.pos.domain.feature

import com.moamen.pos.data.SyncPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * كل وحدة مسجّلة مكتملة الوصف، وكل جدول في المخطط له مالك صريح (النواة أو وحدة واحدة).
 * إضافة جدول بلا قرار عمّن يملكه تُفشل هذا الاختبار (والبوابة المعمارية `module-tables-registered` في CI).
 */
class FeatureCatalogCoverageTest {
    private val registry = FeatureRegistry.default
    private val moduleTables = registry.all.flatMap { it.tables }

    @Test
    fun theCatalogHasSeventeenModulesEachWithASection() {
        assertEquals(17, registry.all.size)
        registry.all.forEach { assertNotNull("${it.id} has no section", it.section) }
    }

    @Test
    fun everyDatabaseTableIsCoreOrOwnedByExactlyOneModule() {
        val all = SyncPolicy.tables.keys
        val owned = FeatureCatalog.coreTables + moduleTables
        assertEquals("tables without an owner: ${all - owned}", emptySet<String>(), all - owned)
        assertEquals("catalog lists tables that do not exist: ${owned - all}", emptySet<String>(), owned - all)
        assertEquals("a table is listed twice", owned.size, FeatureCatalog.coreTables.size + moduleTables.size)
    }

    @Test
    fun everyModuleTableHasASyncClassification() {
        moduleTables.forEach { assertNotNull("$it has no SyncPolicy entry", SyncPolicy.tables[it]) }
    }

    @Test
    fun syncInfrastructureTablesStayLocalWhileRecipeAndBatchDataIsSynced() {
        registry[FeatureId.SYNC].tables.forEach {
            assertEquals("$it", SyncPolicy.Scope.LOCAL_ONLY, SyncPolicy.tables.getValue(it).scope)
        }
        (registry[FeatureId.RECIPES].tables + registry[FeatureId.BATCH_TRACKING].tables).forEach {
            assertEquals("$it", SyncPolicy.Scope.SYNCED, SyncPolicy.tables.getValue(it).scope)
        }
    }

    @Test
    fun modulesWithDataKeepItReadableWhenTheModuleIsOff() {
        // قاعدة الخطة: إيقاف وحدة لا يحذف بياناتها. جداول الوحدات لا تُستثنى من المخطط ولا من تصنيف المزامنة.
        FeatureId.entries.forEach { id ->
            registry[id].tables.forEach { table -> assertTrue("$id/$table", table in SyncPolicy.tables) }
        }
    }

    @Test
    fun sectorDefaultsMatchTheDocumentedTemplates() {
        assertEquals(setOf(FeatureId.RECIPES), registry.enabledForSector("bakery"))
        assertEquals(setOf(FeatureId.WEIGHT_SALES), registry.enabledForSector("SUPERMARKET"))
        assertEquals(setOf(FeatureId.BATCH_TRACKING), registry.enabledForSector("PHARMACY"))
        assertEquals(emptySet<FeatureId>(), registry.enabledForSector("GENERAL"))
        assertEquals(emptySet<FeatureId>(), registry.enabledForSector("UNKNOWN"))
        assertEquals(
            setOf(
                FeatureId.RECIPES,
                FeatureId.TABLE_NUMBERS,
                FeatureId.KITCHEN_BATCHES,
                FeatureId.KITCHEN_DISPLAY,
                FeatureId.PRINT_STATIONS,
            ),
            registry.enabledForSector("RESTAURANT"),
        )
    }
}
