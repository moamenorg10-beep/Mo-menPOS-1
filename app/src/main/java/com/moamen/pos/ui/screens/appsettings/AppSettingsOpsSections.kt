package com.moamen.pos.ui.screens.appsettings

import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material.icons.Icons
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.moamen.pos.R
import com.moamen.pos.ui.icons.AccessTime
import com.moamen.pos.ui.icons.AccountBalanceWallet
import com.moamen.pos.ui.icons.Assessment
import com.moamen.pos.ui.icons.Calculate
import com.moamen.pos.ui.icons.Inventory
import com.moamen.pos.ui.icons.LocalAtm
import com.moamen.pos.ui.icons.MenuBook
import com.moamen.pos.ui.icons.NotificationsActive
import com.moamen.pos.ui.icons.Print
import com.moamen.pos.ui.icons.ReceiptLong
import com.moamen.pos.ui.icons.Warning
import com.moamen.pos.ui.theme.Amber500
import com.moamen.pos.ui.theme.Amber600
import com.moamen.pos.ui.theme.Emerald600
import com.moamen.pos.ui.theme.Indigo500
import com.moamen.pos.ui.theme.Red500
import com.moamen.pos.ui.theme.Red600
import com.moamen.pos.ui.theme.Sky600
import com.moamen.pos.ui.theme.Slate100
import com.moamen.pos.ui.theme.Teal600
import com.moamen.pos.ui.theme.Violet500
import com.moamen.pos.util.AppSettings

@OptIn(ExperimentalMaterial3Api::class)
fun LazyListScope.AppSettingsRecipesSection(
    uiState: AppSettingsScreenState,
    applyAndSave: (AppSettings) -> Boolean,
) {
    var settings by uiState.settings
    var searchQuery by uiState.searchQuery
    // =========================================================================
    // 4. محرك الوصفات والتكلفة والمخزون
    // =========================================================================
    if (searchQuery.isBlank() || matchesSettingsSearch(searchQuery, AppSettingsKeywords.RECIPES)) {
        item {
            CategoryHeader(
                title = "محرك الوصفات والمخزون والتكاليف (BOM)",
                subtitle = "إدارة خصم المقادير وحساب تكلفة الأطباق وهامش الربح الحقيقي",
                icon = Icons.AutoMirrored.Filled.MenuBook,
                iconColor = Violet500,
            )
        }

        item {
            SettingsCard {
                FeatureToggleItem(
                    title = "تفعيل محرك الوصفات والتركيبات (Recipes/BOM)",
                    description = "إظهار نوع منتج «وصفة» وشاشة الوصفات في الرئيسية والقائمة الجانبية. عند التعطيل لا يمكن إنشاء منتجات جديدة بوصفة",
                    icon = Icons.AutoMirrored.Filled.MenuBook,
                    iconColor = Indigo500,
                    checked = settings.enableRecipes,
                    onCheckedChange = { applyAndSave(settings.copy(enableRecipes = it, showRecipeBomCard = it, showRecipeBomDrawer = it)) },
                    testTag = "toggle_enable_recipes",
                )
                HorizontalDivider(color = Slate100)

                FeatureToggleItem(
                    title = "تفعيل تتبع الصلاحية والتشغيلات (Batch Tracking)",
                    description = "إتاحة نوع منتج «تشغيلات» (FEFO) وإظهار تنبيهات قرب الانتهاء في الرئيسية",
                    icon = Icons.Default.AccessTime,
                    iconColor = Amber500,
                    checked = settings.enableBatchTracking,
                    onCheckedChange = { applyAndSave(settings.copy(enableBatchTracking = it)) },
                    testTag = "toggle_enable_batch",
                )
                HorizontalDivider(color = Slate100)

                FeatureToggleItem(
                    title = "دعم الموازين والبيع بالوزن (Weight Scales)",
                    description = "السماح بالكميات العشرية (وزن) للأصناف في فئات «وزن / عشري». عند التعطيل تُقبل كميات صحيحة فقط",
                    icon = Icons.Default.Calculate,
                    iconColor = Teal600,
                    checked = settings.enableWeightSales,
                    onCheckedChange = { applyAndSave(settings.copy(enableWeightSales = it)) },
                    testTag = "toggle_enable_weight",
                )
                HorizontalDivider(color = Slate100)

                FeatureToggleItem(
                    title = "منع بيع الأصناف منتهية الصلاحية",
                    description = "رفض البيع من التشغيلات التي انتهت صلاحيتها (يفيد الصيدليات والأغذية)",
                    icon = Icons.Default.Warning,
                    iconColor = Amber600,
                    checked = settings.blockExpiredSales,
                    onCheckedChange = { applyAndSave(settings.copy(blockExpiredSales = it)) },
                    testTag = "toggle_block_expired",
                )
                HorizontalDivider(color = Slate100)

                FeatureToggleItem(
                    title = "تفعيل تحويل الوحدات للمخزون",
                    description = "إتاحة إدارة وحدات التحويل للخامات (كيلو/جرام، كرتونة/قطعة...)",
                    icon = Icons.Default.Calculate,
                    iconColor = Teal600,
                    checked = settings.enableUnitConversion,
                    onCheckedChange = { applyAndSave(settings.copy(enableUnitConversion = it)) },
                    testTag = "toggle_unit_conversion",
                )
                HorizontalDivider(color = Slate100)

                FeatureToggleItem(
                    title = "استخدام تحويل الوحدات في المشتريات",
                    description = "إدخال كميات الشراء بوحدة مختلفة عن وحدة المخزون. يتطلب تفعيل تحويل الوحدات",
                    icon = Icons.Default.Calculate,
                    iconColor = Teal600,
                    checked = settings.enablePurchaseUnitConversion && settings.enableUnitConversion,
                    onCheckedChange = { applyAndSave(settings.copy(enablePurchaseUnitConversion = it)) },
                    testTag = "toggle_purchase_unit_conversion",
                    enabled = settings.enableUnitConversion,
                )
                HorizontalDivider(color = Slate100)

                FeatureToggleItem(
                    title = "الخصم التلقائي للمكونات من المخزون فور البيع",
                    description = "إنقاص كميات المواد الخام تلقائياً بناءً على شجرة الوصفة المحددة للوجبة",
                    icon = Icons.Default.Inventory,
                    iconColor = Violet500,
                    checked = settings.enableAutoBomDeduction,
                    onCheckedChange = { applyAndSave(settings.copy(enableAutoBomDeduction = it)) },
                    testTag = "toggle_auto_bom",
                )
                HorizontalDivider(color = Slate100)

                FeatureToggleItem(
                    title = "إظهار تكلفة المواد وهامش الربح الفعلي",
                    description = "عرض التكلفة المقدرة ونسبة الربح في شاشات الإدارة وشجرة الوصفات",
                    icon = Icons.Default.Assessment,
                    iconColor = Emerald600,
                    checked = settings.showFoodCostAndMargins,
                    onCheckedChange = { applyAndSave(settings.copy(showFoodCostAndMargins = it)) },
                    testTag = "toggle_food_cost_margins",
                )
                HorizontalDivider(color = Slate100)

                FeatureToggleItem(
                    title = "شارة وتنبيهات نواقص المخزون في شريط التطبيق",
                    description = "إظهار عداد بالأصناف التي أوشكت على النفاد في الترويسة الرئيسية",
                    icon = Icons.Default.NotificationsActive,
                    iconColor = Red500,
                    checked = settings.enableLowStockBadge,
                    onCheckedChange = { applyAndSave(settings.copy(enableLowStockBadge = it)) },
                    testTag = "toggle_low_stock_badge",
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
fun LazyListScope.AppSettingsTreasurySection(
    uiState: AppSettingsScreenState,
    applyAndSave: (AppSettings) -> Boolean,
) {
    var settings by uiState.settings
    var searchQuery by uiState.searchQuery
    // =========================================================================
    // 5. الخزينة والرقابة المالية
    // =========================================================================
    if (searchQuery.isBlank() || matchesSettingsSearch(searchQuery, AppSettingsKeywords.TREASURY)) {
        item {
            CategoryHeader(
                title = "الخزينة والصندوق والرقابة المالية",
                subtitle = "التحكم في حركة السيولة النقدية وتسجيل المصروفات",
                icon = Icons.Default.LocalAtm,
                iconColor = Amber500,
            )
        }

        item {
            SettingsCard {
                FeatureToggleItem(
                    title = "إلزام إدخال عهدة افتتاحية عند بدء الوردية",
                    description = "منع فتح وردية بعهدة صفر؛ يجب إدخال مبلغ أكبر من صفر",
                    icon = Icons.Default.LocalAtm,
                    iconColor = Amber500,
                    checked = settings.requireOpeningCash,
                    onCheckedChange = { applyAndSave(settings.copy(requireOpeningCash = it)) },
                    testTag = "toggle_require_opening_cash",
                )
                HorizontalDivider(color = Slate100)

                FeatureToggleItem(
                    title = "إلزام كتابة سبب وملاحظات عند تسجيل المصروفات",
                    description = "منع تسجيل أي حركة صرف بدون إيضاح البيان والملاحظات لزيادة التدقيق",
                    icon = Icons.Default.AccountBalanceWallet,
                    iconColor = Red600,
                    checked = settings.requireExpenseNotes,
                    onCheckedChange = { applyAndSave(settings.copy(requireExpenseNotes = it)) },
                    testTag = "toggle_require_expense_notes",
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
fun LazyListScope.AppSettingsInvoicesSection(
    uiState: AppSettingsScreenState,
    applyAndSave: (AppSettings) -> Boolean,
) {
    var settings by uiState.settings
    var searchQuery by uiState.searchQuery
    // =========================================================================
    // 6. الفواتير والطباعة والإيصالات
    // =========================================================================
    if (searchQuery.isBlank() || matchesSettingsSearch(searchQuery, AppSettingsKeywords.INVOICES)) {
        item {
            CategoryHeader(
                title = "الفواتير والطباعة والإيصالات",
                subtitle = "خيارات ظهور نافذة الإيصال بعد كل عملية بيع",
                icon = Icons.AutoMirrored.Filled.ReceiptLong,
                iconColor = Sky600,
            )
        }

        item {
            SettingsCard {
                FeatureToggleItem(
                    title = "الفتح التلقائي لنافذة الإيصال الحراري بعد كل عملية بيع",
                    description = "إظهار معاينة الإيصال وزر الطباعة ومشاركة الفاتورة فور الدفع",
                    icon = Icons.AutoMirrored.Filled.ReceiptLong,
                    iconColor = Sky600,
                    checked = settings.autoShowReceiptDialog,
                    onCheckedChange = { applyAndSave(settings.copy(autoShowReceiptDialog = it)) },
                    testTag = "toggle_auto_receipt_dialog",
                )
                HorizontalDivider(color = Slate100)

                FeatureToggleItem(
                    title = stringResource(R.string.settings_multi_print_stations_title),
                    description = stringResource(R.string.settings_multi_print_stations_desc),
                    icon = Icons.Default.Print,
                    iconColor = Indigo500,
                    checked = settings.enableMultiPrintStations,
                    onCheckedChange = { applyAndSave(settings.copy(enableMultiPrintStations = it)) },
                    testTag = "toggle_multi_print_stations",
                )
            }
        }
    }
}
