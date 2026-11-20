package com.moamen.pos.navigation

import org.junit.Assert.assertEquals
import org.junit.Test

class AppRouteTest {
    @Test
    fun `legacy navigation keys map to typed routes`() {
        val routes =
            mapOf(
                "dashboard" to DashboardRoute,
                "sales_pos" to SalesPosRoute,
                "inventory" to InventoryRoute,
                "products" to ProductsRoute,
                "recipe_bom" to RecipeBomRoute,
                "customers" to CustomersRoute,
                "suppliers" to SuppliersRoute,
                "orders_history" to OrdersHistoryRoute,
                "purchases" to PurchasesRoute,
                "cash_safe" to CashSafeRoute,
                "expenses" to ExpensesRoute,
                "reports" to ReportsRoute,
                "returns" to ReturnsRoute,
                "backup_restore" to BackupRestoreRoute,
                "printer_settings" to PrinterSettingsRoute,
                "app_settings" to AppSettingsRoute,
                "sync_settings" to SyncSettingsRoute,
                "shifts" to ShiftsRoute,
                "kitchen_display" to KitchenDisplayRoute,
                "login" to LoginRoute,
                "user_permissions" to UserPermissionsRoute,
            )

        routes.forEach { (key, route) -> assertEquals(route, appRouteFromKey(key)) }
    }

    @Test(expected = IllegalStateException::class)
    fun `unknown navigation key fails explicitly`() {
        appRouteFromKey("unknown")
    }
}
