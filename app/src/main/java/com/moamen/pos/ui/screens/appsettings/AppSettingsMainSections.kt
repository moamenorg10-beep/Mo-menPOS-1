package com.moamen.pos.ui.screens.appsettings

import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material.icons.Icons
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.testTag
import com.moamen.pos.ui.icons.AccountBalanceWallet
import com.moamen.pos.ui.icons.Assessment
import com.moamen.pos.ui.icons.AssignmentReturn
import com.moamen.pos.ui.icons.Inventory
import com.moamen.pos.ui.icons.LocalAtm
import com.moamen.pos.ui.icons.LocalShipping
import com.moamen.pos.ui.icons.MenuBook
import com.moamen.pos.ui.icons.People
import com.moamen.pos.ui.icons.PointOfSale
import com.moamen.pos.ui.icons.Print
import com.moamen.pos.ui.icons.SettingsBackupRestore
import com.moamen.pos.ui.icons.Storefront
import com.moamen.pos.ui.theme.Indigo500
import com.moamen.pos.ui.theme.Rose600
import com.moamen.pos.ui.theme.Sky600
import com.moamen.pos.ui.theme.Slate100
import com.moamen.pos.ui.theme.SystemBlue
import com.moamen.pos.ui.theme.SystemCyan
import com.moamen.pos.ui.theme.SystemGreen
import com.moamen.pos.ui.theme.SystemIndigo
import com.moamen.pos.ui.theme.SystemOrange
import com.moamen.pos.ui.theme.SystemPurple
import com.moamen.pos.ui.theme.SystemRed
import com.moamen.pos.ui.theme.SystemYellow
import com.moamen.pos.ui.theme.Teal600
import com.moamen.pos.util.AppSettings

@OptIn(ExperimentalMaterial3Api::class)
fun LazyListScope.AppSettingsMainCardsSection(
    uiState: AppSettingsScreenState,
    applyAndSave: (AppSettings) -> Boolean,
) {
    var settings by uiState.settings
    var searchQuery by uiState.searchQuery
    // =========================================================================
    // 1. أقسام وبطاقات الواجهة الرئيسية
    // =========================================================================
    if (searchQuery.isBlank() || matchesSettingsSearch(searchQuery, AppSettingsKeywords.MAIN_CARDS)) {
        item {
            CategoryHeader(
                title = "بطاقات وأقسام الواجهة الرئيسية",
                subtitle = "إظهار أو إخفاء البطاقات الكبيرة في شاشة البداية",
                icon = Icons.Default.PointOfSale,
                iconColor = SystemBlue,
            )
        }

        item {
            SettingsCard {
                FeatureToggleItem(
                    title = "بطاقة دليل المنتجات والأصناف",
                    description = "إظهار قسم إدارة المنتجات، الأسعار، الباركود، الصلاحية والمخزون لكافة الأنشطة",
                    icon = Icons.Default.Storefront,
                    iconColor = Sky600,
                    checked = settings.showProductsCard,
                    onCheckedChange = { applyAndSave(settings.copy(showProductsCard = it)) },
                    testTag = "toggle_products_card",
                )
                HorizontalDivider(color = Slate100)

                FeatureToggleItem(
                    title = "بطاقة المشتريات والتوريد",
                    description = "إظهار قسم تسجيل فواتير الشراء وتوريد المواد الخام للمخزن",
                    icon = Icons.Default.Inventory,
                    iconColor = SystemOrange,
                    checked = settings.showPurchasesCard,
                    onCheckedChange = { applyAndSave(settings.copy(showPurchasesCard = it)) },
                    testTag = "toggle_purchases_card",
                )
                HorizontalDivider(color = Slate100)

                FeatureToggleItem(
                    title = "بطاقة العملاء وحساباتهم",
                    description = "إظهار قسم سجل بيانات العملاء، أرقام الهواتف ونقاط الولاء",
                    icon = Icons.Default.People,
                    iconColor = SystemCyan,
                    checked = settings.showCustomersCard,
                    onCheckedChange = { applyAndSave(settings.copy(showCustomersCard = it)) },
                    testTag = "toggle_customers_card",
                )
                HorizontalDivider(color = Slate100)

                FeatureToggleItem(
                    title = "بطاقة الموردين والتجار",
                    description = "إظهار قسم سجل بيانات الموردين وسلاسل الإمداد ومجالات التوريد",
                    icon = Icons.Default.LocalShipping,
                    iconColor = SystemGreen,
                    checked = settings.showSuppliersCard,
                    onCheckedChange = { applyAndSave(settings.copy(showSuppliersCard = it)) },
                    testTag = "toggle_suppliers_card",
                )
                HorizontalDivider(color = Slate100)

                FeatureToggleItem(
                    title = "بطاقة الصندوق والخزينة والسيولة",
                    description = "إظهار رصيد النقدية وسجل الإيداعات والسحوبات النقدية المباشرة",
                    icon = Icons.Default.LocalAtm,
                    iconColor = SystemYellow,
                    checked = settings.showCashDrawerCard,
                    onCheckedChange = { applyAndSave(settings.copy(showCashDrawerCard = it)) },
                    testTag = "toggle_cash_safe_card",
                )
                HorizontalDivider(color = Slate100)

                FeatureToggleItem(
                    title = "بطاقة المصروفات والتشغيل",
                    description = "إظهار قسم تسجيل المصروفات وفواتير الكهرباء والرواتب والنثريات",
                    icon = Icons.Default.AccountBalanceWallet,
                    iconColor = SystemRed,
                    checked = settings.showExpensesCard,
                    onCheckedChange = { applyAndSave(settings.copy(showExpensesCard = it)) },
                    testTag = "toggle_expenses_card",
                )
                HorizontalDivider(color = Slate100)

                FeatureToggleItem(
                    title = "بطاقة المخزون والمواد الخام",
                    description = "إظهار قسم إدارة أرصدة المواد الخام وتنبيهات نفاد المخزون",
                    icon = Icons.Default.Inventory,
                    iconColor = SystemIndigo,
                    checked = settings.showInventoryCard,
                    onCheckedChange = { applyAndSave(settings.copy(showInventoryCard = it)) },
                    testTag = "toggle_inventory_card",
                )
                HorizontalDivider(color = Slate100)

                FeatureToggleItem(
                    title = "بطاقة الاستعلامات والتقارير المالية",
                    description = "إظهار تقارير الأرباح، المبيعات اليومية، وتكلفة المنتجات والهامش",
                    icon = Icons.Default.Assessment,
                    iconColor = SystemPurple,
                    checked = settings.showReportsCard,
                    onCheckedChange = { applyAndSave(settings.copy(showReportsCard = it)) },
                    testTag = "toggle_reports_card",
                )
                HorizontalDivider(color = Slate100)

                FeatureToggleItem(
                    title = "بطاقة المرتجعات واسترداد المبيعات",
                    description = "إظهار بطاقة المرتجعات وإشعارات الخصم والاسترجاع بالواجهة",
                    icon = Icons.AutoMirrored.Filled.AssignmentReturn,
                    iconColor = Rose600,
                    checked = settings.showReturnsCard,
                    onCheckedChange = { applyAndSave(settings.copy(showReturnsCard = it)) },
                    testTag = "toggle_returns_card",
                )
                HorizontalDivider(color = Slate100)

                FeatureToggleItem(
                    title = "بطاقة الرسيبي وشجرة الوصفات",
                    description = "إظهار بطاقة محرك شجرة الوصفات والتكلفة وتراكيب المنتجات بالواجهة",
                    icon = Icons.AutoMirrored.Filled.MenuBook,
                    iconColor = Indigo500,
                    checked = settings.showRecipeBomCard && settings.enableRecipes,
                    onCheckedChange = { applyAndSave(settings.copy(showRecipeBomCard = it)) },
                    testTag = "toggle_recipe_bom_card",
                    enabled = settings.enableRecipes,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
fun LazyListScope.AppSettingsDrawerSection(
    uiState: AppSettingsScreenState,
    applyAndSave: (AppSettings) -> Boolean,
) {
    var settings by uiState.settings
    var searchQuery by uiState.searchQuery
    // =========================================================================
    // 2. أقسام القائمة الجانبية
    // =========================================================================
    if (searchQuery.isBlank() || matchesSettingsSearch(searchQuery, AppSettingsKeywords.DRAWER)) {
        item {
            CategoryHeader(
                title = "أقسام القائمة الجانبية (Sidebar)",
                subtitle = "التحكم في ظهور الأدوات الخاصة في القائمة الجانبية",
                icon = Icons.AutoMirrored.Filled.MenuBook,
                iconColor = Indigo500,
            )
        }

        item {
            SettingsCard {
                FeatureToggleItem(
                    title = "دليل المنتجات والأصناف في القائمة",
                    description = "إظهار زر الوصول السريع لدليل المنتجات والباركود في القائمة الجانبية",
                    icon = Icons.Default.Storefront,
                    iconColor = Sky600,
                    checked = settings.showProductsDrawer,
                    onCheckedChange = { applyAndSave(settings.copy(showProductsDrawer = it)) },
                    testTag = "toggle_products_drawer",
                )
                HorizontalDivider(color = Slate100)

                FeatureToggleItem(
                    title = "محرك شجرة الوصفات وحساب التكلفة (BOM)",
                    description = "إظهار زر الدخول لمحرك نسب المكونات والربحية وتكلفة الوجبات",
                    icon = Icons.AutoMirrored.Filled.MenuBook,
                    iconColor = Indigo500,
                    checked = settings.showRecipeBomDrawer && settings.enableRecipes,
                    onCheckedChange = { applyAndSave(settings.copy(showRecipeBomDrawer = it)) },
                    testTag = "toggle_recipe_drawer",
                    enabled = settings.enableRecipes,
                )
                HorizontalDivider(color = Slate100)

                FeatureToggleItem(
                    title = "قسم المرتجعات واسترداد المبيعات",
                    description = "إظهار تبويب إرجاع الفواتير وخصم الصندوق واستعادة المخزون في القائمة الجانبية",
                    icon = Icons.AutoMirrored.Filled.AssignmentReturn,
                    iconColor = Rose600,
                    checked = settings.showReturnsDrawer,
                    onCheckedChange = { applyAndSave(settings.copy(showReturnsDrawer = it)) },
                    testTag = "toggle_returns_drawer",
                )
                HorizontalDivider(color = Slate100)

                FeatureToggleItem(
                    title = "النسخ الاحتياطي واسترجاع البيانات وإكسيل",
                    description = "إظهار خيارات حفظ واسترجاع النسخ السحابية والمحلية وملفات CSV",
                    icon = Icons.Default.SettingsBackupRestore,
                    iconColor = Sky600,
                    checked = settings.showBackupRestoreDrawer,
                    onCheckedChange = { applyAndSave(settings.copy(showBackupRestoreDrawer = it)) },
                    testTag = "toggle_backup_drawer",
                )
                HorizontalDivider(color = Slate100)

                FeatureToggleItem(
                    title = "إعدادات الطابعات الحرارية والأجهزة (ESC/POS)",
                    description = "إظهار تبويب إعدادات طابعات البلوتوث والشبكة وتخصيص حجم الورق",
                    icon = Icons.Default.Print,
                    iconColor = Teal600,
                    checked = settings.showPrinterDrawer,
                    onCheckedChange = { applyAndSave(settings.copy(showPrinterDrawer = it)) },
                    testTag = "toggle_printer_drawer",
                )
                HorizontalDivider(color = Slate100)

                FeatureToggleItem(
                    title = "تبويب إدارة الورديات وتقفيل الكاشير (Z-Report)",
                    description = "إظهار قسم الورديات وتقفيل الصندوق وجرد الكاشير في القائمة الجانبية",
                    icon = Icons.Default.PointOfSale,
                    iconColor = Sky600,
                    checked = settings.showShiftsDrawer,
                    onCheckedChange = { applyAndSave(settings.copy(showShiftsDrawer = it)) },
                    testTag = "toggle_shifts_drawer",
                )
            }
        }
    }
}
