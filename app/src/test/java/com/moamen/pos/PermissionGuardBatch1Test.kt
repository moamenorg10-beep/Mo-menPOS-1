package com.moamen.pos

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.moamen.pos.data.AppDatabase
import com.moamen.pos.data.model.Order
import com.moamen.pos.data.model.OrderItem
import com.moamen.pos.data.model.ReturnItem
import com.moamen.pos.data.model.ReturnTransaction
import com.moamen.pos.data.model.Shift
import com.moamen.pos.data.model.User
import com.moamen.pos.ui.viewmodel.PosViewModel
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PermissionGuardBatch1Test {
    private lateinit var db: AppDatabase
    private lateinit var viewModel: PosViewModel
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
        viewModel = PosViewModel(context as Application)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
        db.close()
        clearAppDatabaseSingleton()
    }

    private suspend fun setupRestrictedUser(
        canPos: Boolean = false,
        canReturns: Boolean = false,
        canExpenses: Boolean = false,
        canCashSafe: Boolean = false,
        canShifts: Boolean = false,
    ) {
        val user =
            User(
                id = 10,
                username = "test_user",
                displayName = "Test User",
                passwordHash = PasswordHasher.hash("Pass1234"),
                role = "CASHIER",
                canAccessPos = canPos,
                canAccessReturns = canReturns,
                canAccessExpenses = canExpenses,
                canAccessCashSafe = canCashSafe,
                canAccessShifts = canShifts,
                isActive = true,
            )
        db.posDao().insertUser(user)
        viewModel.login("test_user", "Pass1234") {}
        testDispatcher.scheduler.advanceUntilIdle()
    }

    @Test
    fun checkoutRequiresPosPermission() =
        runTest {
            // Without POS permission
            setupRestrictedUser(canPos = false)
            var failureMsg = ""
            viewModel.checkout(
                onFailure = { failureMsg = it },
                onSuccess = { _, _ -> },
            )
            advanceUntilIdle()
            assertTrue("Checkout should fail without POS permission", failureMsg.contains("صلاحية"))
        }

    @Test
    fun cancelOrderRequiresReturnsPermission() =
        runTest {
            setupRestrictedUser(canReturns = false)
            var success = true
            var message = ""
            viewModel.cancelOrder(99L, "Reason") { s, m ->
                success = s
                message = m
            }
            advanceUntilIdle()
            assertFalse("cancelOrder should fail without RETURNS permission", success)
            assertTrue(message.contains("صلاحية"))
        }

    @Test
    fun processReturnRequiresReturnsPermission() =
        runTest {
            setupRestrictedUser(canReturns = false)
            val dummyOrder = Order(id = 1, orderNumber = "ORD-1", orderType = "DINE_IN", totalAmount = 1000L)
            val itemsToReturn: List<Pair<OrderItem, Long>> = emptyList()
            var success = true
            var message = ""
            viewModel.processReturn(
                order = dummyOrder,
                itemsToReturn = itemsToReturn,
                reason = "test",
                refundMethod = "CASH",
                shouldRestockBOM = true,
                onResult = { s: Boolean, m: String, _: ReturnTransaction?, _: List<ReturnItem>? ->
                    success = s
                    message = m
                },
            )
            advanceUntilIdle()
            assertFalse("processReturn should fail without RETURNS permission", success)
            assertTrue(message.contains("صلاحية"))
        }

    @Test
    fun closeShiftRequiresShiftsPermission() =
        runTest {
            setupRestrictedUser(canShifts = false)
            val dummyShift = Shift(id = 1, shiftNumber = "SH-1", cashierName = "Test", openingCash = 1000L, status = "OPEN")
            var shiftResult: Shift? = null
            var errorMsg: String? = null
            viewModel.closeShift(dummyShift, 1000L, "notes") { s, _, err ->
                shiftResult = s
                errorMsg = err
            }
            advanceUntilIdle()
            assertNull("closeShift should fail without SHIFTS permission", shiftResult)
            assertTrue(errorMsg?.contains("صلاحية") == true)
        }

    @Test
    fun addExpenseRequiresExpensesPermission() =
        runTest {
            setupRestrictedUser(canExpenses = false)
            var success = true
            var message = ""
            viewModel.addExpense("نثرية", 5000L, "عام", "ملاحظة") { s, m ->
                success = s
                message = m
            }
            advanceUntilIdle()
            assertFalse("addExpense should fail without EXPENSES permission", success)
            assertTrue(message.contains("صلاحية"))
        }

    @Test
    fun deleteExpenseRequiresExpensesPermission() =
        runTest {
            setupRestrictedUser(canExpenses = false)
            var success = true
            viewModel.deleteExpense(100L) { s -> success = s }
            advanceUntilIdle()
            assertFalse("deleteExpense should fail without EXPENSES permission", success)
        }

    @Test
    fun addCashAdjustmentRequiresCashSafePermission() =
        runTest {
            setupRestrictedUser(canCashSafe = false)
            var success = true
            var message = ""
            viewModel.addCashAdjustment("IN", 10000L, "توريد") { s, m ->
                success = s
                message = m
            }
            advanceUntilIdle()
            assertFalse("addCashAdjustment should fail without CASH_SAFE permission", success)
            assertTrue(message.contains("صلاحية"))
        }
}
