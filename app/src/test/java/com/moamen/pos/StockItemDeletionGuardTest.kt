package com.moamen.pos

import com.moamen.pos.data.model.ProductAddon
import com.moamen.pos.data.model.StockItem
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * WP-D / D5: صنف مخزون مرتبط بمنتج أو بإضافة لا يُحذف أبدًا،
 * حتى لو كانت حركته الوحيدة هي حركة الافتتاح (OPENING).
 */
class StockItemDeletionGuardTest : StockTestBase() {
    @Test
    fun stockItemLinkedToProductCannotBeDeleted() =
        runBlocking {
            val product = newSimpleProduct("منتج مرتبط", 5.0)
            val itemId = product.stockItemId!!

            assertFalse(dao.deleteStockItemIfUnused(itemId))
            assertNotNull(dao.getStockItemById(itemId))
            assertNotNull(dao.getProductById(product.id))
        }

    @Test
    fun forceDeleteRefusesStockItemLinkedToProduct() =
        runBlocking {
            val product = newSimpleProduct("منتج مرتبط", 5.0)
            val itemId = product.stockItemId!!

            assertFalse(dao.forceDeleteIngredient(itemId))
            assertNotNull(dao.getStockItemById(itemId))
        }

    @Test
    fun stockItemLinkedToAddonCannotBeDeleted() =
        runBlocking {
            val itemId =
                dao.createStockItemWithOpening(
                    StockItem(name = "مكوّن إضافة", unit = "pcs", costPerUnitMilli = c(1.0), stockQuantity = 0L, minStockAlert = 0L),
                    q(3.0),
                )
            dao.insertProductAddon(ProductAddon(name = "إضافة", price = m(2.0), linkedStockItemId = itemId))

            assertFalse(dao.deleteStockItemIfUnused(itemId))
            assertFalse(dao.forceDeleteIngredient(itemId))
            assertNotNull(dao.getStockItemById(itemId))
        }

    @Test
    fun unlinkedStockItemCanStillBeDeleted() =
        runBlocking {
            val itemId =
                dao.createStockItemWithOpening(
                    StockItem(name = "صنف حر", unit = "pcs", costPerUnitMilli = c(1.0), stockQuantity = 0L, minStockAlert = 0L),
                    q(3.0),
                )

            assertTrue(dao.deleteStockItemIfUnused(itemId))
            assertNull(dao.getStockItemById(itemId))
        }
}
