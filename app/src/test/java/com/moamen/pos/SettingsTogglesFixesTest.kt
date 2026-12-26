package com.moamen.pos

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.moamen.pos.data.AppDatabase
import com.moamen.pos.data.model.DiscountType
import com.moamen.pos.data.model.Shift
import com.moamen.pos.data.model.User
import com.moamen.pos.ui.viewmodel.PosViewModel
import com.moamen.pos.ui.viewmodel.SessionViewModel
import com.moamen.pos.ui.viewmodel.SettingsViewModel
import com.moamen.pos.ui.viewmodel.ShiftsViewModel
import com.moamen.pos.util.AppSettings
import com.moamen.pos.util.AppSettingsManager
import com.moamen.pos.util.PasswordHasher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * إصلاحات الإعدادات العامة: حفظ المفاتيح، رفض غير المدير بنتيجة صريحة، اسم الكاشير والوضع الداكن لغير المدير،
 * العهدة الافتتاحية الإلزامية، والخصم اليدوي المعطّل.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SettingsTogglesFixesTest {
    private lateinit var context: Context
    private var vmDb: AppDatabase? = null
    private var viewModel: PosViewModel? = null
    private var sessionViewModel: SessionViewModel? = null
    private var settingsViewModel: SettingsViewModel? = null
    private var shiftsViewModel: ShiftsViewModel? = null
    private val testDispatcher = StandardTestDispatcher()

    private fun clearAppDatabaseSingleton() {
        val field = AppDatabase::class.java.getDeclaredField("INSTANCE")
        field.isAccessible = true
        field.set(null, null)
    }

    @Before
    fun setup() {
        clearAppDatabaseSingleton()
        context = ApplicationProvider.getApplicationContext()
        AppSettingsManager.clearAll(context)
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        TestViewModels.cancelPosViewModels()
        Dispatchers.resetMain()
        vmDb?.close()
        clearAppDatabaseSingleton()
        AppSettingsManager.clearAll(context)
    }

    private fun startViewModel() {
        val viewModels = TestViewModels(context)
        viewModel = viewModels.pos()
        sessionViewModel = viewModels.sessionVm()
        settingsViewModel = viewModels.settingsVm()
        shiftsViewModel = viewModels.shifts()
        vmDb = AppDatabase.getDatabaseSync(context)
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

    private fun loginCashier(
        displayName: String = "كاشير الاختبار",
        canShifts: Boolean = true,
        canPos: Boolean = true,
    ) {
        db {
            vmDb!!.posDao().insertUser(
                User(
                    id = 10,
                    username = "cashier_x",
                    displayName = displayName,
                    passwordHash = PasswordHasher.hash("Pass1234"),
                    role = "CASHIER",
                    canAccessShifts = canShifts,
                    canAccessPos = canPos,
                    isActive = true,
                ),
            )
        }
        sessionViewModel!!.login("cashier_x", "Pass1234") {}
        assertTrue("تسجيل الدخول لم يكتمل: الاختبار غير صالح", waitUntil { viewModel!!.currentUser.value != null })
    }

    // ---------------- الحفظ والقراءة ----------------

    @Test
    fun newlyExposedTogglesRoundTripThroughPreferences() {
        val custom =
            AppSettings(
                blockExpiredSales = true,
                enableUnitConversion = false,
                enablePurchaseUnitConversion = false,
                requireOpeningCash = true,
                showFoodCostAndMargins = false,
                enableRecipes = false,
                enableBatchTracking = false,
                enableWeightSales = false,
            )
        AppSettingsManager.saveSettings(context, custom)
        val loaded = AppSettingsManager.getSettings(context)

        assertTrue(loaded.blockExpiredSales)
        assertFalse(loaded.enableUnitConversion)
        assertFalse(loaded.enablePurchaseUnitConversion)
        assertTrue(loaded.requireOpeningCash)
        assertFalse(loaded.showFoodCostAndMargins)
        assertFalse(loaded.enableRecipes)
        assertFalse(loaded.enableBatchTracking)
        assertFalse(loaded.enableWeightSales)
    }

    @Test
    fun openingCashIsNotRequiredByDefault() {
        assertFalse(AppSettings().requireOpeningCash)
        assertFalse(AppSettingsManager.getSettings(context).requireOpeningCash)
    }

    // ---------------- غير المدير ----------------

    @Test
    fun nonAdminUpdateAppSettingsIsRejectedWithExplicitResult() {
        startViewModel()
        loginCashier()
        val before = viewModel!!.appSettings.value.storeName

        val accepted = settingsViewModel!!.updateAppSettings(viewModel!!.appSettings.value.copy(storeName = "HACKED"))

        assertFalse(accepted)
        assertEquals(before, viewModel!!.appSettings.value.storeName)
    }

    @Test
    fun cashierLoginUpdatesCurrentCashierName() {
        startViewModel()
        loginCashier(displayName = "أحمد الكاشير")

        assertEquals("أحمد الكاشير", viewModel!!.appSettings.value.currentCashierName)
        pumpFor(300)
        assertEquals("أحمد الكاشير", AppSettingsManager.getSettings(context).currentCashierName)
    }

    @Test
    fun cashierCanToggleDarkMode() {
        startViewModel()
        loginCashier()
        assertFalse(viewModel!!.appSettings.value.isDarkMode)

        settingsViewModel!!.toggleDarkMode()

        assertTrue(viewModel!!.appSettings.value.isDarkMode)
    }

    // ---------------- العهدة الافتتاحية ----------------

    @Test
    fun startShiftWithZeroCashIsRejectedWhenOpeningCashRequired() {
        AppSettingsManager.saveSettings(context, AppSettings(requireOpeningCash = true))
        startViewModel()
        loginCashier()
        var shift: Shift? = null
        var message: String? = null

        shiftsViewModel!!.startShift(0L, "كاشير", "") { s, e ->
            shift = s
            message = e
        }
        pumpFor(600)

        assertNull(shift)
        assertNotNull(message)
        assertNull(db { vmDb!!.posDao().getActiveShiftSync() })
    }

    @Test
    fun startShiftWithZeroCashIsAllowedByDefault() {
        startViewModel()
        loginCashier()
        var shift: Shift? = null

        shiftsViewModel!!.startShift(0L, "كاشير", "") { s, _ -> shift = s }

        assertTrue("الوردية لم تُفتح بعهدة صفر رغم أن الإعداد معطّل", waitUntil { shift != null })
    }

    // ---------------- الخصم اليدوي ----------------

    @Test
    fun manualDiscountIsIgnoredWhenDisabled() {
        AppSettingsManager.saveSettings(context, AppSettings(enableManualDiscount = false))
        startViewModel()

        viewModel!!.setOrderDiscount(DiscountType.PERCENTAGE, 10.0)

        assertEquals(DiscountType.NONE, viewModel!!.orderDiscountType.value)
        assertEquals(0.0, viewModel!!.orderDiscountValue.value, 0.0)
    }

    @Test
    fun manualDiscountWorksWhenEnabled() {
        startViewModel()
        loginCashier()

        viewModel!!.setOrderDiscount(DiscountType.PERCENTAGE, 10.0)

        assertEquals(DiscountType.PERCENTAGE, viewModel!!.orderDiscountType.value)
        assertEquals(10.0, viewModel!!.orderDiscountValue.value, 0.0)
    }
}
