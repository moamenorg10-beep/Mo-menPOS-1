package com.moamen.pos

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.moamen.pos.data.AppDatabase
import com.moamen.pos.data.model.Category
import com.moamen.pos.data.model.Product
import com.moamen.pos.ui.viewmodel.PosViewModel
import com.moamen.pos.util.AppSettings
import com.moamen.pos.util.AppSettingsManager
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** مسح ملصق الميزان (المرحلة 5د) مع قاعدة بيانات حقيقية: الإضافة بالكمية، والسعر، والرفض، وأولوية الباركود العادي. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ScaleBarcodeScanTest {
    private lateinit var context: Context
    private var vmDb: AppDatabase? = null
    private var viewModel: PosViewModel? = null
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

    private fun start(settings: AppSettings) {
        AppSettingsManager.saveSettings(context, settings)
        val viewModels = TestViewModels(context)
        viewModel = viewModels.pos()
        vmDb = AppDatabase.getDatabaseSync(context)
    }

    private fun <T> db(block: suspend () -> T): T = runBlocking { block() }

    private fun waitUntil(condition: () -> Boolean): Boolean {
        val end = System.currentTimeMillis() + 5000
        while (System.currentTimeMillis() < end) {
            testDispatcher.scheduler.advanceUntilIdle()
            if (condition()) return true
            Thread.sleep(25)
        }
        testDispatcher.scheduler.advanceUntilIdle()
        return condition()
    }

    // رقم الفحص EAN-13 بصيغة مستقلة عن التنفيذ: من اليمين الخانة الأولى بوزن 3 ثم 1
    private fun withCheck(body12: String): String {
        val sum = body12.reversed().mapIndexed { i, c -> (c - '0') * (if (i % 2 == 0) 3 else 1) }.sum()
        return body12 + ((10 - sum % 10) % 10)
    }

    private fun addProduct(
        plu: String?,
        decimals: Boolean = true,
        barcode: String? = null,
    ): Product {
        val dao = vmDb!!.posDao()
        val categoryId = db { dao.insertCategory(Category(name = "Weighed", allowDecimalQty = decimals)) }
        val product = Product(name = "Tomatoes", price = 5000L, barcode = barcode, categoryId = categoryId, scalePlu = plu)
        val id = db { dao.insertProductNew(product) }
        return product.copy(id = id)
    }

    private fun scan(code: String): Pair<Boolean, String>? {
        var result: Pair<Boolean, String>? = null
        viewModel!!.onBarcodeScanned(code) { ok, message -> result = ok to message }
        waitUntil { result != null }
        return result
    }

    private fun scaleOn(price: Boolean = false): AppSettings {
        val base = AppSettings(enableWeightSales = true, enableScaleBarcode = true)
        return base.copy(scaleBarcodeCarriesPrice = price)
    }

    @Test
    fun aWeightLabelAddsTheProductWithItsWeight() {
        start(scaleOn())
        addProduct(plu = "123")
        val result = scan(withCheck("210012301250"))
        assertNotNull(result)
        assertTrue(result!!.second, result.first)
        assertEquals(
            1250L,
            viewModel!!
                .cart.value
                .single()
                .quantity,
        )
    }

    @Test
    fun aPriceLabelDividesThePriceByTheProductPrice() {
        start(scaleOn(price = true))
        addProduct(plu = "123")
        val result = scan(withCheck("210012301500"))
        assertTrue(result!!.second, result.first)
        // 1500 قرش على سعر 5000 للوحدة = 0.300
        assertEquals(
            300L,
            viewModel!!
                .cart.value
                .single()
                .quantity,
        )
    }

    @Test
    fun theLabelIsIgnoredWhenTheModuleIsOff() {
        start(AppSettings(enableWeightSales = true, enableScaleBarcode = false))
        addProduct(plu = "123")
        val result = scan(withCheck("210012301250"))
        assertFalse(result!!.first)
        assertTrue(viewModel!!.cart.value.isEmpty())
    }

    @Test
    fun aDamagedLabelIsRejectedAndNothingIsAdded() {
        start(scaleOn())
        addProduct(plu = "123")
        val good = withCheck("210012301250")
        val damaged = good.dropLast(1) + ((good.last() - '0' + 1) % 10)
        val result = scan(damaged)
        assertFalse(result!!.first)
        assertTrue(viewModel!!.cart.value.isEmpty())
    }

    @Test
    fun anUnknownProductCodeIsRejected() {
        start(scaleOn())
        addProduct(plu = "123")
        val result = scan(withCheck("210099901250"))
        assertFalse(result!!.first)
        assertTrue(viewModel!!.cart.value.isEmpty())
    }

    @Test
    fun aFractionalWeightIsRefusedForAProductSoldByThePiece() {
        start(scaleOn())
        addProduct(plu = "123", decimals = false)
        val result = scan(withCheck("210012301250"))
        assertFalse(result!!.first)
        assertTrue(viewModel!!.cart.value.isEmpty())
    }

    @Test
    fun theStoredBarcodeWinsOverTheScaleInterpretation() {
        start(scaleOn())
        val code = withCheck("210012301250")
        addProduct(plu = null, barcode = code)
        val result = scan(code)
        assertTrue(result!!.second, result.first)
        assertEquals(
            1000L,
            viewModel!!
                .cart.value
                .single()
                .quantity,
        )
    }

    @Test
    fun aConfiguredFormatIsHonouredAndTheOldFormatIsNoLongerALabel() {
        start(scaleOn().copy(scaleBarcodePrefixFrom = 30, scaleBarcodePrefixTo = 39, scaleBarcodePluDigits = 6))
        addProduct(plu = "123456")
        val result = scan(withCheck("311234561250"))
        assertTrue(result!!.second, result.first)
        assertEquals(
            1250L,
            viewModel!!
                .cart.value
                .single()
                .quantity,
        )
        val old = scan(withCheck("210012301250"))
        assertFalse(old!!.first)
        assertEquals(1, viewModel!!.cart.value.size)
    }

    @Test
    fun aScalePluCountsOnlyOtherActiveProducts() {
        start(scaleOn())
        val first = addProduct(plu = "123")
        val dao = vmDb!!.posDao()
        assertEquals(0, db { dao.countOtherProductsWithScalePlu("123", first.id) })
        assertEquals(1, db { dao.countOtherProductsWithScalePlu("123", 0L) })
        assertEquals(0, db { dao.countOtherProductsWithScalePlu("999", 0L) })
    }
}
