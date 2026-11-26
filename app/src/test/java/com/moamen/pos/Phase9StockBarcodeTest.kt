package com.moamen.pos

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.moamen.pos.data.AppDatabase
import com.moamen.pos.data.model.Product
import com.moamen.pos.data.model.ProductVariant
import com.moamen.pos.data.model.StockItem
import com.moamen.pos.data.model.UnitConversion
import com.moamen.pos.data.repository.PosRepository
import com.moamen.pos.util.BackupHelper
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** باركود مادة المخزن (`stock_items.barcode`): التفرد عبر الجداول، البحث، بحث المنتجات بباركود المتغير والوحدة، والنسخ الاحتياطي. */
class Phase9StockBarcodeTest : StockTestBase() {
    private val repo by lazy { PosRepository(dao) }
    private val extra = mutableListOf<AppDatabase>()

    @After
    fun closeExtra() {
        extra.forEach { it.close() }
    }

    private suspend fun newItem(
        name: String,
        barcode: String? = null,
    ): Long =
        dao.createStockItemWithOpening(
            StockItem(name = name, unit = "قطعة", costPerUnitMilli = c(10.0), stockQuantity = 0L, minStockAlert = 0L, barcode = barcode),
            q(0.0),
        )

    @Test
    fun itemBarcode_isStored_andFoundByLookup() =
        runBlocking {
            val id = newItem("سكر", "6221234500011")
            assertEquals("6221234500011", dao.getStockItemById(id)!!.barcode)
            assertEquals(id, repo.getStockItemByBarcode("6221234500011")?.id)
            assertNull(repo.getStockItemByBarcode("0000"))
        }

    @Test
    fun itemWithoutBarcode_storesNull_soManyItemsCanHaveNoBarcode() =
        runBlocking {
            val a = newItem("أ")
            val b = newItem("ب")
            assertNull(dao.getStockItemById(a)!!.barcode)
            assertNull(dao.getStockItemById(b)!!.barcode)
        }

    @Test
    fun isBarcodeTaken_coversStockItems_andHonoursExceptId() =
        runBlocking {
            val id = newItem("أرز", "BC-STOCK-1")
            assertTrue(repo.isBarcodeTaken("BC-STOCK-1"))
            assertFalse(repo.isBarcodeTaken("BC-STOCK-1", exceptStockItemId = id))
            assertFalse(repo.isBarcodeTaken("BC-STOCK-2"))
            assertFalse(repo.isBarcodeTaken(""))
            assertFalse(repo.isBarcodeTaken(null))
        }

    @Test
    fun barcodeUsedByProduct_isTakenForStockItemsToo() =
        runBlocking {
            dao.insertProductNew(Product(name = "شاي", price = m(5.0), barcode = "BC-PROD-1"))
            assertTrue(repo.isBarcodeTaken("BC-PROD-1", exceptStockItemId = 0L))
        }

    private suspend fun createSimpleProduct(
        name: String,
        barcode: String?,
    ): Pair<Long, Long> {
        val productId =
            dao.createProductWithStock(
                product = Product(name = name, price = m(5.0), barcode = barcode, trackingMode = "SIMPLE"),
                stockItem = StockItem(name = name, unit = "قطعة", costPerUnitMilli = c(3.0), stockQuantity = 0L, minStockAlert = 0L),
                openingQty = q(0.0),
                recipeLines = emptyList(),
            )
        return productId to dao.getProductById(productId)!!.stockItemId!!
    }

    @Test
    fun simpleProduct_andItsStockItem_mayShareTheSameBarcode() =
        runBlocking {
            val (productId, stockId) = createSimpleProduct("بيبسي", "SHARED-1")
            // إنشاء المنتج ينسخ باركوده لمادته
            assertEquals("SHARED-1", dao.getStockItemById(stockId)!!.barcode)
            // حفظ المادة بباركود منتجها المرتبط مسموح، وحفظ المنتج بباركود مادته مسموح
            assertFalse(repo.isBarcodeTaken("SHARED-1", exceptStockItemId = stockId, exceptProductsOfStockItemId = stockId))
            assertFalse(repo.isBarcodeTaken("SHARED-1", exceptProductId = productId, exceptStockItemId = stockId))
        }

    @Test
    fun sharedBarcode_isStillTakenForEverythingElse() =
        runBlocking {
            val (_, stockId) = createSimpleProduct("بيبسي", "SHARED-2")
            val (otherProductId, otherStockId) = createSimpleProduct("سفن أب", "SEVEN-1")
            // مادة غير مرتبطة، ومنتج آخر، وسجل جديد: كلها ما زالت ترى الباركود مستعملاً
            assertTrue(repo.isBarcodeTaken("SHARED-2", exceptStockItemId = otherStockId, exceptProductsOfStockItemId = otherStockId))
            assertTrue(repo.isBarcodeTaken("SHARED-2", exceptProductId = otherProductId, exceptStockItemId = otherStockId))
            assertTrue(repo.isBarcodeTaken("SHARED-2"))
            assertTrue(stockId != otherStockId)
        }

    @Test
    fun createProduct_withBarcodeUsedByAnotherStockItem_isRejected() =
        runBlocking {
            newItem("سكر", "TAKEN-BY-STOCK")
            val result =
                dao.createProductWithStock(
                    product = Product(name = "سكر معبأ", price = m(5.0), barcode = "TAKEN-BY-STOCK", trackingMode = "SIMPLE"),
                    stockItem =
                        StockItem(name = "سكر معبأ", unit = "قطعة", costPerUnitMilli = c(3.0), stockQuantity = 0L, minStockAlert = 0L),
                    openingQty = q(0.0),
                    recipeLines = emptyList(),
                )
            assertEquals(-1L, result)
        }

    @Test
    fun editingProductBarcode_carriesItToLinkedStockItem_whenTheyWereInSync() =
        runBlocking {
            val (productId, stockId) = createSimpleProduct("شيبسي", "CHIPS-1")
            val product = dao.getProductById(productId)!!
            dao.updateProductAudited(product.copy(barcode = "CHIPS-2"))
            assertEquals("CHIPS-2", dao.getProductById(productId)!!.barcode)
            assertEquals("CHIPS-2", dao.getStockItemById(stockId)!!.barcode)
        }

    @Test
    fun editingProductBarcode_leavesAStockItemWithItsOwnDifferentBarcode() =
        runBlocking {
            val (productId, stockId) = createSimpleProduct("عصير", "JUICE-A")
            dao.writeStockItemFromGateway(dao.getStockItemById(stockId)!!.copy(barcode = "JUICE-STOCK-ONLY"))
            val product = dao.getProductById(productId)!!
            dao.updateProductAudited(product.copy(barcode = "JUICE-B"))
            assertEquals("JUICE-STOCK-ONLY", dao.getStockItemById(stockId)!!.barcode)
        }

    @Test
    fun editingProductBarcode_fillsAMissingStockBarcode_ofOldData() =
        runBlocking {
            val (productId, stockId) = createSimpleProduct("لبن", "MILK-1")
            // بيانات قديمة: المادة بلا باركود
            dao.writeStockItemFromGateway(dao.getStockItemById(stockId)!!.copy(barcode = null))
            dao.updateProductAudited(dao.getProductById(productId)!!.copy(barcode = "MILK-2"))
            assertEquals("MILK-2", dao.getStockItemById(stockId)!!.barcode)
        }

    @Test
    fun duplicateItemBarcode_isRejectedByUniqueIndex() =
        runBlocking {
            newItem("أ", "DUP-1")
            val failed = runCatching { newItem("ب", "DUP-1") }.isFailure
            assertTrue("الفهرس الفريد يجب أن يرفض باركود مادة مكرر", failed)
        }

    @Test
    fun unitConversionBarcode_resolvesToItsStockItem() =
        runBlocking {
            val id = newItem("مياه")
            dao.insertUnitConversion(
                UnitConversion(stockItemId = id, unitName = "كرتونة", conversionFactor = 24_000L, barcode = "CARTON-24"),
            )
            val conversion = repo.getUnitConversionByBarcode("CARTON-24")
            assertEquals(id, conversion?.stockItemId)
            assertEquals(24_000L, conversion?.conversionFactor)
        }

    @Test
    fun productsSearchBarcodes_includeVariantsAndUnitConversions() =
        runBlocking {
            val stockId = newItem("عصير")
            val productId =
                dao.insertProductNew(Product(name = "عصير برتقال", price = m(8.0), barcode = "JUICE-1", stockItemId = stockId))
            dao.insertProductVariant(
                ProductVariant(
                    productId = productId,
                    name = "كبير",
                    combinationKey = "size=large",
                    price = m(12.0),
                    barcode = "JUICE-L",
                ),
            )
            dao.insertUnitConversion(
                UnitConversion(stockItemId = stockId, unitName = "كرتونة", conversionFactor = 12_000L, barcode = "JUICE-BOX"),
            )

            val extraBarcodes = repo.productExtraBarcodes.first()[productId].orEmpty()
            assertTrue("JUICE-L" in extraBarcodes)
            assertTrue("JUICE-BOX" in extraBarcodes)
            assertFalse("JUICE-1" in extraBarcodes) // باركود المنتج نفسه يُطابَق مباشرة في القائمة
        }

    @Test
    fun backup_roundTrip_keepsItemBarcode() =
        runBlocking {
            newItem("بن", "BACKUP-BC-1")
            newItem("هيل")
            val json = BackupHelper.createFullBackupJson(repo.exportFullBackupData())
            val target =
                Room
                    .inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), AppDatabase::class.java)
                    .allowMainThreadQueries()
                    .build()
                    .also { extra += it }
            PosRepository(target.posDao())
                .restoreFullDatabase(BackupHelper.parseFullBackupJson(json, requireAllSections = true))
            val restored = target.posDao().getAllIngredientsSync().associateBy { it.name }
            assertEquals("BACKUP-BC-1", restored.getValue("بن").barcode)
            assertNull(restored.getValue("هيل").barcode)
        }
}
