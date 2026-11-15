package com.moamen.pos

import com.moamen.pos.data.CategoryNames
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CategoryNamesTest {
    @Test
    fun testIsValidCategoryName() {
        assertFalse(CategoryNames.isValidCategoryName(""))
        assertFalse(CategoryNames.isValidCategoryName("   "))
        assertFalse(CategoryNames.isValidCategoryName("الكل"))
        assertFalse(CategoryNames.isValidCategoryName(" الكل "))
        assertFalse(CategoryNames.isValidCategoryName("بدون فئة"))
        assertFalse(CategoryNames.isValidCategoryName(" بدون فئة "))

        assertTrue(CategoryNames.isValidCategoryName("مشروبات"))
        assertTrue(CategoryNames.isValidCategoryName("عام"))
        assertTrue(CategoryNames.isValidCategoryName("عصائر طازجة"))
    }

    @Test
    fun testNormalizeLegacy() {
        assertEquals("", CategoryNames.normalizeLegacy("عام"))
        assertEquals("", CategoryNames.normalizeLegacy(" عام "))
        assertEquals("عامل", CategoryNames.normalizeLegacy("عامل"))
        assertEquals("مشروبات", CategoryNames.normalizeLegacy("مشروبات"))
    }
}
