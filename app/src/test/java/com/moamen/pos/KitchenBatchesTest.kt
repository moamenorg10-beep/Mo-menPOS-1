package com.moamen.pos

import com.moamen.pos.data.model.CartItem
import com.moamen.pos.data.model.KitchenItemStatus
import com.moamen.pos.data.model.Product
import com.moamen.pos.domain.kitchen.KitchenBatches
import com.moamen.pos.util.Money
import com.moamen.pos.util.Qty
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** المرحلة 5: منطق الدفعات نقياً: المعلّق، ترقيم الدفعة، الختم، الإلغاء بعد الإرسال، وحساب الإجمالي. */
class KitchenBatchesTest {
    private fun product(id: Long) = Product(id = id, name = "صنف$id", price = Money.fromPounds(20.0))

    private fun line(
        productId: Long,
        qty: Double = 1.0,
    ) = CartItem(product = product(productId), quantity = Qty.fromDouble(qty))

    @Test
    fun emptyCart_hasNoPending_andFirstBatchIsOne() {
        assertFalse(KitchenBatches.hasPending(emptyList()))
        assertEquals(1, KitchenBatches.nextBatch(emptyList()))
        assertEquals(0, KitchenBatches.lastBatch(emptyList()))
    }

    @Test
    fun stampPending_stampsOnlyPendingLines_andKeepsQuantityAndTotals() {
        val cart = listOf(line(1, 2.0), line(2))
        val first = KitchenBatches.stampPending(cart, batch = 1, now = 1_000L)
        assertTrue(first.all { it.kitchenBatch == 1 && it.kitchenSentAt == 1_000L && it.kitchenStatus == KitchenItemStatus.NEW })
        assertEquals(cart.sumOf { it.subtotal }, first.sumOf { it.subtotal })
        assertEquals(cart.map { it.quantity }, first.map { it.quantity })
        assertFalse(KitchenBatches.hasPending(first))
        assertEquals(2, KitchenBatches.nextBatch(first))

        // إضافة جديدة بعد الإرسال: بتتختم بالدفعة التانية والدفعة الأولى ما بتتغيّرش
        val second = KitchenBatches.stampPending(first + line(3), batch = 2, now = 2_000L)
        assertEquals(listOf(1, 1, 2), second.map { it.kitchenBatch })
        assertEquals(listOf(1_000L, 1_000L, 2_000L), second.map { it.kitchenSentAt })
        assertTrue(KitchenBatches.isAddition(2))
        assertFalse(KitchenBatches.isAddition(1))
    }

    @Test
    fun stampPending_withSnapshot_skipsLinesChangedWhilePrinting() {
        val snapshot = listOf(line(1, 1.0), line(2, 1.0))
        val current = listOf(snapshot[0], snapshot[1].copy(quantity = line(2, 3.0).quantity)) // الكمية زادت وقت الطباعة
        val stamped = KitchenBatches.stampPending(current, batch = 1, now = 5L, only = snapshot)
        assertEquals(1, stamped[0].kitchenBatch)
        assertEquals(0, stamped[1].kitchenBatch)
        assertTrue(KitchenBatches.hasPending(stamped))
    }

    @Test
    fun cancelSent_marksLineCancelled_keepsItVisible_andZeroesItsTotals() {
        val sent = KitchenBatches.stampPending(listOf(line(1, 2.0), line(2)), batch = 1, now = 10L)
        val before = sent.sumOf { it.subtotal }
        val cancelled = KitchenBatches.cancelSent(sent, sent[0].lineId, now = 20L)
        assertNotNull(cancelled)
        assertEquals(2, cancelled!!.size)
        assertEquals(20L, cancelled[0].kitchenCancelledAt)
        assertTrue(cancelled[0].isCancelled)
        assertEquals(0L, cancelled[0].subtotal)
        assertEquals(0L, cancelled[0].itemDiscountAmount)
        assertEquals(before - sent[0].subtotal, cancelled.sumOf { it.subtotal })
        assertEquals(1, KitchenBatches.activeLines(cancelled).size)
    }

    @Test
    fun cancelSent_rejectsUnsentMissingAndAlreadyCancelledLines() {
        val cart = listOf(line(1))
        val id = cart.single().lineId
        assertNull(KitchenBatches.cancelSent(cart, id, now = 1L)) // لسه ما اتبعتش
        val sent = KitchenBatches.stampPending(cart, batch = 1, now = 1L)
        assertNull(KitchenBatches.cancelSent(sent, "missing", now = 2L)) // سطر تاني
        val once = KitchenBatches.cancelSent(sent, id, now = 2L)
        assertNotNull(once)
        assertNull(KitchenBatches.cancelSent(once!!, id, now = 3L)) // اتلغى قبل كده
    }

    @Test
    fun hasActiveSent_ignoresCancelledAndPendingLines() {
        val sent = KitchenBatches.stampPending(listOf(line(1)), batch = 1, now = 1L)
        assertTrue(KitchenBatches.hasActiveSent(sent))
        assertFalse(KitchenBatches.hasActiveSent(listOf(line(1))))
        val cancelled = KitchenBatches.cancelSent(sent, sent.single().lineId, 2L)!!
        assertFalse(KitchenBatches.hasActiveSent(cancelled))
        assertFalse(KitchenBatches.hasPending(cancelled))
    }

    @Test
    fun cancelledLine_isNotPending_evenWithPositiveQuantity() {
        val cancelled = line(1).copy(kitchenCancelledAt = 5L)
        assertFalse(KitchenBatches.isPending(cancelled))
        assertEquals(0, KitchenBatches.pending(listOf(cancelled)).size)
    }

    @Test
    fun twoLinesOfSameProduct_areCancelledAndStampedIndependently() {
        val cart = listOf(line(1), line(1))
        val sent = KitchenBatches.stampPending(cart, batch = 1, now = 1L, only = listOf(cart[1]))
        assertEquals(listOf(0, 1), sent.map { it.kitchenBatch })

        val both = KitchenBatches.stampPending(cart, batch = 1, now = 1L)
        val cancelled = KitchenBatches.cancelSent(both, both[1].lineId, now = 2L)!!
        assertEquals(listOf(false, true), cancelled.map { it.isCancelled })
    }
}
