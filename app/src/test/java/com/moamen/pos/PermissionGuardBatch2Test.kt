package com.moamen.pos

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.moamen.pos.data.AppDatabase
import com.moamen.pos.data.model.PurchaseInvoice
import com.moamen.pos.data.model.Supplier
import com.moamen.pos.data.model.User
import com.moamen.pos.ui.viewmodel.PartiesViewModel
import com.moamen.pos.ui.viewmodel.PosViewModel
import com.moamen.pos.ui.viewmodel.SessionViewModel
import com.moamen.pos.ui.viewmodel.SuppliersViewModel
import com.moamen.pos.util.PasswordHasher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PermissionGuardBatch2Test {
    private lateinit var db: AppDatabase
    private lateinit var viewModel: PosViewModel
    private lateinit var sessionViewModel: SessionViewModel
    private lateinit var partiesViewModel: PartiesViewModel
    private lateinit var suppliersViewModel: SuppliersViewModel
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
        db =
            Room
                .inMemoryDatabaseBuilder(context, AppDatabase::class.java)
                .allowMainThreadQueries()
                .build()
        Dispatchers.setMain(testDispatcher)
        val viewModels = TestViewModels(context)
        viewModel = viewModels.pos()
        sessionViewModel = viewModels.sessionVm()
        partiesViewModel = viewModels.parties()
        suppliersViewModel = viewModels.suppliers()
    }

    @After
    fun tearDown() {
        TestViewModels.cancelPosViewModels()
        Dispatchers.resetMain()
        db.close()
        clearAppDatabaseSingleton()
    }

    private suspend fun setupRestrictedUser(canPurchases: Boolean = false) {
        val user =
            User(
                id = 10,
                username = "test_user",
                displayName = "Test User",
                passwordHash = PasswordHasher.hash("Pass1234"),
                role = "CASHIER",
                canAccessPurchases = canPurchases,
                isActive = true,
            )
        db.posDao().insertUser(user)
        sessionViewModel.login("test_user", "Pass1234") {}
        testDispatcher.scheduler.advanceUntilIdle()
    }

    @Test
    fun createPurchaseInvoiceRequiresPurchasesPermission() =
        runTest {
            setupRestrictedUser(canPurchases = false)
            var success = true
            var message = ""
            suppliersViewModel.createPurchaseInvoice(1L, "Supp", emptyList(), 0L, "CASH", "notes") { s, m ->
                success = s
                message = m
            }
            advanceUntilIdle()
            assertFalse("createPurchaseInvoice should fail without PURCHASES permission", success)
            assertTrue(message.contains("صلاحية"))
        }

    @Test
    fun deletePurchaseInvoiceRequiresPurchasesPermission() =
        runTest {
            setupRestrictedUser(canPurchases = false)
            var success = true
            suppliersViewModel.deletePurchaseInvoice(99L) { s, _ -> success = s }
            advanceUntilIdle()
            assertFalse("deletePurchaseInvoice should fail without PURCHASES permission", success)
        }

    @Test
    fun addSupplierRequiresPurchasesPermission() =
        runTest {
            setupRestrictedUser(canPurchases = false)
            // addSupplier does not have a callback, so we check if it was inserted in DB
            partiesViewModel.addSupplier("Supp", "Cat", "123")
            advanceUntilIdle()
            val suppliers = db.posDao().getAllSuppliersSync()
            assertTrue("Supplier should not be inserted without PURCHASES permission", suppliers.isEmpty())
        }
}
