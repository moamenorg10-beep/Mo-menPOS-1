package com.moamen.pos

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.moamen.pos.data.AppDatabase
import com.moamen.pos.data.model.Category
import com.moamen.pos.data.model.Product
import com.moamen.pos.data.model.ProductAddon
import com.moamen.pos.data.model.StockItem
import com.moamen.pos.data.model.User
import com.moamen.pos.ui.viewmodel.InventoryViewModel
import com.moamen.pos.ui.viewmodel.PosViewModel
import com.moamen.pos.ui.viewmodel.ProductsViewModel
import com.moamen.pos.ui.viewmodel.SessionViewModel
import com.moamen.pos.util.PasswordHasher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * WP-C الدفعة 3: فرض صلاحية INVENTORY على ثماني دوال في PosViewModel.
 *
 * ملاحظة مهمة: هذا الاختبار يقرأ ويكتب في قاعدة البيانات التي يستعملها الـ ViewModel فعليًا
 * (AppDatabase.getDatabaseSync) وليس في قاعدة منفصلة، وفيه اختبار ضابط (harnessWorks...) يثبت أن
 * تسجيل الدخول والكتابة يعملان؛ إن فشل الضابط فالاختبار نفسه غير صالح ويجب إبلاغ المالك لا تعديل الباقي.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PermissionGuardBatch3Test {
    private lateinit var vmDb: AppDatabase
    private lateinit var viewModel: PosViewModel
    private lateinit var sessionViewModel: SessionViewModel
    private lateinit var productsViewModel: ProductsViewModel
    private lateinit var inventoryViewModel: InventoryViewModel
    private val testDispatcher = StandardTestDispatcher()

    private fun clearAppDatabaseSingleton() {
        val field = AppDatabase::class.java.getDeclaredField("INSTANCE")
        field.isAccessible = true
        field.set(null, null)
    }

    @Before
    fun setup() {
        clearAppDatabaseSingleton()
        val context = ApplicationProvider.getApplicationContext<Context>()
        Dispatchers.setMain(testDispatcher)
        val viewModels = TestViewModels(context)
        viewModel = viewModels.pos()
        sessionViewModel = viewModels.sessionVm()
        productsViewModel = viewModels.products()
        inventoryViewModel = viewModels.inventory()
        vmDb = AppDatabase.getDatabaseSync(context)
    }

    @After
    fun tearDown() {
        TestViewModels.cancelPosViewModels()
        Dispatchers.resetMain()
        vmDb.close()
        clearAppDatabaseSingleton()
    }

    private fun <T> db(block: suspend () -> T): T = runBlocking { block() }

    private fun waitUntil(
        timeoutMillis: Long = 5000,
        condition: () -> Boolean,
    ): Boolean {
        val end = System.currentTimeMillis() + timeoutMillis
        while (System.currentTimeMillis() < end) {
            testDispatcher.scheduler.advanceUntilIdle()
            if (condition()) return true
            Thread.sleep(25)
        }
        testDispatcher.scheduler.advanceUntilIdle()
        return condition()
    }

    private fun pumpFor(millis: Long) {
        val end = System.currentTimeMillis() + millis
        while (System.currentTimeMillis() < end) {
            testDispatcher.scheduler.advanceUntilIdle()
            Thread.sleep(25)
        }
        testDispatcher.scheduler.advanceUntilIdle()
    }

    private fun loginAs(canInventory: Boolean) {
        db {
            vmDb.posDao().insertUser(
                User(
                    id = 10,
                    username = "test_user",
                    displayName = "Test User",
                    passwordHash = PasswordHasher.hash("Pass1234"),
                    role = "CASHIER",
                    canAccessInventory = canInventory,
                    isActive = true,
                ),
            )
        }
        sessionViewModel.login("test_user", "Pass1234") {}
        assertTrue(
            "تسجيل الدخول لم يكتمل: الاختبار غير صالح",
            waitUntil { viewModel.currentUser.value != null },
        )
    }

    private fun seedStockItem(name: String = "A"): Long =
        db {
            vmDb.posDao().createStockItemWithOpening(
                StockItem(name = name, unit = "kg", costPerUnitMilli = 0L, stockQuantity = 0L, minStockAlert = 0L),
                0L,
            )
        }

    private fun stockItemName(id: Long): String? = db { vmDb.posDao().getStockItemById(id)?.name }

    private fun stockItemQuantity(id: Long): Long? = db { vmDb.posDao().getStockItemById(id)?.stockQuantity }

    @Test
    fun harnessWorks_updateStockItemSucceedsWithInventoryPermission() {
        loginAs(canInventory = true)
        val id = seedStockItem("A")
        val item = db { vmDb.posDao().getStockItemById(id)!! }

        inventoryViewModel.updateStockItem(item.copy(name = "B"))

        assertTrue(
            "التعديل لم يُطبَّق رغم وجود الصلاحية: الاختبار غير صالح",
            waitUntil { stockItemName(id) == "B" },
        )
    }

    @Test
    fun updateStockItemRequiresInventoryPermission() {
        loginAs(canInventory = false)
        val id = seedStockItem("A")
        val item = db { vmDb.posDao().getStockItemById(id)!! }

        inventoryViewModel.updateStockItem(item.copy(name = "B"))
        pumpFor(600)

        assertEquals("A", stockItemName(id))
    }

    @Test
    fun restockStockItemRequiresInventoryPermission() {
        loginAs(canInventory = false)
        val id = seedStockItem("A")
        var result: Boolean? = null

        inventoryViewModel.restockStockItem(id, 5000L, 0L) { result = it }
        pumpFor(600)

        assertEquals(false, result)
        assertEquals(0L, stockItemQuantity(id))
    }

    @Test
    fun forceDeleteIngredientRequiresInventoryPermission() {
        loginAs(canInventory = false)
        val id = seedStockItem("A")
        var result: Boolean? = null

        inventoryViewModel.forceDeleteIngredient(id) { result = it }
        pumpFor(600)

        assertEquals(false, result)
        assertNotNull(db { vmDb.posDao().getStockItemById(id) })
    }

    @Test
    fun updateProductStockRequiresInventoryPermission() {
        loginAs(canInventory = false)
        val productId =
            db {
                vmDb.posDao().createProductWithStock(
                    Product(name = "P", price = 1000L, trackingMode = "SIMPLE"),
                    StockItem(name = "P", unit = "pcs", costPerUnitMilli = 0L, stockQuantity = 0L, minStockAlert = 0L),
                    0L,
                    emptyList(),
                )
            }
        val stockItemId = db { vmDb.posDao().getProductById(productId)!!.stockItemId!! }

        inventoryViewModel.updateProductStock(productId, 5000L)
        pumpFor(600)

        assertEquals(0L, stockItemQuantity(stockItemId))
    }

    @Test
    fun addCategoryWithFlagsRequiresInventoryPermission() {
        loginAs(canInventory = false)
        val before = db { vmDb.posDao().getAllCategoriesSync() }.size
        var result: Boolean? = null

        productsViewModel.addCategoryWithFlags("فئة جديدة", false, false) { result = it }
        pumpFor(600)

        assertEquals(false, result)
        assertEquals(before, db { vmDb.posDao().getAllCategoriesSync() }.size)
    }

    @Test
    fun renameCategoryRequiresInventoryPermission() {
        loginAs(canInventory = false)
        db { vmDb.posDao().insertCategory(Category(name = "قديم")) }
        var result: Int? = null

        productsViewModel.renameCategory("قديم", "جديد") { result = it }
        pumpFor(600)

        assertEquals(0, result)
        val names = db { vmDb.posDao().getAllCategoriesSync() }.map { it.name }
        assertTrue(names.contains("قديم"))
        assertTrue(!names.contains("جديد"))
    }

    @Test
    fun updateProductAddonRequiresInventoryPermission() {
        loginAs(canInventory = false)
        val id = db { vmDb.posDao().insertProductAddon(ProductAddon(name = "A", price = 100L)) }
        val addon = db { vmDb.posDao().getProductAddonById(id)!! }

        productsViewModel.updateProductAddon(addon.copy(name = "B"))
        pumpFor(600)

        assertEquals("A", db { vmDb.posDao().getProductAddonById(id)!!.name })
    }

    @Test
    fun toggleProductAddonAvailabilityRequiresInventoryPermission() {
        loginAs(canInventory = false)
        val id = db { vmDb.posDao().insertProductAddon(ProductAddon(name = "A", price = 100L)) }
        val addon = db { vmDb.posDao().getProductAddonById(id)!! }

        productsViewModel.toggleProductAddonAvailability(addon)
        pumpFor(600)

        assertTrue(db { vmDb.posDao().getProductAddonById(id)!!.isAvailable })
    }
}
