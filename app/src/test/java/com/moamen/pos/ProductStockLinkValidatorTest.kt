package com.moamen.pos

import com.moamen.pos.data.ProductStockLinkValidator
import com.moamen.pos.data.ProductStockViolation
import com.moamen.pos.data.model.Product
import com.moamen.pos.data.model.Recipe
import com.moamen.pos.data.model.StockItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ProductStockLinkValidatorTest {
    private fun sampleStockItem(
        id: Long = 10L,
        trackingMode: String = "SIMPLE",
    ) = StockItem(
        id = id,
        name = "صنف مخزون $id",
        unit = "قطعة",
        costPerUnitMilli = 1000L,
        stockQuantity = 50000L,
        minStockAlert = 5000L,
        trackingMode = trackingMode,
    )

    private fun sampleProduct(
        id: Long = 1L,
        trackingMode: String = "SIMPLE",
        stockItemId: Long? = 10L,
    ) = Product(
        id = id,
        name = "منتج تجريبي $id",
        price = 2500L,
        trackingMode = trackingMode,
        stockItemId = stockItemId,
    )

    private fun sampleRecipe(
        productId: Long = 1L,
        stockItemId: Long = 10L,
    ) = Recipe(
        id = 1L,
        productId = productId,
        stockItemId = stockItemId,
        quantityRequired = 1000L,
    )

    // ==========================================
    // 1. SIMPLE Tests (Positive + Negative)
    // ==========================================

    @Test
    fun `SIMPLE product - valid configuration produces no violations`() {
        val product = sampleProduct(trackingMode = "SIMPLE", stockItemId = 10L)
        val stockItem = sampleStockItem(id = 10L, trackingMode = "SIMPLE")

        val violations = ProductStockLinkValidator.validate(product, stockItem, emptyList())
        assertTrue("Expected no violations, but got: $violations", violations.isEmpty())
    }

    @Test
    fun `SIMPLE product - missing stockItemId produces STOCK_ITEM_REQUIRED`() {
        val product = sampleProduct(trackingMode = "SIMPLE", stockItemId = null)

        val violations = ProductStockLinkValidator.validate(product, null, emptyList())
        assertEquals(1, violations.size)
        assertEquals(ProductStockLinkValidator.RULE_STOCK_ITEM_REQUIRED, violations[0].rule)
        assertEquals(product.id, violations[0].productId)
    }

    @Test
    fun `SIMPLE product - stockItem not found produces STOCK_ITEM_NOT_FOUND`() {
        val product = sampleProduct(trackingMode = "SIMPLE", stockItemId = 999L)

        val violations = ProductStockLinkValidator.validate(product, null, emptyList())
        assertEquals(1, violations.size)
        assertEquals(ProductStockLinkValidator.RULE_STOCK_ITEM_NOT_FOUND, violations[0].rule)
    }

    @Test
    fun `SIMPLE product - tracking mode mismatch produces TRACKING_MODE_MISMATCH`() {
        val product = sampleProduct(trackingMode = "SIMPLE", stockItemId = 10L)
        val stockItem = sampleStockItem(id = 10L, trackingMode = "BATCH") // StockItem is BATCH

        val violations = ProductStockLinkValidator.validate(product, stockItem, emptyList())
        assertEquals(1, violations.size)
        assertEquals(ProductStockLinkValidator.RULE_TRACKING_MODE_MISMATCH, violations[0].rule)
    }

    @Test
    fun `SIMPLE product - having recipes produces RECIPES_NOT_ALLOWED`() {
        val product = sampleProduct(trackingMode = "SIMPLE", stockItemId = 10L)
        val stockItem = sampleStockItem(id = 10L, trackingMode = "SIMPLE")
        val recipe = sampleRecipe(productId = product.id, stockItemId = 10L)

        val violations = ProductStockLinkValidator.validate(product, stockItem, listOf(recipe))
        assertEquals(1, violations.size)
        assertEquals(ProductStockLinkValidator.RULE_RECIPES_NOT_ALLOWED, violations[0].rule)
    }

    // ==========================================
    // 2. BATCH Tests (Positive + Negative)
    // ==========================================

    @Test
    fun `BATCH product - valid configuration produces no violations`() {
        val product = sampleProduct(trackingMode = "BATCH", stockItemId = 20L)
        val stockItem = sampleStockItem(id = 20L, trackingMode = "BATCH")

        val violations = ProductStockLinkValidator.validate(product, stockItem, emptyList())
        assertTrue("Expected no violations, but got: $violations", violations.isEmpty())
    }

    @Test
    fun `BATCH product - missing stockItemId produces STOCK_ITEM_REQUIRED`() {
        val product = sampleProduct(trackingMode = "BATCH", stockItemId = null)

        val violations = ProductStockLinkValidator.validate(product, null, emptyList())
        assertEquals(1, violations.size)
        assertEquals(ProductStockLinkValidator.RULE_STOCK_ITEM_REQUIRED, violations[0].rule)
    }

    @Test
    fun `BATCH product - stockItem not found produces STOCK_ITEM_NOT_FOUND`() {
        val product = sampleProduct(trackingMode = "BATCH", stockItemId = 999L)

        val violations = ProductStockLinkValidator.validate(product, null, emptyList())
        assertEquals(1, violations.size)
        assertEquals(ProductStockLinkValidator.RULE_STOCK_ITEM_NOT_FOUND, violations[0].rule)
    }

    @Test
    fun `BATCH product - tracking mode mismatch produces TRACKING_MODE_MISMATCH`() {
        val product = sampleProduct(trackingMode = "BATCH", stockItemId = 20L)
        val stockItem = sampleStockItem(id = 20L, trackingMode = "SIMPLE") // StockItem is SIMPLE

        val violations = ProductStockLinkValidator.validate(product, stockItem, emptyList())
        assertEquals(1, violations.size)
        assertEquals(ProductStockLinkValidator.RULE_TRACKING_MODE_MISMATCH, violations[0].rule)
    }

    @Test
    fun `BATCH product - having recipes produces RECIPES_NOT_ALLOWED`() {
        val product = sampleProduct(trackingMode = "BATCH", stockItemId = 20L)
        val stockItem = sampleStockItem(id = 20L, trackingMode = "BATCH")
        val recipe = sampleRecipe(productId = product.id, stockItemId = 20L)

        val violations = ProductStockLinkValidator.validate(product, stockItem, listOf(recipe))
        assertEquals(1, violations.size)
        assertEquals(ProductStockLinkValidator.RULE_RECIPES_NOT_ALLOWED, violations[0].rule)
    }

    // ==========================================
    // 3. RECIPE Tests (Positive + Negative)
    // ==========================================

    @Test
    fun `RECIPE product - valid configuration produces no violations`() {
        val product = sampleProduct(trackingMode = "RECIPE", stockItemId = null)
        val recipe = sampleRecipe(productId = product.id, stockItemId = 30L)

        val violations = ProductStockLinkValidator.validate(product, null, listOf(recipe))
        assertTrue("Expected no violations, but got: $violations", violations.isEmpty())
    }

    @Test
    fun `RECIPE product - having direct stockItemId produces STOCK_ITEM_NOT_ALLOWED`() {
        val product = sampleProduct(trackingMode = "RECIPE", stockItemId = 30L)
        val recipe = sampleRecipe(productId = product.id, stockItemId = 30L)

        val violations = ProductStockLinkValidator.validate(product, null, listOf(recipe))
        assertEquals(1, violations.size)
        assertEquals(ProductStockLinkValidator.RULE_STOCK_ITEM_NOT_ALLOWED, violations[0].rule)
    }

    @Test
    fun `RECIPE product - having empty recipes produces RECIPE_REQUIRED`() {
        val product = sampleProduct(trackingMode = "RECIPE", stockItemId = null)

        val violations = ProductStockLinkValidator.validate(product, null, emptyList())
        assertEquals(1, violations.size)
        assertEquals(ProductStockLinkValidator.RULE_RECIPE_REQUIRED, violations[0].rule)
    }

    // ==========================================
    // 4. SERVICE Tests (Positive + Negative)
    // ==========================================

    @Test
    fun `SERVICE product - valid configuration produces no violations`() {
        val product = sampleProduct(trackingMode = "SERVICE", stockItemId = null)

        val violations = ProductStockLinkValidator.validate(product, null, emptyList())
        assertTrue("Expected no violations, but got: $violations", violations.isEmpty())
    }

    @Test
    fun `SERVICE product - having stockItemId produces STOCK_ITEM_NOT_ALLOWED`() {
        val product = sampleProduct(trackingMode = "SERVICE", stockItemId = 40L)

        val violations = ProductStockLinkValidator.validate(product, null, emptyList())
        assertEquals(1, violations.size)
        assertEquals(ProductStockLinkValidator.RULE_STOCK_ITEM_NOT_ALLOWED, violations[0].rule)
    }

    @Test
    fun `SERVICE product - having recipes produces RECIPES_NOT_ALLOWED`() {
        val product = sampleProduct(trackingMode = "SERVICE", stockItemId = null)
        val recipe = sampleRecipe(productId = product.id, stockItemId = 40L)

        val violations = ProductStockLinkValidator.validate(product, null, listOf(recipe))
        assertEquals(1, violations.size)
        assertEquals(ProductStockLinkValidator.RULE_RECIPES_NOT_ALLOWED, violations[0].rule)
    }

    // ==========================================
    // 5. Unknown Tracking Mode
    // ==========================================

    @Test
    fun `UNKNOWN tracking mode produces UNKNOWN_TRACKING_MODE`() {
        val product = sampleProduct(trackingMode = "CUSTOM_MODE", stockItemId = null)

        val violations = ProductStockLinkValidator.validate(product, null, emptyList())
        assertEquals(1, violations.size)
        assertEquals(ProductStockLinkValidator.RULE_UNKNOWN_TRACKING_MODE, violations[0].rule)
    }

    // ==========================================
    // 6. Bulk validateAll Tests
    // ==========================================

    @Test
    fun `validateAll correctly aggregates violations across multiple products`() {
        val p1 = sampleProduct(id = 1L, trackingMode = "SIMPLE", stockItemId = null) // Invalid: missing stockItemId
        val p2 = sampleProduct(id = 2L, trackingMode = "RECIPE", stockItemId = null) // Invalid: missing recipes
        val p3 = sampleProduct(id = 3L, trackingMode = "SERVICE", stockItemId = null) // Valid

        val stockMap = emptyMap<Long, StockItem>()
        val recipeMap = emptyMap<Long, List<Recipe>>()

        val violations = ProductStockLinkValidator.validateAll(listOf(p1, p2, p3), stockMap, recipeMap)
        assertEquals(2, violations.size)
        assertEquals(1L, violations[0].productId)
        assertEquals(ProductStockLinkValidator.RULE_STOCK_ITEM_REQUIRED, violations[0].rule)
        assertEquals(2L, violations[1].productId)
        assertEquals(ProductStockLinkValidator.RULE_RECIPE_REQUIRED, violations[1].rule)
    }
}
