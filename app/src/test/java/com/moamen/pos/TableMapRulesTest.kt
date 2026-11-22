package com.moamen.pos

import com.moamen.pos.data.model.CartItem
import com.moamen.pos.data.model.HeldInvoice
import com.moamen.pos.data.model.HeldInvoiceWithDetails
import com.moamen.pos.data.model.Product
import com.moamen.pos.data.model.TableDef
import com.moamen.pos.data.model.TableMapProblem
import com.moamen.pos.data.model.TableMapRules
import com.moamen.pos.data.model.TableShape
import com.moamen.pos.data.model.TableStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** المرحلة 11: خريطة الطاولات، منطق نقي (التنقية والتحقق والحالات والمقاسات). */
class TableMapRulesTest {
    private fun table(
        number: String,
        shape: String = TableShape.SQUARE,
        seats: Int = 4,
        reserved: Boolean = false,
    ) = TableDef(number, shape, seats, reserved)

    private fun openOrder(
        tableNumber: String?,
        id: Long = 1,
        qty: Long = 2000L,
    ): HeldInvoiceWithDetails {
        val line = CartItem(product = Product(id = id, name = "صنف", categoryId = null, price = 5000L), quantity = qty)
        return HeldInvoiceWithDetails(HeldInvoice(id = id, tableNumber = tableNumber), listOf(line))
    }

    // ---------------------------------------------------------------- التنقية

    @Test
    fun sanitize_unifiesNumbers_dropsDuplicatesAndInvalid_andSortsNumerically() {
        val clean =
            TableMapRules.sanitize(
                listOf(table("10"), table("٢"), table("vip1"), table("2"), table("5#"), table("  "), table("1")),
            )
        assertEquals(listOf("1", "2", "10", "VIP1"), clean.map { it.number })
    }

    @Test
    fun sanitize_clampsSeats_fallsBackShape_andCapsCount() {
        val clean = TableMapRules.sanitize(listOf(table("1", shape = "TRIANGLE", seats = 99), table("2", seats = 0)))
        assertEquals(TableShape.SQUARE, clean[0].shape)
        assertEquals(TableMapRules.MAX_SEATS, clean[0].seats)
        assertEquals(TableMapRules.MIN_SEATS, clean[1].seats)

        val many = (1..TableMapRules.MAX_TABLES + 10).map { table(it.toString()) }
        assertEquals(TableMapRules.MAX_TABLES, TableMapRules.sanitize(many).size)
    }

    // ---------------------------------------------------------------- التحقق

    @Test
    fun validate_reportsEachProblem() {
        val existing = listOf(table("1"), table("2"))
        assertEquals(TableMapProblem.EMPTY, TableMapRules.validate(table("  "), existing, null))
        assertEquals(TableMapProblem.TOO_LONG, TableMapRules.validate(table("1234567890123"), existing, null))
        assertEquals(TableMapProblem.INVALID_CHARS, TableMapRules.validate(table("5#"), existing, null))
        assertEquals(TableMapProblem.BAD_SEATS, TableMapRules.validate(table("3", seats = 0), existing, null))
        assertEquals(TableMapProblem.BAD_SEATS, TableMapRules.validate(table("3", seats = 21), existing, null))
        assertEquals(TableMapProblem.DUPLICATE, TableMapRules.validate(table("2"), existing, null))
        assertNull(TableMapRules.validate(table("3"), existing, null))
    }

    @Test
    fun validate_editingKeepsOwnNumber_butCannotTakeAnotherTablesNumber() {
        val existing = listOf(table("1"), table("2"))
        assertNull(TableMapRules.validate(table("2", seats = 6), existing, replacing = "2"))
        assertEquals(TableMapProblem.DUPLICATE, TableMapRules.validate(table("1"), existing, replacing = "2"))
    }

    @Test
    fun validate_limitOnlyBlocksAdding_notEditing() {
        val full = (1..TableMapRules.MAX_TABLES).map { table(it.toString()) }
        assertEquals(TableMapProblem.LIMIT_REACHED, TableMapRules.validate(table("A"), full, null))
        assertNull(TableMapRules.validate(table("1", seats = 8), full, replacing = "1"))
    }

    // ---------------------------------------------------------------- التعديل

    @Test
    fun upsert_remove_andNextNumber() {
        var tables = listOf(table("1"), table("2"), table("4"))
        assertEquals("3", TableMapRules.nextNumber(tables))
        tables = TableMapRules.upsert(tables, table("3"), null)
        assertEquals(listOf("1", "2", "3", "4"), tables.map { it.number })

        // تغيير رقم طاولة موجودة بيشيل القديم
        tables = TableMapRules.upsert(tables, table("9", shape = TableShape.ROUND), replacing = "4")
        assertEquals(listOf("1", "2", "3", "9"), tables.map { it.number })
        assertEquals(TableShape.ROUND, tables.last().shape)

        assertEquals(listOf("1", "3", "9"), TableMapRules.remove(tables, "2").map { it.number })
    }

    @Test
    fun generate_fillsMissingNumbers_withoutDuplicates() {
        val generated = TableMapRules.generate(listOf(table("2")), count = 3)
        assertEquals(listOf("1", "2", "3", "4"), generated.map { it.number })
    }

    // ---------------------------------------------------------------- الحالات

    @Test
    fun buildSlots_statusAndTotal_followOpenOrders() {
        val defs = listOf(table("1"), table("2", reserved = true), table("3", reserved = true))
        val order = openOrder("3")
        val slots = TableMapRules.buildSlots(defs, listOf(order))

        assertEquals(TableStatus.FREE, slots[0].status)
        assertNull(slots[0].orderTotal)
        assertEquals(TableStatus.RESERVED, slots[1].status)
        // الطلب المفتوح بيغلب الحجز: الطاولة 3 محجوزة وعليها طلب فتبقى مشغولة
        assertEquals(TableStatus.OCCUPIED, slots[2].status)
        assertEquals(order.totalAmount, slots[2].orderTotal)
        assertTrue(order.totalAmount > 0)
    }

    @Test
    fun buildSlots_matchesOpenOrderByCanonicalNumber() {
        val slots = TableMapRules.buildSlots(listOf(table("VIP1"), table("5")), listOf(openOrder("vip1", id = 1), openOrder("٥", id = 2)))
        assertTrue(slots.all { it.status == TableStatus.OCCUPIED })
    }

    @Test
    fun buildSlots_openOrderOnUnmappedTable_staysVisibleAsOffMap() {
        val slots = TableMapRules.buildSlots(listOf(table("1")), listOf(openOrder("7"), openOrder(null, id = 2), openOrder("  ", id = 3)))
        assertEquals(listOf("1", "7"), slots.map { it.number })
        assertTrue(slots[0].onMap)
        assertFalse(slots[1].onMap)
        assertEquals(TableStatus.OCCUPIED, slots[1].status)
    }

    @Test
    fun counts_groupSlotsByStatus() {
        val slots =
            TableMapRules.buildSlots(
                listOf(table("1"), table("2"), table("3", reserved = true), table("4")),
                listOf(openOrder("4")),
            )
        val counts = TableMapRules.counts(slots)
        assertEquals(2, counts[TableStatus.FREE])
        assertEquals(1, counts[TableStatus.RESERVED])
        assertEquals(1, counts[TableStatus.OCCUPIED])
    }

    // ---------------------------------------------------------------- المقاسات

    @Test
    fun sizeDp_growsWithSeats_roundAndSquareStayEqualSided() {
        val small = TableMapRules.sizeDp(TableShape.ROUND, 2)
        val big = TableMapRules.sizeDp(TableShape.ROUND, 8)
        assertEquals(small.width, small.height)
        assertTrue(big.width > small.width)

        val square = TableMapRules.sizeDp(TableShape.SQUARE, 4)
        assertEquals(square.width, square.height)

        val rect = TableMapRules.sizeDp(TableShape.RECT, 6)
        assertTrue(rect.width > rect.height)
        // أكبر مقاس يفضل داخل خلية الشبكة (160dp)
        assertTrue(TableMapRules.sizeDp(TableShape.RECT, 20).width <= 156)
    }
}
