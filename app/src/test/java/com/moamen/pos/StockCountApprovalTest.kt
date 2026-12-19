package com.moamen.pos

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.moamen.pos.data.AppDatabase
import com.moamen.pos.data.model.StockCountStatus
import com.moamen.pos.data.model.StockItem
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** مستند الجرد (المرحلة 5أ) بقاعدة حقيقية: لقطة المتوقع، والاعتماد مرة واحدة، والتسوية على الرصيد الحالي. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class StockCountApprovalTest {
    private lateinit var context: Context
    private lateinit var db: AppDatabase

    private fun clearAppDatabaseSingleton() {
        val field = AppDatabase::class.java.getDeclaredField("INSTANCE")
        field.isAccessible = true
        field.set(null, null)
    }

    @Before
    fun setup() {
        clearAppDatabaseSingleton()
        context = ApplicationProvider.getApplicationContext()
        db = AppDatabase.getDatabaseSync(context)
    }

    @After
    fun tearDown() {
        db.close()
        clearAppDatabaseSingleton()
    }

    private val dao get() = db.posDao()

    private fun newItem(
        name: String,
        initial: Long = 0L,
    ): Long {
        val item = StockItem(name = name, unit = "kg", costPerUnitMilli = 0L, stockQuantity = initial, minStockAlert = 0L)
        return runBlocking { dao.insertStockItemNew(item) }
    }

    private fun receive(
        item: Long,
        qty: Long,
    ) = runBlocking { dao.stockIn(item, qty, null, "PURCHASE", "MANUAL", 0L) }

    private fun sell(
        item: Long,
        qty: Long,
    ) = runBlocking { dao.stockOut(item, qty, "SALE", "ORDER", 1L, false) }

    private fun balance(item: Long): Long = runBlocking { dao.getIngredientById(item)!!.stockQuantity }

    private fun create(countDate: Long = System.currentTimeMillis()): Long {
        val note = "  note  "
        return runBlocking { dao.createStockCount(countDate, note, null) }
    }

    private fun lines(count: Long) = runBlocking { dao.getStockCountLines(count) }

    @Test
    fun theSnapshotKeepsTheBalanceAtCountTimeEvenIfStockMovesLater() {
        val a = newItem("A")
        receive(a, 10_000L)
        val count = create()
        sell(a, 3000L)
        assertEquals(7000L, balance(a))
        assertEquals(10_000L, lines(count).single().expectedQty)
        assertEquals("note", runBlocking { dao.getStockCount(count)!!.note })
    }

    @Test
    fun approvalAppliesTheDifferenceToTheCurrentBalanceExactlyOnce() {
        val a = newItem("A")
        receive(a, 10_000L)
        val count = create()
        sell(a, 3000L)
        val line = lines(count).single()
        assertEquals(1, runBlocking { dao.setCountedQty(line.id, 8000L) })

        val first = runBlocking { dao.approveStockCount(count, null, 5L) }
        assertEquals(1, first!!.adjusted)
        assertEquals(0, first.failed)
        // الرصيد الحالي 7000 + (المعدود 8000 − المتوقع 10000)
        assertEquals(5000L, balance(a))
        assertEquals(StockCountStatus.APPROVED, runBlocking { dao.getStockCount(count)!!.status })

        assertNull(runBlocking { dao.approveStockCount(count, null, 6L) })
        assertEquals(5000L, balance(a))
        assertEquals(0, runBlocking { dao.setCountedQty(line.id, 1L) })
    }

    @Test
    fun anIncreaseIsAppliedAsAnIncomingAdjustment() {
        val a = newItem("A")
        receive(a, 2000L)
        val count = create()
        runBlocking { dao.setCountedQty(lines(count).single().id, 2750L) }
        runBlocking { dao.approveStockCount(count, null, 5L) }
        assertEquals(2750L, balance(a))
    }

    @Test
    fun uncountedLinesAndEqualCountsGenerateNoAdjustments() {
        val a = newItem("A")
        val b = newItem("B")
        receive(a, 4000L)
        receive(b, 6000L)
        val count = create()
        val byItem = lines(count).associateBy { it.itemId }
        runBlocking { dao.setCountedQty(byItem.getValue(a).id, 4000L) }
        val result = runBlocking { dao.approveStockCount(count, null, 5L) }!!
        assertEquals(0, result.adjusted)
        assertEquals(1, result.uncounted)
        assertEquals(4000L, balance(a))
        assertEquals(6000L, balance(b))
    }

    @Test
    fun anItemWithoutAnyMovementUsesItsCurrentQuantityAndAnItemCreatedAfterTheDateCountsZero() {
        val untouched = newItem("Untouched", initial = 5000L)
        val later = newItem("Later")
        receive(later, 9000L)
        val atEpoch = lines(create(countDate = 1L)).associateBy { it.itemId }
        assertEquals(5000L, atEpoch.getValue(untouched).expectedQty)
        assertEquals(0L, atEpoch.getValue(later).expectedQty)
    }

    @Test
    fun aCancelledCountCannotBeApprovedAndLeavesStockUntouched() {
        val a = newItem("A")
        receive(a, 1000L)
        val count = create()
        runBlocking { dao.setCountedQty(lines(count).single().id, 1L) }
        assertEquals(1, runBlocking { dao.finishStockCount(count, StockCountStatus.CANCELLED, null) })
        assertNull(runBlocking { dao.approveStockCount(count, null, 5L) })
        assertEquals(1000L, balance(a))
    }

    @Test
    fun theStatusRuleAcceptsOnlyTheThreeKnownValues() {
        assertEquals(StockCountStatus.DRAFT, StockCountStatus.normalize("garbage"))
        assertEquals(StockCountStatus.APPROVED, StockCountStatus.normalize("APPROVED"))
    }
}
