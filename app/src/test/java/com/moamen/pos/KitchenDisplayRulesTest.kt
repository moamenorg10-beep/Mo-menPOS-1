package com.moamen.pos

import com.moamen.pos.data.model.KitchenItemStatus
import com.moamen.pos.data.model.OrderType
import com.moamen.pos.domain.kitchen.KitchenDisplayRules
import com.moamen.pos.domain.kitchen.KitchenLine
import com.moamen.pos.domain.kitchen.KitchenLineRef
import com.moamen.pos.domain.kitchen.KitchenQueue
import com.moamen.pos.domain.kitchen.KitchenTicket
import com.moamen.pos.domain.kitchen.KitchenTicketKey
import com.moamen.pos.domain.kitchen.KitchenTicketSource
import com.moamen.pos.domain.kitchen.KitchenTimer
import com.moamen.pos.domain.kitchen.KitchenTimerLevel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** المرحلة 6: قواعد شاشة التحضير نقياً (الوقت المتوقع، العدّاد والتلوين، ترتيب البدء، التبويبات). */
class KitchenDisplayRulesTest {
    private val t0 = 1_000_000L

    private fun line(
        productId: Long,
        prep: Int?,
        status: String = KitchenItemStatus.NEW,
        batch: Int = 1,
        sentAt: Long? = t0,
        cancelled: Boolean = false,
        readyAt: Long? = null,
    ) = KitchenLine(
        productId = productId,
        variantId = null,
        batch = batch,
        productName = "صنف$productId",
        variantName = "",
        quantity = 1000L,
        note = "",
        addons = emptyList(),
        status = status,
        sentAt = sentAt,
        readyAt = readyAt,
        cancelled = cancelled,
        prepSeconds = prep,
    )

    private fun ticket(
        vararg lines: KitchenLine,
        id: Long = 1L,
        overrideSeconds: Int? = null,
        source: KitchenTicketSource = KitchenTicketSource.HELD,
    ) = KitchenTicket(
        key = KitchenTicketKey(source, id),
        orderType = OrderType.DINE_IN,
        tableNumber = "5",
        customerName = null,
        orderNumber = "",
        overrideSeconds = overrideSeconds,
        lines = lines.toList(),
    )

    @Test
    fun expected_isTheLongestItem_notTheSum() {
        val t = ticket(line(1, 300), line(2, 600), line(3, 120))
        assertEquals(600, KitchenTimer.expectedSeconds(t))
    }

    @Test
    fun expected_ignoresItemsWithoutTime_andIsNullWhenNoneHasTime() {
        assertEquals(300, KitchenTimer.expectedSeconds(ticket(line(1, 300), line(2, null))))
        assertNull(KitchenTimer.expectedSeconds(ticket(line(1, null), line(2, null))))
    }

    @Test
    fun expected_overrideWinsEvenWhenNoItemHasTime() {
        assertEquals(900, KitchenTimer.expectedSeconds(ticket(line(1, 300), overrideSeconds = 900)))
        assertEquals(900, KitchenTimer.expectedSeconds(ticket(line(1, null), overrideSeconds = 900)))
    }

    @Test
    fun expected_skipsReadyAndCancelledItems() {
        val t = ticket(line(1, 900, status = KitchenItemStatus.READY), line(2, 800, cancelled = true), line(3, 200))
        assertEquals(200, KitchenTimer.expectedSeconds(t))
    }

    @Test
    fun timer_startsFromTheOldestOpenItem_andNeverGoesNegative() {
        val t = ticket(line(1, 600, sentAt = t0 + 5_000), line(2, 600, sentAt = t0))
        assertEquals(t0, KitchenTimer.startedAt(t))
        assertEquals(10L, KitchenTimer.elapsedSeconds(t, t0 + 10_000))
        assertEquals(0L, KitchenTimer.elapsedSeconds(t, t0 - 5_000))
        assertEquals(590L, KitchenTimer.remainingSeconds(t, t0 + 10_000))
    }

    @Test
    fun level_isOnTime_thenWarningAt75Percent_thenLateAfterTheLimit() {
        val t = ticket(line(1, 400))
        assertEquals(KitchenTimerLevel.ON_TIME, KitchenTimer.level(t, t0 + 299_000))
        assertEquals(KitchenTimerLevel.WARNING, KitchenTimer.level(t, t0 + 300_000))
        assertEquals(KitchenTimerLevel.WARNING, KitchenTimer.level(t, t0 + 400_000))
        assertEquals(KitchenTimerLevel.LATE, KitchenTimer.level(t, t0 + 401_000))
    }

    @Test
    fun level_isNoneWithoutExpectedTime() {
        val t = ticket(line(1, null))
        assertEquals(KitchenTimerLevel.NONE, KitchenTimer.level(t, t0 + 999_000))
        assertNull(KitchenTimer.remainingSeconds(t, t0))
    }

    @Test
    fun overrideExtendsTheDeadline() {
        val t = ticket(line(1, 400), overrideSeconds = 1_200)
        assertEquals(KitchenTimerLevel.ON_TIME, KitchenTimer.level(t, t0 + 500_000))
    }

    @Test
    fun startOrder_longestFirst_untimedLast_tiesByBatch() {
        val t = ticket(line(1, 120), line(2, null), line(3, 600, batch = 2), line(4, 600, batch = 1))
        assertEquals(listOf(4L, 3L, 1L, 2L), KitchenTimer.startOrder(t).map { it.productId })
    }

    @Test
    fun startDelay_letsEveryItemFinishWithTheLongest() {
        val long = line(1, 600)
        val short = line(2, 180)
        val untimed = line(3, null)
        val t = ticket(long, short, untimed)
        assertEquals(0, KitchenTimer.startDelaySeconds(t, long))
        assertEquals(420, KitchenTimer.startDelaySeconds(t, short))
        assertNull(KitchenTimer.startDelaySeconds(t, untimed))
    }

    @Test
    fun formatClock_padsAndMarksNegative() {
        assertEquals("07:30", KitchenTimer.formatClock(450))
        assertEquals("00:05", KitchenTimer.formatClock(5))
        assertEquals("-02:10", KitchenTimer.formatClock(-130))
        assertEquals("100:00", KitchenTimer.formatClock(6_000))
    }

    @Test
    fun readiness_requiresAllActiveLinesReady_cancelledDoNotCount() {
        val partial = ticket(line(1, 60, status = KitchenItemStatus.READY), line(2, 60))
        assertFalse(KitchenDisplayRules.isFullyReady(partial))
        assertTrue(KitchenDisplayRules.isInQueue(partial))
        val done = ticket(line(1, 60, status = KitchenItemStatus.READY), line(2, 60, cancelled = true))
        assertTrue(KitchenDisplayRules.isFullyReady(done))
        assertFalse(KitchenDisplayRules.isInQueue(done))
        assertFalse(KitchenDisplayRules.isFullyReady(ticket(line(1, 60, cancelled = true))))
    }

    @Test
    fun nextStatus_walksNewPreparingReady() {
        assertEquals(KitchenItemStatus.PREPARING, KitchenDisplayRules.nextStatus(KitchenItemStatus.NEW))
        assertEquals(KitchenItemStatus.READY, KitchenDisplayRules.nextStatus(KitchenItemStatus.PREPARING))
        assertNull(KitchenDisplayRules.nextStatus(KitchenItemStatus.READY))
    }

    @Test
    fun withStatus_updatesOnlyTheTargetLine_andSetsReadyAt() {
        val t = ticket(line(1, 60), line(2, 60))
        val after = KitchenDisplayRules.withStatus(t, KitchenLineRef(1L, null, 1), KitchenItemStatus.READY, now = 77L)
        assertEquals(KitchenItemStatus.READY, after.lines[0].status)
        assertEquals(77L, after.lines[0].readyAt)
        assertEquals(KitchenItemStatus.NEW, after.lines[1].status)
        val undone = KitchenDisplayRules.withStatus(after, KitchenLineRef(1L, null, 1), KitchenItemStatus.PREPARING, now = 99L)
        assertNull(undone.lines[0].readyAt)
    }

    @Test
    fun withAllReady_skipsCancelledLines() {
        val t = ticket(line(1, 60), line(2, 60, cancelled = true))
        val after = KitchenDisplayRules.withAllReady(t, now = 5L)
        assertEquals(KitchenItemStatus.READY, after.lines[0].status)
        assertEquals(KitchenItemStatus.NEW, after.lines[1].status)
        assertTrue(KitchenDisplayRules.isFullyReady(after))
    }

    @Test
    fun queue_isOldestFirst_andExcludesFullyReadyTickets() {
        val newer = ticket(line(1, 60, sentAt = t0 + 5_000), id = 1)
        val older = ticket(line(2, 60, sentAt = t0), id = 2)
        val ready = ticket(line(3, 60, status = KitchenItemStatus.READY, readyAt = t0), id = 3)
        assertEquals(listOf(2L, 1L), KitchenQueue.queue(listOf(newer, older, ready)).map { it.key.id })
    }

    @Test
    fun recentlyReady_keepsTwoHours_newestFirst() {
        val now = t0 + KitchenQueue.READY_VISIBLE_MILLIS
        val fresh = ticket(line(1, 60, status = KitchenItemStatus.READY, readyAt = now - 1_000), id = 1)
        val boundary = ticket(line(2, 60, status = KitchenItemStatus.READY, readyAt = t0), id = 2)
        val stale = ticket(line(3, 60, status = KitchenItemStatus.READY, readyAt = t0 - 1), id = 3)
        val noReadyTime = ticket(line(4, 60, status = KitchenItemStatus.READY, readyAt = null), id = 4)
        val open = ticket(line(5, 60), id = 5)
        val result = KitchenQueue.recentlyReady(listOf(boundary, stale, fresh, noReadyTime, open), now)
        assertEquals(listOf(1L, 2L), result.map { it.key.id })
    }

    @Test
    fun displayOrder_putsOpenFirstThenReadyThenCancelled() {
        val t =
            ticket(
                line(1, 60, status = KitchenItemStatus.READY),
                line(2, 60, cancelled = true),
                line(3, 300),
                line(4, 120),
            )
        assertEquals(listOf(3L, 4L, 1L, 2L), KitchenQueue.displayOrder(t).map { it.productId })
    }

    @Test
    fun openLineIds_changeWhenANewLineArrives_andNotWhenOneBecomesReady() {
        val before = KitchenQueue.openLineIds(listOf(ticket(line(1, 60))))
        val withAddition = KitchenQueue.openLineIds(listOf(ticket(line(1, 60), line(1, 60, batch = 2))))
        assertEquals(1, (withAddition - before).size)
        val afterReady = KitchenQueue.openLineIds(listOf(ticket(line(1, 60, status = KitchenItemStatus.READY))))
        assertTrue((afterReady - before).isEmpty())
    }
}
