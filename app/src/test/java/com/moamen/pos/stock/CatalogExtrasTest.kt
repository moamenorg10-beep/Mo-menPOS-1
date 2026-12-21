package com.moamen.pos.stock

import com.moamen.pos.StockTestBase
import com.moamen.pos.data.model.Category
import com.moamen.pos.data.model.Product
import com.moamen.pos.data.model.UnitConversion
import com.moamen.pos.domain.catalog.AddBarcodeResult
import com.moamen.pos.domain.catalog.ParentCheck
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** البندان الاختياريان في المرحلة 5: تصنيفات متداخلة (`categories.parentId`) وباركودات إضافية (`product_barcodes`). */
class CatalogExtrasTest : StockTestBase() {
    private suspend fun category(name: String): Long = dao.insertCategory(Category(name = name))

    private suspend fun product(
        name: String,
        barcode: String? = null,
        categoryId: Long? = null,
    ): Long = dao.insertProductNew(Product(name = name, price = m(5.0), barcode = barcode, categoryId = categoryId))

    // --- التصنيفات المتداخلة ---

    @Test
    fun setParentRejectsCyclesAndTooDeepAndWritesNothing() =
        runBlocking {
            val a = category("A")
            val b = category("B")
            val c = category("C")
            val d = category("D")
            assertEquals(ParentCheck.OK, dao.setCategoryParent(b, a))
            assertEquals(ParentCheck.OK, dao.setCategoryParent(c, b))

            assertEquals(ParentCheck.CYCLE, dao.setCategoryParent(a, c))
            assertEquals(ParentCheck.SELF, dao.setCategoryParent(a, a))
            // D تحت C سيكون مستوى 4
            assertEquals(ParentCheck.TOO_DEEP, dao.setCategoryParent(d, c))
            assertNull(dao.getCategoryById(a)?.parentId)
            assertNull(dao.getCategoryById(d)?.parentId)
            assertEquals(b, dao.getCategoryById(c)?.parentId)
        }

    @Test
    fun deletingAParentLiftsItsChildrenToTheGrandparent() =
        runBlocking {
            val a = category("A")
            val b = category("B")
            val c = category("C")
            dao.setCategoryParent(b, a)
            dao.setCategoryParent(c, b)
            val inB = product("p", categoryId = b)

            dao.deleteCategoryDetachingProducts(b)

            assertEquals(a, dao.getCategoryById(c)?.parentId)
            assertNull(dao.getCategoryById(b))
            assertNull(dao.getProductById(inB)?.categoryId)
        }

    @Test
    fun deletingARootMakesItsChildrenRoots() =
        runBlocking {
            val a = category("A")
            val b = category("B")
            dao.setCategoryParent(b, a)

            dao.deleteCategoryDetachingProducts(a)

            assertNull(dao.getCategoryById(b)?.parentId)
        }

    // --- الباركودات الإضافية ---

    @Test
    fun extraBarcodeFindsTheProductAndPrimaryWins() =
        runBlocking {
            val p = product("Cola", barcode = "111")
            val other = product("Pepsi", barcode = "222")
            assertEquals(AddBarcodeResult.ADDED, dao.addProductBarcode(p, " 333 "))

            assertEquals(p, dao.getProductByBarcode("333")?.id)
            assertEquals(p, dao.getProductByBarcode("111")?.id)
            assertEquals(other, dao.getProductByBarcode("222")?.id)
            assertEquals(listOf("333"), dao.getProductBarcodesSync(p).map { it.barcode })
        }

    @Test
    fun uniquenessIsCentralAcrossAllFiveTables() =
        runBlocking {
            val p = product("Cola", barcode = "111")
            val q2 = product("Pepsi")
            dao.insertUnitConversion(
                UnitConversion(stockItemId = stockItem(), unitName = "box", conversionFactor = q(6.0), barcode = "U-1"),
            )

            assertEquals(AddBarcodeResult.TAKEN, dao.addProductBarcode(q2, "111"))
            assertEquals(AddBarcodeResult.TAKEN, dao.addProductBarcode(q2, "U-1"))
            assertEquals(AddBarcodeResult.ADDED, dao.addProductBarcode(q2, "X-1"))
            // لا منتج آخر ولا الباركود نفسه مرتين
            assertEquals(AddBarcodeResult.TAKEN, dao.addProductBarcode(p, "X-1"))
            assertEquals(AddBarcodeResult.TAKEN, dao.addProductBarcode(q2, "X-1"))
            // ولا باركوده الأساسي نفسه
            assertEquals(AddBarcodeResult.TAKEN, dao.addProductBarcode(p, "111"))
            // والفحص المركزي يرى الباركود الإضافي من كل كاتب آخر
            assertTrue(dao.isBarcodeTaken("X-1"))
            assertFalse(dao.isBarcodeTaken("X-1", exceptProductBarcodeId = dao.getProductBarcodesSync(q2).single().id))
        }

    @Test
    fun emptyAndMissingProductAreRefused() =
        runBlocking {
            val p = product("Cola")
            assertEquals(AddBarcodeResult.EMPTY, dao.addProductBarcode(p, "   "))
            assertEquals(AddBarcodeResult.EMPTY, dao.addProductBarcode(p, null))
            assertEquals(AddBarcodeResult.PRODUCT_MISSING, dao.addProductBarcode(999L, "Z"))
            assertTrue(dao.getAllProductBarcodesSync().isEmpty())
        }

    @Test
    fun deletingTheProductCascadesAndFreesTheBarcode() =
        runBlocking {
            val p = product("Cola")
            dao.addProductBarcode(p, "333")
            db.openHelper.writableDatabase.execSQL("DELETE FROM products WHERE id = $p")

            assertTrue(dao.getAllProductBarcodesSync().isEmpty())
            assertFalse(dao.isBarcodeTaken("333"))
            assertNull(dao.getProductByBarcode("333"))
        }

    @Test
    fun removedExtraBarcodeNoLongerScans() =
        runBlocking {
            val p = product("Cola")
            dao.addProductBarcode(p, "333")
            val row = dao.getProductBarcodesSync(p).single()
            dao.deleteProductBarcode(row.id)

            assertNull(dao.getProductByBarcode("333"))
            assertNotNull(dao.getProductById(p))
        }

    @Test
    fun nestedCategoriesAndExtraBarcodesSurviveBackupRestore() =
        runBlocking {
            val repo =
                com.moamen.pos.data.repository
                    .PosRepository(dao)
            val a = category("A")
            val b = category("B")
            dao.setCategoryParent(b, a)
            val p = product("Cola", barcode = "111", categoryId = b)
            dao.addProductBarcode(p, "333")

            val json =
                com.moamen.pos.util.BackupHelper
                    .createFullBackupJson(repo.exportFullBackupData())
            repo.restoreFullDatabase(
                com.moamen.pos.util.BackupHelper
                    .parseFullBackupJson(json),
            )

            assertEquals(a, dao.getCategoryById(b)?.parentId)
            assertEquals(listOf("333"), dao.getAllProductBarcodesSync().map { it.barcode })
            assertEquals(p, dao.getProductByBarcode("333")?.id)
        }

    private suspend fun stockItem(): Long =
        dao.createStockItemWithOpening(
            com.moamen.pos.data.model.StockItem(
                name = "Item",
                unit = "pcs",
                costPerUnitMilli = c(1.0),
                stockQuantity = 0L,
                minStockAlert = 0L,
                trackingMode = "SIMPLE",
            ),
            openingQty = q(1.0),
        )
}
