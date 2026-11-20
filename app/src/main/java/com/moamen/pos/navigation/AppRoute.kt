package com.moamen.pos.navigation

import kotlinx.serialization.Serializable

@Serializable
sealed interface AppRoute

@Serializable
data object DashboardRoute : AppRoute

@Serializable
data object SalesPosRoute : AppRoute

@Serializable
data object InventoryRoute : AppRoute

@Serializable
data object ProductsRoute : AppRoute

@Serializable
data object RecipeBomRoute : AppRoute

@Serializable
data object CustomersRoute : AppRoute

@Serializable
data object SuppliersRoute : AppRoute

@Serializable
data object OrdersHistoryRoute : AppRoute

@Serializable
data object PurchasesRoute : AppRoute

@Serializable
data object CashSafeRoute : AppRoute

@Serializable
data object ExpensesRoute : AppRoute

@Serializable
data object ReportsRoute : AppRoute

@Serializable
data object ReturnsRoute : AppRoute

@Serializable
data object BackupRestoreRoute : AppRoute

@Serializable
data object PrinterSettingsRoute : AppRoute

@Serializable
data object AppSettingsRoute : AppRoute

@Serializable
data object SyncSettingsRoute : AppRoute

@Serializable
data object ShiftsRoute : AppRoute

@Serializable
data object KitchenDisplayRoute : AppRoute

@Serializable
data object LoginRoute : AppRoute

@Serializable
data object UserPermissionsRoute : AppRoute

private val routesByKey =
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

fun appRouteFromKey(key: String): AppRoute = routesByKey[key] ?: error("Unknown navigation key: $key")
