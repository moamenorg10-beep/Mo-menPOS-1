package com.moamen.pos.navigation

import com.moamen.pos.data.model.User

/**
 * هل [user] يقدر يفتح [route]؟ نفس قواعد الصلاحيات اللي كانت جوّه `MainActivity`، ومنفصلة هنا علشان تتختبر ولتخفيف الملف.
 * من غير مستخدم مسجّل دخول: ممنوع على كل المسارات.
 */
fun isRouteAllowed(
    user: User?,
    route: AppRoute,
): Boolean =
    when (route) {
        SalesPosRoute, KitchenDisplayRoute -> user?.canAccessPos == true
        InventoryRoute, ProductsRoute -> user?.canAccessInventory == true
        ReportsRoute, OrdersHistoryRoute -> user?.canAccessReports == true
        PurchasesRoute -> user?.canAccessPurchases == true
        ExpensesRoute -> user?.canAccessExpenses == true
        CashSafeRoute -> user?.canAccessCashSafe == true
        ReturnsRoute -> user?.canAccessReturns == true
        RecipeBomRoute -> user?.canAccessRecipes == true
        ShiftsRoute -> user?.canAccessShifts == true
        AppSettingsRoute, PrinterSettingsRoute, BackupRestoreRoute, SyncSettingsRoute -> user?.canAccessSettings == true
        UserPermissionsRoute -> user?.canManageUsers == true
        CustomersRoute, SuppliersRoute -> user?.canAccessPos == true
        else -> user != null
    }
