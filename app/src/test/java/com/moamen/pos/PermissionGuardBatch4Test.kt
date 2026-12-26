package com.moamen.pos

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.moamen.pos.data.AppDatabase
import com.moamen.pos.data.model.Customer
import com.moamen.pos.data.model.Product
import com.moamen.pos.data.model.Recipe
import com.moamen.pos.data.model.Shift
import com.moamen.pos.data.model.StockItem
import com.moamen.pos.data.model.User
import com.moamen.pos.ui.viewmodel.PartiesViewModel
import com.moamen.pos.ui.viewmodel.PosViewModel
import com.moamen.pos.ui.viewmodel.ProductsViewModel
import com.moamen.pos.ui.viewmodel.SessionViewModel
import com.moamen.pos.ui.viewmodel.ShiftsViewModel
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * WP-C الدفعة 4: updateProductRecipe وremoveRecipeIngredient (INVENTORY أو RECIPES)،
 * وstartShift (SHIFTS)، وdeleteCustomer (POS).
 *
 * يقرأ ويكتب في قاعدة البيانات التي يستعملها الـ ViewModel فعليًا (AppDatabase.getDatabaseSync)،
 * وفيه اختباران ضابطان (harness...) يثبتان أن تسجيل الدخول والكتابة يعملان؛ إن فشل أيٌّ منهما
 * فالاختبار نفسه غير صالح ويجب إبلاغ المالك لا تعديل الباقي.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PermissionGuardBatch4Test {
    private lateinit var vmDb: AppDatabase
    private lateinit var viewModel: PosViewModel
    private lateinit var sessionViewModel: SessionViewModel
    private lateinit var partiesViewModel: PartiesViewModel
    private lateinit var shiftsViewModel: ShiftsViewModel
    private lateinit var productsViewModel: ProductsViewModel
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
        partiesViewModel = viewModels.parties()
        shiftsViewModel = viewModels.shifts()
        productsViewModel = viewModels.products()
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

    private fun loginAs(
        canInventory: Boolean = false,
        canRecipes: Boolean = false,
        canShifts: Boolean = false,
        canPos: Boolean = false,
    ) {
        db {
            vmDb.posDao().insertUser(
                User(
                    id = 10,
                    username = "test_user",
                    displayName = "Test User",
                    passwordHash = PasswordHasher.hash("Pass1234"),
                    role = "CASHIER",
                    canAccessInventory = canInventory,
                    canAccessRecipes = canRecipes,
                    canAccessShifts = canShifts,
                    canAccessPos = canPos,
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

    /** منتج بسيط مع صنفه، ومعه صنف مكوّن مستقل لاستعماله في الوصفة. */
    private fun seedProductAndIngredient(): Pair<Long, Long> =
        db {
            val productId =
                vmDb.posDao().createProductWithStock(
                    Product(name = "P", price = 1000L, trackingMode = "SIMPLE"),
                    StockItem(name = "P", unit = "pcs", costPerUnitMilli = 0L, stockQuantity = 0L, minStockAlert = 0L),
                    0L,
                    emptyList(),
                )
            val ingredientId =
                vmDb.posDao().createStockItemWithOpening(
                    StockItem(name = "I", unit = "kg", costPerUnitMilli = 0L, stockQuantity = 0L, minStockAlert = 0L),
                    0L,
                )
            productId to ingredientId
        }

    private fun recipesOf(productId: Long): List<Recipe> = db { vmDb.posDao().getRecipesForProductSync(productId) }

    @Test
    fun harnessWorks_deleteCustomerSucceedsWithPosPermission() {
        loginAs(canPos = true)
        val id = db { vmDb.posDao().insertCustomer(Customer(name = "عميل")) }

        partiesViewModel.deleteCustomer(id)

        assertTrue(
            "الحذف لم يُنفَّذ رغم وجود الصلاحية: الاختبار غير صالح",
            waitUntil { db { vmDb.posDao().getCustomerById(id) } == null },
        )
    }

    @Test
    fun harnessWorks_removeRecipeIngredientSucceedsWithRecipesPermissionOnly() {
        loginAs(canInventory = false, canRecipes = true)
        val (productId, ingredientId) = seedProductAndIngredient()
        db { vmDb.posDao().insertRecipeNew(Recipe(productId = productId, stockItemId = ingredientId, quantityRequired = 1000L)) }

        productsViewModel.removeRecipeIngredient(productId, ingredientId)

        assertTrue(
            "الحذف لم يُنفَّذ رغم وجود صلاحية RECIPES: الاختبار غير صالح أو الصلاحية خاطئة",
            waitUntil { recipesOf(productId).isEmpty() },
        )
    }

    @Test
    fun removeRecipeIngredientRequiresInventoryOrRecipesPermission() {
        loginAs(canInventory = false, canRecipes = false)
        val (productId, ingredientId) = seedProductAndIngredient()
        db { vmDb.posDao().insertRecipeNew(Recipe(productId = productId, stockItemId = ingredientId, quantityRequired = 1000L)) }

        productsViewModel.removeRecipeIngredient(productId, ingredientId)
        pumpFor(600)

        assertEquals(1, recipesOf(productId).size)
    }

    @Test
    fun updateProductRecipeRequiresInventoryOrRecipesPermission() {
        loginAs(canInventory = false, canRecipes = false)
        val (productId, ingredientId) = seedProductAndIngredient()

        productsViewModel.updateProductRecipe(productId, listOf(ingredientId to 1000L))
        pumpFor(600)

        assertTrue(recipesOf(productId).isEmpty())
    }

    @Test
    fun startShiftRequiresShiftsPermission() {
        loginAs(canShifts = false)
        var shift: Shift? = null
        var message: String? = null

        shiftsViewModel.startShift(10000L, "كاشير", "") { s, e ->
            shift = s
            message = e
        }
        pumpFor(600)

        assertNull(shift)
        assertNotNull(message)
        assertTrue(message!!.contains("صلاحية"))
        assertNull(db { vmDb.posDao().getActiveShiftSync() })
    }

    @Test
    fun deleteCustomerRequiresPosPermission() {
        loginAs(canPos = false)
        val id = db { vmDb.posDao().insertCustomer(Customer(name = "عميل")) }

        partiesViewModel.deleteCustomer(id)
        pumpFor(600)

        assertNotNull(db { vmDb.posDao().getCustomerById(id) })
    }
}
