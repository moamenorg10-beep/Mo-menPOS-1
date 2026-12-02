package com.moamen.pos

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.moamen.pos.data.model.CartItem
import com.moamen.pos.data.model.DiscountType
import com.moamen.pos.data.model.KitchenItemStatus
import com.moamen.pos.data.model.OrderType
import com.moamen.pos.data.model.Product
import com.moamen.pos.data.repository.LookupRepository
import com.moamen.pos.data.repository.PosRepository
import com.moamen.pos.ui.viewmodel.CartDraftSync
import com.moamen.pos.ui.viewmodel.CartOperations
import com.moamen.pos.ui.viewmodel.CartState
import com.moamen.pos.ui.viewmodel.PermissionGate
import com.moamen.pos.util.AppDispatchers
import com.moamen.pos.util.AppSettings
import com.moamen.pos.util.CartDraft
import com.moamen.pos.util.CartDrafts
import com.moamen.pos.util.DispatcherProvider
import com.moamen.pos.util.StandardDispatcherProvider
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * الحفظ التلقائي للسلة: الطلب اللي اتبعت للمطبخ بيرجع بعد قفل التطبيق (إعادة بناء `CartOperations` على نفس مخزن
 * المسودة بتحاكي تشغيل جديد)، والسلة الفاضية أو تعديل فاتورة محفوظة بيمسحوا المسودة، وزر `enableCartDraft` بيقفل كل ده.
 *
 * الاختبارات حتمية: الزمن افتراضي (`runTest` + `advanceTimeBy`) ومزوّد الـdispatchers بيتبدّل بـdispatcher اختباري،
 * وانتهاء الاسترجاع بيتستنى بـ[CartDraftSync.awaitRestored] بدل الـpolling والانتظار الفعلي.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class CartDraftSyncTest : StockTestBase() {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val store = InMemoryCartDraftStore()
    private val testDispatcher = StandardTestDispatcher()
    private val enabled = AppSettings(enableCartDraft = true)

    @Before
    fun useTestDispatchers() {
        AppDispatchers.provider =
            object : DispatcherProvider {
                override val io: CoroutineDispatcher = testDispatcher
                override val default: CoroutineDispatcher = testDispatcher
                override val main: CoroutineDispatcher = testDispatcher
            }
    }

    @After
    fun cleanUp() {
        AppDispatchers.provider = StandardDispatcherProvider
    }

    private fun startApp(
        state: CartState,
        scope: CoroutineScope,
        settings: AppSettings = enabled,
    ): CartDraftSync =
        CartOperations(
            scope = scope,
            repository = PosRepository(dao),
            lookups = LookupRepository(dao),
            permissions = PermissionGate { null },
            context = context,
            state = state,
            appSettings = { settings },
            features = testFeatures { settings },
            heldInvoices = { emptyList() },
            allProductAddons = { emptyList() },
        ).startDraftSync(store, SAVE_DELAY_MS)

    /** يعدّي زمن تأخير الحفظ الافتراضي كله (من غير انتظار فعلي) ويشغّل اللي استحق. */
    private fun TestScope.letDebounceElapse() {
        runCurrent()
        advanceTimeBy(SAVE_DELAY_MS)
        runCurrent()
    }

    @Test
    fun sentOrder_survivesAppRestart() =
        runTest(testDispatcher) {
            val tea = newSimpleProduct("شاي", 10.0)
            val state = CartState()
            val oldProcess = CoroutineScope(testDispatcher + SupervisorJob())
            startApp(state, oldProcess).awaitRestored()
            state.cart.value =
                listOf(
                    CartItem(
                        product = tea,
                        quantity = 2000L,
                        kitchenBatch = 1,
                        kitchenStatus = KitchenItemStatus.NEW,
                        kitchenSentAt = 5_000L,
                    ),
                )
            state.tableNumber.value = "5"
            state.orderType.value = OrderType.DINE_IN
            state.draftFlush() // زي الإرسال للمطبخ: حفظ فوري
            assertEquals("5", store.load()?.tableNumber)

            // "قفل التطبيق": العملية القديمة بتتلغي وحالة سلة جديدة فاضية على نفس الملف
            oldProcess.cancel()
            val restarted = CartState()
            startApp(restarted, backgroundScope).awaitRestored()

            val line = restarted.cart.value.single()
            assertEquals(tea.id, line.product.id)
            assertEquals(2000L, line.quantity)
            assertTrue(line.isSent)
            assertEquals(1, line.kitchenBatch)
            assertEquals("5", restarted.tableNumber.value)
        }

    @Test
    fun save_waitsForTheDebounceThenWrites() =
        runTest(testDispatcher) {
            val tea = newSimpleProduct("شاي", 10.0)
            val state = CartState()
            startApp(state, backgroundScope).awaitRestored()
            state.cart.value = listOf(CartItem(product = tea))
            runCurrent()

            advanceTimeBy(SAVE_DELAY_MS - 1)
            runCurrent()
            assertNull(store.load())

            advanceTimeBy(1)
            runCurrent()
            assertNotNull(store.load())
        }

    @Test
    fun flushHook_writesTheDraftWithoutWaitingForTheDebounce() =
        runTest(testDispatcher) {
            val tea = newSimpleProduct("شاي", 10.0)
            val state = CartState()
            startApp(state, backgroundScope).awaitRestored()
            state.cart.value = listOf(CartItem(product = tea))

            state.draftFlush()
            assertEquals(1, store.load()?.lines?.size)
        }

    @Test
    fun clearHook_removesTheDraftImmediately() =
        runTest(testDispatcher) {
            val tea = newSimpleProduct("شاي", 10.0)
            val state = CartState()
            startApp(state, backgroundScope).awaitRestored()
            state.cart.value = listOf(CartItem(product = tea))
            state.draftFlush()
            assertNotNull(store.load())

            // زي الدفع: السلة بتتفرّغ ثم المسح الفوري، من غير انتظار تأخير الحفظ
            state.cart.value = emptyList()
            state.draftClear()
            assertNull(store.load())
        }

    @Test
    fun emptyingTheCart_clearsTheDraft() =
        runTest(testDispatcher) {
            val tea = newSimpleProduct("شاي", 10.0)
            val state = CartState()
            startApp(state, backgroundScope).awaitRestored()
            state.cart.value = listOf(CartItem(product = tea))
            state.draftFlush()
            assertNotNull(store.load())

            state.cart.value = emptyList()
            letDebounceElapse()
            assertNull(store.load())
        }

    @Test
    fun editingASavedOrder_doesNotKeepADraft() =
        runTest(testDispatcher) {
            val tea = newSimpleProduct("شاي", 10.0)
            val state = CartState()
            startApp(state, backgroundScope).awaitRestored()
            state.cart.value = listOf(CartItem(product = tea))
            state.draftFlush()
            assertNotNull(store.load())

            state.editingOrderId.value = 42L
            letDebounceElapse()
            assertNull(store.load())
        }

    @Test
    fun restore_skipsWhenEditingASavedOrder() =
        runTest(testDispatcher) {
            val tea = newSimpleProduct("شاي", 10.0)
            store.save(draftFor(tea))

            val editing = CartState().also { it.editingOrderId.value = 3L }
            startApp(editing, backgroundScope).awaitRestored()
            assertTrue(editing.cart.value.isEmpty())
        }

    @Test
    fun restore_emptyResultClearsStaleDraft() =
        runTest(testDispatcher) {
            val ghost = newSimpleProduct("شاي", 10.0).copy(id = 9999L)
            store.save(draftFor(ghost))

            startApp(CartState(), backgroundScope).awaitRestored()
            assertNull(store.load())
        }

    @Test
    fun disabledSetting_skipsRestoreAndRemovesTheStaleDraft() =
        runTest(testDispatcher) {
            val tea = newSimpleProduct("شاي", 10.0)
            store.save(draftFor(tea))

            val state = CartState()
            startApp(state, backgroundScope, settings = AppSettings()).awaitRestored()
            assertTrue(state.cart.value.isEmpty())
            assertNull(store.load())
        }

    @Test
    fun disabledSetting_neverWritesADraft() =
        runTest(testDispatcher) {
            val tea = newSimpleProduct("شاي", 10.0)
            val state = CartState()
            startApp(state, backgroundScope, settings = AppSettings()).awaitRestored()
            state.cart.value = listOf(CartItem(product = tea))

            state.draftFlush()
            letDebounceElapse()
            assertNull(store.load())
        }

    private fun draftFor(product: Product) =
        CartDraft(
            lines = listOf(CartDrafts.lineOf(CartItem(product = product, quantity = 1000L))),
            orderType = OrderType.DINE_IN,
            deliveryFee = 0L,
            discountType = DiscountType.NONE,
            discountValue = 0.0,
            redeemedPoints = 0,
            customerId = null,
            customerPhone = "",
            customerAddress = "",
            tableNumber = null,
            prepSecondsOverride = null,
            savedAt = 1L,
        )

    private companion object {
        const val SAVE_DELAY_MS = 250L
    }
}
