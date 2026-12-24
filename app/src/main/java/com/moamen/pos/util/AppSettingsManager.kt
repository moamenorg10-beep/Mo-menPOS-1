package com.moamen.pos.util

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.moamen.pos.data.SectorPresets
import com.moamen.pos.domain.feature.FeatureGate
import com.moamen.pos.domain.feature.FeatureId
import com.moamen.pos.domain.feature.SectorModules
import com.moamen.pos.domain.feature.withSectorModules
import com.moamen.pos.domain.permission.DiscountPolicy
import com.moamen.pos.domain.pricing.TaxRoundingModes
import com.moamen.pos.domain.pricing.sanitizeStoredVatRate

private const val EMPTY_STRING = ""

data class AppSettings(
    // --- 0. Theme & Appearance (IBM Carbon) ---
    val isDarkMode: Boolean = false,
    // --- 0.1 Business Sector Profile (لكافة الأنشطة التجارية) ---
    // Options: GENERAL (عام), SUPERMARKET (سوبرماركت وبقالة), PHARMACY (صيدلية ومستلزمات طبية),
    // RETAIL (ملابس ومحلات تجارية), RESTAURANT (مطاعم وكافيهات), ELECTRONICS (إلكترونيات وموبايلات), BAKERY (مخابز وحلويات)
    val businessSector: String = "GENERAL",
    // --- 1. Dashboard Cards Control ---
    val showProductsCard: Boolean = true,
    val showPurchasesCard: Boolean = true,
    val showCustomersCard: Boolean = true,
    val showSuppliersCard: Boolean = true,
    val showCashDrawerCard: Boolean = true,
    val showExpensesCard: Boolean = true,
    val showInventoryCard: Boolean = true,
    val showReportsCard: Boolean = true,
    val showReturnsCard: Boolean = true,
    val showRecipeBomCard: Boolean = true,
    // --- 2. Sidebar Sections Control ---
    val showProductsDrawer: Boolean = true,
    val showRecipeBomDrawer: Boolean = true,
    val showReturnsDrawer: Boolean = true,
    val showBackupRestoreDrawer: Boolean = true,
    val showPrinterDrawer: Boolean = true,
    val showShiftsDrawer: Boolean = true,
    // --- 3. Shift & Cashier Management ---
    val currentCashierName: String = "الكاشير",
    // افتراضيها false كي لا يتغير سلوك المتاجر الحالية (كانت تفتح وردية بعهدة صفر)
    val requireOpeningCash: Boolean = false,
    // --- 4. POS & Sales Features ---
    val enableVatTax: Boolean = true,
    val vatRatePercent: Double = 14.0,
    // نظام النسب المتعددة (docs/TAX_MODEL.md): مطفأ افتراضياً فيبقى سلوك المتاجر القائمة (نسبة واحدة وسعر غير شامل)
    val enableMultiTaxRates: Boolean = false,
    // PER_INVOICE (الافتراضي، يطابق الحساب القديم) أو PER_LINE
    val taxRoundingMode: String = "PER_INVOICE",
    // إعفاء فاتورة من الضريبة بسبب مكتوب؛ مطفأ افتراضياً ويحتاج صلاحية المدير
    val enableTaxExemption: Boolean = false,
    val enableManualDiscount: Boolean = true,
    // بيع الجملة من الكاشير بأسعار الجملة المسجلة على المنتجات
    val enableWholesale: Boolean = false,
    /** تصميم شاشة البيع بثلاثة أعمدة على الشاشات العريضة (التابلت). */
    val enableTabletPosLayout: Boolean = true,
    /** خطوة تقريب المبلغ بالقرش (0 معطّل) واتجاهه: NEAREST أو UP أو DOWN. */
    val cashRoundingStep: Long = 0L,
    val cashRoundingDirection: String = "NEAREST",
    // صلاحيات العمليات والتجاوز بكلمة مرور مدير (المرحلة 2): مطفأة افتراضياً فيبقى سلوك المتاجر القائمة كما كان
    val enableActionPermissions: Boolean = false,
    // أقصى خصم يدوي بالنسبة المئوية الصحيحة دون موافقة مدير؛ صفر = بلا حد. يعمل مع enableActionPermissions فقط
    val discountLimitPercent: Int = 0,
    val enableCustomerTableInput: Boolean = true,
    val enableQuickCashCheckout: Boolean = true,
    val enableBarcodeScanner: Boolean = true,
    val allowNegativeStock: Boolean = false,
    /**
     * سياسة البيع عند نفاد الرصيد: `allow` أو `block` أو `override` (يحتاج إذن مدير). الفارغ = لم يُختر بعد:
     * تُشتق من [allowNegativeStock] والصلاحيات (انظر OutOfStockRule). (الخطة 5ب)
     */
    val outOfStockPolicy: String = "",
    /** جرد المخزون بمستند ومسح باركود (الخطة 5أ). مطفأ افتراضياً. */
    val enableStockCount: Boolean = false,
    /** تقرير إعادة الطلب حسب المورد (الخطة 5ب). مطفأ افتراضياً. */
    val enableReorder: Boolean = false,
    /** تصنيفات متداخلة (فرعية) عبر `categories.parentId` (بند اختياري، الخطة 5). مطفأ افتراضياً. */
    val enableNestedCategories: Boolean = false,
    /** أكثر من باركود للمنتج عبر `product_barcodes` (بند اختياري، الخطة 5). مطفأ افتراضياً. */
    val enableMultiBarcodes: Boolean = false,
    val enableSoundEffects: Boolean = true,
    val enableBarcodeBeep: Boolean = true,
    val enableAddToCartBeep: Boolean = true,
    // --- 4. Recipe BOM & Costing Features ---
    val enableAutoBomDeduction: Boolean = true,
    val showFoodCostAndMargins: Boolean = true,
    val enableLowStockBadge: Boolean = true,
    val enableBatchTracking: Boolean = true,
    val enableRecipes: Boolean = true,
    val enableWeightSales: Boolean = true,
    /** باركود الميزان (المرحلة 5د): بادئة 20-29 ثم رمز المنتج ثم الوزن أو السعر. مطفأ افتراضياً. */
    val enableScaleBarcode: Boolean = false,
    /** رقم باركود الميزان يحمل السعر (قرش) لا الوزن (جرام). */
    val scaleBarcodeCarriesPrice: Boolean = false,
    /** بادئتا ملصق الميزان (الخانتان الأوليان): من 20 إلى 29 افتراضياً. */
    val scaleBarcodePrefixFrom: Int = 20,
    val scaleBarcodePrefixTo: Int = 29,
    /** عدد خانات رمز المنتج في الملصق (4 إلى 6)؛ الباقي للقيمة فيبقى مجموع الخانات 13. */
    val scaleBarcodePluDigits: Int = 5,
    val blockExpiredSales: Boolean = false,
    // --- 4.1 Unit Conversion Features (WP-E) ---
    val enableUnitConversion: Boolean = true,
    val enablePurchaseUnitConversion: Boolean = true,
    // --- 4.2 Feature toggles (A1): افتراضيها true كي لا يتغير سلوك المتاجر الحالية ---
    val enableSplitPayment: Boolean = true,
    val detailedZReport: Boolean = false,
    val enableCreditSales: Boolean = true,
    val enableLoyaltyPoints: Boolean = true,
    val enableHoldOrders: Boolean = true,
    /** سطر جديد في السلة لكل إضافة منتج. الافتراضي الفعلي من القطاع ([SectorPresets])، والدمج للقطاع العام. */
    val newLinePerAdd: Boolean = false,
    val enableDeliveryOrder: Boolean = true,
    val enableTakeawayOrder: Boolean = true,
    // --- 4.3 رقم الطاولة على الطلب المفتوح: افتراضيها false فيبقى السلوك الحالي كما هو ---
    val enableTableNumbers: Boolean = false,
    // --- 4.3.1 خريطة الطاولات (مرحلة 11): افتراضيها false، وبتشتغل بس لو رقم الطاولة مفعّل كمان ---
    val enableTableMap: Boolean = false,
    // --- 4.4 الإرسال للمطبخ بدفعات (خطة الطاولات، المرحلة 5): افتراضيها false فيبقى السلوك الحالي كما هو ---
    val enableKitchenBatches: Boolean = false,
    // --- 4.5 شاشة التحضير (خطة الطاولات، المرحلة 6): افتراضيها false فيبقى السلوك الحالي كما هو ---
    val enableKitchenDisplay: Boolean = false,
    // --- 4.6 حفظ السلة تلقائياً على الجهاز (مسودة) واسترجاعها بعد قفل التطبيق: افتراضيها false فيبقى السلوك الحالي كما هو ---
    val enableCartDraft: Boolean = false,
    // --- 5. Cash Safe & Accounting ---
    val requireExpenseNotes: Boolean = false,
    // --- 6. Printing & Receipts ---
    val autoShowReceiptDialog: Boolean = true,
    // --- 6.1 محطات الطباعة المتعددة: افتراضيها false فيبقى سلوك الطباعة الحالي (طابعة واحدة) كما هو ---
    val enableMultiPrintStations: Boolean = false,
    // --- 6.2 الطباعة على A4 (خطة الطاولات، المرحلة 7): افتراضيها false فيبقى السلوك الحالي كما هو. بتحتاج محطات الطباعة المتعددة كمان ---
    val enableA4Printing: Boolean = false,
    // --- 6.3 طباعة مستندات المخزن (خطة الطاولات، المرحلة 8): افتراضيها false فيبقى السلوك الحالي كما هو ---
    val enableWarehousePrinting: Boolean = false,
    // --- 6.4 اكتشاف الطابعات تلقائياً (خطة الطاولات، المرحلة 9): افتراضيها false فيبقى السلوك الحالي كما هو. بتحتاج محطات الطباعة المتعددة كمان ---
    val enableAutoDiscovery: Boolean = false,
    // --- 6.5 معرّف المتصل: وحدة متقدمة؛ افتراضيها true فيبقى سلوك من يملكه كما هو، وتحجبه الخطة الأساسية ---
    val enableCallerId: Boolean = true,
    val enablePricingRules: Boolean = false,
    // --- 7. Automatic Backup ---
    val autoBackupEnabled: Boolean = false,
    val autoBackupOnLaunch: Boolean = true,
    val autoBackupOnExit: Boolean = false,
    val autoBackupIntervalHours: Int = 24,
    val backupDirectoryUri: String = EMPTY_STRING,
    // --- 8. Store Info & Currency ---
    val storeName: String = "Mo'menPOS",
    val currencySymbol: String = "ج.م",
    val storeLogoUri: String = EMPTY_STRING,
    // --- 9. Custom Categories Created by User ---
    val customCategories: Set<String> = emptySet(),
) {
    /** نسبة الضريبة ككسر عشري (14.0% => 0.14) كما يتوقع PosRepository.checkout. */
    val taxRate: Double
        get() = if (enableVatTax && vatRatePercent.isFinite()) (vatRatePercent / 100.0).coerceIn(0.0, 1.0) else 0.0
}

object AppSettingsManager {
    private const val SCALE_BARCODE_PREFIX_MIN = 20
    private const val SCALE_BARCODE_PREFIX_MAX = 29
    private const val SCALE_BARCODE_DIGITS_MIN = 4
    private const val SCALE_BARCODE_DIGITS_MAX = 6
    private const val SCALE_BARCODE_DIGITS_DEFAULT = 5
    private const val SCALE_BARCODE_CODE_MAX = 99

    const val PREFS_NAME = "momen_pos_app_feature_settings"
    const val LEGACY_PREFS_NAME = "momen_pos_app_settings"

    private const val KEY_VAT_RATE_PERCENT_EXACT = "vatRatePercentExact"
    private const val KEY_VAT_RATE_PERCENT = "vatRatePercent"

    /**
     * يقرأ نسبة الضريبة بدقة كاملة. النسخ القديمة كانت تخزنها Float (14.1 => 14.100000381)،
     * لذلك نفضّل القيمة النصية الدقيقة ونرجع للقيمة القديمة بعد تحويلها عبر toString.
     */
    private fun readVatRate(prefs: SharedPreferences): Double {
        val exactText = prefs.getString(KEY_VAT_RATE_PERCENT_EXACT, null)
        val legacy: Double? =
            try {
                prefs.getFloat(KEY_VAT_RATE_PERCENT, 14.0f).toString().toDouble()
            } catch (_: ClassCastException) {
                null
            }
        return sanitizeStoredVatRate(exactText, legacy)
    }

    /** هل الضريبة مفعّلة؟ قراءة خفيفة للفاتورة (بدون تحميل كل الإعدادات). */
    fun isTaxEnabled(context: Context): Boolean = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getBoolean("enableVatTax", true)

    /** هل الخصم اليدوي مفعّل؟ قراءة خفيفة للفاتورة (بدون تحميل كل الإعدادات). */
    fun isManualDiscountEnabled(context: Context): Boolean = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getBoolean("enableManualDiscount", true)

    /** هل محطات الطباعة المتعددة ظاهرة (مفعّل في الإعدادات وضمن خطة الترخيص)؟ قراءة لمسار الطباعة. */
    fun isMultiPrintStationsEnabled(context: Context): Boolean = isModuleVisible(context, FeatureId.PRINT_STATIONS)

    /** هل الطباعة على A4 ظاهرة (مفعّل في الإعدادات وضمن خطة الترخيص)؟ قراءة لمسار الطباعة. */
    fun isA4PrintingEnabled(context: Context): Boolean = isModuleVisible(context, FeatureId.A4_PRINTING)

    /** هل طباعة مستندات المخزن ظاهرة (مفعّل في الإعدادات وضمن خطة الترخيص)؟ قراءة لمسار الطباعة. */
    fun isWarehousePrintingEnabled(context: Context): Boolean = isModuleVisible(context, FeatureId.WAREHOUSE_PRINTING)

    /** هل رقم الطاولة ظاهر (مفعّل في الإعدادات وضمن خطة الترخيص)؟ قراءة لمسار الطباعة. */
    fun isTableNumbersEnabled(context: Context): Boolean = isModuleVisible(context, FeatureId.TABLE_NUMBERS)

    /** مصدر واحد لقراءات الطباعة غير المحقونة: الوحدة تُعدّ ظاهرة بحسب البوابة (إعدادات المتجر + خطة الترخيص). */
    private fun isModuleVisible(
        context: Context,
        id: FeatureId,
    ): Boolean = FeatureGate({ getSettings(context) }, { LicenseManager.knownPlan() }, { false }).isVisible(id)

    fun getSettings(context: Context): AppSettings {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return AppSettings(
            isDarkMode = prefs.getBoolean("isDarkMode", false),
            businessSector = prefs.getString("businessSector", "GENERAL") ?: "GENERAL",
            showProductsCard = prefs.getBoolean("showProductsCard", true),
            showPurchasesCard = prefs.getBoolean("showPurchasesCard", true),
            showCustomersCard = prefs.getBoolean("showCustomersCard", true),
            showSuppliersCard = prefs.getBoolean("showSuppliersCard", true),
            showCashDrawerCard = prefs.getBoolean("showCashDrawerCard", true),
            showExpensesCard = prefs.getBoolean("showExpensesCard", true),
            showInventoryCard = prefs.getBoolean("showInventoryCard", true),
            showReportsCard = prefs.getBoolean("showReportsCard", true),
            showReturnsCard = prefs.getBoolean("showReturnsCard", true),
            showRecipeBomCard = prefs.getBoolean("showRecipeBomCard", true),
            showProductsDrawer = prefs.getBoolean("showProductsDrawer", true),
            showRecipeBomDrawer = prefs.getBoolean("showRecipeBomDrawer", true),
            showReturnsDrawer = prefs.getBoolean("showReturnsDrawer", true),
            showBackupRestoreDrawer = prefs.getBoolean("showBackupRestoreDrawer", true),
            showPrinterDrawer = prefs.getBoolean("showPrinterDrawer", true),
            showShiftsDrawer = prefs.getBoolean("showShiftsDrawer", true),
            currentCashierName = prefs.getString("currentCashierName", "الكاشير") ?: "الكاشير",
            requireOpeningCash = prefs.getBoolean("requireOpeningCash", false),
            enableVatTax = prefs.getBoolean("enableVatTax", true),
            vatRatePercent = readVatRate(prefs),
            enableManualDiscount = prefs.getBoolean("enableManualDiscount", true),
            enableActionPermissions = prefs.getBoolean("enableActionPermissions", false),
            discountLimitPercent = prefs.getInt("discountLimitPercent", 0).coerceIn(0, DiscountPolicy.MAX_PERCENT),
            enableCustomerTableInput = prefs.getBoolean("enableCustomerTableInput", true),
            enableQuickCashCheckout = prefs.getBoolean("enableQuickCashCheckout", true),
            enableBarcodeScanner = prefs.getBoolean("enableBarcodeScanner", true),
            allowNegativeStock = prefs.getBoolean("allowNegativeStock", false),
            outOfStockPolicy = prefs.getString("outOfStockPolicy", "").orEmpty(),
            enableStockCount = prefs.getBoolean("enableStockCount", false),
            enableReorder = prefs.getBoolean("enableReorder", false),
            enableNestedCategories = prefs.getBoolean("enableNestedCategories", false),
            enableMultiBarcodes = prefs.getBoolean("enableMultiBarcodes", false),
            enableSoundEffects = prefs.getBoolean("enableSoundEffects", true),
            enableBarcodeBeep = prefs.getBoolean("enableBarcodeBeep", true),
            enableAddToCartBeep = prefs.getBoolean("enableAddToCartBeep", true),
            enableAutoBomDeduction = prefs.getBoolean("enableAutoBomDeduction", true),
            showFoodCostAndMargins = prefs.getBoolean("showFoodCostAndMargins", true),
            enableLowStockBadge = prefs.getBoolean("enableLowStockBadge", true),
            enableBatchTracking = prefs.getBoolean("enableBatchTracking", true),
            enableRecipes = prefs.getBoolean("enableRecipes", true),
            enableWeightSales = prefs.getBoolean("enableWeightSales", true),
            enableScaleBarcode = prefs.getBoolean("enableScaleBarcode", false),
            scaleBarcodeCarriesPrice = prefs.getBoolean("scaleBarcodeCarriesPrice", false),
            scaleBarcodePrefixFrom =
                prefs.getInt("scaleBarcodePrefixFrom", SCALE_BARCODE_PREFIX_MIN).coerceIn(0, SCALE_BARCODE_CODE_MAX),
            scaleBarcodePrefixTo =
                prefs.getInt("scaleBarcodePrefixTo", SCALE_BARCODE_PREFIX_MAX).coerceIn(0, SCALE_BARCODE_CODE_MAX),
            scaleBarcodePluDigits =
                prefs.getInt("scaleBarcodePluDigits", SCALE_BARCODE_DIGITS_DEFAULT).coerceIn(
                    SCALE_BARCODE_DIGITS_MIN,
                    SCALE_BARCODE_DIGITS_MAX,
                ),
            blockExpiredSales = prefs.getBoolean("blockExpiredSales", false),
            enableUnitConversion = prefs.getBoolean("enableUnitConversion", true),
            enablePurchaseUnitConversion = prefs.getBoolean("enablePurchaseUnitConversion", true),
            enableSplitPayment = prefs.getBoolean("enableSplitPayment", true),
            detailedZReport = prefs.getBoolean("detailedZReport", false),
            enableCreditSales = prefs.getBoolean("enableCreditSales", true),
            enableLoyaltyPoints = prefs.getBoolean("enableLoyaltyPoints", true),
            enableHoldOrders = prefs.getBoolean("enableHoldOrders", true),
            // لو المستخدم ما اختارش: حسب القطاع المحفوظ، علشان المتاجر المركّبة قبل الإعداد ده تاخد الافتراضي الصح
            newLinePerAdd =
                prefs.getBoolean(
                    "newLinePerAdd",
                    SectorPresets.forSector(prefs.getString("businessSector", "GENERAL") ?: "GENERAL").newLinePerAdd,
                ),
            enableWholesale = prefs.getBoolean("enableWholesale", false),
            enableTabletPosLayout = prefs.getBoolean("enableTabletPosLayout", true),
            cashRoundingStep = prefs.getLong("cashRoundingStep", 0L),
            cashRoundingDirection = prefs.getString("cashRoundingDirection", "NEAREST") ?: "NEAREST",
            enableDeliveryOrder = prefs.getBoolean("enableDeliveryOrder", true),
            enableTakeawayOrder = prefs.getBoolean("enableTakeawayOrder", true),
            enableTableNumbers = prefs.getBoolean("enableTableNumbers", false),
            enableTableMap = prefs.getBoolean("enableTableMap", false),
            enableKitchenBatches = prefs.getBoolean("enableKitchenBatches", false),
            enableKitchenDisplay = prefs.getBoolean("enableKitchenDisplay", false),
            enableCartDraft = prefs.getBoolean("enableCartDraft", false),
            requireExpenseNotes = prefs.getBoolean("requireExpenseNotes", false),
            autoShowReceiptDialog = prefs.getBoolean("autoShowReceiptDialog", true),
            enableMultiPrintStations = prefs.getBoolean("enableMultiPrintStations", false),
            enableA4Printing = prefs.getBoolean("enableA4Printing", false),
            enableWarehousePrinting = prefs.getBoolean("enableWarehousePrinting", false),
            enableAutoDiscovery = prefs.getBoolean("enableAutoDiscovery", false),
            enableCallerId = prefs.getBoolean("enableCallerId", true),
            enablePricingRules = prefs.getBoolean("enablePricingRules", false),
            enableMultiTaxRates = prefs.getBoolean("enableMultiTaxRates", false),
            taxRoundingMode = TaxRoundingModes.normalize(prefs.getString("taxRoundingMode", null)),
            enableTaxExemption = prefs.getBoolean("enableTaxExemption", false),
            autoBackupEnabled = prefs.getBoolean("autoBackupEnabled", false),
            autoBackupOnLaunch = prefs.getBoolean("autoBackupOnLaunch", true),
            autoBackupOnExit = prefs.getBoolean("autoBackupOnExit", false),
            autoBackupIntervalHours = prefs.getInt("autoBackupIntervalHours", 24).coerceIn(1, 168),
            backupDirectoryUri = prefs.getString("backupDirectoryUri", "") ?: "",
            storeName = prefs.getString("storeName", "Mo'menPOS") ?: "Mo'menPOS",
            currencySymbol = prefs.getString("currencySymbol", "ج.م") ?: "ج.م",
            storeLogoUri =
                run {
                    val raw = prefs.getString("storeLogoUri", "") ?: ""
                    val resolved = ImageStorage.resolveImagePath(context, raw, "store_logo")
                    if (resolved != raw && resolved.isNotBlank()) {
                        prefs.edit { putString("storeLogoUri", resolved) }
                    }
                    resolved
                },
            customCategories = prefs.getStringSet("customCategories", emptySet()) ?: emptySet(),
        )
    }

    fun saveSettings(
        context: Context,
        settings: AppSettings,
    ) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().apply {
            putBoolean("isDarkMode", settings.isDarkMode)
            putString("businessSector", settings.businessSector)
            putBoolean("showProductsCard", settings.showProductsCard)
            putBoolean("showPurchasesCard", settings.showPurchasesCard)
            putBoolean("showCustomersCard", settings.showCustomersCard)
            putBoolean("showSuppliersCard", settings.showSuppliersCard)
            putBoolean("showCashDrawerCard", settings.showCashDrawerCard)
            putBoolean("showExpensesCard", settings.showExpensesCard)
            putBoolean("showInventoryCard", settings.showInventoryCard)
            putBoolean("showReportsCard", settings.showReportsCard)
            putBoolean("showReturnsCard", settings.showReturnsCard)
            putBoolean("showRecipeBomCard", settings.showRecipeBomCard)

            putBoolean("showProductsDrawer", settings.showProductsDrawer)
            putBoolean("showRecipeBomDrawer", settings.showRecipeBomDrawer)
            putBoolean("showReturnsDrawer", settings.showReturnsDrawer)
            putBoolean("showBackupRestoreDrawer", settings.showBackupRestoreDrawer)
            putBoolean("showPrinterDrawer", settings.showPrinterDrawer)
            putBoolean("showShiftsDrawer", settings.showShiftsDrawer)

            putString("currentCashierName", settings.currentCashierName)
            putBoolean("requireOpeningCash", settings.requireOpeningCash)

            putBoolean("enableVatTax", settings.enableVatTax)
            putFloat("vatRatePercent", settings.vatRatePercent.toFloat())
            putString("vatRatePercentExact", settings.vatRatePercent.toString())
            putBoolean("enableManualDiscount", settings.enableManualDiscount)
            putBoolean("enableActionPermissions", settings.enableActionPermissions)
            putInt("discountLimitPercent", settings.discountLimitPercent.coerceIn(0, DiscountPolicy.MAX_PERCENT))
            putBoolean("enableCustomerTableInput", settings.enableCustomerTableInput)
            putBoolean("enableQuickCashCheckout", settings.enableQuickCashCheckout)
            putBoolean("enableBarcodeScanner", settings.enableBarcodeScanner)
            putBoolean("allowNegativeStock", settings.allowNegativeStock)
            putString("outOfStockPolicy", settings.outOfStockPolicy)
            putBoolean("enableStockCount", settings.enableStockCount)
            putBoolean("enableReorder", settings.enableReorder)
            putBoolean("enableNestedCategories", settings.enableNestedCategories)
            putBoolean("enableMultiBarcodes", settings.enableMultiBarcodes)
            putBoolean("enableSoundEffects", settings.enableSoundEffects)
            putBoolean("enableBarcodeBeep", settings.enableBarcodeBeep)
            putBoolean("enableAddToCartBeep", settings.enableAddToCartBeep)

            putBoolean("enableAutoBomDeduction", settings.enableAutoBomDeduction)
            putBoolean("showFoodCostAndMargins", settings.showFoodCostAndMargins)
            putBoolean("enableLowStockBadge", settings.enableLowStockBadge)
            putBoolean("enableBatchTracking", settings.enableBatchTracking)
            putBoolean("enableRecipes", settings.enableRecipes)
            putBoolean("enableWeightSales", settings.enableWeightSales)
            putBoolean("enableScaleBarcode", settings.enableScaleBarcode)
            putBoolean("scaleBarcodeCarriesPrice", settings.scaleBarcodeCarriesPrice)
            putInt("scaleBarcodePrefixFrom", settings.scaleBarcodePrefixFrom.coerceIn(0, SCALE_BARCODE_CODE_MAX))
            putInt("scaleBarcodePrefixTo", settings.scaleBarcodePrefixTo.coerceIn(0, SCALE_BARCODE_CODE_MAX))
            putInt(
                "scaleBarcodePluDigits",
                settings.scaleBarcodePluDigits.coerceIn(SCALE_BARCODE_DIGITS_MIN, SCALE_BARCODE_DIGITS_MAX),
            )
            putBoolean("blockExpiredSales", settings.blockExpiredSales)

            putBoolean("enableUnitConversion", settings.enableUnitConversion)
            putBoolean("enablePurchaseUnitConversion", settings.enablePurchaseUnitConversion)

            putBoolean("enableSplitPayment", settings.enableSplitPayment)
            putBoolean("detailedZReport", settings.detailedZReport)
            putBoolean("enableCreditSales", settings.enableCreditSales)
            putBoolean("enableLoyaltyPoints", settings.enableLoyaltyPoints)
            putBoolean("enableHoldOrders", settings.enableHoldOrders)
            putBoolean("newLinePerAdd", settings.newLinePerAdd)
            putBoolean("enableWholesale", settings.enableWholesale)
            putBoolean("enableTabletPosLayout", settings.enableTabletPosLayout)
            putLong("cashRoundingStep", settings.cashRoundingStep)
            putString("cashRoundingDirection", settings.cashRoundingDirection)
            putBoolean("enableDeliveryOrder", settings.enableDeliveryOrder)
            putBoolean("enableTakeawayOrder", settings.enableTakeawayOrder)
            putBoolean("enableTableNumbers", settings.enableTableNumbers)
            putBoolean("enableTableMap", settings.enableTableMap)
            putBoolean("enableKitchenBatches", settings.enableKitchenBatches)
            putBoolean("enableKitchenDisplay", settings.enableKitchenDisplay)
            putBoolean("enableCartDraft", settings.enableCartDraft)

            putBoolean("requireExpenseNotes", settings.requireExpenseNotes)

            putBoolean("autoShowReceiptDialog", settings.autoShowReceiptDialog)
            putBoolean("enableMultiPrintStations", settings.enableMultiPrintStations)
            putBoolean("enableA4Printing", settings.enableA4Printing)
            putBoolean("enableWarehousePrinting", settings.enableWarehousePrinting)
            putBoolean("enableAutoDiscovery", settings.enableAutoDiscovery)
            putBoolean("enableCallerId", settings.enableCallerId)
            putBoolean("enablePricingRules", settings.enablePricingRules)
            putBoolean("enableMultiTaxRates", settings.enableMultiTaxRates)
            putString("taxRoundingMode", TaxRoundingModes.normalize(settings.taxRoundingMode))
            putBoolean("enableTaxExemption", settings.enableTaxExemption)

            putBoolean("autoBackupEnabled", settings.autoBackupEnabled)
            putBoolean("autoBackupOnLaunch", settings.autoBackupOnLaunch)
            putBoolean("autoBackupOnExit", settings.autoBackupOnExit)
            putInt("autoBackupIntervalHours", settings.autoBackupIntervalHours.coerceIn(1, 168))
            putString("backupDirectoryUri", settings.backupDirectoryUri)

            putString("storeName", settings.storeName)
            putString("currencySymbol", settings.currencySymbol)
            putString("storeLogoUri", settings.storeLogoUri)
            putStringSet("customCategories", settings.customCategories)
            apply()
        }
    }

    fun resetToDefaults(context: Context): AppSettings {
        val defaults = AppSettings()
        saveSettings(context, defaults)
        return defaults
    }

    fun clearAll(context: Context) {
        context
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit { clear() }
        context
            .getSharedPreferences(LEGACY_PREFS_NAME, Context.MODE_PRIVATE)
            .edit { clear() }
        ReportsPrefs.clear(context)
    }
}

/**
 * «استعادة الافتراضي»: يعيد مفاتيح الميزات والبطاقات والقوائم ونسبة الضريبة وقالب النشاط إلى قيمها الافتراضية،
 * ويُبقي بيانات المتجر وتفضيلاته كما هي: الاسم والعملة واللوجو والفئات المخصصة واسم الكاشير والوضع الداكن
 * وإعدادات النسخ الاحتياطي. (كان الزر يمسحها كلها دون تأكيد، ومنها الفئات المخصصة ومسار النسخ الاحتياطي.)
 */
fun AppSettings.withFeatureDefaults(): AppSettings =
    AppSettings().copy(
        isDarkMode = isDarkMode,
        currentCashierName = currentCashierName,
        autoBackupEnabled = autoBackupEnabled,
        autoBackupOnLaunch = autoBackupOnLaunch,
        autoBackupOnExit = autoBackupOnExit,
        autoBackupIntervalHours = autoBackupIntervalHours,
        backupDirectoryUri = backupDirectoryUri,
        storeName = storeName,
        currencySymbol = currencySymbol,
        storeLogoUri = storeLogoUri,
        customCategories = customCategories,
    )

fun AppSettings.applyPreset(sector: String): AppSettings {
    val p = SectorPresets.forSector(sector)
    val recipes = FeatureId.RECIPES in SectorModules.forSector(sector)
    return withSectorModules(sector).copy(
        businessSector = sector,
        blockExpiredSales = p.blockExpiredSales,
        newLinePerAdd = p.newLinePerAdd,
        showRecipeBomCard = recipes,
        showRecipeBomDrawer = recipes,
    )
}
