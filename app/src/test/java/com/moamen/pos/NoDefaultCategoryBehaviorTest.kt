package com.moamen.pos

import com.moamen.pos.data.model.Category
import com.moamen.pos.data.model.Product
import com.moamen.pos.data.model.ProductAddon
import com.moamen.pos.data.model.StockItem
import com.moamen.pos.util.BackupHelper
import com.moamen.pos.util.Money
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NoDefaultCategoryBehaviorTest : StockTestBase() {
    @Test
    fun deleteCategoryDetachingProducts_movesProductsToNoCategory_andDoesNotCreateBlankCategoryRow() =
        runBlocking {
            val catId = dao.insertCategory(Category(name = "مشروبات"))
            val product =
                Product(
                    name = "عصير برتقال",
                    categoryId = catId,
                    price = Money.fromPounds(20.0),
                )
            val prodId = dao.insertProductNew(product)

            val detached = dao.deleteCategoryDetachingProducts(catId)
            assertEquals(1, detached)

            val updatedProd = dao.getProductById(prodId)
            assertNull(updatedProd?.categoryId)

            val allCategories = dao.getAllCategoriesSync()
            assertFalse(allCategories.any { it.name.isBlank() })
            assertTrue(allCategories.none { it.id == catId })
        }

    @Test
    fun createProductWithStock_withBlankCategory_doesNotInsertCategoryRow() =
        runBlocking {
            val initialCategories = dao.getAllCategoriesSync()

            val product =
                Product(
                    name = "منتج بدون فئة",
                    price = Money.fromPounds(15.0),
                    trackingMode = "SIMPLE",
                )
            val stockItem =
                StockItem(
                    name = "منتج بدون فئة",
                    unit = "قطعة",
                    costPerUnitMilli = 0L,
                    stockQuantity = 0L,
                    minStockAlert = 0L,
                )

            dao.createProductWithStock(product, stockItem, 0L, emptyList())

            val finalCategories = dao.getAllCategoriesSync()
            assertEquals(initialCategories.size, finalCategories.size)
            assertFalse(finalCategories.any { it.name.isBlank() })
        }

    @Test
    fun backupHelper_categoryIdIsNumeric_legacyNamesMapToCategories_andOtherVersionsRejected() {
        assertEquals(BackupHelper.FORMAT_VERSION, BackupHelper.FullBackupData().version)

        fun backupJson(version: Int): String =
            JSONObject()
                .apply {
                    put("version", version)
                    put("appName", "Mo'menPOS")
                    put(
                        "products",
                        JSONArray().apply {
                            put(
                                JSONObject().apply {
                                    put("id", 102L)
                                    put("name", "منتج 2")
                                    put("categoryId", 4L)
                                    put("price", 1000L)
                                },
                            )
                        },
                    )
                    put(
                        "productAddons",
                        JSONArray().apply {
                            put(
                                JSONObject().apply {
                                    put("id", 202L)
                                    put("name", "إضافة 2")
                                    put("categoryName", "عام")
                                },
                            )
                        },
                    )
                    put(
                        "categories",
                        JSONArray().apply {
                            put(
                                JSONObject().apply {
                                    put("id", 3L)
                                    put("name", "عام")
                                },
                            )
                            put(
                                JSONObject().apply {
                                    put("id", 4L)
                                    put("name", "مشروبات")
                                },
                            )
                        },
                    )
                }.toString()

        // 1. إصدار الصيغة الحالي: categoryId رقم يُستعاد كما هو
        val parsed = BackupHelper.parseFullBackupJson(backupJson(BackupHelper.FORMAT_VERSION))
        assertEquals(4L, parsed.products.first().categoryId)
        assertEquals("عام", parsed.productAddons.first().categoryName)
        assertEquals(listOf("عام", "مشروبات"), parsed.categories.map { it.name })

        // 2. أي إصدار خارج المدى المدعوم يُرفض (الأقدم المدعوم يُقبل)
        for (other in listOf(BackupHelper.MIN_SUPPORTED_FORMAT_VERSION - 1, BackupHelper.FORMAT_VERSION + 1)) {
            val failure = runCatching { BackupHelper.parseFullBackupJson(backupJson(other)) }.exceptionOrNull()
            assertTrue("الإصدار $other يجب أن يُرفض", failure is IllegalArgumentException)
        }

        // 3. Round-trip: منتج بلا فئة (NULL) ومنتج بفئة
        val originalData =
            BackupHelper.FullBackupData(
                version = BackupHelper.FORMAT_VERSION,
                products =
                    listOf(
                        Product(id = 1L, name = "صنف بلا فئة", categoryId = null, price = 5000L),
                        Product(id = 2L, name = "صنف بفئة", categoryId = 7L, price = 5000L),
                    ),
                categories = listOf(Category(id = 7L, name = "مشروبات")),
            )
        val exportedJson = BackupHelper.createFullBackupJson(originalData)
        val roundTripData = BackupHelper.parseFullBackupJson(exportedJson)
        assertNull(roundTripData.products[0].categoryId)
        assertEquals(7L, roundTripData.products[1].categoryId)
        assertEquals(originalData.categories.single().uuid, roundTripData.categories.single().uuid)
    }

    @Test
    fun backupHelper_legacyStringCategoryId_isMappedToCategoryRow_andCreatedWhenMissing() {
        val json =
            JSONObject()
                .apply {
                    put("version", BackupHelper.MIN_SUPPORTED_FORMAT_VERSION)
                    put(
                        "products",
                        JSONArray().apply {
                            put(
                                JSONObject().apply {
                                    put("id", 1L)
                                    put("name", "أ")
                                    put("categoryId", "مشروبات")
                                    put("price", 100L)
                                },
                            )
                            put(
                                JSONObject().apply {
                                    put("id", 2L)
                                    put("name", "ب")
                                    put("categoryId", " مشروبات ")
                                    put("price", 100L)
                                },
                            )
                            put(
                                JSONObject().apply {
                                    put("id", 3L)
                                    put("name", "ج")
                                    put("categoryId", "حلويات")
                                    put("price", 100L)
                                },
                            )
                            put(
                                JSONObject().apply {
                                    put("id", 4L)
                                    put("name", "د")
                                    put("categoryId", "")
                                    put("price", 100L)
                                },
                            )
                        },
                    )
                    put(
                        "categories",
                        JSONArray().apply {
                            put(
                                JSONObject().apply {
                                    put("id", 4L)
                                    put("name", "مشروبات")
                                },
                            )
                        },
                    )
                }.toString()

        val parsed = BackupHelper.parseFullBackupJson(json)
        assertEquals(4L, parsed.products[0].categoryId)
        assertEquals(4L, parsed.products[1].categoryId)
        val sweets = parsed.categories.single { it.name == "حلويات" }
        assertEquals(sweets.id, parsed.products[2].categoryId)
        assertNull(parsed.products[3].categoryId)
        assertEquals(2, parsed.categories.size)
    }

    @Test
    fun importProductsFromCsv_normalizesCategories() {
        val csv =
            """
            الباركود,اسم المنتج,الفئة,السعر,سعر الشراء,سعر الجملة
            111,منتج 1,,10.0,5.0,8.0
            222,منتج 2,عام,15.0,7.0,12.0
            333,منتج 3,مشروبات,20.0,10.0,16.0
            """.trimIndent()

        val products = BackupHelper.importProductsFromCsv(csv)
        assertEquals(3, products.size)
        assertEquals("", products[0].categoryName)
        assertEquals("", products[1].categoryName)
        assertEquals("مشروبات", products[2].categoryName)
    }
}
