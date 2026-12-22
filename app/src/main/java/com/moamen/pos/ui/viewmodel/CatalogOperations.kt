package com.moamen.pos.ui.viewmodel

import com.moamen.pos.data.Barcodes
import com.moamen.pos.data.CategoryNames
import com.moamen.pos.data.ProductStockLinkValidator
import com.moamen.pos.data.model.Category
import com.moamen.pos.data.model.Product
import com.moamen.pos.data.model.ProductAddon
import com.moamen.pos.data.model.StockItem
import com.moamen.pos.data.repository.PosRepository
import com.moamen.pos.domain.catalog.AddBarcodeResult
import com.moamen.pos.domain.catalog.ParentCheck
import com.moamen.pos.util.AppDispatchers
import com.moamen.pos.util.AppSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** رمز خطأ ثابت يعود من الحفظ حين يتكرر رمز الميزان؛ الواجهة تحوّله لنص مترجم (`product_scale_plu_taken`). */
internal const val SCALE_PLU_TAKEN_ERROR = "scale_plu_taken"

/**
 * منطق الكتالوج: المنتجات (إضافة وتعديل وحذف)، الفئات (إضافة وإعادة تسمية وحذف)،
 * وإضافات المنتجات (Add-ons).
 *
 * لا يعرف شيئاً عن الـViewModel: كل ما يحتاجه يصله عبر الـconstructor، ولا يحمل قيماً افتراضية
 * للمعاملات (القيم الافتراضية تبقى في الواجهة العامة لـ[PosViewModel]).
 *
 * @param categories تُستدعى وقت إعادة التسمية والحذف لقراءة قائمة الفئات الحالية (لا تُحفظ نتيجتها).
 * @param appSettings تُستدعى لقراءة إعدادات التطبيق الحالية (لتنظيف الفئات المخصصة القديمة).
 * @param updateAppSettings تحفظ الإعدادات المعدّلة؛ هي نفسها دالة PosViewModel بفحص صلاحياتها.
 */
internal class CatalogOperations(
    internal val scope: CoroutineScope,
    internal val repository: PosRepository,
    internal val permissions: PermissionGate,
    internal val categories: () -> List<Category>,
    internal val appSettings: () -> AppSettings,
    internal val updateAppSettings: (AppSettings) -> Unit,
    internal val currentUserId: () -> Long? = { null },
) {
    // --- المنتجات ---

    @Suppress("LongParameterList") // نفس حقول نموذج المنتج؛ الجديدة ليها قيمة افتراضية
    fun addProduct(
        name: String,
        category: String,
        price: Long,
        barcode: String,
        description: String,
        wholesalePrice: Long,
        stockQuantity: Long,
        minStockAlert: Long,
        unit: String,
        trackingMode: String,
        costPrice: Long,
        expiryDate: String,
        batchNumber: String,
        recipeIngredients: List<Pair<Long, Long>>,
        imageUri: String = "",
        prepTimeSeconds: Int? = null,
        tax: ProductTaxChoice = ProductTaxChoice(),
        scalePlu: String? = null,
        onResult: (Boolean, String?) -> Unit = { _, _ -> },
    ) {
        if (!permissions.has(Permission.INVENTORY)) return
        scope.launch {
            if (repository.scalePluInUse(scalePlu)) {
                onResult(false, SCALE_PLU_TAKEN_ERROR)
                return@launch
            }
            val generatedBarcode = barcode.trim().ifBlank { repository.generateUniqueBarcode() }

            val newId =
                repository.createProductWithStock(
                    product =
                        Product(
                            name = name.trim(),
                            price = price,
                            wholesalePrice = wholesalePrice,
                            barcode = generatedBarcode,
                            imageUri = imageUri,
                            prepTimeSeconds = prepTimeSeconds,
                            taxRateId = tax.taxRateId,
                            priceIncludesTax = tax.priceIncludesTax,
                            priceChangeAllowed = tax.priceChangeAllowed,
                            scalePlu = scalePlu,
                            description = description.trim(),
                            unit = unit,
                            trackingMode = trackingMode,
                        ),
                    stockItem =
                        if (trackingMode == "SIMPLE" || trackingMode == "BATCH") {
                            StockItem(
                                name = name.trim(),
                                unit = unit,
                                costPerUnitMilli = costPrice,
                                stockQuantity = 0L,
                                minStockAlert = minStockAlert,
                                itemType = "RESALE",
                                trackingMode = trackingMode,
                            )
                        } else {
                            null
                        },
                    openingQty = stockQuantity,
                    recipeLines = recipeIngredients,
                    batchNumber = batchNumber,
                    expiryDate = expiryDate,
                    categoryName = category,
                )
            // -1 = باركود مستعمل (رُفض قبل أي كتابة)
            if (newId > 0L) onResult(true, null) else onResult(false, "الباركود مستخدم بالفعل في منتج أو متغير أو وحدة أخرى")
        }
    }

    /**
     * @param categoryName اسم الفئة الجديد للمنتج (الواجهة تتعامل بالأسماء): null = إبقاء [Product.categoryId] كما هو،
     * "" = بلا فئة، وأي اسم آخر يُحَلّ إلى معرّف الفئة وتُنشأ إن لم توجد.
     */
    fun updateProduct(
        product: Product,
        onResult: (Boolean, String?) -> Unit,
        categoryName: String? = null,
    ) {
        if (!permissions.has(Permission.INVENTORY)) {
            onResult(false, PERMISSION_DENIED_MESSAGE)
            return
        }
        scope.launch {
            val toSave =
                if (categoryName == null) {
                    product
                } else {
                    product.copy(categoryId = repository.ensureCategoryId(categoryName, product.trackingMode))
                }
            val stockItem = toSave.stockItemId?.let { repository.getStockItemById(it) }
            val recipes = if (toSave.trackingMode == "RECIPE") repository.getRecipesForProductSync(toSave.id) else emptyList()
            val violations = ProductStockLinkValidator.validate(toSave, stockItem, recipes)
            if (violations.isNotEmpty()) {
                val errorMsg = violations.joinToString("، ") { it.messageArabic }
                onResult(false, errorMsg)
                return@launch
            }
            if (repository.scalePluInUse(toSave.scalePlu, exceptProductId = toSave.id)) {
                onResult(false, SCALE_PLU_TAKEN_ERROR)
                return@launch
            }
            val cleanBarcode = Barcodes.normalize(toSave.barcode)
            // مادة المخزن المرتبطة بالمنتج نفس الصنف فيجوز أن تحمل باركوده
            if (repository.isBarcodeTaken(cleanBarcode, exceptProductId = toSave.id, exceptStockItemId = toSave.stockItemId ?: 0L)) {
                onResult(false, "الباركود مستخدم بالفعل في منتج أو متغير أو وحدة أخرى")
                return@launch
            }
            try {
                repository.updateProduct(toSave.copy(barcode = cleanBarcode), currentUserId())
            } catch (e: android.database.sqlite.SQLiteConstraintException) {
                onResult(false, "الباركود مستخدم بالفعل في منتج أو متغير أو وحدة أخرى")
                return@launch
            }
            onResult(true, null)
        }
    }

    fun deleteProduct(id: Long) {
        if (!permissions.has(Permission.INVENTORY)) return
        scope.launch {
            // له تاريخ (طلبات/وصفات) → يُوقف بدل الحذف؛ بلا ارتباط → يُحذف (المرحلة 5-ج)
            repository.removeOrDeactivateProduct(id, currentUserId())
        }
    }

    // --- الفئات ---

    fun addCategory(
        categoryName: String,
        onComplete: (Boolean) -> Unit,
    ) {
        if (!permissions.has(Permission.INVENTORY)) {
            onComplete(false)
            return
        }
        val trimmed = CategoryNames.clean(categoryName)
        if (!CategoryNames.isValidCategoryName(trimmed)) {
            onComplete(false)
            return
        }
        scope.launch {
            repository.saveCategoryByName(Category(name = trimmed))
            onComplete(true)
        }
    }

    fun addCategoryWithFlags(
        name: String,
        allowDecimals: Boolean,
        hasAddons: Boolean,
        onComplete: (Boolean) -> Unit,
    ) {
        if (!permissions.has(Permission.INVENTORY)) {
            onComplete(false)
            return
        }
        val trimmed = CategoryNames.clean(name)
        if (!CategoryNames.isValidCategoryName(trimmed)) {
            onComplete(false)
            return
        }
        scope.launch {
            repository.saveCategoryByName(
                Category(
                    name = trimmed,
                    allowDecimalQty = allowDecimals,
                    hasAddons = hasAddons,
                ),
            )
            onComplete(true)
        }
    }

    /**
     * يضبط أب الفئة المسماة [categoryName] (null = جذر). النتيجة null عند غياب الصلاحية أو الفئة،
     * وإلا [ParentCheck] (غير OK = لم يُكتب شيء). الفحص النهائي للدورات والعمق داخل المعاملة في DAO.
     */
    fun setCategoryParent(
        categoryName: String,
        parentId: Long?,
        onComplete: (ParentCheck?) -> Unit,
    ) {
        if (!permissions.has(Permission.INVENTORY)) {
            onComplete(null)
            return
        }
        val key = CategoryNames.key(CategoryNames.clean(categoryName))
        scope.launch {
            val target = repository.getAllCategoriesSync().firstOrNull { CategoryNames.key(it.name) == key }
            val result = if (target == null) null else repository.setCategoryParent(target.id, parentId)
            withContext(AppDispatchers.main) { onComplete(result) }
        }
    }

    /** يضيف باركوداً إضافياً لمنتج. النتيجة null عند غياب الصلاحية؛ الفحص المركزي لتفرده داخل DAO. */
    fun addProductBarcode(
        productId: Long,
        barcode: String,
        onComplete: (AddBarcodeResult?) -> Unit,
    ) {
        if (!permissions.has(Permission.INVENTORY)) {
            onComplete(null)
            return
        }
        scope.launch {
            val result = repository.addProductBarcode(productId, barcode)
            withContext(AppDispatchers.main) { onComplete(result) }
        }
    }

    fun deleteProductBarcode(id: Long) {
        if (!permissions.has(Permission.INVENTORY)) return
        scope.launch { repository.deleteProductBarcode(id) }
    }

    fun renameCategory(
        oldCategory: String,
        newCategory: String,
        onComplete: (Int) -> Unit,
    ) {
        if (!permissions.has(Permission.INVENTORY)) {
            onComplete(0)
            return
        }
        val oldTrimmed = CategoryNames.clean(oldCategory)
        val newTrimmed = CategoryNames.clean(newCategory)
        if (!CategoryNames.isValidCategoryName(newTrimmed)) {
            onComplete(0)
            return
        }

        scope.launch {
            val cats = categories()
            val target = cats.find { CategoryNames.key(it.name) == CategoryNames.key(oldTrimmed) }

            // Cleanup SharedPreferences legacy if exists
            val currentCustom = appSettings().customCategories.toMutableSet()
            if (currentCustom.remove(oldTrimmed)) {
                updateAppSettings(appSettings().copy(customCategories = currentCustom))
            }

            // المنتجات مرتبطة بمعرّف الفئة فتتبع الاسم الجديد؛ والتصادم مع اسم موجود يُدمج داخل المعاملة.
            val count = if (target != null) repository.renameCategory(target.id, newTrimmed) else 0
            withContext(AppDispatchers.main) {
                onComplete(count)
            }
        }
    }

    fun deleteCategory(
        categoryName: String,
        onComplete: (Int) -> Unit,
    ) {
        if (!permissions.has(Permission.INVENTORY)) {
            onComplete(0)
            return
        }
        val trimmed = CategoryNames.clean(categoryName)

        scope.launch {
            val cats = categories()
            val target = cats.find { CategoryNames.key(it.name) == CategoryNames.key(trimmed) }

            // Cleanup SharedPreferences legacy if exists
            val currentCustom = appSettings().customCategories.toMutableSet()
            if (currentCustom.remove(trimmed)) {
                updateAppSettings(appSettings().copy(customCategories = currentCustom))
            }

            // منتجات الفئة تصير بلا فئة (categoryId = NULL) ثم تُحذف الفئة، في معاملة واحدة.
            val count = if (target != null) repository.deleteCategoryDetachingProducts(target.id) else 0
            withContext(AppDispatchers.main) {
                onComplete(count)
            }
        }
    }

    // --- إضافات المنتجات ---

    fun addProductAddon(
        name: String,
        categoryName: String,
        price: Long,
        costPrice: Long,
        linkedIngredientId: Long?,
        linkedIngredientQty: Long,
        onComplete: (Boolean) -> Unit,
    ) {
        if (!permissions.has(Permission.INVENTORY)) {
            onComplete(false)
            return
        }
        val newAddon =
            ProductAddon(
                id = 0L,
                name = name.trim(),
                categoryName = categoryName.trim(),
                price = price.coerceAtLeast(0L),
                costPrice = costPrice.coerceAtLeast(0L),
                linkedStockItemId = linkedIngredientId,
                linkedStockItemQty = linkedIngredientQty,
            )
        scope.launch {
            val insertedId = repository.insertProductAddon(newAddon)
            onComplete(insertedId > 0)
        }
    }

    fun updateProductAddon(
        addon: ProductAddon,
        onComplete: () -> Unit,
    ) {
        if (!permissions.has(Permission.INVENTORY)) {
            onComplete()
            return
        }
        scope.launch {
            repository.updateProductAddon(addon)
            onComplete()
        }
    }

    fun deleteProductAddon(
        id: Long,
        onComplete: () -> Unit,
    ) {
        if (!permissions.has(Permission.INVENTORY)) {
            onComplete()
            return
        }
        scope.launch {
            repository.deleteProductAddon(id)
            onComplete()
        }
    }

    fun toggleProductAddonAvailability(addon: ProductAddon) {
        if (!permissions.has(Permission.INVENTORY)) return
        scope.launch {
            repository.updateProductAddon(addon.copy(isAvailable = !addon.isAvailable))
        }
    }
}
