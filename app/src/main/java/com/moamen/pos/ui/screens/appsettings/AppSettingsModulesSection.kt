package com.moamen.pos.ui.screens.appsettings

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material.icons.Icons
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import com.moamen.pos.R
import com.moamen.pos.domain.feature.FeatureId
import com.moamen.pos.domain.feature.FeatureRegistry
import com.moamen.pos.domain.feature.FeatureSection
import com.moamen.pos.domain.feature.storeSwitch
import com.moamen.pos.domain.feature.withStoreSwitch
import com.moamen.pos.ui.icons.AccessTime
import com.moamen.pos.ui.icons.AccountBalanceWallet
import com.moamen.pos.ui.icons.Calculate
import com.moamen.pos.ui.icons.Category
import com.moamen.pos.ui.icons.Inventory
import com.moamen.pos.ui.icons.MenuBook
import com.moamen.pos.ui.icons.People
import com.moamen.pos.ui.icons.Phone
import com.moamen.pos.ui.icons.Print
import com.moamen.pos.ui.icons.QrCode
import com.moamen.pos.ui.icons.Restaurant
import com.moamen.pos.ui.icons.Star
import com.moamen.pos.ui.theme.Amber500
import com.moamen.pos.ui.theme.Amber600
import com.moamen.pos.ui.theme.Emerald600
import com.moamen.pos.ui.theme.Indigo500
import com.moamen.pos.ui.theme.Rose600
import com.moamen.pos.ui.theme.Slate100
import com.moamen.pos.ui.theme.Teal600
import com.moamen.pos.ui.theme.Violet500
import com.moamen.pos.util.AppSettings

/** صف وحدة في شاشة «الوحدات»: النصوص والأيقونة ومعرّف الاختبار. المفتاح والخطة والاعتماديات تأتي من السجل لا من هنا. */
internal data class ModuleRow(
    val id: FeatureId,
    @StringRes val title: Int,
    @StringRes val description: Int,
    val icon: ImageVector,
    val color: Color,
    val testTag: String,
)

/** مجموعة وحدات تحت عنوان واحد. */
internal data class ModuleGroup(
    val section: FeatureSection,
    @StringRes val title: Int,
    @StringRes val subtitle: Int,
    val icon: ImageVector,
    val color: Color,
    val rows: List<ModuleRow>,
)

/**
 * كل الوحدات القابلة للتفعيل من هذه الشاشة، مجمّعة بحسب الموضوع. المزامنة والنسخ التلقائي خارجها عمداً:
 * لكلٍّ منهما قسمه في تبويب «البيانات» بخياراته التفصيلية.
 */
internal fun moduleGroups(): List<ModuleGroup> = listOf(stockModules(), customerModules(), tableModules(), printingModules())

/** مجموعة المخزون والمنتجات. */
private fun stockModules(): ModuleGroup =
    ModuleGroup(
        section = FeatureSection.STOCK,
        title = R.string.modules_group_stock_title,
        subtitle = R.string.modules_group_stock_subtitle,
        icon = Icons.Default.Inventory,
        color = Teal600,
        rows =
            listOf(
                ModuleRow(
                    FeatureId.RECIPES,
                    R.string.appsettings_app_settings_ops_21,
                    R.string.appsettings_app_settings_ops_8,
                    Icons.AutoMirrored.Filled.MenuBook,
                    Indigo500,
                    "toggle_enable_recipes",
                ),
                ModuleRow(
                    FeatureId.BATCH_TRACKING,
                    R.string.appsettings_app_settings_ops_19,
                    R.string.appsettings_app_settings_ops_2,
                    Icons.Default.AccessTime,
                    Amber500,
                    "toggle_enable_batch",
                ),
                ModuleRow(
                    FeatureId.WEIGHT_SALES,
                    R.string.appsettings_app_settings_ops_23,
                    R.string.appsettings_app_settings_ops_16,
                    Icons.Default.Calculate,
                    Teal600,
                    "toggle_enable_weight",
                ),
                ModuleRow(
                    FeatureId.SCALE_BARCODE,
                    R.string.settings_scale_barcode_title,
                    R.string.settings_scale_barcode_desc,
                    Icons.Default.Calculate,
                    Teal600,
                    "toggle_scale_barcode",
                ),
                ModuleRow(
                    FeatureId.STOCK_COUNT,
                    R.string.settings_stock_count_title,
                    R.string.settings_stock_count_desc,
                    Icons.Default.Inventory,
                    Teal600,
                    "toggle_stock_count",
                ),
                ModuleRow(
                    FeatureId.REORDER,
                    R.string.settings_reorder_title,
                    R.string.settings_reorder_desc,
                    Icons.Default.Inventory,
                    Teal600,
                    "toggle_reorder",
                ),
                ModuleRow(
                    FeatureId.NESTED_CATEGORIES,
                    R.string.settings_nested_categories_title,
                    R.string.settings_nested_categories_desc,
                    Icons.Default.Category,
                    Teal600,
                    "toggle_nested_categories",
                ),
                ModuleRow(
                    FeatureId.MULTI_BARCODES,
                    R.string.settings_multi_barcodes_title,
                    R.string.settings_multi_barcodes_desc,
                    Icons.Default.QrCode,
                    Teal600,
                    "toggle_multi_barcodes",
                ),
            ),
    )

/** مجموعة العملاء. */
private fun customerModules(): ModuleGroup =
    ModuleGroup(
        section = FeatureSection.CUSTOMERS,
        title = R.string.modules_group_customers_title,
        subtitle = R.string.modules_group_customers_subtitle,
        icon = Icons.Default.People,
        color = Rose600,
        rows =
            listOf(
                ModuleRow(
                    FeatureId.CREDIT_SALES,
                    R.string.appsettings_app_settings_pos_14,
                    R.string.appsettings_app_settings_pos_12,
                    Icons.Default.AccountBalanceWallet,
                    Rose600,
                    "toggle_credit_sales",
                ),
                ModuleRow(
                    FeatureId.LOYALTY_POINTS,
                    R.string.appsettings_app_settings_pos_25,
                    R.string.appsettings_app_settings_pos_9,
                    Icons.Default.Star,
                    Amber500,
                    "toggle_loyalty_points",
                ),
                ModuleRow(
                    FeatureId.CALLER_ID,
                    R.string.settings_caller_id_title,
                    R.string.settings_caller_id_desc,
                    Icons.Default.Phone,
                    Teal600,
                    "toggle_caller_id",
                ),
            ),
    )

/** مجموعة الطاولات والمطبخ. */
private fun tableModules(): ModuleGroup =
    ModuleGroup(
        section = FeatureSection.TABLES,
        title = R.string.modules_group_tables_title,
        subtitle = R.string.modules_group_tables_subtitle,
        icon = Icons.Default.Restaurant,
        color = Emerald600,
        rows =
            listOf(
                ModuleRow(
                    FeatureId.TABLE_NUMBERS,
                    R.string.settings_table_numbers_title,
                    R.string.settings_table_numbers_desc,
                    Icons.Default.Restaurant,
                    Amber600,
                    "toggle_table_numbers",
                ),
                ModuleRow(
                    FeatureId.TABLE_MAP,
                    R.string.settings_table_map_title,
                    R.string.settings_table_map_desc,
                    Icons.Default.Restaurant,
                    Emerald600,
                    "toggle_table_map",
                ),
                ModuleRow(
                    FeatureId.KITCHEN_BATCHES,
                    R.string.settings_kitchen_batches_title,
                    R.string.settings_kitchen_batches_desc,
                    Icons.Default.Restaurant,
                    Emerald600,
                    "toggle_kitchen_batches",
                ),
                ModuleRow(
                    FeatureId.KITCHEN_DISPLAY,
                    R.string.settings_kitchen_display_title,
                    R.string.settings_kitchen_display_desc,
                    Icons.Default.AccessTime,
                    Emerald600,
                    "toggle_kitchen_display",
                ),
            ),
    )

/** مجموعة الطباعة. */
private fun printingModules(): ModuleGroup =
    ModuleGroup(
        section = FeatureSection.PRINTING,
        title = R.string.modules_group_printing_title,
        subtitle = R.string.modules_group_printing_subtitle,
        icon = Icons.Default.Print,
        color = Indigo500,
        rows =
            listOf(
                ModuleRow(
                    FeatureId.PRINT_STATIONS,
                    R.string.settings_multi_print_stations_title,
                    R.string.settings_multi_print_stations_desc,
                    Icons.Default.Print,
                    Indigo500,
                    "toggle_multi_print_stations",
                ),
                ModuleRow(
                    FeatureId.A4_PRINTING,
                    R.string.settings_a4_printing_title,
                    R.string.settings_a4_printing_desc,
                    Icons.Default.Print,
                    Indigo500,
                    "toggle_a4_printing",
                ),
                ModuleRow(
                    FeatureId.WAREHOUSE_PRINTING,
                    R.string.settings_warehouse_printing_title,
                    R.string.settings_warehouse_printing_desc,
                    Icons.Default.Print,
                    Indigo500,
                    "toggle_warehouse_printing",
                ),
                ModuleRow(
                    FeatureId.AUTO_DISCOVERY,
                    R.string.settings_auto_discovery_title,
                    R.string.settings_auto_discovery_desc,
                    Icons.Default.Print,
                    Indigo500,
                    "toggle_auto_discovery",
                ),
            ),
    )

/**
 * نسخة من الإعدادات بمفتاح الوحدة [id] على [on]. الوصفات تتحكم كذلك في بطاقتها وصفّها في القائمة الجانبية
 * (كما كان مفتاحها القديم يفعل)، فلا تبقى بطاقة وصفات ظاهرة لوحدة مغلقة.
 */
internal fun AppSettings.withModule(
    id: FeatureId,
    on: Boolean,
): AppSettings {
    val updated = withStoreSwitch(id, on)
    return if (id == FeatureId.RECIPES) updated.copy(showRecipeBomCard = on, showRecipeBomDrawer = on) else updated
}

/**
 * الوحدات التي يعتمد عليها [id] ومفتاحها في المتجر مغلق الآن. غير فارغة تعني أن تفعيل [id] مرفوض حتى تُفعَّل
 * (قاعدة الخطة: لا تفعيل لوحدة قبل وحدتها المعتمدة). الفحص على مفاتيح المتجر لا على الخطة، فمنعُ الخطة له علامته الخاصة.
 */
internal fun missingModuleDependencies(
    settings: AppSettings,
    id: FeatureId,
): List<FeatureId> = FeatureRegistry.default[id].dependsOn.filter { !settings.storeSwitch(it, syncLinked = false) }

/**
 * تبويب «الوحدات»: قائمة مولَّدة من [moduleGroups]، مفتاح لكل وحدة. الوحدة التي لا تشملها خطة الترخيص
 * يظهر عليها «تتطلب الخطة المتقدمة» ولا يمكن تفعيلها، وإن كانت مفعّلة من قبل (تخفيض خطة) يبقى مفتاحها
 * قابلاً للإيقاف فقط، وتبقى بياناتها مقروءة ولا يُحذف منها شيء.
 * نصوص القسم وكلمات بحثه في `strings.xml` (قاعدة `no-arabic-literals`).
 *
 * اسم الدالة بحرف صغير عمدًا لنفس سبب `appSettingsDiagnosticsSection` (detekt `FunctionNaming`).
 */
fun LazyListScope.appSettingsModulesSection(
    uiState: AppSettingsScreenState,
    context: Context,
    applyAndSave: (AppSettings) -> Boolean,
) {
    val settings by uiState.settings
    val searchQuery by uiState.searchQuery
    if (searchQuery.isNotBlank() && !matchesSettingsSearch(searchQuery, context.getString(R.string.settings_modules_keywords))) return
    val groups = moduleGroups()
    val titles = groups.flatMap { it.rows }.associate { it.id to it.title }
    groups.forEach { group ->
        item {
            CategoryHeader(
                title = stringResource(group.title),
                subtitle = stringResource(group.subtitle),
                icon = group.icon,
                iconColor = group.color,
            )
        }
        item {
            SettingsCard {
                group.rows.forEachIndexed { index, row ->
                    if (index > 0) HorizontalDivider(color = Slate100)
                    val enabledByStore = settings.storeSwitch(row.id, syncLinked = false)
                    val included = uiState.features.isIncludedInPlan(row.id)
                    val missing = missingModuleDependencies(settings, row.id)
                    val blocked = missing.isNotEmpty() && !enabledByStore
                    var description = stringResource(row.description)
                    if (!included) description += "\n" + stringResource(R.string.modules_plan_required)
                    if (blocked) {
                        val names = missing.map { stringResource(titles.getValue(it)) }
                        val separator = stringResource(R.string.modules_list_separator)
                        description += "\n" + stringResource(R.string.modules_requires, names.joinToString(separator))
                    }
                    FeatureToggleItem(
                        title = stringResource(row.title),
                        description = description,
                        icon = row.icon,
                        iconColor = if (included) row.color else Violet500,
                        checked = enabledByStore,
                        onCheckedChange = { on -> if (!on || missing.isEmpty()) applyAndSave(settings.withModule(row.id, on)) },
                        testTag = row.testTag,
                        enabled = (included && !blocked) || enabledByStore,
                    )
                }
            }
        }
    }
}
