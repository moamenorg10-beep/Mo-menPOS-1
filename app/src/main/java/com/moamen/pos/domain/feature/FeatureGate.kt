package com.moamen.pos.domain.feature

import com.moamen.pos.util.AppSettings

/**
 * مفتاح التفعيل الذي اختاره المتجر للوحدة [id]، مقروءاً من الإعدادات الحالية.
 * هذا هو المكان الوحيد الذي يربط معرّف الوحدة بحقل `AppSettings`، و`when` شاملة فلا تُضاف وحدة بلا ربط.
 *
 * @param syncLinked true إذا كان المتجر مربوطاً بالمزامنة (مفعّلة أو موقوفة مؤقتاً)، لأن المزامنة ليست حقلاً في الإعدادات.
 */
internal fun AppSettings.storeSwitch(
    id: FeatureId,
    syncLinked: Boolean,
): Boolean =
    when (id) {
        FeatureId.RECIPES -> enableRecipes
        FeatureId.BATCH_TRACKING -> enableBatchTracking
        FeatureId.WEIGHT_SALES -> enableWeightSales
        FeatureId.SCALE_BARCODE -> enableScaleBarcode
        FeatureId.STOCK_COUNT -> enableStockCount
        FeatureId.REORDER -> enableReorder
        FeatureId.NESTED_CATEGORIES -> enableNestedCategories
        FeatureId.MULTI_BARCODES -> enableMultiBarcodes
        FeatureId.CREDIT_SALES -> enableCreditSales
        FeatureId.LOYALTY_POINTS -> enableLoyaltyPoints
        FeatureId.TABLE_NUMBERS -> enableTableNumbers
        FeatureId.TABLE_MAP -> enableTableMap
        FeatureId.KITCHEN_BATCHES -> enableKitchenBatches
        FeatureId.KITCHEN_DISPLAY -> enableKitchenDisplay
        FeatureId.PRINT_STATIONS -> enableMultiPrintStations
        FeatureId.A4_PRINTING -> enableA4Printing
        FeatureId.WAREHOUSE_PRINTING -> enableWarehousePrinting
        FeatureId.AUTO_DISCOVERY -> enableAutoDiscovery
        FeatureId.SYNC -> syncLinked
        FeatureId.AUTO_BACKUP -> autoBackupEnabled
        FeatureId.CALLER_ID -> enableCallerId
        FeatureId.PRICING_RULES -> enablePricingRules
    }

/**
 * عكس [storeSwitch]: نسخة من الإعدادات يُضبط فيها مفتاح الوحدة [id] على [on]. `when` شاملة كذلك.
 * المزامنة ليست حقلاً في الإعدادات (ترتبط بربط المتجر)، فتُرجَع الإعدادات كما هي.
 */
internal fun AppSettings.withStoreSwitch(
    id: FeatureId,
    on: Boolean,
): AppSettings =
    when (id) {
        FeatureId.RECIPES -> copy(enableRecipes = on)
        FeatureId.BATCH_TRACKING -> copy(enableBatchTracking = on)
        FeatureId.WEIGHT_SALES -> copy(enableWeightSales = on)
        FeatureId.SCALE_BARCODE -> copy(enableScaleBarcode = on)
        FeatureId.STOCK_COUNT -> copy(enableStockCount = on)
        FeatureId.REORDER -> copy(enableReorder = on)
        FeatureId.NESTED_CATEGORIES -> copy(enableNestedCategories = on)
        FeatureId.MULTI_BARCODES -> copy(enableMultiBarcodes = on)
        FeatureId.CREDIT_SALES -> copy(enableCreditSales = on)
        FeatureId.LOYALTY_POINTS -> copy(enableLoyaltyPoints = on)
        FeatureId.TABLE_NUMBERS -> copy(enableTableNumbers = on)
        FeatureId.TABLE_MAP -> copy(enableTableMap = on)
        FeatureId.KITCHEN_BATCHES -> copy(enableKitchenBatches = on)
        FeatureId.KITCHEN_DISPLAY -> copy(enableKitchenDisplay = on)
        FeatureId.PRINT_STATIONS -> copy(enableMultiPrintStations = on)
        FeatureId.A4_PRINTING -> copy(enableA4Printing = on)
        FeatureId.WAREHOUSE_PRINTING -> copy(enableWarehousePrinting = on)
        FeatureId.AUTO_DISCOVERY -> copy(enableAutoDiscovery = on)
        FeatureId.SYNC -> this
        FeatureId.AUTO_BACKUP -> copy(autoBackupEnabled = on)
        FeatureId.CALLER_ID -> copy(enableCallerId = on)
        FeatureId.PRICING_RULES -> copy(enablePricingRules = on)
    }

/**
 * البوابة الوحيدة التي تسأل عنها الشاشات والـ ViewModels والمنطق: هل الوحدة تعمل الآن؟
 * تقرأ الإعدادات والخطة وحالة المزامنة عند كل سؤال ولا تحتفظ بنتيجة قديمة،
 * فأي تغيير في الإعدادات أو الترخيص ينعكس فوراً.
 *
 * الشاشات التي تستلم `appSettings` كوسيط تمرّره في الدوال ذات المعامل `settings` كي يتطابق الجواب
 * مع اللقطة نفسها التي ترسمها.
 *
 * @param settings الإعدادات الحالية.
 * @param plan خطة الترخيص الحالية.
 * @param syncLinked هل المتجر مربوط بالمزامنة.
 * @param resolver حاسب الوصول (السجل الافتراضي ما لم يُمرَّر غيره في الاختبارات).
 */
class FeatureGate internal constructor(
    private val settings: () -> AppSettings,
    private val plan: () -> LicensePlan,
    private val syncLinked: () -> Boolean,
    private val resolver: FeatureResolver = FeatureResolver(),
) {
    /** حالة وصول المتجر إلى الوحدة [id] بحسب لقطة الإعدادات [snapshot]. */
    fun access(
        id: FeatureId,
        snapshot: AppSettings,
    ): FeatureAccess {
        val linked = syncLinked()
        return resolver.access(id, plan()) { snapshot.storeSwitch(it, linked) }
    }

    /** حالة وصول المتجر إلى الوحدة [id] بحسب الإعدادات الحالية. */
    fun access(id: FeatureId): FeatureAccess = access(id, settings())

    /** true إذا كانت خطة الترخيص الحالية تشمل الوحدة [id]؛ false يعني أن تفعيلها يتطلب ترقية الخطة. */
    fun isIncludedInPlan(id: FeatureId): Boolean = resolver.isIncludedInPlan(id, plan())

    /** true إذا كانت الوحدة تعمل بالكامل: يُسمح بالإنشاء والتعديل. */
    fun isOn(id: FeatureId): Boolean = access(id) == FeatureAccess.ON

    /** كسابقتها لكن بحسب لقطة الإعدادات [snapshot]. */
    fun isOn(
        id: FeatureId,
        snapshot: AppSettings,
    ): Boolean = access(id, snapshot) == FeatureAccess.ON

    /** true إذا كانت بيانات الوحدة تُعرض (تعمل بالكامل أو للقراءة فقط). */
    fun isVisible(id: FeatureId): Boolean = access(id) != FeatureAccess.OFF

    /** كسابقتها لكن بحسب لقطة الإعدادات [snapshot]. */
    fun isVisible(
        id: FeatureId,
        snapshot: AppSettings,
    ): Boolean = access(id, snapshot) != FeatureAccess.OFF
}
