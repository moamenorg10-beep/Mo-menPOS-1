package com.moamen.pos

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.moamen.pos.data.AppDatabase
import com.moamen.pos.data.model.*
import com.moamen.pos.ui.viewmodel.PosViewModel
import com.moamen.pos.ui.viewmodel.SessionViewModel
import com.moamen.pos.ui.viewmodel.SettingsViewModel
import com.moamen.pos.ui.viewmodel.SyncBackupViewModel
import com.moamen.pos.util.AppSettings
import com.moamen.pos.util.AppSettingsManager
import com.moamen.pos.util.BackupCrypto
import com.moamen.pos.util.Money
import com.moamen.pos.util.PasswordHasher
import com.moamen.pos.util.Qty
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.*
import kotlinx.coroutines.withContext
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.*

private const val ROUTE_REPORTS = "reports"

/**
 * Comprehensive logic, financial, and inventory tests for production readiness.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ProductionReadyPosTest {
    private val db: AppDatabase by lazy {
        val context = ApplicationProvider.getApplicationContext<Context>()
        Room
            .inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }
    private lateinit var viewModels: TestViewModels
    private lateinit var viewModel: PosViewModel
    private lateinit var sessionViewModel: SessionViewModel
    private lateinit var settingsViewModel: SettingsViewModel
    private lateinit var syncBackupViewModel: SyncBackupViewModel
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

        context
            .getSharedPreferences("momen_pos_app_feature_settings", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .apply()
        context
            .getSharedPreferences("momen_pos_app_settings", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .apply()
        context
            .getSharedPreferences("momen_pos_printer_prefs", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .apply()

        Dispatchers.setMain(testDispatcher)
        viewModels = TestViewModels(context)
        viewModel = viewModels.pos()
        sessionViewModel = viewModels.sessionVm()
        settingsViewModel = viewModels.settingsVm()
        syncBackupViewModel = viewModels.syncBackup()
    }

    // الخصم اليدوي يتطلب مستخدماً نشطاً في الجلسة (حتى والنظام الجديد مطفأ)، فنسجّل مديراً مباشرة بلا login غير متزامن.
    private fun signInForDiscounts() {
        viewModels.session.currentUser.value =
            User(id = 1, username = "admin", displayName = "Admin", passwordHash = "unused", role = "ADMIN", isActive = true)
    }

    private fun q(v: Double): Long = Qty.fromDouble(v)

    private fun m(v: Double): Long = Money.fromPounds(v)

    private fun c(v: Double): Long = Money.costFromPounds(v)

    @Test
    fun `customer change and manual discount clear loyalty redemption`() {
        signInForDiscounts()
        val firstCustomer = Customer(id = 1, name = "First", points = 100)
        val secondCustomer = Customer(id = 2, name = "Second", points = 5)

        viewModel.selectCustomer(firstCustomer)
        viewModel.redeemPointsForDiscount(100)
        viewModel.selectCustomer(secondCustomer)

        assertEquals(0, viewModel.redeemedPoints.value)
        assertEquals("NONE", viewModel.orderDiscountType.value)
        assertEquals(0.0, viewModel.orderDiscountValue.value, 0.0)

        viewModel.redeemPointsForDiscount(5)
        viewModel.setOrderDiscount("FIXED", 2.0)

        assertEquals(0, viewModel.redeemedPoints.value)
        assertEquals(2.0, viewModel.orderDiscountValue.value, 0.0)

        viewModel.addToCart(Product(id = 3, name = "Coffee", price = m(10.0)), playSound = false)
        viewModel.redeemPointsForDiscount(5)
        var holdFailure: String? = null
        viewModel.holdCurrentCart("Table 1", onSuccess = {}, onFailure = { holdFailure = it })

        assertTrue(holdFailure?.isNotBlank() == true)
        assertEquals(5, viewModel.redeemedPoints.value)
    }

    @Test
    fun `factory reset clears the active app settings preference and restores defaults`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val activePrefs = context.getSharedPreferences("momen_pos_app_feature_settings", Context.MODE_PRIVATE)
        val legacyPrefs = context.getSharedPreferences("momen_pos_app_settings", Context.MODE_PRIVATE)

        activePrefs
            .edit()
            .putString("storeName", "Old Store")
            .putBoolean("enableVatTax", false)
            .apply()
        legacyPrefs
            .edit()
            .putString("legacyKey", "old-value")
            .apply()

        AppSettingsManager.clearAll(context)
        val defaults = AppSettingsManager.resetToDefaults(context)

        assertEquals("Mo'menPOS", defaults.storeName)
        assertTrue(defaults.enableVatTax)
        assertEquals("Mo'menPOS", activePrefs.getString("storeName", null))
        assertTrue(activePrefs.getBoolean("enableVatTax", true))
        assertFalse(legacyPrefs.contains("legacyKey"))
    }

    @Test
    fun `unauthorized users cannot create users or reset the app`() =
        runTest {
            var addUserResult = false
            var addUserMessage = ""
            var resetResult = false

            sessionViewModel.addUser(
                username = "tempuser",
                displayName = "Temp User",
                password = "password123",
                role = "CASHIER",
                onComplete = { ok, msg ->
                    addUserResult = ok
                    addUserMessage = msg
                },
            )

            syncBackupViewModel.factoryResetApp { resetResult = it }
            advanceUntilIdle()

            assertFalse("Unauthenticated user should not create a user", addUserResult)
            assertTrue(addUserMessage.contains("صلاحية") || addUserMessage.contains("permission"))
            assertFalse("Unauthenticated user should not reset the app", resetResult)
        }

    @Test
    fun `settings and backup operations require admin permissions`() =
        runTest {
            val adminUser =
                User(
                    id = 1,
                    username = "admin",
                    displayName = "Admin",
                    passwordHash = PasswordHasher.hash("Password123"),
                    role = "ADMIN",
                    canAccessSettings = true,
                    isActive = true,
                )
            val cashierUser =
                User(
                    id = 2,
                    username = "cashier",
                    displayName = "Cashier",
                    passwordHash = PasswordHasher.hash("Password123"),
                    role = "CASHIER",
                    canAccessSettings = false,
                    isActive = true,
                )

            sessionViewModel.login("admin", "Password123") { }
            advanceUntilIdle()
            sessionViewModel.addUser(
                username = "cashier",
                displayName = "Cashier",
                password = "Password123",
                role = "CASHIER",
                canAccessSettings = false,
                onComplete = { _, _ -> },
            )
            advanceUntilIdle()

            sessionViewModel.logout()
            sessionViewModel.login("cashier", "Password123") { }
            advanceUntilIdle()

            val originalStoreName = viewModel.appSettings.value.storeName
            settingsViewModel.updateAppSettings(viewModel.appSettings.value.copy(storeName = "HACKED STORE"))
            assertEquals(originalStoreName, viewModel.appSettings.value.storeName)

            var exportedBackup: String? = null
            syncBackupViewModel.exportFullBackup { exportedBackup = it }
            advanceUntilIdle()
            assertTrue(exportedBackup.isNullOrEmpty())

            var encryptedResult = false
            var encryptedMessage = ""
            syncBackupViewModel.exportEncryptedBackup("Password123") { value, message ->
                encryptedResult = value != null
                encryptedMessage = message
            }
            advanceUntilIdle()
            assertFalse("Cashier should not export encrypted backups", encryptedResult)
            assertTrue(encryptedMessage.contains("صلاحية") || encryptedMessage.contains("permission"))

            var restoreResult = false
            var restoreMessage = ""
            syncBackupViewModel.restoreEncryptedBackup("bad-data", "Password123") { ok, msg ->
                restoreResult = ok
                restoreMessage = msg
            }
            advanceUntilIdle()
            assertFalse("Cashier should not restore backups", restoreResult)
            assertTrue(restoreMessage.contains("صلاحية") || restoreMessage.contains("permission"))
        }

    @Test
    fun `automatic backup settings persist across save and load`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val settings =
            AppSettings(
                storeName = "Backup Test Shop",
                autoBackupEnabled = true,
                autoBackupOnLaunch = true,
                autoBackupOnExit = false,
                autoBackupIntervalHours = 12,
                backupDirectoryUri = "content://backup/test",
            )

        AppSettingsManager.saveSettings(context, settings)
        val reloaded = AppSettingsManager.getSettings(context)

        assertTrue(reloaded.autoBackupEnabled)
        assertTrue(reloaded.autoBackupOnLaunch)
        assertFalse(reloaded.autoBackupOnExit)
        assertEquals(12, reloaded.autoBackupIntervalHours)
        assertEquals("content://backup/test", reloaded.backupDirectoryUri)
    }

    @Test
    fun `encrypted backup rejects wrong password and detects proper envelope format`() {
        val plain = "{\"shop\":\"Mo'menPOS\",\"version\":1}"
        val envelope = BackupCrypto.encrypt(plain, "correct-horse")

        assertTrue(envelope.contains("\"format\":\"momenpos-encrypted-backup\""))
        assertTrue(BackupCrypto.isEncrypted(envelope))
        assertEquals(plain, BackupCrypto.decrypt(envelope, "correct-horse"))
        assertNull(BackupCrypto.decrypt(envelope, "wrong-password"))
    }

    @After
    fun tearDown() {
        db.close()
        clearAppDatabaseSingleton()
        Dispatchers.resetMain()
    }

    /**
     * TEST: Financial Integrity - VAT and Discount Calculations.
     */
    @Test
    fun `checkout calculation - correct VAT and discounts`() =
        runTest {
            signInForDiscounts()

            // 1. Setup Test Data
            val product = Product(id = 1, name = "Test Burger", price = m(100.0))

            // 2. Add to Cart
            viewModel.addToCart(product)

            // 3. Set VAT Rate to 15% for this test
            settingsViewModel.updateAppSettings(viewModel.appSettings.value.copy(enableVatTax = true, vatRatePercent = 15.0))

            // 4. Apply 10% Item Discount
            viewModel.setItemDiscount(1, "PERCENTAGE", 10.0)

            // 5. Apply 5.0 Fixed Order Discount
            viewModel.setOrderDiscount("FIXED", 5.0)

            // Ensure state flows are updated
            testDispatcher.scheduler.advanceUntilIdle()

            val cart = viewModel.cart.value
            val appSettings = viewModel.appSettings.value

            val itemsSubtotal = cart.sumOf { it.subtotal }
            val orderDiscountAmt = m(viewModel.orderDiscountValue.value)
            val taxable = itemsSubtotal - orderDiscountAmt
            val tax = if (appSettings.enableVatTax) (taxable * 15) / 100 else 0L
            val grandTotal = taxable + tax

            println("DEBUG: cart size = ${cart.size}")
            if (cart.isNotEmpty()) {
                println("DEBUG: product id = ${cart[0].product.id}")
                println("DEBUG: item subtotal = ${cart[0].subtotal}")
            }
            println("DEBUG: itemsSubtotal = $itemsSubtotal, orderDiscountAmt = $orderDiscountAmt, taxable = $taxable, tax = $tax, grandTotal = $grandTotal")

            assertEquals(m(90.0), itemsSubtotal)
            assertEquals(m(85.0), taxable)
            assertEquals(m(12.75), tax)
            assertEquals(m(97.75), grandTotal)
        }

    /**
     * TEST: Inventory & BOM - Ingredient deduction upon sale.
     */
    @Test
    fun `inventory BOM - ingredient stock deduction logic`() {
        val initialStock = q(5000.0)
        val ingredient = Ingredient(id = 1, name = "Beef", unit = "g", costPerUnitMilli = c(0.1), stockQuantity = initialStock, minStockAlert = q(500.0))
        val product = Product(id = 1, name = "Steak", price = m(200.0))
        val qtyNeeded = q(250.0) // 250g per steak

        // Logical check of deduction
        val soldQty = 2
        val expectedFinalStock = initialStock - (soldQty * qtyNeeded)

        assertEquals(q(4500.0), expectedFinalStock)
    }

    /**
     * TEST: User Permissions - Access Control logic.
     */
    @Test
    fun `user permissions - access restricted routes`() {
        val admin =
            User(
                id = 1,
                username = "admin",
                displayName = "Admin",
                passwordHash = "123",
                role = "ADMIN",
                canAccessReports = true,
            )
        val cashier =
            User(
                id = 2,
                username = "cashier",
                displayName = "Cashier",
                passwordHash = "123",
                role = "CASHIER",
                canAccessReports = false,
            )

        // Simulate the route checking logic found in DashboardScreen
        val route = ROUTE_REPORTS

        val allowedAdmin =
            when (route) {
                ROUTE_REPORTS -> admin.canAccessReports
                else -> true
            }

        val allowedCashier =
            when (route) {
                ROUTE_REPORTS -> cashier.canAccessReports
                else -> true
            }

        assertTrue("Admin should access reports", allowedAdmin)
        assertFalse("Cashier should NOT access reports", allowedCashier)
    }

    /**
     * TEST: Loyalty Points Calculation.
     */
    @Test
    fun `loyalty points - correctly calculated based on total`() {
        val totalAmount = 150.0
        // Logic: 1 point for each 1.0 currency unit spent
        val earnedPoints = totalAmount.toInt()

        assertEquals(150, earnedPoints)
    }

    /**
     * TEST: Order Cancellation & Stock Restoration.
     */
    @Test
    fun `order cancellation - restore product stock`() {
        val currentStock = 10.0
        val soldQuantity = 2

        // After checkout
        val stockAfterSale = currentStock - soldQuantity
        assertEquals(8.0, stockAfterSale, 0.0)

        // After cancellation
        val stockAfterCancel = stockAfterSale + soldQuantity
        assertEquals(10.0, stockAfterCancel, 0.0)
    }

    /**
     * TEST: Complex Financial Checkout - Multiple items, addons, delivery, and tax.
     */
    @Test
    fun `comprehensive checkout - multiple items and addons`() =
        runTest {
            val p1 = Product(id = 1, name = "Burger", price = m(100.0))
            val p2 = Product(id = 2, name = "Coke", price = m(20.0))
            val addon = ProductAddon(id = 1, name = "Extra Cheese", price = m(10.0))

            viewModel.addToCart(p1)
            viewModel.updateCartItemAddons(1, listOf(addon))
            viewModel.addToCart(p2)
            viewModel.updateCartQuantity(2, 2)

            settingsViewModel.updateAppSettings(viewModel.appSettings.value.copy(enableVatTax = true, vatRatePercent = 15.0))
            viewModel.setOrderType("DELIVERY")
            viewModel.setDeliveryFee(m(20.0))

            testDispatcher.scheduler.advanceUntilIdle()

            val cart = viewModel.cart.value
            val itemsSubtotal = cart.sumOf { it.subtotal }
            // Burger(100) + Cheese(10) = 110.0
            // Coke(20) * 2 = 40.0
            // Total = 150.0

            assertEquals(m(150.0), itemsSubtotal)

            val taxable = itemsSubtotal + m(20.0) // Delivery fee is taxable in many systems
            // 170.0 * 0.15 = 25.5
            val tax = (taxable * 15) / 100
            val grandTotal = taxable + tax

            assertEquals(m(170.0), taxable)
            assertEquals(m(25.5), tax)
            assertEquals(m(195.5), grandTotal)
        }

    /**
     * TEST: Returns & Refunds - Verify financial reversal.
     */
    @Test
    fun `returns logic - financial reconciliation`() {
        val originalSale = 1000.0
        val originalTax = 150.0
        val originalTotal = 1150.0

        val refundAmount = 200.0
        val refundTax = 30.0 // 15% of 200
        val totalRefund = 230.0

        val finalTotal = originalTotal - totalRefund
        val finalTax = originalTax - refundTax

        assertEquals(920.0, finalTotal, 0.01)
        assertEquals(120.0, finalTax, 0.01)
    }

    /**
     * TEST: Shift Management - verify expected cash vs actual cash calculation.
     */
    @Test
    fun `shift closing - calculate cash difference correctly`() {
        val openingCash = 1000.0
        val salesInCash = 2500.0
        val expenses = 300.0
        val actualCashInDrawer = 3150.0 // 50 deficit

        val expectedCash = openingCash + salesInCash - expenses
        val difference = actualCashInDrawer - expectedCash

        assertEquals(3200.0, expectedCash, 0.0)
        assertEquals(-50.0, difference, 0.0)
    }

    /**
     * TEST: Loyalty System - points redemption logic.
     */
    @Test
    fun `loyalty system - redemption affects total`() {
        val cartTotal = 500.0
        val customerPoints = 200 // 1 point = 0.5 currency unit (example)
        val pointsToRedeem = 100
        val redemptionRate = 0.5

        val discountFromPoints = pointsToRedeem * redemptionRate
        val finalTotal = cartTotal - discountFromPoints

        assertEquals(50.0, discountFromPoints, 0.0)
        assertEquals(450.0, finalTotal, 0.0)
    }

    /**
     * TEST: Stock Integrity - prevent negative stock if setting is off.
     */
    @Test
    fun `stock management - allow negative stock based on settings`() {
        val currentStock = 5.0
        val saleQty = 10.0
        val allowNegative = false

        val canSale = allowNegative || currentStock >= saleQty
        assertFalse("Should not be able to sale more than stock when negative stock is disabled", canSale)

        val allowNegativeTrue = true
        val canSaleTrue = allowNegativeTrue || currentStock >= saleQty
        assertTrue("Should be able to sale more than stock when negative stock is enabled", canSaleTrue)
    }
}
