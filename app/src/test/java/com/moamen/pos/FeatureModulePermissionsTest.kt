package com.moamen.pos

import com.moamen.pos.domain.feature.FeatureId
import com.moamen.pos.domain.feature.FeatureRegistry
import com.moamen.pos.ui.viewmodel.Permission
import org.junit.Assert.assertTrue
import org.junit.Test

/** صلاحيات الوحدات في السجل أسماء حقيقية في `Permission`، ولا تُعلَن صلاحية لوحدتين. */
class FeatureModulePermissionsTest {
    private val names = Permission.entries.map { it.name }.toSet()

    @Test
    fun everyDeclaredPermissionExists() {
        FeatureRegistry.default.all.forEach { module ->
            module.permissions.forEach { assertTrue("${module.id} declares unknown permission $it", it in names) }
        }
    }

    @Test
    fun recipesAndCreditSalesOwnTheirPermissions() {
        val registry = FeatureRegistry.default
        assertTrue("RECIPES" in registry[FeatureId.RECIPES].permissions)
        assertTrue("CREDIT_SALES" in registry[FeatureId.CREDIT_SALES].permissions)
    }

    @Test
    fun noPermissionBelongsToTwoModules() {
        val all = FeatureRegistry.default.all.flatMap { it.permissions }
        assertTrue("a permission is declared twice: $all", all.size == all.toSet().size)
    }
}
