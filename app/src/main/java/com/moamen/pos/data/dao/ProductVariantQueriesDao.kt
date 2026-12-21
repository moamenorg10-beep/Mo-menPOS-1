package com.moamen.pos.data.dao

import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.moamen.pos.data.model.ProductAttribute
import com.moamen.pos.data.model.ProductAttributeValue
import com.moamen.pos.data.model.ProductBarcodeRow
import com.moamen.pos.data.model.ProductVariant
import com.moamen.pos.data.model.VariantAttributeValue
import com.moamen.pos.data.model.VariantRecipe
import com.moamen.pos.data.model.VariantRecipeDetail
import kotlinx.coroutines.flow.Flow

/** استعلامات وإدراجات متغيّرات المنتجات المجرّدة (مقتطعة من ProductVariantDao دون تغيير). */
interface ProductVariantQueriesDao : CatalogDao {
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

    @Query("SELECT * FROM product_variants ORDER BY productId, sortOrder, id")
    suspend fun getAllProductVariantsSync(): List<ProductVariant>

    @Query("SELECT * FROM variant_attribute_values ORDER BY variantId, valueId")
    suspend fun getAllVariantAttributeValuesSync(): List<VariantAttributeValue>

    @Query("SELECT * FROM product_variants WHERE id = :variantId LIMIT 1")
    suspend fun getProductVariant(variantId: Long): ProductVariant?

    @Query("SELECT * FROM product_variants WHERE barcode = :barcode AND isActive = 1 LIMIT 1")
    suspend fun getProductVariantByBarcode(barcode: String): ProductVariant?

    /** باركودات المتغيرات النشطة مع معرّف منتجها (لبحث شاشة المنتجات). */
    @Query("SELECT productId, barcode FROM product_variants WHERE barcode IS NOT NULL AND barcode <> '' AND isActive = 1")
    fun observeVariantBarcodes(): Flow<List<ProductBarcodeRow>>

    /**
     * باركودات وحدات التحويل النشطة مع معرّف كل منتج مرتبط بنفس صنف المخزون، ومعها الباركودات الإضافية
     * للمنتج (`product_barcodes`) كي يجد بحث شاشة المنتجات المنتج بأي منها.
     */
    @Query(
        "SELECT p.id AS productId, uc.barcode AS barcode FROM unit_conversions uc " +
            "JOIN products p ON p.stockItemId = uc.stockItemId " +
            "WHERE uc.barcode IS NOT NULL AND uc.barcode <> '' AND uc.isActive = 1 " +
            "UNION ALL SELECT productId, barcode FROM product_barcodes WHERE deletedAt IS NULL",
    )
    fun observeUnitConversionBarcodesByProduct(): Flow<List<ProductBarcodeRow>>

    @Query("SELECT COUNT(*) FROM product_attribute_values WHERE id IN (:valueIds)")
    suspend fun countExistingAttributeValues(valueIds: List<Long>): Int

    @Query("SELECT COUNT(DISTINCT attributeId) FROM product_attribute_values WHERE id IN (:valueIds)")
    suspend fun countDistinctAttributesForValues(valueIds: List<Long>): Int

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
