package com.moamen.pos

import com.moamen.pos.util.Money
import com.moamen.pos.util.Qty
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** خطة صفحة الاستعلامات — المرحلة 5 (المخازن): «حركة منتج» و«المنتجات التالفة» (البيانات المزروعة في [Phase5ReportsFixture]). */
class Phase5MovementReportsTest : Phase5ReportsFixture() {
    // ------------------------------------------------------------------ حركة منتج

    @Test
    fun productMovementShowsOpeningBalanceMovementsAndTotalsForThePeriod() =
        runBlocking {
            seed()
            val t = table("product_movement", productId = a)
            assertTrue(t.isWellFormed)
            // رصيد قبل الفترة + شراء + تالف + بيع
            assertEquals(4, t.rows.size)
            assertEquals("رصيد ما قبل الفترة", t.rows[0].cells[1])
            assertEquals("90", t.rows[0].cells[4])
            assertEquals(listOf("شراء", "تالف", "بيع"), t.rows.drop(1).map { it.cells[1] })
            assertEquals(listOf("50", "", ""), t.rows.drop(1).map { it.cells[2] })
            assertEquals(listOf("", "5", "20"), t.rows.drop(1).map { it.cells[3] })
            assertEquals(listOf("140", "135", "115"), t.rows.drop(1).map { it.cells[4] })
            assertEquals("2026/10/10 10:00", t.rows[2].cells[0])
            assertEquals("كسر — بواسطة أحمد", t.rows[2].cells[6])
            assertEquals("—", t.rows[1].cells[6])
            assertEquals(Money.formatCost(c(10.0)), t.rows[1].cells[5])

            assertEquals(listOf("الإجمالي (3)", "", "50", "25", "115", "", ""), t.totals!!.cells)
            assertEquals("90 كجم", summary(t, "الرصيد قبل الفترة"))
            assertEquals("50 كجم", summary(t, "إجمالي الوارد"))
            assertEquals("25 كجم", summary(t, "إجمالي الصادر"))
            assertEquals("115 كجم", summary(t, "رصيد نهاية الفترة"))
            assertEquals("100 كجم", summary(t, "الرصيد الحالي"))
            assertEquals("مواد جافة", summary(t, "التصنيف"))
            // الفترة لا تمتد إلى الآن: تنبيه
            assertTrue(t.notes.any { it.contains("يختلف عن الرصيد الحالي") })
            assertTrue(t.columns[2].title.contains("كجم"))
        }

    @Test
    fun lastBalanceOfAFullPeriodEqualsTheStoredStockQuantity() =
        runBlocking {
            seed()
            for (id in listOf(a, b, salt, pepper)) {
                val item = dao.getStockItemById(id)!!
                val t = table("product_movement", productId = id, f = 0L, t = Long.MAX_VALUE)
                assertTrue(t.isWellFormed)
                assertEquals("0", t.rows[0].cells[4])
                assertEquals(Qty.format(item.stockQuantity), t.rows.last().cells[4])
                assertEquals(Qty.format(item.stockQuantity), t.totals!!.cells[4])
                assertFalse(t.notes.any { it.contains("يختلف عن الرصيد الحالي") })
            }
        }

    @Test
    fun computedRunningBalanceMatchesTheLedgerBalanceAfter() =
        runBlocking {
            seed()
            val t = table("product_movement", productId = a, f = 0L, t = Long.MAX_VALUE)
            val recorded =
                dao
                    .getAllStockMovementsSync()
                    .filter { it.itemId == a }
                    .sortedWith(compareBy({ it.createdAt }, { it.id }))
                    .map { Qty.format(it.balanceAfter) }
            assertEquals(recorded, t.rows.drop(1).map { it.cells[4] })
        }

    @Test
    fun productWithoutMovementsInThePeriodStillShowsItsOpeningBalance() =
        runBlocking {
            seed()
            val t = table("product_movement", productId = a, f = at(20, 0), t = at(21, 0))
            assertEquals(1, t.rows.size)
            assertEquals("100", t.rows[0].cells[4])
            assertEquals("100 كجم", summary(t, "رصيد نهاية الفترة"))
            assertTrue(t.notes.any { it.contains("لا توجد حركات") })
        }

    @Test
    fun movementPeriodBoundariesAreInclusive() =
        runBlocking {
            seed()
            // الفترة تبدأ بالضبط عند وقت الشراء وتنتهي بالضبط عند وقت البيع
            val t = table("product_movement", productId = a, f = at(10, 9), t = at(11, 9))
            assertEquals(listOf("شراء", "تالف", "بيع"), t.rows.drop(1).map { it.cells[1] })
            assertEquals("90", t.rows[0].cells[4])
        }

    // ------------------------------------------------------------------ المنتجات التالفة

    @Test
    fun damagedProductsListsOnlyWasteInThePeriodWithCost() =
        runBlocking {
            seed()
            val costA = dao.getStockItemById(a)!!.costPerUnitMilli
            val costD = dao.getStockItemById(pepper)!!.costPerUnitMilli
            val t = table("damaged_products")
            assertTrue(t.isWellFormed)
            assertEquals(listOf("سكر", "فلفل"), t.rows.map { it.cells[1] })
            assertEquals(listOf("5 كجم", "1 كجم"), t.rows.map { it.cells[2] })
            val valueA = Money.costForQty(q(5.0), costA)
            val valueD = Money.costForQty(q(1.0), costD)
            assertEquals(listOf(money(valueA), money(valueD)), t.rows.map { it.cells[4] })
            assertEquals(listOf("كسر", "—"), t.rows.map { it.cells[5] })
            assertEquals(listOf("أحمد", "—"), t.rows.map { it.cells[6] })
            assertEquals(money(valueA + valueD), t.totals!!.cells[4])
            assertEquals("2", summary(t, "عدد حركات التالف"))
            assertEquals("2", summary(t, "عدد المواد"))
            assertEquals(money(valueA + valueD), summary(t, "إجمالي قيمة التالف"))
            assertTrue(summary(t, "الأكثر هدرًا").startsWith("سكر"))

            // الفترة الأوسع تضيف تالف يوم 12
            val wide = table("damaged_products", f = 0L, t = Long.MAX_VALUE)
            assertEquals(3, wide.rows.size)
        }

    @Test
    fun damagedProductsOfAnEmptyPeriod() =
        runBlocking {
            seed()
            val t = table("damaged_products", f = at(20, 0), t = at(21, 0))
            assertTrue(t.rows.isEmpty())
            assertTrue(t.isWellFormed)
            assertTrue(t.emptyMessage.contains("لا توجد"))
        }
}
