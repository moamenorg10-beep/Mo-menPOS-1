package com.moamen.pos.ui.screens.dashboard

import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.moamen.pos.data.model.Expense
import com.moamen.pos.data.model.StockItem
import com.moamen.pos.domain.feature.FeatureGate
import com.moamen.pos.domain.feature.FeatureId
import com.moamen.pos.ui.icons.AccountBalanceWallet
import com.moamen.pos.ui.icons.Assessment
import com.moamen.pos.ui.icons.Inventory
import com.moamen.pos.ui.icons.LocalAtm
import com.moamen.pos.ui.icons.LocalShipping
import com.moamen.pos.ui.icons.People
import com.moamen.pos.ui.icons.ShoppingCart
import com.moamen.pos.ui.theme.Amber600
import com.moamen.pos.ui.theme.Blue0051C7
import com.moamen.pos.ui.theme.Green700
import com.moamen.pos.ui.theme.Indigo700
import com.moamen.pos.ui.theme.Orange700
import com.moamen.pos.ui.theme.Red600
import com.moamen.pos.ui.theme.Sky600
import com.moamen.pos.ui.theme.SystemBlue
import com.moamen.pos.ui.theme.SystemCyan
import com.moamen.pos.ui.theme.SystemGreen
import com.moamen.pos.ui.theme.SystemIndigo
import com.moamen.pos.ui.theme.SystemOrange
import com.moamen.pos.ui.theme.SystemPurple
import com.moamen.pos.ui.theme.SystemRed
import com.moamen.pos.ui.theme.SystemYellow
import com.moamen.pos.ui.theme.Violet700
import com.moamen.pos.util.AppSettings
import com.moamen.pos.util.Money

data class ArabicDashboardItem(
    val id: String,
    val titleAr: String,
    val subtitle: String,
    val icon: ImageVector,
    val gradientStart: Color,
    val gradientEnd: Color,
    val badgeCount: Int = 0,
)

fun buildDashboardItems(
    appSettings: AppSettings,
    cashBalance: Double,
    expenses: List<Expense>,
    ingredients: List<StockItem>,
    lowStockItems: List<StockItem>,
): List<ArabicDashboardItem> =
    listOf(
        ArabicDashboardItem(
            id = "sales_pos",
            titleAr = "المبيعات",
            subtitle = "نقطة البيع والكاشير",
            icon = Icons.Default.ShoppingCart,
            gradientStart = SystemBlue, // iOS Blue
            gradientEnd = Blue0051C7,
            badgeCount = 0,
        ),
        ArabicDashboardItem(
            id = "purchases",
            titleAr = "المشتريات",
            subtitle = "فواتير التوريد والمواد",
            icon = Icons.Default.Inventory,
            gradientStart = SystemOrange, // iOS Orange
            gradientEnd = Orange700,
            badgeCount = 0,
        ),
        ArabicDashboardItem(
            id = "customers",
            titleAr = "العملاء",
            subtitle = "سجل وبيانات العملاء",
            icon = Icons.Default.People,
            gradientStart = SystemCyan, // iOS Cyan / Sky
            gradientEnd = Sky600,
            badgeCount = 0,
        ),
        ArabicDashboardItem(
            id = "suppliers",
            titleAr = "الموردين",
            subtitle = "سلاسل الإمداد والتجار",
            icon = Icons.Default.LocalShipping,
            gradientStart = SystemGreen, // iOS Green
            gradientEnd = Green700,
            badgeCount = 0,
        ),
        ArabicDashboardItem(
            id = "cash_safe",
            titleAr = "الصندوق",
            subtitle = "${Money.format(cashBalance.toLong(), true, appSettings.currencySymbol)}",
            icon = Icons.Default.LocalAtm,
            gradientStart = SystemYellow, // iOS Gold / Yellow
            gradientEnd = Amber600,
            badgeCount = 0,
        ),
        ArabicDashboardItem(
            id = "expenses",
            titleAr = "المصروفات",
            subtitle = "${Money.format(expenses.sumOf { it.amount })} ${appSettings.currencySymbol}",
            icon = Icons.Default.AccountBalanceWallet,
            gradientStart = SystemRed, // iOS Coral Red
            gradientEnd = Red600,
            badgeCount = 0,
        ),
        ArabicDashboardItem(
            id = "inventory",
            titleAr = "المخزون",
            subtitle = "${ingredients.size} مواد خام",
            icon = Icons.Default.Inventory,
            gradientStart = SystemIndigo, // iOS Indigo
            gradientEnd = Indigo700,
            badgeCount = if (appSettings.enableLowStockBadge) lowStockItems.size else 0,
        ),
        ArabicDashboardItem(
            id = "reports",
            titleAr = "الاستعلامات",
            subtitle = "تقارير الأرباح والتكلفة",
            icon = Icons.Default.Assessment,
            gradientStart = SystemPurple, // iOS Purple
            gradientEnd = Violet700,
            badgeCount = 0,
        ),
    )

/** يُبقي البطاقات المفعّلة من الإعدادات فقط، بالترتيب نفسه. */
fun filterDashboardItems(
    allDashboardItems: List<ArabicDashboardItem>,
    appSettings: AppSettings,
    features: FeatureGate,
): List<ArabicDashboardItem> =
    allDashboardItems.filter { item ->
        when (item.id) {
            "sales_pos" -> true
            "purchases" -> appSettings.showPurchasesCard
            "customers" -> appSettings.showCustomersCard
            "suppliers" -> appSettings.showSuppliersCard
            "cash_safe" -> appSettings.showCashDrawerCard
            "expenses" -> appSettings.showExpensesCard
            "inventory" -> appSettings.showInventoryCard
            "reports" -> appSettings.showReportsCard
            "products" -> appSettings.showProductsCard
            "returns" -> appSettings.showReturnsCard
            "recipe_bom" -> appSettings.showRecipeBomCard && features.isVisible(FeatureId.RECIPES, appSettings)
            else -> true
        }
    }
