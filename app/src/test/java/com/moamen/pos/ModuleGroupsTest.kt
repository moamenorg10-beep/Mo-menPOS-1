package com.moamen.pos

import com.moamen.pos.domain.feature.FeatureId
import com.moamen.pos.domain.feature.storeSwitch
import com.moamen.pos.ui.screens.appsettings.moduleGroups
import com.moamen.pos.ui.screens.appsettings.withModule
import com.moamen.pos.util.AppSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** شاشة «الوحدات» المولَّدة: كل وحدة قابلة للتفعيل لها صف واحد بالضبط، ومفاتيحها تكتب في حقلها هي. */
class ModuleGroupsTest {
    private val rows = moduleGroups().flatMap { it.rows }

    @Test
    fun everyModuleExceptSyncAndBackupHasExactlyOneRow() {
        val expected = FeatureId.entries.toSet() - setOf(FeatureId.SYNC, FeatureId.AUTO_BACKUP)
        assertEquals(expected, rows.map { it.id }.toSet())
        assertEquals("no module has two rows", rows.size, rows.map { it.id }.toSet().size)
    }

    @Test
    fun testTagsAreUnique() {
        assertEquals(rows.size, rows.map { it.testTag }.toSet().size)
    }

    @Test
    fun togglingAModuleWritesOnlyItsOwnField() {
        val base = AppSettings()
        rows.forEach { row ->
            val on = base.withModule(row.id, true)
            val off = base.withModule(row.id, false)
            assertTrue("${row.id} on", on.storeSwitch(row.id, syncLinked = false))
            assertFalse("${row.id} off", off.storeSwitch(row.id, syncLinked = false))
            FeatureId.entries.filter { it != row.id && it != FeatureId.SYNC && it != FeatureId.RECIPES }.forEach { other ->
                assertEquals("${row.id} touched $other", base.storeSwitch(other, false), off.storeSwitch(other, false))
            }
        }
    }

    @Test
    fun recipesToggleAlsoControlsItsDashboardCardAndDrawerRow() {
        val off = AppSettings().withModule(FeatureId.RECIPES, false)
        assertFalse(off.showRecipeBomCard)
        assertFalse(off.showRecipeBomDrawer)
        val on = off.withModule(FeatureId.RECIPES, true)
        assertTrue(on.showRecipeBomCard)
        assertTrue(on.showRecipeBomDrawer)
    }
}
