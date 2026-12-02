package com.moamen.pos.navigation

import com.moamen.pos.data.model.User
import com.moamen.pos.domain.feature.FeatureId
import com.moamen.pos.testFeatures
import com.moamen.pos.util.AppSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RoutePermissionsTest {
    private val user = User(username = "u", displayName = "u", passwordHash = "x")

    private fun gate(
        recipes: Boolean,
        kitchenDisplay: Boolean,
    ) = testFeatures { AppSettings(enableRecipes = recipes, enableKitchenDisplay = kitchenDisplay) }

    @Test
    fun `only module screens map to a feature`() {
        assertEquals(FeatureId.RECIPES, featureForRoute(RecipeBomRoute))
        assertEquals(FeatureId.KITCHEN_DISPLAY, featureForRoute(KitchenDisplayRoute))
        assertNull(featureForRoute(SalesPosRoute))
        assertNull(featureForRoute(ReportsRoute))
    }

    @Test
    fun `module screen is blocked when its module is off even for a permitted user`() {
        val features = gate(recipes = false, kitchenDisplay = false)
        assertFalse(isRouteAllowed(user, RecipeBomRoute, features))
        assertFalse(isRouteAllowed(user, KitchenDisplayRoute, features))
    }

    @Test
    fun `module screen opens when its module is on and the user has the permission`() {
        val features = gate(recipes = true, kitchenDisplay = true)
        assertTrue(isRouteAllowed(user, RecipeBomRoute, features))
        assertTrue(isRouteAllowed(user, KitchenDisplayRoute, features))
        assertFalse(isRouteAllowed(user.copy(canAccessRecipes = false), RecipeBomRoute, features))
        assertFalse(isRouteAllowed(null, KitchenDisplayRoute, features))
    }

    @Test
    fun `core screens ignore module switches`() {
        val features = gate(recipes = false, kitchenDisplay = false)
        assertTrue(isRouteAllowed(user, SalesPosRoute, features))
        assertTrue(isRouteAllowed(user, ReportsRoute, features))
        assertFalse(isRouteAllowed(null, SalesPosRoute, features))
    }
}
