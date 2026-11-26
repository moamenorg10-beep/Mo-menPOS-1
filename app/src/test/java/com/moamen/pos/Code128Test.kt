package com.moamen.pos

import com.moamen.pos.util.Code128
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Code128Test {
    @Test
    fun symbolValuesMatchReferenceEncoder() {
        // القيم المرجعية من مكتبة Code128 مستقلة (reportlab) لنصوص تُرمَّز كلها بالمجموعة B
        assertArrayEquals(intArrayOf(104, 33, 34, 13, 17, 18, 93, 106), Code128.symbolValues("AB-12"))
        assertArrayEquals(intArrayOf(104, 41, 46, 54, 15, 23, 23, 94, 106), Code128.symbolValues("INV/77"))
    }

    @Test
    fun moduleCountFollowsFormula() {
        assertEquals(101, Code128.moduleCount("A-1042"))
        assertEquals(Code128.moduleCount("A-1042"), Code128.modules("A-1042").size)
    }

    @Test
    fun barcodeStartsWithBarAndEndsWithStopPattern() {
        val m = Code128.modules("AB-12")
        assertTrue(m.first())
        // رمز الختام 2331112: ينتهي بشريطين متجاورين (عرض 2) فاللي قبله فراغ
        assertTrue(m.last())
        assertTrue(m[m.size - 2])
        assertFalse(m[m.size - 3])
    }

    @Test
    fun rejectsEmptyAndNonAsciiText() {
        assertFalse(Code128.isEncodable(""))
        assertFalse(Code128.isEncodable("فاتورة-1"))
        assertTrue(Code128.isEncodable("A-1042"))
    }
}
