package com.moamen.pos.navigation

import androidx.navigation.NavController

private val routeNavigators: Map<AppRoute, NavController.() -> Unit> =
    mapOf(
        DashboardRoute to { navigate(DashboardRoute) },
        SalesPosRoute to { navigate(SalesPosRoute) },
        InventoryRoute to { navigate(InventoryRoute) },
        ProductsRoute to { navigate(ProductsRoute) },
        RecipeBomRoute to { navigate(RecipeBomRoute) },
        CustomersRoute to { navigate(CustomersRoute) },
        SuppliersRoute to { navigate(SuppliersRoute) },
        OrdersHistoryRoute to { navigate(OrdersHistoryRoute) },
        PurchasesRoute to { navigate(PurchasesRoute) },
        CashSafeRoute to { navigate(CashSafeRoute) },
        ExpensesRoute to { navigate(ExpensesRoute) },
        ReportsRoute to { navigate(ReportsRoute) },
        ReturnsRoute to { navigate(ReturnsRoute) },
        BackupRestoreRoute to { navigate(BackupRestoreRoute) },
        PrinterSettingsRoute to { navigate(PrinterSettingsRoute) },
        AppSettingsRoute to { navigate(AppSettingsRoute) },
        SyncSettingsRoute to { navigate(SyncSettingsRoute) },
        ShiftsRoute to { navigate(ShiftsRoute) },
        KitchenDisplayRoute to { navigate(KitchenDisplayRoute) },
        LoginRoute to { navigate(LoginRoute) },
        UserPermissionsRoute to { navigate(UserPermissionsRoute) },
    )

fun NavController.navigateTo(route: AppRoute) {
    val navigator = routeNavigators[route] ?: error("No navigator registered for route: $route")
    navigator(this)
}
