package com.moamen.pos.data.dao

import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.moamen.pos.data.Barcodes
import com.moamen.pos.data.model.Category
import com.moamen.pos.data.model.Product
import com.moamen.pos.data.model.ProductAttribute
import com.moamen.pos.data.model.ProductAttributeValue
import com.moamen.pos.data.model.ProductVariant
import com.moamen.pos.data.model.ProductVariantDraft
import com.moamen.pos.data.model.ProductVariantView
import com.moamen.pos.data.model.StockItem
import com.moamen.pos.data.model.VariantAttributeValue
import com.moamen.pos.data.model.VariantRecipe
import com.moamen.pos.data.model.VariantRecipeDetail
import com.moamen.pos.data.model.VariantStockMode
import com.moamen.pos.data.model.VariantStockRequirements
import java.util.Locale

/** متغيّرات المنتجات ووصفاتها وسماتها. جزء من PosDao (خطة التقسيم، المرحلة 3.1). */
interface ProductVariantDao : CatalogDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertProductAttribute(attribute: ProductAttribute): Long

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertProductAttributeValue(value: ProductAttributeValue): Long

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertProductVariant(variant: ProductVariant): Long

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertVariantAttributeValues(values: List<VariantAttributeValue>)

    @Query("SELECT * FROM product_attributes ORDER BY sortOrder, name")
    suspend fun getProductAttributes(): List<ProductAttribute>

    @Query("SELECT * FROM product_attributes WHERE name = :name LIMIT 1")
    suspend fun getProductAttributeByName(name: String): ProductAttribute?

    @Query("SELECT * FROM product_attribute_values ORDER BY attributeId, sortOrder, value")
    suspend fun getAllProductAttributeValuesSync(): List<ProductAttributeValue>

    @Query("SELECT * FROM product_attribute_values WHERE attributeId = :attributeId ORDER BY sortOrder, value")
    suspend fun getProductAttributeValues(attributeId: Long): List<ProductAttributeValue>

    @Query("SELECT * FROM product_attribute_values WHERE attributeId = :attributeId AND value = :value LIMIT 1")
    suspend fun getProductAttributeValue(
        attributeId: Long,
        value: String,
    ): ProductAttributeValue?

    @Query("SELECT * FROM product_variants WHERE productId = :productId ORDER BY sortOrder, id")
    suspend fun getProductVariants(productId: Long): List<ProductVariant>

    /**
     * المتغيرات النشطة مع المتاح للبيع من كلٍّ منها:
     * - OWN_ITEM: رصيد صنف المتغير نفسه.
     * - وصفة المنتج / وصفة المتغير: عدد الوحدات التي تكفيها كل المكونات (وصفة + الصنف المرتبط).
     */
    @Transaction
    suspend fun getActiveProductVariantViews(productId: Long): List<ProductVariantView> {
        val product = getProductById(productId) ?: return emptyList()
        return getProductVariants(productId).filter { it.isActive }.mapNotNull { variant ->
            variantAvailability(product, variant)
        }
    }

    /** كل المتغيرات (النشطة وغير النشطة) لشاشة الإدارة؛ المتغير غير الصالح يظهر برصيد صفر بدل أن يختفي. */
    @Transaction
    suspend fun getAllProductVariantViews(productId: Long): List<ProductVariantView> {
        val product = getProductById(productId) ?: return emptyList()
        return getProductVariants(productId).map { variant ->
            variantAvailability(product, variant) ?: ProductVariantView(variant, 0L, product.unit)
        }
    }

    /** المتاح من متغير واحد، أو null لو بياناته غير صالحة (صنف محذوف مثلاً). */
    suspend fun variantAvailability(
        product: Product,
        variant: ProductVariant,
    ): ProductVariantView? {
        if (variant.stockMode == VariantStockMode.OWN_ITEM) {
            val itemId = variant.stockItemId ?: return null
            val item = getStockItemById(itemId) ?: return null
            return ProductVariantView(variant, item.stockQuantity, item.unit)
        }
        val req = variantPerUnitRequirements(product, variant) ?: return null
        val all = LinkedHashMap<Long, Long>(req.base)
        for ((id, q) in req.linked) all[id] = (all[id] ?: 0L) + q
        all.entries.removeAll { it.value <= 0L }
        if (all.isEmpty()) return ProductVariantView(variant, 0L, product.unit, tracksStock = false)
        var portions = Long.MAX_VALUE
        for ((id, perUnit) in all) {
            val stock = (getStockItemById(id) ?: return null).stockQuantity.coerceAtLeast(0L)
            portions = minOf(portions, stock * 1000L / perUnit)
        }
        // وحدات كاملة فقط: لو المتبقي أقل من وحدة لا يمكن بيعه
        return ProductVariantView(variant, portions / 1000L * 1000L, product.unit)
    }

    /**
     * ما يخصمه متغير واحد للوحدة الواحدة (بالميلي وحدة)، أو null لو المتغير غير صالح للبيع.
     * الصنف المرتبط ([ProductVariant.linkedStockItemId]) يُخصم دائماً فوق الأساس، مثل الإضافات.
     */
    suspend fun variantPerUnitRequirements(
        product: Product,
        variant: ProductVariant,
    ): VariantStockRequirements? {
        val linkedId = variant.linkedStockItemId
        val linked: Map<Long, Long> =
            if (linkedId != null && variant.linkedStockItemQty > 0L) {
                mapOf(linkedId to variant.linkedStockItemQty)
            } else {
                emptyMap()
            }
        return when (variant.stockMode) {
            VariantStockMode.OWN_ITEM -> {
                val itemId = variant.stockItemId ?: return null
                val item = getStockItemById(itemId) ?: return null
                if (item.trackingMode !in setOf("SIMPLE", "BATCH")) return null
                VariantStockRequirements(
                    base = perUnitRequirements(product.copy(trackingMode = item.trackingMode, stockItemId = item.id)),
                    baseFromRecipe = false,
                    linked = linked,
                )
            }

            VariantStockMode.PRODUCT_RECIPE -> {
                if (product.trackingMode in listOf("SIMPLE", "BATCH") && product.stockItemId == null) return null
                VariantStockRequirements(
                    base = perUnitRequirements(product),
                    baseFromRecipe = product.trackingMode == "RECIPE",
                    linked = linked,
                )
            }

            VariantStockMode.OWN_RECIPE -> {
                VariantStockRequirements(
                    base =
                        getVariantRecipesSync(variant.id)
                            .groupBy { it.stockItemId }
                            .mapValues { (_, rows) -> rows.sumOf { it.quantityRequired } },
                    baseFromRecipe = true,
                    linked = linked,
                )
            }

            else -> {
                null
            }
        }
    }

    // --- Variant recipes (وصفة خاصة بكل متغير) ---
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertVariantRecipes(rows: List<VariantRecipe>)

    @Query("SELECT * FROM variant_recipes WHERE variantId = :variantId ORDER BY id")
    suspend fun getVariantRecipesSync(variantId: Long): List<VariantRecipe>

    @Query("SELECT * FROM variant_recipes ORDER BY variantId, id")
    suspend fun getAllVariantRecipesSync(): List<VariantRecipe>

    @Query("DELETE FROM variant_recipes WHERE variantId = :variantId")
    suspend fun deleteVariantRecipes(variantId: Long)

    @Query("DELETE FROM variant_recipes")
    suspend fun deleteAllVariantRecipes()

    @Query(
        """
        SELECT
            r.id AS recipeId,
            r.variantId AS variantId,
            r.stockItemId AS stockItemId,
            s.name AS itemName,
            s.unit AS unit,
            s.costPerUnitMilli AS costPerUnitMilli,
            r.quantityRequired AS quantityRequired,
            s.stockQuantity AS currentStock
        FROM variant_recipes r
        INNER JOIN stock_items s ON r.stockItemId = s.id
        WHERE r.variantId = :variantId
        ORDER BY r.id
    """,
    )
    suspend fun getVariantRecipeDetailsSync(variantId: Long): List<VariantRecipeDetail>

    @Update
    suspend fun updateProductVariant(variant: ProductVariant)

    @Query("SELECT COUNT(*) FROM product_variants WHERE productId = :productId AND combinationKey = :key AND id != :excludeId")
    suspend fun countVariantsWithCombinationKey(
        productId: Long,
        key: String,
        excludeId: Long,
    ): Int

    @Query("SELECT COUNT(*) FROM product_variants WHERE barcode = :barcode AND barcode != '' AND id != :excludeId")
    suspend fun countOtherVariantsWithBarcode(
        barcode: String,
        excludeId: Long,
    ): Int

    @Query("SELECT COALESCE(MAX(sortOrder), -1) + 1 FROM product_variants WHERE productId = :productId")
    suspend fun nextVariantSortOrder(productId: Long): Int

    @Query("SELECT COUNT(*) FROM order_items WHERE variantId = :variantId")
    suspend fun countOrderItemsForVariant(variantId: Long): Int

    @Query("SELECT COUNT(*) FROM return_items WHERE variantId = :variantId")
    suspend fun countReturnItemsForVariant(variantId: Long): Int

    @Query("SELECT COUNT(*) FROM held_invoice_items WHERE variantId = :variantId")
    suspend fun countHeldInvoiceItemsForVariant(variantId: Long): Int

    @Query("DELETE FROM product_variants WHERE id = :variantId")
    suspend fun deleteProductVariantRow(variantId: Long): Int

    /**
     * إنشاء/تعديل متغير يخصم من المخزون عبر وصفة (وصفة المنتج أو وصفة خاصة) + صنف مرتبط اختياري.
     * [variantId] = 0 للإنشاء. يرجع رقم المتغير أو -1 عند فشل التحقق (لا كتابة جزئية).
     * لا يغيّر متغيرات OWN_ITEM (المقاس/اللون لسلعة جاهزة).
     */
    @Transaction
    suspend fun saveRecipeVariant(
        productId: Long,
        variantId: Long,
        name: String,
        barcode: String,
        price: Long?,
        stockMode: String,
        linkedStockItemId: Long?,
        linkedStockItemQty: Long,
        recipeLines: List<Pair<Long, Long>>,
    ): Long {
        val cleanName = name.trim()
        val cleanBarcode = barcode.trim()
        if (getProductById(productId) == null || cleanName.isBlank() ||
            stockMode !in setOf(VariantStockMode.PRODUCT_RECIPE, VariantStockMode.OWN_RECIPE) ||
            price?.let { it < 0L } == true
        ) {
            return -1L
        }

        if (linkedStockItemId != null &&
            (linkedStockItemQty <= 0L || getStockItemById(linkedStockItemId) == null)
        ) {
            return -1L
        }

        val lines = if (stockMode == VariantStockMode.OWN_RECIPE) recipeLines else emptyList()
        if (lines.any { (itemId, qty) -> qty <= 0L || getStockItemById(itemId) == null } ||
            lines.map { it.first }.distinct().size != lines.size
        ) {
            return -1L
        }

        val existing = if (variantId != 0L) getProductVariant(variantId) else null
        if (variantId != 0L &&
            (existing == null || existing.productId != productId || existing.stockMode == VariantStockMode.OWN_ITEM)
        ) {
            return -1L
        }

        val key = "N:" + cleanName.lowercase(Locale.ROOT)
        if (countVariantsWithCombinationKey(productId, key, variantId) > 0) return -1L
        // التفرد عبر المنتجات والمتغيرات والوحدات (المرحلة 3-ب)
        if (isBarcodeTaken(cleanBarcode, exceptVariantId = variantId)) return -1L

        val savedId: Long
        if (existing == null) {
            savedId =
                insertProductVariant(
                    ProductVariant(
                        productId = productId,
                        name = cleanName,
                        combinationKey = key,
                        barcode = Barcodes.normalize(cleanBarcode),
                        price = price,
                        stockItemId = null,
                        sortOrder = nextVariantSortOrder(productId),
                        stockMode = stockMode,
                        linkedStockItemId = linkedStockItemId,
                        linkedStockItemQty = if (linkedStockItemId != null) linkedStockItemQty else 1000L,
                    ),
                )
        } else {
            updateProductVariant(
                existing.copy(
                    name = cleanName,
                    combinationKey = key,
                    barcode = Barcodes.normalize(cleanBarcode),
                    price = price,
                    stockMode = stockMode,
                    linkedStockItemId = linkedStockItemId,
                    linkedStockItemQty = if (linkedStockItemId != null) linkedStockItemQty else 1000L,
                ),
            )
            savedId = existing.id
        }
        deleteVariantRecipes(savedId)
        if (lines.isNotEmpty()) {
            insertVariantRecipes(
                lines.map { (itemId, qty) ->
                    VariantRecipe(variantId = savedId, stockItemId = itemId, quantityRequired = qty)
                },
            )
        }
        return savedId
    }

    /** حذف متغير وصفة لم يُستخدم في أي فاتورة/مرتجع/فاتورة معلّقة؛ وإلا يُعطَّل بدل الحذف. */
    @Transaction
    suspend fun deleteRecipeVariantIfUnused(variantId: Long): Boolean {
        val variant = getProductVariant(variantId) ?: return false
        if (variant.stockMode == VariantStockMode.OWN_ITEM) return false
        if (countOrderItemsForVariant(variantId) > 0 || countReturnItemsForVariant(variantId) > 0 ||
            countHeldInvoiceItemsForVariant(variantId) > 0
        ) {
            return false
        }
        return deleteProductVariantRow(variantId) == 1
    }

    @Query("SELECT * FROM product_variants ORDER BY productId, sortOrder, id")
    suspend fun getAllProductVariantsSync(): List<ProductVariant>

    @Query("SELECT * FROM variant_attribute_values ORDER BY variantId, valueId")
    suspend fun getAllVariantAttributeValuesSync(): List<VariantAttributeValue>

    @Query("SELECT * FROM product_variants WHERE id = :variantId LIMIT 1")
    suspend fun getProductVariant(variantId: Long): ProductVariant?

    @Query("SELECT * FROM product_variants WHERE barcode = :barcode AND isActive = 1 LIMIT 1")
    suspend fun getProductVariantByBarcode(barcode: String): ProductVariant?

    @Query("SELECT COUNT(*) FROM product_variants WHERE barcode = :barcode AND barcode != ''")
    suspend fun countVariantsWithBarcode(barcode: String): Int

    @Query("SELECT COUNT(*) FROM product_attribute_values WHERE id IN (:valueIds)")
    suspend fun countExistingAttributeValues(valueIds: List<Long>): Int

    @Query("SELECT COUNT(DISTINCT attributeId) FROM product_attribute_values WHERE id IN (:valueIds)")
    suspend fun countDistinctAttributesForValues(valueIds: List<Long>): Int

    @Transaction
    suspend fun createProductVariantWithStock(
        productId: Long,
        name: String,
        combinationKey: String,
        barcode: String,
        price: Long?,
        wholesalePrice: Long?,
        stockItem: StockItem,
        openingQty: Long,
        attributeValueIds: List<Long>,
        batchNumber: String = "",
        expiryDate: String = "",
    ): Long {
        if (getProductById(productId) == null || name.isBlank() || combinationKey.isBlank() ||
            openingQty < 0L || stockItem.costPerUnitMilli < 0L || stockItem.minStockAlert < 0L ||
            stockItem.trackingMode !in setOf("SIMPLE", "BATCH") || price?.let { it < 0L } == true ||
            wholesalePrice?.let { it < 0L } == true || attributeValueIds.isEmpty() ||
            attributeValueIds.distinct().size != attributeValueIds.size ||
            countExistingAttributeValues(attributeValueIds) != attributeValueIds.size ||
            countDistinctAttributesForValues(attributeValueIds) != attributeValueIds.size
        ) {
            return -1L
        }

        if (isBarcodeTaken(barcode)) return -1L

        val stockItemId =
            createStockItemWithOpening(
                stockItem.copy(id = 0L, stockQuantity = 0L, itemType = "RESALE"),
                openingQty,
                batchNumber,
                expiryDate,
            )
        val variantId =
            insertProductVariant(
                ProductVariant(
                    productId = productId,
                    name = name.trim(),
                    combinationKey = combinationKey,
                    barcode = Barcodes.normalize(barcode),
                    price = price,
                    wholesalePrice = wholesalePrice,
                    stockItemId = stockItemId,
                ),
            )
        insertVariantAttributeValues(attributeValueIds.map { VariantAttributeValue(variantId, it) })
        return variantId
    }

    @Transaction
    suspend fun createProductWithVariants(
        product: Product,
        attributes: List<Pair<String, List<String>>>,
        variants: List<ProductVariantDraft>,
        /** اسم الفئة (اختياري): يُحَلّ إلى معرّف الفئة وتُنشأ إن لم توجد، ويحلّ محل product.categoryId. */
        categoryName: String = "",
    ): Long {
        if (product.id != 0L || product.stockItemId != null || product.trackingMode !in setOf("SIMPLE", "BATCH") ||
            product.price < 0L || product.wholesalePrice < 0L || attributes.isEmpty() || variants.isEmpty()
        ) {
            return -1L
        }

        val normalizedAttributes =
            attributes.map { (name, values) ->
                name.trim() to values.map(String::trim).filter(String::isNotBlank).distinct()
            }
        if (normalizedAttributes.any { (name, values) -> name.isBlank() || values.isEmpty() } ||
            normalizedAttributes.map { it.first.lowercase(Locale.ROOT) }.distinct().size != normalizedAttributes.size
        ) {
            return -1L
        }

        val attributeNames = normalizedAttributes.map { it.first }.toSet()
        if (product.name.isBlank() ||
            variants.any { draft ->
                draft.name.isBlank() || draft.costPerUnitMilli < 0L || draft.openingQty < 0L ||
                    draft.minStockAlert < 0L || draft.trackingMode !in setOf("SIMPLE", "BATCH") ||
                    draft.price?.let { it < 0L } == true || draft.wholesalePrice?.let { it < 0L } == true ||
                    draft.attributeValues.keys != attributeNames ||
                    draft.attributeValues.any { (attribute, value) ->
                        normalizedAttributes.firstOrNull { it.first == attribute }?.second?.contains(value.trim()) != true
                    }
            }
        ) {
            return -1L
        }
        val combinationSignatures =
            variants.map { draft ->
                normalizedAttributes
                    .map { (attributeName, _) -> draft.attributeValues.getValue(attributeName).trim() }
                    .joinToString("\u0000")
            }
        if (combinationSignatures.distinct().size != combinationSignatures.size) return -1L

        val nonBlankBarcodes = variants.map { it.barcode.trim() }.filter(String::isNotBlank)
        if (nonBlankBarcodes.distinct().size != nonBlankBarcodes.size) return -1L
        for (barcode in nonBlankBarcodes) {
            if (isBarcodeTaken(barcode)) return -1L
        }
        // باركود المنتج نفسه: "" يصير NULL، ولا يتكرر مع أي متغير جديد أو سجل موجود
        val productBarcode = Barcodes.normalize(product.barcode)
        if (isBarcodeTaken(productBarcode) || (productBarcode != null && productBarcode in nonBlankBarcodes)) return -1L

        val attributeIds = LinkedHashMap<String, Long>()
        val valueIds = LinkedHashMap<Pair<String, String>, Long>()
        normalizedAttributes.forEachIndexed { attributeIndex, (attributeName, values) ->
            val attributeId =
                getProductAttributeByName(attributeName)?.id
                    ?: insertProductAttribute(ProductAttribute(name = attributeName, sortOrder = attributeIndex))
            attributeIds[attributeName] = attributeId
            values.forEachIndexed { valueIndex, value ->
                val valueId =
                    getProductAttributeValue(attributeId, value)?.id
                        ?: insertProductAttributeValue(
                            ProductAttributeValue(attributeId = attributeId, value = value, sortOrder = valueIndex),
                        )
                valueIds[attributeName to value] = valueId
            }
        }

        val variantValuePairs =
            variants.map { draft ->
                normalizedAttributes.map { (attributeName, _) ->
                    valueIds.getValue(attributeName to draft.attributeValues.getValue(attributeName))
                }
            }
        val combinationKeys = variantValuePairs.map { it.joinToString(",") }
        if (combinationKeys.distinct().size != combinationKeys.size) return -1L

        val resolvedCategoryId =
            if (categoryName.isNotBlank()) {
                ensureCategoryId(categoryName, product.trackingMode)
            } else {
                product.categoryId
            }
        val productId =
            insertProductNew(
                product.copy(stockItemId = null, categoryId = resolvedCategoryId, barcode = productBarcode),
            )
        variants.forEachIndexed { index, draft ->
            val stockItemId =
                createStockItemWithOpening(
                    StockItem(
                        name = "${product.name.trim()} ${draft.name.trim()}",
                        unit = draft.unit.trim().ifBlank { product.unit },
                        costPerUnitMilli = draft.costPerUnitMilli,
                        stockQuantity = 0L,
                        minStockAlert = draft.minStockAlert,
                        itemType = "RESALE",
                        trackingMode = draft.trackingMode,
                    ),
                    draft.openingQty,
                    draft.batchNumber,
                    draft.expiryDate,
                )
            val variantId =
                insertProductVariant(
                    ProductVariant(
                        productId = productId,
                        name = draft.name.trim(),
                        combinationKey = combinationKeys[index],
                        barcode = Barcodes.normalize(draft.barcode),
                        price = draft.price,
                        wholesalePrice = draft.wholesalePrice,
                        stockItemId = stockItemId,
                        sortOrder = index,
                    ),
                )
            insertVariantAttributeValues(variantValuePairs[index].map { VariantAttributeValue(variantId, it) })
        }
        return productId
    }

    @Query("UPDATE product_variants SET isActive = :isActive WHERE id = :variantId")
    suspend fun setProductVariantActive(
        variantId: Long,
        isActive: Boolean,
    ): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun restoreProductAttributeRows(rows: List<ProductAttribute>): List<Long>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun restoreProductAttributeValueRows(rows: List<ProductAttributeValue>): List<Long>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun restoreProductVariantRows(rows: List<ProductVariant>): List<Long>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun restoreVariantAttributeValueRows(rows: List<VariantAttributeValue>)

    @Query("DELETE FROM product_variants")
    suspend fun deleteAllProductVariants()

    @Query("DELETE FROM product_attribute_values")
    suspend fun deleteAllProductAttributeValues()

    @Query("DELETE FROM product_attributes")
    suspend fun deleteAllProductAttributes()
}
