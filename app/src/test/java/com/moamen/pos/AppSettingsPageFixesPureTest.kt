package com.moamen.pos

import com.moamen.pos.domain.pricing.sanitizeStoredVatRate
import com.moamen.pos.ui.screens.appsettings.AppSettingsKeywords
import com.moamen.pos.ui.screens.appsettings.matchesSettingsSearch
import com.moamen.pos.ui.screens.appsettings.parseVatPercentInput
import com.moamen.pos.ui.screens.appsettings.sanitizeDecimalInput
import com.moamen.pos.ui.screens.appsettings.sanitizeDigitsInput
import com.moamen.pos.util.AppSettings
import com.moamen.pos.util.withFeatureDefaults
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** اختبارات JUnit عادية (بلا Android) لإصلاحات صفحة الإعدادات العامة. */
class AppSettingsPageFixesPureTest {
    // ---------------- البحث ----------------

    @Test
    fun searchIsOrderInsensitiveAndMatchesEveryWord() {
        assertTrue(matchesSettingsSearch("ضريبة خصم", AppSettingsKeywords.POS))
        assertTrue(matchesSettingsSearch("خصم ضريبة", AppSettingsKeywords.POS))
        assertFalse(matchesSettingsSearch("خصم طابعة", AppSettingsKeywords.POS))
    }

    @Test
    fun searchFindsFeaturesThatTheOldKeywordListMissed() {
        assertTrue(matchesSettingsSearch("صوت", AppSettingsKeywords.POS))
        assertTrue(matchesSettingsSearch("ولاء", AppSettingsKeywords.POS))
        assertTrue(matchesSettingsSearch("آجل", AppSettingsKeywords.POS))
        assertTrue(matchesSettingsSearch("سفري", AppSettingsKeywords.POS))
        assertTrue(matchesSettingsSearch("تعليق", AppSettingsKeywords.POS))
        assertTrue(matchesSettingsSearch("فترة", AppSettingsKeywords.BACKUP))
    }

    @Test
    fun searchNormalizesArabicLettersDiacriticsAndCase() {
        assertTrue(matchesSettingsSearch("اجل", AppSettingsKeywords.POS))
        assertTrue(matchesSettingsSearch("ضَريبه", AppSettingsKeywords.POS))
        assertTrue(matchesSettingsSearch("BOM", AppSettingsKeywords.MAIN_CARDS))
        assertTrue(matchesSettingsSearch("Recipes", AppSettingsKeywords.RECIPES))
    }

    @Test
    fun blankSearchMatchesEverySection() {
        assertTrue(matchesSettingsSearch("", AppSettingsKeywords.FACTORY))
        assertTrue(matchesSettingsSearch("   ", AppSettingsKeywords.SYNC))
    }

    // ---------------- الإدخال الرقمي ----------------

    @Test
    fun vatInputAcceptsValidNumbersIncludingArabicDigits() {
        assertEquals(14.0, parseVatPercentInput("14")!!, 0.0)
        assertEquals(14.5, parseVatPercentInput("14.5")!!, 0.0)
        assertEquals(1.5, parseVatPercentInput("1,5")!!, 0.0)
        assertEquals(14.5, parseVatPercentInput("١٤٫٥")!!, 0.0)
        assertEquals(0.0, parseVatPercentInput("0")!!, 0.0)
    }

    @Test
    fun vatInputRejectsEmptyAndNonNumericText() {
        assertNull(parseVatPercentInput(""))
        assertNull(parseVatPercentInput("."))
        assertNull(parseVatPercentInput("abc"))
        assertNull(parseVatPercentInput("NaN"))
        assertNull(parseVatPercentInput("Infinity"))
    }

    @Test
    fun vatInputIsClampedToHundred() {
        assertEquals(100.0, parseVatPercentInput("150")!!, 0.0)
        assertEquals(100.0, parseVatPercentInput("999")!!, 0.0)
    }

    @Test
    fun decimalSanitizerLimitsDigitsAndDots() {
        assertEquals("12.34", sanitizeDecimalInput("12.3456"))
        assertEquals("123", sanitizeDecimalInput("12345"))
        assertEquals("5.", sanitizeDecimalInput("5.."))
        assertEquals("", sanitizeDecimalInput("abc"))
    }

    @Test
    fun digitsSanitizerKeepsOnlyDigits() {
        assertEquals("24", sanitizeDigitsInput("٢٤س"))
        assertEquals("123", sanitizeDigitsInput("1234"))
        assertEquals("", sanitizeDigitsInput("abc"))
    }

    // ---------------- الضريبة التالفة ----------------

    @Test
    fun nonFiniteVatRateNeverProducesNaNTaxRate() {
        assertEquals(0.0, AppSettings(vatRatePercent = Double.NaN).taxRate, 0.0)
        assertEquals(0.0, AppSettings(vatRatePercent = Double.POSITIVE_INFINITY).taxRate, 0.0)
        assertEquals(0.14, AppSettings(vatRatePercent = 14.0).taxRate, 1e-12)
    }

    @Test
    fun storedVatRateIsClampedToValidRange() {
        assertEquals(100.0, sanitizeStoredVatRate("500", null), 0.0)
        assertEquals(0.0, sanitizeStoredVatRate("-5", null), 0.0)
        assertEquals(0.0, sanitizeStoredVatRate(null, -3.0), 0.0)
        assertEquals(100.0, sanitizeStoredVatRate(null, 250.0), 0.0)
    }

    @Test
    fun corruptedStoredVatRateFallsBackToDefault() {
        assertEquals(14.0, sanitizeStoredVatRate("NaN", null), 0.0)
        assertEquals(14.0, sanitizeStoredVatRate("abc", null), 0.0)
        assertEquals(14.0, sanitizeStoredVatRate(null, Double.NaN), 0.0)
        assertEquals(14.0, sanitizeStoredVatRate(null, Double.POSITIVE_INFINITY), 0.0)
        assertEquals(14.0, sanitizeStoredVatRate(null, null), 0.0)
    }

    @Test
    fun exactStoredVatRateWinsOverLegacyValue() {
        assertEquals(12.5, sanitizeStoredVatRate("12.5", 7.5), 0.0)
        // النص الدقيق التالف يسقط إلى القيمة القديمة السليمة.
        assertEquals(7.5, sanitizeStoredVatRate("abc", 7.5), 0.0)
    }

    // ---------------- استعادة الافتراضي ----------------

    @Test
    fun restoreDefaultsResetsFeaturesButKeepsStoreData() {
        val custom =
            AppSettings(
                isDarkMode = true,
                businessSector = "PHARMACY",
                showProductsCard = false,
                enableVatTax = false,
                vatRatePercent = 5.0,
                enableSoundEffects = false,
                enableBarcodeBeep = false,
                requireOpeningCash = true,
                currentCashierName = "أحمد",
                autoBackupEnabled = true,
                autoBackupOnExit = true,
                autoBackupIntervalHours = 6,
                backupDirectoryUri = "content://backup/tree",
                storeName = "متجر النور",
                currencySymbol = "ر.س",
                storeLogoUri = "/data/logo.png",
                customCategories = setOf("حلويات", "مشروبات"),
            )

        val restored = custom.withFeatureDefaults()

        // ما يجب أن يعود للافتراضي
        assertFalse(restored.requireOpeningCash)
        assertTrue(restored.showProductsCard)
        assertTrue(restored.enableVatTax)
        assertEquals(14.0, restored.vatRatePercent, 0.0)
        assertTrue(restored.enableSoundEffects)
        assertTrue(restored.enableBarcodeBeep)
        assertEquals("GENERAL", restored.businessSector)
        // ما يجب أن يبقى كما هو
        assertTrue(restored.isDarkMode)
        assertEquals("أحمد", restored.currentCashierName)
        assertTrue(restored.autoBackupEnabled)
        assertTrue(restored.autoBackupOnExit)
        assertEquals(6, restored.autoBackupIntervalHours)
        assertEquals("content://backup/tree", restored.backupDirectoryUri)
        assertEquals("متجر النور", restored.storeName)
        assertEquals("ر.س", restored.currencySymbol)
        assertEquals("/data/logo.png", restored.storeLogoUri)
        assertEquals(setOf("حلويات", "مشروبات"), restored.customCategories)
    }
}
