package com.moamen.pos.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.moamen.pos.data.model.Category
import com.moamen.pos.data.model.Product
import com.moamen.pos.data.model.ProductAddon
import com.moamen.pos.data.model.ProductBarcode
import com.moamen.pos.data.model.ProductCostAnalysis
import com.moamen.pos.data.model.ProductVariantDraft
import com.moamen.pos.data.model.ProductVariantView
import com.moamen.pos.data.model.ProductView
import com.moamen.pos.data.model.StockItem
import com.moamen.pos.data.model.VariantRecipeDetail
import com.moamen.pos.data.repository.PosRepository
import com.moamen.pos.domain.catalog.AddBarcodeResult
import com.moamen.pos.domain.catalog.ParentCheck
import com.moamen.pos.domain.feature.FeatureGate
import com.moamen.pos.domain.feature.FeatureId
import com.moamen.pos.util.AppSettingsManager
import com.moamen.pos.util.Money
import com.moamen.pos.util.PrinterConfigManager
import com.moamen.pos.util.Qty
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val WHILE_SUBSCRIBED_TIMEOUT_MILLIS = 5_000L

/**
 * المنتجات والفئات والإضافات والوصفات (خطة 3.2): قوائم القراءة وعمليات الكتابة (إضافة/تعديل/حذف المنتج، الفئات،
 * الإضافات، المتغيرات والوصفات، تحليل التكلفة). كانت عمليات الكتابة في [PosViewModel]؛ نُقلت حرفياً مع
 * [CatalogOperations] و[VariantRecipeOperations]. المستخدم الحالي وإعدادات التطبيق من [SessionState] و[SettingsState]
 * المشتركَين مع بقية الـViewModels. طباعة ملصق الباركود وتصدير/استيراد CSV بقيت في [PosViewModel] (طباعة ونسخ).
 */
class ProductsViewModel(
    application: Application,
    private val posRepository: PosRepository,
    sessionState: SessionState = SessionState(),
    settingsState: SettingsState =
        SettingsState(
            AppSettingsManager.getSettings(application),
            PrinterConfigManager.getSettings(application),
        ),
) : AndroidViewModel(application) {
    private val permissions = PermissionGate { sessionState.currentUser.value }
    private val settingsStore = AppSettingsStore(viewModelScope, application, settingsState, permissions) { sessionState.currentUser.value }

    /** بوابة الوحدات الاختيارية المشتركة (انظر [SettingsState.features]). */
    val features: FeatureGate = settingsState.features

    val products: StateFlow<List<Product>> =
        posRepository.allProducts.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(WHILE_SUBSCRIBED_TIMEOUT_MILLIS),
            emptyList(),
        )

    val productViews: StateFlow<List<ProductView>> =
        posRepository.allProductViews.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(WHILE_SUBSCRIBED_TIMEOUT_MILLIS),
            emptyList(),
        )

    /** منتج → باركودات متغيراته ووحدات تحويله، حتى يجد البحث (والمسح) المنتج من أي باركود له. */
    val productExtraBarcodes: StateFlow<Map<Long, List<String>>> =
        posRepository.productExtraBarcodes.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(WHILE_SUBSCRIBED_TIMEOUT_MILLIS),
            emptyMap(),
        )

    val categories: StateFlow<List<Category>> =
        posRepository.allCategories.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(WHILE_SUBSCRIBED_TIMEOUT_MILLIS),
            emptyList(),
        )

    val productAddons: StateFlow<List<ProductAddon>> =
        posRepository.allProductAddons.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(WHILE_SUBSCRIBED_TIMEOUT_MILLIS),
            emptyList(),
        )

    val stockItems: StateFlow<List<StockItem>> =
        posRepository.allStockItems.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(WHILE_SUBSCRIBED_TIMEOUT_MILLIS),
            emptyList(),
        )

    // --- Recipe BOM & Food Cost Analysis ---
    private val _selectedProductCostAnalysis = MutableStateFlow<ProductCostAnalysis?>(null)

    val selectedProductCostAnalysis: StateFlow<ProductCostAnalysis?> = _selectedProductCostAnalysis.asStateFlow()

    fun loadProductCostAnalysis(product: Product) {
        viewModelScope.launch {
            val analysis = posRepository.getProductCostAnalysis(product)
            _selectedProductCostAnalysis.value = analysis
        }
    }

    // --- Products, Categories & Add-ons ---
    // المنطق كله في CatalogOperations؛ هنا واجهة عامة ثابتة تفوّض إليه.
    private val catalog =
        CatalogOperations(
            scope = viewModelScope,
            repository = posRepository,
            permissions = permissions,
            categories = { categories.value },
            appSettings = { settingsState.appSettings.value },
            updateAppSettings = { settingsStore.updateAppSettings(it) },
            currentUserId = { sessionState.currentUser.value?.id },
        )

    // --- Products & Recipes ---
    @Suppress("LongParameterList") // نفس حقول نموذج المنتج؛ الجديدة ليها قيمة افتراضية
    fun addProduct(
        name: String,
        category: String,
        price: Long,
        barcode: String = "",
        description: String = "",
        wholesalePrice: Long = 0L,
        stockQuantity: Long = 0L,
        minStockAlert: Long = 5000L,
        unit: String = "قطعة",
        trackingMode: String = "SIMPLE",
        costPrice: Long = 0L,
        expiryDate: String = "",
        batchNumber: String = "",
        businessType: String = "GENERAL",
        recipeIngredients: List<Pair<Long, Long>> = emptyList(),
        imageUri: String = "",
        prepTimeSeconds: Int? = null,
        tax: ProductTaxChoice = ProductTaxChoice(),
        scalePlu: String? = null,
        onResult: (Boolean, String?) -> Unit = { _, _ -> },
    ) = catalog.addProduct(
        name,
        category,
        price,
        barcode,
        description,
        wholesalePrice,
        stockQuantity,
        minStockAlert,
        unit,
        trackingMode,
        costPrice,
        expiryDate,
        batchNumber,
        recipeIngredients,
        imageUri,
        prepTimeSeconds,
        tax,
        scalePlu,
        onResult,
    )

    // --- المتغيرات والوصفات ---
    // المنطق كله في VariantRecipeOperations؛ هنا واجهة عامة ثابتة تفوّض إليه.
    // تحليل تكلفة الوصفة (selectedProductCostAnalysis) يبقى حالة في الـViewModel وتُحدَّث عبر loadProductCostAnalysis.
    private val variantRecipes =
        VariantRecipeOperations(
            scope = viewModelScope,
            repository = posRepository,
            permissions = permissions,
            recipesEnabled = { features.isOn(FeatureId.RECIPES) },
            getProductById = { id -> posRepository.getProductById(id) },
            loadProductCostAnalysis = { loadProductCostAnalysis(it) },
            logFailure = { logFailure(it) },
            userMessage = { e, fallback -> userMessage(e, fallback) },
        )

    // --- متغيرات بوصفة/مخزون خاص (كريب بانيه: جبنة موتزاريلا، رومي، خضروات...) ---
    fun loadProductVariantsForManagement(
        productId: Long,
        onLoaded: (List<ProductVariantView>) -> Unit,
    ) = variantRecipes.loadProductVariantsForManagement(productId, onLoaded)

    fun loadVariantRecipe(
        variantId: Long,
        onLoaded: (List<VariantRecipeDetail>) -> Unit,
    ) = variantRecipes.loadVariantRecipe(variantId, onLoaded)

    /**
     * يحفظ متغيراً يخصم من المخزون عبر وصفة المنتج أو وصفة خاصة به، مع صنف مرتبط اختياري (مثل الإضافة).
     * [variantId] = 0 للإضافة. الأسعار بالقروش والكميات بالميلي وحدة.
     */
    fun saveRecipeVariant(
        productId: Long,
        variantId: Long,
        name: String,
        barcode: String,
        price: Long?,
        stockMode: String,
        linkedStockItemId: Long?,
        linkedStockItemQty: Long,
        recipeLines: List<Pair<Long, Long>>,
        wholesalePrice: Long? = null,
        onResult: (Boolean, String) -> Unit,
    ) = variantRecipes.saveRecipeVariant(
        productId,
        variantId,
        name,
        barcode,
        price,
        stockMode,
        linkedStockItemId,
        linkedStockItemQty,
        recipeLines,
        wholesalePrice,
        onResult,
    )

    fun setProductVariantActive(
        variantId: Long,
        isActive: Boolean,
        onResult: (Boolean) -> Unit,
    ) = variantRecipes.setProductVariantActive(variantId, isActive, onResult)

    fun deleteRecipeVariant(
        variantId: Long,
        onResult: (Boolean, String) -> Unit,
    ) = variantRecipes.deleteRecipeVariant(variantId, onResult)

    fun addProductWithVariants(
        product: Product,
        attributes: List<Pair<String, List<String>>>,
        variants: List<ProductVariantDraft>,
        categoryName: String = "",
        onResult: (Boolean, String) -> Unit,
    ) = variantRecipes.addProductWithVariants(product, attributes, variants, categoryName, onResult)

    fun addProduct(
        name: String,
        category: String,
        price: Double,
        barcode: String = "",
        description: String = "",
        wholesalePrice: Double = 0.0,
        stockQuantity: Double = 0.0,
        minStockAlert: Double = 5.0,
        unit: String = "قطعة",
        trackingMode: String = "SIMPLE",
        costPrice: Double = 0.0,
        expiryDate: String = "",
        batchNumber: String = "",
        businessType: String = "GENERAL",
        recipeIngredients: List<Pair<Long, Double>> = emptyList(),
        imageUri: String = "",
        onResult: (Boolean, String?) -> Unit = { _, _ -> },
    ) {
        if (!permissions.has(Permission.INVENTORY)) return
        addProduct(
            name = name,
            category = category,
            price = Money.fromPounds(price),
            barcode = barcode,
            description = description,
            wholesalePrice = Money.fromPounds(wholesalePrice),
            stockQuantity = Qty.fromDouble(stockQuantity),
            minStockAlert = Qty.fromDouble(minStockAlert),
            unit = unit,
            trackingMode = trackingMode,
            costPrice = Money.costFromPounds(costPrice),
            expiryDate = expiryDate,
            batchNumber = batchNumber,
            businessType = businessType,
            recipeIngredients = recipeIngredients.map { (id, q) -> id to Qty.fromDouble(q) },
            imageUri = imageUri,
            onResult = onResult,
        )
    }

    /** @param categoryName null = إبقاء فئة المنتج الحالية، "" = بلا فئة، أو اسم الفئة الجديدة. */
    fun updateProduct(
        product: Product,
        onResult: (Boolean, String?) -> Unit = { _, _ -> },
        categoryName: String? = null,
    ) = catalog.updateProduct(product, onResult, categoryName)

    fun addCategory(
        categoryName: String,
        onComplete: (Boolean) -> Unit = {},
    ) = catalog.addCategory(categoryName, onComplete)

    fun addCategoryWithFlags(
        name: String,
        allowDecimals: Boolean,
        hasAddons: Boolean,
        onComplete: (Boolean) -> Unit = {},
    ) = catalog.addCategoryWithFlags(name, allowDecimals, hasAddons, onComplete)

    /** يضبط أب فئة (التصنيفات المتداخلة). الوحدة مطفأة: لا يحدث شيء ويرجع null. */
    fun setCategoryParent(
        categoryName: String,
        parentId: Long?,
        onComplete: (ParentCheck?) -> Unit = {},
    ) {
        if (!features.isOn(FeatureId.NESTED_CATEGORIES)) {
            onComplete(null)
            return
        }
        catalog.setCategoryParent(categoryName, parentId, onComplete)
    }

    /** الباركودات الإضافية لمنتج (للعرض في حوار تعديله). */
    fun productBarcodes(productId: Long): Flow<List<ProductBarcode>> = posRepository.observeProductBarcodes(productId)

    /** يضيف باركوداً إضافياً لمنتج. الوحدة مطفأة: لا يحدث شيء ويرجع null. */
    fun addProductBarcode(
        productId: Long,
        barcode: String,
        onComplete: (AddBarcodeResult?) -> Unit,
    ) {
        if (!features.isOn(FeatureId.MULTI_BARCODES)) {
            onComplete(null)
            return
        }
        catalog.addProductBarcode(productId, barcode, onComplete)
    }

    fun deleteProductBarcode(id: Long) {
        if (features.isOn(FeatureId.MULTI_BARCODES)) catalog.deleteProductBarcode(id)
    }

    fun renameCategory(
        oldCategory: String,
        newCategory: String,
        onComplete: (Int) -> Unit = {},
    ) = catalog.renameCategory(oldCategory, newCategory, onComplete)

    fun deleteCategory(
        categoryName: String,
        onComplete: (Int) -> Unit = {},
    ) = catalog.deleteCategory(categoryName, onComplete)

    fun addProductAddon(
        name: String,
        categoryName: String,
        price: Long,
        costPrice: Long = 0L,
        linkedIngredientId: Long? = null,
        linkedIngredientQty: Long = 1000L,
        onComplete: (Boolean) -> Unit = {},
    ) = catalog.addProductAddon(name, categoryName, price, costPrice, linkedIngredientId, linkedIngredientQty, onComplete)

    fun addProductAddon(
        name: String,
        categoryName: String,
        price: Double,
        costPrice: Double = 0.0,
        linkedIngredientId: Long? = null,
        linkedIngredientQty: Double = 1.0,
        onComplete: (Boolean) -> Unit = {},
    ) {
        if (!permissions.has(Permission.INVENTORY)) {
            onComplete(false)
            return
        }
        addProductAddon(
            name = name,
            categoryName = categoryName,
            price = Money.fromPounds(price),
            costPrice = Money.fromPounds(costPrice),
            linkedIngredientId = linkedIngredientId,
            linkedIngredientQty = Qty.fromDouble(linkedIngredientQty),
            onComplete = onComplete,
        )
    }

    fun updateProductAddon(
        addon: ProductAddon,
        onComplete: () -> Unit = {},
    ) = catalog.updateProductAddon(addon, onComplete)

    fun deleteProductAddon(
        id: Long,
        onComplete: () -> Unit = {},
    ) = catalog.deleteProductAddon(id, onComplete)

    fun toggleProductAddonAvailability(addon: ProductAddon) = catalog.toggleProductAddonAvailability(addon)

    fun generateRandomBarcode(prefix: String = "622"): String {
        val randomDigits = (100000000..999999999).random().toString()
        val raw = "$prefix$randomDigits".take(12)
        // Calculate EAN-13 checksum
        var sum = 0
        for (i in 0 until 12) {
            val digit = raw[i].toString().toInt()
            sum += if (i % 2 == 0) digit else digit * 3
        }
        val checksum = (10 - (sum % 10)) % 10
        return "$raw$checksum"
    }

    fun seedBusinessPreset(
        sector: String,
        onDone: (Int) -> Unit = {},
    ) = catalog.seedBusinessPreset(sector, onDone)

    fun deleteProduct(id: Long) = catalog.deleteProduct(id)

    fun updateProductRecipe(
        productId: Long,
        recipeIngredients: List<Pair<Long, Long>>,
    ) = variantRecipes.updateProductRecipe(productId, recipeIngredients)

    @JvmName("updateProductRecipeDouble")
    fun updateProductRecipe(
        productId: Long,
        recipeIngredients: List<Pair<Long, Double>>,
    ) = updateProductRecipe(productId, recipeIngredients.map { (id, q) -> id to Qty.fromDouble(q) })

    fun addRecipeIngredient(
        productId: Long,
        stockItemId: Long,
        quantity: Long,
    ) = variantRecipes.addRecipeIngredient(productId, stockItemId, quantity)

    fun addRecipeIngredient(
        productId: Long,
        stockItemId: Long,
        quantity: Double,
    ) = addRecipeIngredient(productId, stockItemId, Qty.fromDouble(quantity))

    fun removeRecipeIngredient(
        productId: Long,
        stockItemId: Long,
    ) = variantRecipes.removeRecipeIngredient(productId, stockItemId)
}
