package com.moamen.pos

import android.database.sqlite.SQLiteConstraintException
import com.moamen.pos.data.model.Category
import com.moamen.pos.data.model.Product
import com.moamen.pos.data.model.StockItem
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/** المرحلة 2-ب: الفئة بمعرّف رقمي حقيقي، الاسم الفريد بعد التنظيف، والدمج عند التصادم. */
class CategoryIntegrityTest : StockTestBase() {
    @Test
    fun ensureCategoryId_cleansName_andReusesRegardlessOfCaseAndSpaces() =
        runBlocking {
            val a = dao.ensureCategoryId("  Cold   Drinks ")
            val b = dao.ensureCategoryId("cold drinks")
            assertNotNull(a)
            assertEquals(a, b)
            assertEquals(1, dao.getAllCategoriesSync().size)
            assertEquals("Cold Drinks", dao.getAllCategoriesSync().single().name)
            assertNull(dao.ensureCategoryId("   "))
        }

    @Test
    fun deletingCategoryThatHasProducts_isRejectedByForeignKey() =
        runBlocking {
            val catId = dao.insertCategory(Category(name = "مشروبات"))
            dao.insertProductNew(Product(name = "شاي", categoryId = catId, price = m(5.0)))
            try {
                dao.deleteCategory(catId)
                fail("حذف فئة لها منتجات يجب أن يُرفض")
            } catch (_: SQLiteConstraintException) {
                // المتوقع
            }
            assertEquals(1, dao.getAllCategoriesSync().size)
        }

    @Test
    fun productWithUnknownCategoryId_isRejectedByForeignKey() =
        runBlocking {
            try {
                dao.insertProductNew(Product(name = "يتيم", categoryId = 999L, price = m(5.0)))
                fail("منتج بفئة غير موجودة يجب أن يُرفض")
            } catch (_: SQLiteConstraintException) {
                // المتوقع
            }
        }

    @Test
    fun renameToExistingName_mergesIntoOlderCategory_andMovesProducts() =
        runBlocking {
            val older = dao.insertCategory(Category(name = "Drinks"))
            val newer = dao.insertCategory(Category(name = "مشروبات"))
            val p1 = dao.insertProductNew(Product(name = "أ", categoryId = older, price = m(1.0)))
            val p2 = dao.insertProductNew(Product(name = "ب", categoryId = newer, price = m(1.0)))

            val count = dao.renameCategoryTransaction(newer, " drinks ")

            assertEquals(2, count)
            val cats = dao.getAllCategoriesSync()
            assertEquals(1, cats.size)
            assertEquals(older, cats.single().id)
            assertEquals("drinks", cats.single().name)
            assertEquals(older, dao.getProductById(p1)?.categoryId)
            assertEquals(older, dao.getProductById(p2)?.categoryId)
        }

    @Test
    fun simpleRename_keepsId_soProductsFollowTheNewName() =
        runBlocking {
            val id = dao.insertCategory(Category(name = "قديم"))
            val pid = dao.insertProductNew(Product(name = "س", categoryId = id, price = m(1.0)))
            assertEquals(1, dao.renameCategoryTransaction(id, "جديد"))
            assertEquals(id, dao.getProductById(pid)?.categoryId)
            assertEquals("جديد", dao.getCategoryById(id)?.name)
        }

    @Test
    fun saveCategoryByName_updatesFlagsWithoutChangingId() =
        runBlocking {
            val first = dao.saveCategoryByName(Category(name = "موازين", allowDecimalQty = false))
            val second = dao.saveCategoryByName(Category(name = " موازين ", allowDecimalQty = true))
            assertEquals(first, second)
            assertTrue(dao.getCategoryById(first)!!.allowDecimalQty)
            assertEquals(1, dao.getAllCategoriesSync().size)
        }

    @Test
    fun createProductWithStock_resolvesCategoryNameToId() =
        runBlocking {
            val p = newSimpleProduct("بيبسي", 5.0)
            assertNull(p.categoryId)
            val pid =
                dao.createProductWithStock(
                    Product(name = "عصير", price = m(10.0), trackingMode = "SIMPLE"),
                    StockItem(name = "عصير", unit = "قطعة", costPerUnitMilli = 0L, stockQuantity = 0L, minStockAlert = 0L),
                    0L,
                    emptyList(),
                    categoryName = "  مشروبات ",
                )
            val catId = dao.getProductById(pid)?.categoryId
            assertNotNull(catId)
            assertEquals("مشروبات", dao.getCategoryById(catId!!)?.name)
        }
}
