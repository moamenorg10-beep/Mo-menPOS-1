package com.moamen.pos.navigation

import com.moamen.pos.data.model.User
import com.moamen.pos.domain.feature.FeatureGate
import com.moamen.pos.domain.feature.FeatureId

/**
 * الوحدة الاختيارية التي تقوم عليها الشاشة [route]، أو null إذا كانت الشاشة أساسية لا تتبع وحدة.
 * الشاشة تُفتح ما دامت وحدتها ظاهرة (تعمل أو للقراءة فقط)، فإيقاف الوحدة أو خروجها من الخطة يخفي الشاشة ولا يمسّ بياناتها.
 */
fun featureForRoute(route: AppRoute): FeatureId? =
    when (route) {
        RecipeBomRoute -> FeatureId.RECIPES
        KitchenDisplayRoute -> FeatureId.KITCHEN_DISPLAY
        else -> null
    }

/**
 * هل [user] يقدر يفتح [route]؟ نفس قواعد الصلاحيات اللي كانت جوّه `MainActivity`، ومنفصلة هنا علشان تتختبر ولتخفيف الملف.
 * من غير مستخدم مسجّل دخول: ممنوع على كل المسارات. وإن كانت وحدة الشاشة مخفية ([featureForRoute]) فالمسار ممنوع حتى لمن يملك الصلاحية.
 */
fun isRouteAllowed(
    user: User?,
    route: AppRoute,
    features: FeatureGate,
): Boolean = isRoleAllowed(user, route) && featureForRoute(route)?.let(features::isVisible) != false

/** الشق الخاص بصلاحيات المستخدم فقط من [isRouteAllowed]. */
internal fun isRoleAllowed(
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
