package com.moamen.pos.stock

import com.moamen.pos.StockTestBase
import com.moamen.pos.data.model.Product
import com.moamen.pos.data.model.VariantStockMode
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VariantWholesalePriceTest : StockTestBase() {
    private suspend fun newRecipeProduct(): Long =
        dao.createProductWithStock(
            Product(name = "كريب", price = m(50.0), wholesalePrice = m(40.0), trackingMode = "RECIPE"),
            null,
            0L,
            emptyList(),
        )

    private suspend fun saveVariant(
        productId: Long,
        variantId: Long = 0L,
        name: String = "شيدر",
        wholesalePrice: Long?,
    ): Long =
        dao.saveRecipeVariant(
            productId = productId,
            variantId = variantId,
            name = name,
            barcode = "",
            price = m(55.0),
            stockMode = VariantStockMode.PRODUCT_RECIPE,
            linkedStockItemId = null,
            linkedStockItemQty = 1000L,
            recipeLines = emptyList(),
            wholesalePrice = wholesalePrice,
        )

    @Test
    fun saveRecipeVariantRejectsNegativeWholesalePrice() =
        runBlocking {
            val productId = newRecipeProduct()
            val invalidId = saveVariant(productId, name = "متغير مرفوض", wholesalePrice = -100L)
            assertEquals(-1L, invalidId)
        }

    @Test
    fun saveRecipeVariantPersistsUpdatesAndClearsWholesalePrice() =
        runBlocking {
            val productId = newRecipeProduct()
            val id = saveVariant(productId, wholesalePrice = m(45.0))
            assertTrue(id > 0L)
            assertEquals(m(45.0), dao.getProductVariant(id)?.wholesalePrice)

            assertEquals(id, saveVariant(productId, variantId = id, wholesalePrice = m(42.0)))
            assertEquals(m(42.0), dao.getProductVariant(id)?.wholesalePrice)

            assertEquals(id, saveVariant(productId, variantId = id, wholesalePrice = null))
            assertNull(dao.getProductVariant(id)?.wholesalePrice)
        }
}
