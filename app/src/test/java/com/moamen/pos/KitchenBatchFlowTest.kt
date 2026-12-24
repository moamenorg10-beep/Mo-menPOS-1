package com.moamen.pos

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.moamen.pos.data.model.AuditAction
import com.moamen.pos.data.model.CartItem
import com.moamen.pos.data.model.HeldInvoice
import com.moamen.pos.data.model.KitchenItemStatus
import com.moamen.pos.data.model.User
import com.moamen.pos.data.repository.LookupRepository
import com.moamen.pos.data.repository.PosRepository
import com.moamen.pos.domain.kitchen.KitchenBatches
import com.moamen.pos.ui.viewmodel.CartOperations
import com.moamen.pos.ui.viewmodel.CartState
import com.moamen.pos.ui.viewmodel.PermissionGate
import com.moamen.pos.util.AppSettings
import com.moamen.pos.util.PrinterSettings
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * المرحلة 5: الإرسال للمطبخ بدفعات على قاعدة حقيقية. الحقول بتتحفظ مع الطلب المعلّق والمدفوع،
 * الإرسال والتعليق ما بيخصموش مخزون، الصنف الملغي ما بيدخلش الفاتورة، والإلغاء بصلاحية وسبب وتدقيق.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class KitchenBatchFlowTest : StockTestBase() {
    private fun admin() = User(username = "admin", displayName = "admin", passwordHash = "x")

    private fun cartOps(
        state: CartState,
        enabled: Boolean = true,
        user: User? = admin(),
    ): CartOperations =
        CartOperations(
            scope = CoroutineScope(Dispatchers.Unconfined),
            repository = PosRepository(dao),
            lookups = LookupRepository(dao),
            permissions = PermissionGate { user },
            context = ApplicationProvider.getApplicationContext<Context>(),
            state = state,
            appSettings = { AppSettings(enableKitchenBatches = enabled) },
            features = testFeatures { AppSettings(enableKitchenBatches = enabled) },
            heldInvoices = { emptyList() },
            allProductAddons = { emptyList() },
            receiptSettings = { PrinterSettings() },
            currentUserId = { null },
        )

    private suspend fun stock(productId: Long): Long {
        val product = dao.getProductById(productId) ?: error("missing product")
        return dao.getStockItemById(product.stockItemId ?: error("no stock item"))?.stockQuantity ?: 0L
    }

    @Test
    fun heldInvoice_roundTripsKitchenFields_andDoesNotTouchStock() =
        runBlocking {
            val tea = newSimpleProduct("شاي", 10.0)
            val cake = newSimpleProduct("كيك", 10.0)
            val sent =
                KitchenBatches.stampPending(
                    listOf(CartItem(product = tea, quantity = q(2.0)), CartItem(product = cake, quantity = q(1.0))),
                    batch = 1,
                    now = 100L,
                )
            val cart =
                KitchenBatches.cancelSent(
                    sent,
                    sent.first { it.product.id == cake.id }.lineId,
                    200L,
                )!! + CartItem(product = tea, quantity = q(1.0))

            val state = CartState()
            val ops = cartOps(state)
            val rows = ops.heldItemsFrom(cart)
            val id = dao.insertHeldInvoiceWithItemsIfTableFree(HeldInvoice(referenceNote = "x", tableNumber = "4"), rows)
            assertTrue(id > 0)

            val back = dao.getHeldInvoiceItems(id)
            assertEquals(listOf(1, 1, 0), back.map { it.kitchenBatch })
            assertEquals(listOf(100L, 100L, null), back.map { it.kitchenSentAt })
            assertEquals(listOf(null, 200L, null), back.map { it.kitchenCancelledAt })
            assertEquals(KitchenItemStatus.NEW, back[0].kitchenStatus)
            // التعليق مش بيع: المخزون زي ما هو
            assertEquals(q(10.0), stock(tea.id))
            assertEquals(q(10.0), stock(cake.id))
        }

    @Test
    fun checkout_keepsBatches_excludesCancelled_andDeductsStockOnlyAtPayment() =
        runBlocking {
            val tea = newSimpleProduct("شاي", 10.0)
            val cake = newSimpleProduct("كيك", 10.0)
            val first =
                KitchenBatches.stampPending(
                    listOf(CartItem(product = tea, quantity = q(2.0)), CartItem(product = cake, quantity = q(5.0))),
                    batch = 1,
                    now = 100L,
                )
            assertEquals(q(10.0), stock(tea.id)) // بعد الإرسال لسه مفيش خصم
            val cancelled = KitchenBatches.cancelSent(first, first.first { it.product.id == cake.id }.lineId, 150L)!!
            val withAddition = cancelled + CartItem(product = tea, quantity = q(1.0))
            val finalCart = KitchenBatches.stampPending(KitchenBatches.activeLines(withAddition), batch = 2, now = 200L)

            val orderId = PosRepository(dao).checkoutPaid(finalCart)
            assertTrue(orderId > 0)
            val items = dao.getOrderItemsForOrderSync(orderId)
            assertEquals(2, items.size) // الكيك الملغي ما دخلش الفاتورة
            assertEquals(listOf(1, 2), items.map { it.kitchenBatch })
            assertEquals(listOf(100L, 200L), items.map { it.kitchenSentAt })
            assertTrue(items.all { it.kitchenCancelledAt == null })
            assertEquals(q(7.0), stock(tea.id)) // 2 + 1 اتخصموا عند الدفع
            assertEquals(q(10.0), stock(cake.id)) // الملغي ما اتخصمش
        }

    @Test
    fun cancelSentItem_requiresReturnsPermissionAndReason_thenAuditsAndKeepsLine() =
        runBlocking {
            val tea = newSimpleProduct("شاي", 10.0)
            val state = CartState()
            state.cart.value = KitchenBatches.stampPending(listOf(CartItem(product = tea, quantity = q(2.0))), 1, 100L)

            suspend fun cancel(
                ops: CartOperations,
                reason: String,
            ): Pair<Boolean, String> {
                val done = CompletableDeferred<Pair<Boolean, String>>()
                ops.kitchen.cancelSentItem(
                    state.cart.value
                        .single()
                        .lineId,
                    reason,
                ) { ok, msg -> done.complete(ok to msg) }
                return withTimeout(10_000) { done.await() }
            }

            // من غير مستخدم (من غير صلاحية): مفيش تغيير ولا تدقيق
            assertFalse(cancel(cartOps(state, user = null), "غلط").first)
            // سبب فاضي
            assertFalse(cancel(cartOps(state), "  ").first)
            // الميزة مقفولة
            assertFalse(cancel(cartOps(state, enabled = false), "غلط").first)
            assertNull(state.cart.value[0].kitchenCancelledAt)
            assertEquals(0, count("audit_log"))

            val result = cancel(cartOps(state), "الزبون غيّر رأيه")
            assertTrue(result.first)
            assertEquals(1, state.cart.value.size) // بيفضل ظاهر
            assertTrue(state.cart.value[0].isCancelled)
            assertEquals(0L, state.cart.value[0].subtotal)
            assertEquals(1, dao.getAuditLogByAction(AuditAction.KITCHEN_ITEM_CANCEL).size)
            assertEquals(q(10.0), stock(tea.id))
        }

    @Test
    fun sendToKitchen_isBlockedWhenDisabled_orNothingPending_orPrinterUnavailable() =
        runBlocking {
            val tea = newSimpleProduct("شاي", 10.0)
            val state = CartState()
            state.cart.value = listOf(CartItem(product = tea, quantity = q(1.0)))

            suspend fun send(ops: CartOperations): Pair<Boolean, String> {
                val done = CompletableDeferred<Pair<Boolean, String>>()
                ops.kitchen.sendToKitchen { ok, msg -> done.complete(ok to msg) }
                return withTimeout(10_000) { done.await() }
            }

            assertFalse(send(cartOps(state, enabled = false)).first)
            assertFalse(send(cartOps(state, user = null)).first)
            // مفيش طابعة (الافتراضي NONE): الدفعة ما بتتحسبش اتبعتت والسطر يفضل معلّق
            assertFalse(send(cartOps(state)).first)
            assertEquals(0, state.cart.value[0].kitchenBatch)
            assertTrue(KitchenBatches.hasPending(state.cart.value))

            state.cart.value = emptyList()
            assertFalse(send(cartOps(state)).first)
        }
}
