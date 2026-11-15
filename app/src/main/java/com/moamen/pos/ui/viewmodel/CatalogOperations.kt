package com.moamen.pos.ui.viewmodel

import com.moamen.pos.data.Barcodes
import com.moamen.pos.data.CategoryNames
import com.moamen.pos.data.ProductStockLinkValidator
import com.moamen.pos.data.model.Category
import com.moamen.pos.data.model.Product
import com.moamen.pos.data.model.ProductAddon
import com.moamen.pos.data.model.StockItem
import com.moamen.pos.data.repository.PosRepository
import com.moamen.pos.util.AppDispatchers
import com.moamen.pos.util.AppSettings
import com.moamen.pos.util.Money
import com.moamen.pos.util.Qty
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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
    private val scope: CoroutineScope,
    private val repository: PosRepository,
    private val permissions: PermissionGate,
    private val categories: () -> List<Category>,
    private val appSettings: () -> AppSettings,
    private val updateAppSettings: (AppSettings) -> Unit,
    private val currentUserId: () -> Long? = { null },
) {
    // --- المنتجات ---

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
        onResult: (Boolean, String?) -> Unit = { _, _ -> },
    ) {
        if (!permissions.has(Permission.INVENTORY)) return
        scope.launch {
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
            val cleanBarcode = Barcodes.normalize(toSave.barcode)
            if (repository.isBarcodeTaken(cleanBarcode, exceptProductId = toSave.id)) {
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

    // --- بيانات تجريبية حسب القطاع ---

    fun seedBusinessPreset(
        sector: String,
        onDone: (Int) -> Unit = {},
    ) {
        scope.launch(AppDispatchers.io) {
            val presetItems =
                when (sector) {
                    "SUPERMARKET" -> {
                        listOf(
                            PresetItem(
                                name = "حليب كامل الدسم 1 لتر",
                                categoryName = "ألبان ومشروبات",
                                price = 32.0,
                                costPrice = 26.0,
                                wholesalePrice = 30.0,
                                stockQuantity = 48.0,
                                minStockAlert = 10.0,
                                unit = "علبة",
                                barcode = "6221001000018",
                            ),
                            PresetItem(
                                name = "جبنة بيضاء فيتا 500 جم",
                                categoryName = "ألبان ومشروبات",
                                price = 28.0,
                                costPrice = 22.0,
                                wholesalePrice = 25.0,
                                stockQuantity = 30.0,
                                minStockAlert = 5.0,
                                unit = "علبة",
                                barcode = "6221001000025",
                            ),
                            PresetItem(
                                name = "أرز مصري درجة أولى 1 كجم",
                                categoryName = "بقالة وحبوب",
                                price = 35.0,
                                costPrice = 28.0,
                                wholesalePrice = 32.0,
                                stockQuantity = 100.0,
                                minStockAlert = 15.0,
                                unit = "كجم",
                                barcode = "6221001000032",
                            ),
                            PresetItem(
                                name = "زيت عباد الشمس 800 مل",
                                categoryName = "زيوت وسمن",
                                price = 65.0,
                                costPrice = 54.0,
                                wholesalePrice = 60.0,
                                stockQuantity = 40.0,
                                minStockAlert = 8.0,
                                unit = "زجاجة",
                                barcode = "6221001000049",
                            ),
                            PresetItem(
                                name = "مكرونة فرن 400 جم",
                                categoryName = "بقالة وحبوب",
                                price = 12.0,
                                costPrice = 9.0,
                                wholesalePrice = 10.5,
                                stockQuantity = 80.0,
                                minStockAlert = 20.0,
                                unit = "كيس",
                                barcode = "6221001000056",
                            ),
                            PresetItem(
                                name = "مسحوق غسيل أوتوماتيك 2.5 كجم",
                                categoryName = "منظفات وعناية",
                                price = 145.0,
                                costPrice = 120.0,
                                wholesalePrice = 135.0,
                                stockQuantity = 25.0,
                                minStockAlert = 5.0,
                                unit = "عبوة",
                                barcode = "6221001000063",
                            ),
                            PresetItem(
                                name = "مشروب غازي كانز 330 مل",
                                categoryName = "مشروبات ومياه",
                                price = 15.0,
                                costPrice = 11.0,
                                wholesalePrice = 13.0,
                                stockQuantity = 120.0,
                                minStockAlert = 24.0,
                                unit = "علبة",
                                barcode = "6221001000070",
                            ),
                        )
                    }

                    "PHARMACY" -> {
                        listOf(
                            PresetItem(
                                name = "بانادول إكسترا أقراص",
                                categoryName = "مسكنات وخافض حرارة",
                                price = 45.0,
                                costPrice = 36.0,
                                wholesalePrice = 41.0,
                                stockQuantity = 60.0,
                                minStockAlert = 10.0,
                                unit = "علبة",
                                barcode = "6222001000015",
                                trackingMode = "BATCH",
                            ),
                            PresetItem(
                                name = "أوجمنتين 1 جم مضاد حيوي",
                                categoryName = "مضادات حيوية",
                                price = 110.0,
                                costPrice = 92.0,
                                wholesalePrice = 102.0,
                                stockQuantity = 35.0,
                                minStockAlert = 8.0,
                                unit = "علبة",
                                barcode = "6222001000022",
                                trackingMode = "BATCH",
                            ),
                            PresetItem(
                                name = "فيتامين سي 1000 فوار",
                                categoryName = "فيتامينات ومكملات",
                                price = 55.0,
                                costPrice = 42.0,
                                wholesalePrice = 50.0,
                                stockQuantity = 40.0,
                                minStockAlert = 8.0,
                                unit = "أنبوبة",
                                barcode = "6222001000039",
                                trackingMode = "BATCH",
                            ),
                            PresetItem(
                                name = "شاش معقم طبي 10×10",
                                categoryName = "مستلزمات وإسعافات",
                                price = 18.0,
                                costPrice = 12.0,
                                wholesalePrice = 15.0,
                                stockQuantity = 100.0,
                                minStockAlert = 20.0,
                                unit = "باكت",
                                barcode = "6222001000046",
                                trackingMode = "BATCH",
                            ),
                            PresetItem(
                                name = "كحول طبي معقم 70% 500 مل",
                                categoryName = "مطهرات ومعقمات",
                                price = 30.0,
                                costPrice = 22.0,
                                wholesalePrice = 26.0,
                                stockQuantity = 50.0,
                                minStockAlert = 10.0,
                                unit = "زجاجة",
                                barcode = "6222001000053",
                                trackingMode = "BATCH",
                            ),
                            PresetItem(
                                name = "قطرة مرطبة للعين",
                                categoryName = "أدوية العيون",
                                price = 65.0,
                                costPrice = 52.0,
                                wholesalePrice = 60.0,
                                stockQuantity = 20.0,
                                minStockAlert = 4.0,
                                unit = "زجاجة",
                                barcode = "6222001000060",
                                trackingMode = "BATCH",
                            ),
                        )
                    }

                    "RETAIL" -> {
                        listOf(
                            PresetItem(
                                name = "قميص كاجوال قطن سادة",
                                categoryName = "ملابس رجالي",
                                price = 280.0,
                                costPrice = 170.0,
                                wholesalePrice = 230.0,
                                stockQuantity = 25.0,
                                minStockAlert = 4.0,
                                unit = "قطعة",
                                barcode = "6223001000012",
                            ),
                            PresetItem(
                                name = "بنطلون جينز كلاسيك",
                                categoryName = "ملابس رجالي",
                                price = 350.0,
                                costPrice = 220.0,
                                wholesalePrice = 300.0,
                                stockQuantity = 30.0,
                                minStockAlert = 5.0,
                                unit = "قطعة",
                                barcode = "6223001000029",
                            ),
                            PresetItem(
                                name = "تيشيرت بولو مطرز",
                                categoryName = "ملابس شبابي",
                                price = 190.0,
                                costPrice = 110.0,
                                wholesalePrice = 155.0,
                                stockQuantity = 45.0,
                                minStockAlert = 8.0,
                                unit = "قطعة",
                                barcode = "6223001000036",
                            ),
                            PresetItem(
                                name = "حذاء رياضي مريح",
                                categoryName = "أحذية وحقائب",
                                price = 420.0,
                                costPrice = 270.0,
                                wholesalePrice = 360.0,
                                stockQuantity = 18.0,
                                minStockAlert = 3.0,
                                unit = "زوج",
                                barcode = "6223001000043",
                            ),
                            PresetItem(
                                name = "محفظة جلد طبيعي",
                                categoryName = "إكسسوارات",
                                price = 120.0,
                                costPrice = 65.0,
                                wholesalePrice = 95.0,
                                stockQuantity = 30.0,
                                minStockAlert = 5.0,
                                unit = "قطعة",
                                barcode = "6223001000050",
                            ),
                        )
                    }

                    "ELECTRONICS" -> {
                        listOf(
                            PresetItem(
                                name = "شاحن سريع Type-C 30W",
                                categoryName = "شواحن وكابلات",
                                price = 160.0,
                                costPrice = 90.0,
                                wholesalePrice = 130.0,
                                stockQuantity = 40.0,
                                minStockAlert = 6.0,
                                unit = "قطعة",
                                barcode = "6224001000019",
                            ),
                            PresetItem(
                                name = "سماعة بلوتوث لاسلكية Earbuds",
                                categoryName = "سماعات وصوتيات",
                                price = 390.0,
                                costPrice = 240.0,
                                wholesalePrice = 320.0,
                                stockQuantity = 22.0,
                                minStockAlert = 4.0,
                                unit = "علبة",
                                barcode = "6224001000026",
                            ),
                            PresetItem(
                                name = "باور بنك 20000 مللي أمبير",
                                categoryName = "بطاريات وباوربنك",
                                price = 550.0,
                                costPrice = 380.0,
                                wholesalePrice = 470.0,
                                stockQuantity = 15.0,
                                minStockAlert = 3.0,
                                unit = "قطعة",
                                barcode = "6224001000033",
                            ),
                            PresetItem(
                                name = "كابل آيفون لايتنينج معتمد 1 متر",
                                categoryName = "شواحن وكابلات",
                                price = 95.0,
                                costPrice = 50.0,
                                wholesalePrice = 75.0,
                                stockQuantity = 60.0,
                                minStockAlert = 10.0,
                                unit = "قطعة",
                                barcode = "6224001000040",
                            ),
                            PresetItem(
                                name = "لاصقة حماية زجاجية للشاشة",
                                categoryName = "حمايات وجرابات",
                                price = 50.0,
                                costPrice = 18.0,
                                wholesalePrice = 35.0,
                                stockQuantity = 80.0,
                                minStockAlert = 15.0,
                                unit = "قطعة",
                                barcode = "6224001000057",
                            ),
                        )
                    }

                    "BAKERY" -> {
                        listOf(
                            PresetItem(
                                name = "خبز توست أبيض فاخر",
                                categoryName = "مخبوزات طازجة",
                                price = 25.0,
                                costPrice = 16.0,
                                wholesalePrice = 21.0,
                                stockQuantity = 30.0,
                                minStockAlert = 6.0,
                                unit = "كيس",
                                barcode = "6225001000016",
                            ),
                            PresetItem(
                                name = "كرواسون زبدة فرنسي",
                                categoryName = "حلويات وفطائر",
                                price = 18.0,
                                costPrice = 10.0,
                                wholesalePrice = 14.0,
                                stockQuantity = 40.0,
                                minStockAlert = 8.0,
                                unit = "قطعة",
                                barcode = "6225001000023",
                            ),
                            PresetItem(
                                name = "علبة بقلاوة مشكلة 500 جم",
                                categoryName = "حلويات شرقية",
                                price = 95.0,
                                costPrice = 60.0,
                                wholesalePrice = 80.0,
                                stockQuantity = 20.0,
                                minStockAlert = 4.0,
                                unit = "علبة",
                                barcode = "6225001000030",
                            ),
                            PresetItem(
                                name = "تورتة شوكولاتة وسط",
                                categoryName = "كيك وتورتات",
                                price = 220.0,
                                costPrice = 135.0,
                                wholesalePrice = 185.0,
                                stockQuantity = 8.0,
                                minStockAlert = 2.0,
                                unit = "قطعة",
                                barcode = "6225001000047",
                            ),
                        )
                    }

                    else -> {
                        listOf(
                            PresetItem(
                                name = "منتج تجاري عام 1",
                                categoryName = "",
                                price = 50.0,
                                costPrice = 30.0,
                                wholesalePrice = 42.0,
                                stockQuantity = 20.0,
                                minStockAlert = 4.0,
                                unit = "قطعة",
                                barcode = "6220001000010",
                            ),
                            PresetItem(
                                name = "منتج تجاري عام 2",
                                categoryName = "",
                                price = 85.0,
                                costPrice = 55.0,
                                wholesalePrice = 72.0,
                                stockQuantity = 15.0,
                                minStockAlert = 3.0,
                                unit = "قطعة",
                                barcode = "6220001000027",
                            ),
                        )
                    }
                }

            var count = 0
            for (item in presetItems) {
                val presetId =
                    repository.createProductWithStock(
                        product =
                            Product(
                                name = item.name,
                                price = Money.fromPounds(item.price),
                                wholesalePrice = Money.fromPounds(item.wholesalePrice),
                                barcode = item.barcode,
                                unit = item.unit,
                                trackingMode = item.trackingMode,
                            ),
                        stockItem =
                            StockItem(
                                name = item.name,
                                unit = item.unit,
                                costPerUnitMilli = Money.costFromPounds(item.costPrice),
                                stockQuantity = 0L,
                                minStockAlert = Qty.fromDouble(item.minStockAlert),
                                itemType = "RESALE",
                                trackingMode = item.trackingMode,
                            ),
                        openingQty = Qty.fromDouble(item.stockQuantity),
                        recipeLines = emptyList(),
                        categoryName = item.categoryName,
                    )
                // -1 = باركود القالب موجود (القالب حُمّل من قبل): يُتخطى المنتج بدل تكراره
                if (presetId > 0L) count++
            }

            withContext(AppDispatchers.main) {
                onDone(count)
            }
        }
    }
}

private class PresetItem(
    val name: String,
    val categoryName: String,
    val price: Double,
    val costPrice: Double,
    val wholesalePrice: Double,
    val stockQuantity: Double,
    val minStockAlert: Double,
    val unit: String,
    val barcode: String,
    val trackingMode: String = "SIMPLE",
)
