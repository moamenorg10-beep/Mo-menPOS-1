@file:Suppress("TooManyFunctions")

package com.moamen.pos.util

import com.moamen.pos.data.CategoryNames
import com.moamen.pos.data.StockCategories
import com.moamen.pos.data.model.Category
import com.moamen.pos.data.model.Product
import com.moamen.pos.data.model.ProductAddon
import com.moamen.pos.data.model.ProductAttribute
import com.moamen.pos.data.model.ProductAttributeValue
import com.moamen.pos.data.model.ProductVariant
import com.moamen.pos.data.model.Recipe
import com.moamen.pos.data.model.StockBatch
import com.moamen.pos.data.model.StockItem
import com.moamen.pos.data.model.StockMovement
import com.moamen.pos.data.model.TaxRate
import com.moamen.pos.data.model.UnitConversion
import com.moamen.pos.data.model.VariantAttributeValue
import com.moamen.pos.data.model.VariantRecipe
import com.moamen.pos.data.model.VariantStockMode
import com.moamen.pos.domain.pricing.TaxKinds
import org.json.JSONObject

/** قراءة أقسام الكتالوج والمخزون من JSON النسخة الاحتياطية (انظر [BackupRestorer.parseFullBackupJson]). كل دالة تقرأ قسمها كما هو. */
internal fun readStockItems(root: JSONObject): MutableList<StockItem> {
    val stockItems = mutableListOf<StockItem>()
    val stockItemsArr = root.optJSONArray("stockItems")
    if (stockItemsArr != null) {
        for (i in 0 until stockItemsArr.length()) {
            val obj = stockItemsArr.getJSONObject(i)
            stockItems.add(
                StockItem(
                    id = obj.optLong("id", 0),
                    name = obj.optString("name", ""),
                    unit = obj.optString("unit", "قطعة"),
                    costPerUnitMilli = optUnitCost(obj, "costPerUnit"),
                    stockQuantity = optQty(obj, "stockQuantity"),
                    minStockAlert = optQty(obj, "minStockAlert"),
                    itemType = obj.optString("itemType", "RAW"),
                    trackingMode = obj.optString("trackingMode", "SIMPLE"),
                    updatedAt = obj.optLong("updatedAt", System.currentTimeMillis()),
                    uuid = optUuid(obj),
                    deletedAt = optLongOrNull(obj, "deletedAt"),
                    hlc = obj.optLong("hlc", 0L),
                    // نسخ قديمة بلا الحقل أو بقيمة null → «بدون تصنيف»
                    category = if (obj.isNull("category")) "" else StockCategories.clean(obj.optString("category", "")),
                    // نسخ قديمة بلا الحقل → بلا باركود
                    barcode = optBarcode(obj),
                    preferredQty = optQty(obj, "preferredQty"),
                    supplierId = optLongOrNull(obj, "supplierId"),
                ),
            )
        }
    }
    return stockItems
}

internal fun readRecipes(root: JSONObject): MutableList<Recipe> {
    val recipes = mutableListOf<Recipe>()
    val recArr = root.optJSONArray("recipes")
    if (recArr != null) {
        for (i in 0 until recArr.length()) {
            val obj = recArr.getJSONObject(i)
            recipes.add(
                Recipe(
                    id = obj.optLong("id", 0),
                    productId = obj.optLong("productId", 0),
                    stockItemId = obj.optLong("stockItemId", obj.optLong("ingredientId", 0)),
                    quantityRequired = optQty(obj, "quantityRequired"),
                    uuid = optUuid(obj),
                    deletedAt = optLongOrNull(obj, "deletedAt"),
                    updatedAt = obj.optLong("updatedAt", System.currentTimeMillis()),
                ),
            )
        }
    }
    return recipes
}

internal fun readProductAddons(root: JSONObject): MutableList<ProductAddon> {
    val productAddons = mutableListOf<ProductAddon>()
    val productAddonsArr = root.optJSONArray("productAddons")
    if (productAddonsArr != null) {
        for (i in 0 until productAddonsArr.length()) {
            val obj = productAddonsArr.getJSONObject(i)
            val addonCatName = obj.optString("categoryName", "")
            productAddons.add(
                ProductAddon(
                    id = obj.optLong("id", 0),
                    name = obj.optString("name", ""),
                    categoryName = addonCatName,
                    price = optMoney(obj, "price"),
                    costPrice = optMoney(obj, "costPrice"),
                    isAvailable = obj.optBoolean("isAvailable", true),
                    linkedStockItemId = if (obj.isNull("linkedStockItemId")) null else obj.optLong("linkedStockItemId"),
                    linkedStockItemQty = optQty(obj, "linkedStockItemQty", 1000L),
                    uuid = optUuid(obj),
                    deletedAt = optLongOrNull(obj, "deletedAt"),
                    updatedAt = obj.optLong("updatedAt", System.currentTimeMillis()),
                ),
            )
        }
    }
    return productAddons
}

internal fun readStockMovements(root: JSONObject): MutableList<StockMovement> {
    val stockMovements = mutableListOf<StockMovement>()
    val stockMovementsArr = root.optJSONArray("stockMovements")
    if (stockMovementsArr != null) {
        for (i in 0 until stockMovementsArr.length()) {
            val obj = stockMovementsArr.getJSONObject(i)
            stockMovements.add(
                StockMovement(
                    id = obj.optLong("id", 0),
                    itemId = obj.optLong("itemId", 0),
                    type = obj.optString("type", ""),
                    qtyDelta = optQty(obj, "qtyDelta"),
                    unitCostMilli = optUnitCost(obj, "unitCost"),
                    balanceAfter = optQty(obj, "balanceAfter"),
                    refType = obj.optString("refType", ""),
                    refId = obj.optLong("refId", 0),
                    batchId = if (obj.isNull("batchId")) null else obj.optLong("batchId"),
                    note = obj.optString("note", ""),
                    userId = if (obj.isNull("userId")) null else obj.optLong("userId"),
                    createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                    deviceId = optDeviceId(obj),
                    branchId = optStringOrNull(obj, "branchId"),
                    uuid = optUuid(obj),
                    deletedAt = optLongOrNull(obj, "deletedAt"),
                    refUuid = optStringOrNull(obj, "refUuid"),
                ),
            )
        }
    }
    return stockMovements
}

internal fun readStockBatches(root: JSONObject): MutableList<StockBatch> {
    val stockBatches = mutableListOf<StockBatch>()
    val stockBatchesArr = root.optJSONArray("stockBatches")
    if (stockBatchesArr != null) {
        for (i in 0 until stockBatchesArr.length()) {
            val obj = stockBatchesArr.getJSONObject(i)
            stockBatches.add(
                StockBatch(
                    id = obj.optLong("id", 0),
                    itemId = obj.optLong("itemId", 0),
                    batchNumber = obj.optString("batchNumber", ""),
                    expiryDate = obj.optString("expiryDate", ""),
                    qtyRemaining = optQty(obj, "qtyRemaining"),
                    unitCostMilli = optUnitCost(obj, "unitCost"),
                    receivedAt = obj.optLong("receivedAt", System.currentTimeMillis()),
                    uuid = optUuid(obj),
                    deletedAt = optLongOrNull(obj, "deletedAt"),
                ),
            )
        }
    }
    return stockBatches
}

internal fun readProductAttributes(root: JSONObject): MutableList<ProductAttribute> {
    val productAttributes = mutableListOf<ProductAttribute>()
    root.optJSONArray("productAttributes")?.let { array ->
        for (i in 0 until array.length()) {
            val obj = array.getJSONObject(i)
            productAttributes.add(
                ProductAttribute(
                    id = obj.optLong("id", 0),
                    name = obj.optString("name", ""),
                    sortOrder = obj.optInt("sortOrder", 0),
                    uuid = optUuid(obj),
                    deletedAt = optLongOrNull(obj, "deletedAt"),
                    updatedAt = obj.optLong("updatedAt", System.currentTimeMillis()),
                ),
            )
        }
    }
    return productAttributes
}

internal fun readProductAttributeValues(root: JSONObject): MutableList<ProductAttributeValue> {
    val productAttributeValues = mutableListOf<ProductAttributeValue>()
    root.optJSONArray("productAttributeValues")?.let { array ->
        for (i in 0 until array.length()) {
            val obj = array.getJSONObject(i)
            productAttributeValues.add(
                ProductAttributeValue(
                    id = obj.optLong("id", 0),
                    attributeId = obj.optLong("attributeId", 0),
                    value = obj.optString("value", ""),
                    sortOrder = obj.optInt("sortOrder", 0),
                    uuid = optUuid(obj),
                    deletedAt = optLongOrNull(obj, "deletedAt"),
                    updatedAt = obj.optLong("updatedAt", System.currentTimeMillis()),
                ),
            )
        }
    }
    return productAttributeValues
}

internal fun readProductVariants(root: JSONObject): MutableList<ProductVariant> {
    val productVariants = mutableListOf<ProductVariant>()
    root.optJSONArray("productVariants")?.let { array ->
        for (i in 0 until array.length()) {
            val obj = array.getJSONObject(i)
            productVariants.add(
                ProductVariant(
                    id = obj.optLong("id", 0),
                    productId = obj.optLong("productId", 0),
                    name = obj.optString("name", ""),
                    combinationKey = obj.optString("combinationKey", ""),
                    barcode = optBarcode(obj),
                    price = if (obj.isNull("price")) null else obj.optLong("price"),
                    wholesalePrice = if (obj.isNull("wholesalePrice")) null else obj.optLong("wholesalePrice"),
                    // نسخ ما قبل v22 لا تحمل stockMode: كلها متغيرات بصنف مخزون مستقل
                    stockItemId = if (obj.isNull("stockItemId")) null else obj.optLong("stockItemId"),
                    isActive = obj.optBoolean("isActive", true),
                    sortOrder = obj.optInt("sortOrder", 0),
                    stockMode =
                        obj
                            .optString("stockMode", VariantStockMode.OWN_ITEM)
                            .takeIf { it in VariantStockMode.ALL } ?: VariantStockMode.OWN_ITEM,
                    linkedStockItemId = if (obj.isNull("linkedStockItemId")) null else obj.optLong("linkedStockItemId"),
                    linkedStockItemQty = obj.optLong("linkedStockItemQty", 1000L),
                    uuid = optUuid(obj),
                    deletedAt = optLongOrNull(obj, "deletedAt"),
                    updatedAt = obj.optLong("updatedAt", System.currentTimeMillis()),
                    hlc = obj.optLong("hlc", 0L),
                ),
            )
        }
    }
    return productVariants
}

internal fun readVariantRecipes(root: JSONObject): MutableList<VariantRecipe> {
    val variantRecipes = mutableListOf<VariantRecipe>()
    root.optJSONArray("variantRecipes")?.let { array ->
        for (i in 0 until array.length()) {
            val obj = array.getJSONObject(i)
            variantRecipes.add(
                VariantRecipe(
                    id = obj.optLong("id", 0),
                    variantId = obj.optLong("variantId", 0),
                    stockItemId = obj.optLong("stockItemId", 0),
                    quantityRequired = obj.optLong("quantityRequired", 0),
                    uuid = optUuid(obj),
                    deletedAt = optLongOrNull(obj, "deletedAt"),
                    updatedAt = obj.optLong("updatedAt", System.currentTimeMillis()),
                ),
            )
        }
    }
    return variantRecipes
}

internal fun readVariantAttributeValues(root: JSONObject): MutableList<VariantAttributeValue> {
    val variantAttributeValues = mutableListOf<VariantAttributeValue>()
    root.optJSONArray("variantAttributeValues")?.let { array ->
        for (i in 0 until array.length()) {
            val obj = array.getJSONObject(i)
            variantAttributeValues.add(
                VariantAttributeValue(
                    variantId = obj.optLong("variantId", 0),
                    valueId = obj.optLong("valueId", 0),
                    uuid = optUuid(obj),
                    deletedAt = optLongOrNull(obj, "deletedAt"),
                    updatedAt = obj.optLong("updatedAt", System.currentTimeMillis()),
                ),
            )
        }
    }
    return variantAttributeValues
}

/** نسب الضريبة. القسم غائب في النسخ القديمة (v1) فيُقرأ فارغاً، ويُنشأ الصف الافتراضي من الإعداد عند أول تشغيل. */
internal fun readTaxRates(root: JSONObject): MutableList<TaxRate> {
    val taxRates = mutableListOf<TaxRate>()
    val arr = root.optJSONArray("taxRates") ?: return taxRates
    for (i in 0 until arr.length()) {
        val obj = arr.getJSONObject(i)
        taxRates.add(
            TaxRate(
                id = obj.optLong("id", 0L),
                name = obj.optString("name", ""),
                kind = obj.optString("kind", TaxKinds.PERCENT),
                rateValue = obj.optLong("rateValue", 0L),
                isDefault = obj.optBoolean("isDefault", false),
                isActive = obj.optBoolean("isActive", true),
                deletedAt = optLongOrNull(obj, "deletedAt"),
                updatedAt = obj.optLong("updatedAt", System.currentTimeMillis()),
                uuid = optUuid(obj),
            ),
        )
    }
    return taxRates
}

internal fun readUnitConversions(root: JSONObject): MutableList<UnitConversion> {
    val unitConversions = mutableListOf<UnitConversion>()
    val unitConversionsArr = root.optJSONArray("unitConversions")
    if (unitConversionsArr != null) {
        for (i in 0 until unitConversionsArr.length()) {
            val obj = unitConversionsArr.getJSONObject(i)
            unitConversions.add(
                UnitConversion(
                    id = obj.optLong("id", 0L),
                    stockItemId = obj.getLong("stockItemId"),
                    unitName = obj.getString("unitName"),
                    conversionFactor = obj.getLong("conversionFactor"),
                    barcode = optBarcode(obj),
                    defaultSalePrice = obj.optLong("defaultSalePrice", 0L),
                    defaultPurchaseCost = obj.optLong("defaultPurchaseCost", 0L),
                    isActive = obj.optBoolean("isActive", true),
                    uuid = optUuid(obj),
                    deletedAt = optLongOrNull(obj, "deletedAt"),
                    updatedAt = obj.optLong("updatedAt", System.currentTimeMillis()),
                ),
            )
        }
    }
    return unitConversions
}

internal class CategoriesAndProducts(
    val categories: List<Category>,
    val products: List<Product>,
)

internal fun readCategoriesAndProducts(root: JSONObject): CategoriesAndProducts {
    // الفئات أولاً: المنتجات تشير إليها بالمعرّف (والنسخ القديمة بالاسم فتُحوَّل أدناه)
    val parsedCategories = mutableListOf<Category>()
    val categoriesArr = root.optJSONArray("categories")
    if (categoriesArr != null) {
        for (i in 0 until categoriesArr.length()) {
            val obj = categoriesArr.getJSONObject(i)
            val catName = CategoryNames.clean(obj.optString("name", ""))
            if (catName.isEmpty()) continue
            parsedCategories.add(
                Category(
                    id = obj.optLong("id", 0),
                    uuid =
                        obj.optString("uuid", "").ifBlank {
                            java.util.UUID
                                .randomUUID()
                                .toString()
                        },
                    name = catName,
                    defaultTrackingMode = obj.optString("defaultTrackingMode", "SIMPLE"),
                    allowDecimalQty = obj.optBoolean("allowDecimalQty", false),
                    hasAddons = obj.optBoolean("hasAddons", false),
                    sortOrder = obj.optInt("sortOrder", 0),
                    parentId = optLongOrNull(obj, "parentId"),
                    deletedAt = optLongOrNull(obj, "deletedAt"),
                    updatedAt = obj.optLong("updatedAt", System.currentTimeMillis()),
                    hlc = obj.optLong("hlc", 0L),
                ),
            )
        }
    }
    // فرادة الاسم (غير حساسة للحالة): تبقى الأقدم (الأصغر id) ويُعاد توجيه معرّفات المكررة إليها
    val categories = mutableListOf<Category>()
    val categoryRemap = mutableMapOf<Long, Long>()
    for (c in parsedCategories.sortedBy { it.id }) {
        val existing = categories.firstOrNull { CategoryNames.key(it.name) == CategoryNames.key(c.name) }
        if (existing == null) categories.add(c) else categoryRemap[c.id] = existing.id
    }
    // الأب المحذوف/المدمج يُعاد توجيهه، والأب المجهول أو الذاتي يصير جذراً (الدورات تتسامح معها شجرة العرض)
    val keptIds = categories.map { it.id }.toSet()
    for (i in categories.indices) {
        val c = categories[i]
        val parent = c.parentId?.let { categoryRemap[it] ?: it }?.takeIf { it != c.id && it in keptIds }
        if (parent != c.parentId) categories[i] = c.copy(parentId = parent)
    }
    var nextCategoryId = (categories.maxOfOrNull { it.id } ?: 0L) + 1L

    /** يحوّل قيمة categoryId الخام: رقم (v23+) أو اسم نصي (v21-22) أو null. */
    fun resolveProductCategory(raw: Any?): Long? {
        if (raw == null || raw == JSONObject.NULL) return null
        if (raw is Number) {
            val id = raw.toLong()
            if (id <= 0L) return null
            return categoryRemap[id] ?: id
        }
        val legacyName = CategoryNames.clean(raw.toString())
        if (legacyName.isEmpty()) return null
        val found = categories.firstOrNull { CategoryNames.key(it.name) == CategoryNames.key(legacyName) }
        if (found != null) return found.id
        val created = Category(id = nextCategoryId++, name = legacyName)
        categories.add(created)
        return created.id
    }

    val products = mutableListOf<Product>()
    val prodArr = root.optJSONArray("products")
    if (prodArr != null) {
        for (i in 0 until prodArr.length()) {
            val obj = prodArr.getJSONObject(i)
            val catId = resolveProductCategory(obj.opt("categoryId"))
            products.add(
                Product(
                    id = obj.optLong("id", 0),
                    name = obj.optString("name", ""),
                    categoryId = catId,
                    price = optMoney(obj, "price"),
                    barcode = optBarcode(obj),
                    imageUri = obj.optString("imageUri", ""),
                    description = obj.optString("description", ""),
                    wholesalePrice = optMoney(obj, "wholesalePrice"),
                    unit = obj.optString("unit", "قطعة"),
                    trackingMode = obj.optString("trackingMode", "SIMPLE"),
                    stockItemId = if (obj.has("stockItemId") && obj.getLong("stockItemId") != 0L) obj.getLong("stockItemId") else null,
                    isActive = obj.optBoolean("isActive", true),
                    deletedAt = optLongOrNull(obj, "deletedAt"),
                    updatedAt = obj.optLong("updatedAt", System.currentTimeMillis()),
                    uuid = optUuid(obj),
                    hlc = obj.optLong("hlc", 0L),
                    prepTimeSeconds = optNonNegativeIntOrNull(obj, "prepTimeSeconds"),
                    taxRateId = optLongOrNull(obj, "taxRateId"),
                    priceIncludesTax = obj.optBoolean("priceIncludesTax", false),
                    scalePlu = if (obj.isNull("scalePlu")) null else obj.optString("scalePlu").ifBlank { null },
                    priceChangeAllowed = obj.optBoolean("priceChangeAllowed", false),
                ),
            )
        }
    }
    return CategoriesAndProducts(categories, products)
}
