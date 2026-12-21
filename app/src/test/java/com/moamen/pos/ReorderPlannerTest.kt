package com.moamen.pos

import com.moamen.pos.domain.stock.ReorderCandidate
import com.moamen.pos.domain.stock.ReorderLine
import com.moamen.pos.domain.stock.ReorderPlanner
import com.moamen.pos.domain.stock.SupplierOrder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** قائمة إعادة الطلب (المرحلة 5ب): المطلوب = المفضل − الرصيد، مجمّعة حسب المورد بترتيب ثابت. */
class ReorderPlannerTest {
    @Test
    fun requiredIsThePreferredQuantityMinusTheBalance() {
        val plan = ReorderPlanner.plan(listOf(ReorderCandidate(5L, 2L, 10_000L, 4000L)))
        assertEquals(listOf(SupplierOrder(2L, listOf(ReorderLine(5L, 6000L)))), plan)
    }

    @Test
    fun itemsWithEnoughStockOrNoPreferredQuantityAreLeftOut() {
        val plan =
            ReorderPlanner.plan(
                listOf(
                    ReorderCandidate(1L, 1L, 5000L, 5000L),
                    ReorderCandidate(2L, 1L, 5000L, 9000L),
                    ReorderCandidate(3L, 1L, 0L, 0L),
                    ReorderCandidate(4L, 1L, -1L, -9L),
                ),
            )
        assertTrue(plan.isEmpty())
    }

    @Test
    fun suppliersComeInIdOrderWithNoSupplierLastAndItemsByIdInsideEach() {
        val plan =
            ReorderPlanner.plan(
                listOf(
                    ReorderCandidate(7L, null, 2000L, 500L),
                    ReorderCandidate(9L, 1L, 3000L, 0L),
                    ReorderCandidate(5L, 2L, 10_000L, 4000L),
                    ReorderCandidate(2L, 2L, 1000L, 100L),
                ),
            )
        assertEquals(listOf(1L, 2L, null), plan.map { it.supplierId })
        assertEquals(listOf(2L, 5L), plan[1].lines.map { it.itemId })
        assertEquals(listOf(ReorderLine(7L, 1500L)), plan[2].lines)
    }

    @Test
    fun aNegativeBalanceIncreasesTheRequiredQuantity() {
        val plan = ReorderPlanner.plan(listOf(ReorderCandidate(1L, null, 2000L, -500L)))
        assertEquals(
            2500L,
            plan
                .single()
                .lines
                .single()
                .required,
        )
    }
}
