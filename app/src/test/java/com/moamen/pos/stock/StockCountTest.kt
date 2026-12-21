package com.moamen.pos.stock

import com.moamen.pos.StockTestBase
import com.moamen.pos.data.model.CountApproval
import com.moamen.pos.data.model.StockCountStatus
import com.moamen.pos.data.model.StockItem
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** جرد المخزون (خطة Aronium 5أ): المتوقع من سجل الحركات حتى تاريخ الجرد، والاعتماد ذرّي كحركات ADJUSTMENT. */
class StockCountTest : StockTestBase() {
    private suspend fun newItem(
        name: String,
        qty: Double,
    ): Long =
        dao.createStockItemWithOpening(
            StockItem(
                name = name,
                unit = "pcs",
                costPerUnitMilli = c(2.0),
                stockQuantity = 0L,
                minStockAlert = 0L,
                trackingMode = "SIMPLE",
            ),
            openingQty = q(qty),
        )

    private fun tick() = Thread.sleep(TICK_MILLIS)

    @Test
    fun expectedAtPastDateIgnoresLaterSales() =
        runBlocking {
            val itemId = newItem("Tea", 10.0)
            tick()
            val countDate = System.currentTimeMillis()
            tick()
            dao.stockOut(itemId, q(3.0), type = "SALE", refType = "ORDER", refId = 1L, allowNegative = false)

            val item = dao.getStockItemById(itemId) ?: throw AssertionError("missing item")
            assertEquals(q(7.0), item.stockQuantity)
            assertEquals(q(10.0), dao.expectedStockAt(item, countDate))
        }

    @Test
    fun approvalWritesAdjustmentMovementAndKeepsLedgerIntact() =
        runBlocking {
            val itemId = newItem("Sugar", 10.0)
            tick()
            val countId = dao.createStockCount(System.currentTimeMillis(), "", null)
            dao.setCountedQty(countId, itemId, q(8.0))

            val result = dao.approveStockCount(countId, null)

            assertTrue(result is CountApproval.Approved)
            assertEquals(q(8.0), dao.getStockItemById(itemId)?.stockQuantity)
            val adjustment = dao.getMovementsForItem(itemId).single { it.type == "ADJUSTMENT" }
            assertEquals(-q(2.0), adjustment.qtyDelta)
            assertEquals(StockCountStatus.APPROVED, dao.getStockCount(countId)?.status)
            assertLedger(itemId)
        }

    @Test
    fun saleAfterCountDateSurvivesTheAdjustment() =
        runBlocking {
            val itemId = newItem("Rice", 10.0)
            tick()
            val countId = dao.createStockCount(System.currentTimeMillis(), "", null)
            tick()
            dao.stockOut(itemId, q(3.0), type = "SALE", refType = "ORDER", refId = 2L, allowNegative = false)
            // العدّ وقت الجرد 9 والمتوقع 10: الفرق -1 يُطبَّق فوق الرصيد الحالي 7 فيصير 6
            dao.setCountedQty(countId, itemId, q(9.0))

            assertTrue(dao.approveStockCount(countId, null) is CountApproval.Approved)

            assertEquals(q(6.0), dao.getStockItemById(itemId)?.stockQuantity)
            assertLedger(itemId)
        }

    @Test
    fun emptyOrAlreadyApprovedCountIsRefused() =
        runBlocking {
            val itemId = newItem("Salt", 5.0)
            val countId = dao.createStockCount(System.currentTimeMillis(), "", null)
            assertEquals(CountApproval.NothingCounted, dao.approveStockCount(countId, null))

            dao.setCountedQty(countId, itemId, q(5.0))
            assertTrue(dao.approveStockCount(countId, null) is CountApproval.Approved)
            assertEquals(CountApproval.NotDraft, dao.approveStockCount(countId, null))
        }

    @Test
    fun olderCountCannotOverwriteANewerApprovedOne() =
        runBlocking {
            val itemId = newItem("Flour", 10.0)
            tick()
            val older = dao.createStockCount(System.currentTimeMillis(), "", null)
            tick()
            val newer = dao.createStockCount(System.currentTimeMillis(), "", null)
            dao.setCountedQty(newer, itemId, q(10.0))
            dao.setCountedQty(older, itemId, q(9.0))
            assertTrue(dao.approveStockCount(newer, null) is CountApproval.Approved)

            assertTrue(dao.approveStockCount(older, null) is CountApproval.NewerCountExists)
            assertEquals(q(10.0), dao.getStockItemById(itemId)?.stockQuantity)
        }

    private companion object {
        const val TICK_MILLIS = 5L
    }
}
