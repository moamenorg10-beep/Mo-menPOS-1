package com.moamen.pos

import android.app.Application
import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import com.moamen.pos.data.AppDatabase
import com.moamen.pos.ui.screens.CancelInvoiceDialog
import com.moamen.pos.ui.screens.CashDrawerScreen
import com.moamen.pos.ui.screens.products.ProductsScreen
import com.moamen.pos.ui.screens.shifts.ShiftManagementScreen
import com.moamen.pos.ui.viewmodel.PosViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.*
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class UiSmokeTest {
    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var viewModel: PosViewModel
    private val testDispatcher = StandardTestDispatcher()

    private fun clearAppDatabaseSingleton() {
        val field = AppDatabase::class.java.getDeclaredField("INSTANCE")
        field.isAccessible = true
        field.set(null, null)
    }

    @Before
    fun setUp() {
        clearAppDatabaseSingleton()
        val context = ApplicationProvider.getApplicationContext<Context>()
        Dispatchers.setMain(testDispatcher)
        viewModel = standalonePosViewModel(context as Application)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun shift_management_screen_renders() {
        composeRule.setContent {
            ShiftManagementScreen(viewModel = viewModel, onBack = {})
        }
        composeRule.onNodeWithText("إدارة الورديات وتقفيل الكاشير").assertIsDisplayed()
    }

    @Test
    fun cash_drawer_screen_renders() {
        composeRule.setContent {
            CashDrawerScreen(viewModel = viewModel, onBack = {})
        }
        composeRule.onNodeWithText("الصندوق والخزينة النقدية").assertIsDisplayed()
    }

    @Test
    fun products_screen_renders() {
        composeRule.setContent {
            ProductsScreen(viewModel = viewModel, onBack = {}, onNavigateToInventory = {})
        }
        composeRule.onNodeWithText("إدارة المنتجات والمخزون").assertIsDisplayed()
    }

    @Test
    fun cancel_invoice_dialog_renders() {
        composeRule.setContent {
            CancelInvoiceDialog(viewModel = viewModel, onDismiss = {})
        }
        composeRule.onNodeWithText("إلغاء فاتورة مبيعات").assertIsDisplayed()
    }
}
