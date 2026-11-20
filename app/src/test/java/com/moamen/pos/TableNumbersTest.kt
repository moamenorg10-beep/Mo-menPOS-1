package com.moamen.pos

import com.moamen.pos.data.model.TableNumberProblem
import com.moamen.pos.data.model.TableNumbers
import com.moamen.pos.domain.shift.OpenOrdersSummary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** المرحلة 4: صيغة رقم الطاولة وتوحيده وكشف التكرار وملخص الطلبات المفتوحة (منطق نقي). */
class TableNumbersTest {
    @Test
    fun canonical_unifiesDigitsCaseAndSpaces() {
        assertEquals("5", TableNumbers.canonical("٥"))
        assertEquals("12", TableNumbers.canonical("۱۲"))
        assertEquals("VIP1", TableNumbers.canonical(" vip 1 "))
        assertEquals("", TableNumbers.canonical(null))
    }

    @Test
    fun problemOf_enforcesFormat() {
        assertEquals(TableNumberProblem.EMPTY, TableNumbers.problemOf("   "))
        assertEquals(TableNumberProblem.TOO_LONG, TableNumbers.problemOf("1234567890123"))
        assertEquals(TableNumberProblem.INVALID_CHARS, TableNumbers.problemOf("5#"))
        assertEquals(TableNumberProblem.INVALID_CHARS, TableNumbers.problemOf("5/2"))
        assertNull(TableNumbers.problemOf("123456789012"))
        assertNull(TableNumbers.problemOf("A-1"))
        assertNull(TableNumbers.problemOf("VIP1"))
    }

    @Test
    fun isTaken_ignoresCaseSpacesAndDigitScript() {
        assertTrue(TableNumbers.isTaken("vip1", listOf("VIP1", null)))
        assertTrue(TableNumbers.isTaken("٥", listOf("5")))
        assertFalse(TableNumbers.isTaken("6", listOf("5", null)))
        assertFalse(TableNumbers.isTaken("  ", listOf("", null)))
    }

    @Test
    fun occupied_isSortedNumericFirstAndDistinct() {
        assertEquals(listOf("2", "10", "VIP1"), TableNumbers.occupied(listOf("10", "2", "VIP1", "2", null)))
    }

    @Test
    fun normalize_staysAsPhase3Defined() {
        assertEquals("abcdefghijkl", TableNumbers.normalize("  abcdefghijklmnop "))
        assertNull(TableNumbers.normalize("   "))
    }

    @Test
    fun openOrdersSummary_countsAllAndListsTables() {
        val summary = OpenOrdersSummary.of(listOf("3", null, "3", "VIP1"))
        assertEquals(4, summary.count)
        assertEquals(listOf("3", "VIP1"), summary.tables)
        assertTrue(summary.hasOpenOrders)
        assertFalse(OpenOrdersSummary.of(emptyList()).hasOpenOrders)
    }
}
