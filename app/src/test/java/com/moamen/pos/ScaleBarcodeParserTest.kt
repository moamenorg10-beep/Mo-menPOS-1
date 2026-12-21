package com.moamen.pos

import com.moamen.pos.domain.stock.ScaleBarcodeConfig
import com.moamen.pos.domain.stock.ScaleBarcodeParser
import com.moamen.pos.domain.stock.ScaleParse
import com.moamen.pos.domain.stock.ScaleValueKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/** باركود الميزان (المرحلة 5د): البادئات، رقم الفحص، الوزن والسعر، وتقريب الكمية. */
class ScaleBarcodeParserTest {
    // رقم الفحص بصيغة مستقلة عن التنفيذ: من اليمين الخانة الأولى بوزن 3 ثم 1 بالتناوب
    private fun withCheck(body12: String): String {
        val sum = body12.reversed().mapIndexed { i, c -> (c - '0') * (if (i % 2 == 0) 3 else 1) }.sum()
        return body12 + ((10 - sum % 10) % 10)
    }

    private fun item(
        barcode: String,
        config: ScaleBarcodeConfig = ScaleBarcodeConfig(),
    ) = ScaleBarcodeParser.parse(barcode, config) as ScaleParse.Item

    @Test
    fun aWeightBarcodeGivesTheProductCodeAndTheGrams() {
        val parsed = item(withCheck("210012301250"))
        assertEquals(ScaleParse.Item("00123", ScaleValueKind.WEIGHT, 1250L), parsed)
        assertEquals(1250L, ScaleBarcodeParser.quantityMilli(parsed, 9999L))
    }

    @Test
    fun aPriceBarcodeDividesThePriceByTheUnitPrice() {
        val price = ScaleBarcodeConfig(valueKind = ScaleValueKind.PRICE)
        val parsed = item(withCheck("205432101500"), price)
        assertEquals(ScaleValueKind.PRICE, parsed.kind)
        assertEquals(1500L, parsed.value)
        assertEquals(600L, ScaleBarcodeParser.quantityMilli(parsed, 2500L))
        assertEquals(500L, ScaleBarcodeParser.quantityMilli(parsed, 3000L))
    }

    @Test
    fun priceQuantityRoundsHalfUpOnceAndNeverFailsOnZero() {
        val price = ScaleBarcodeConfig(valueKind = ScaleValueKind.PRICE)
        assertEquals(333L, ScaleBarcodeParser.quantityMilli(item(withCheck("205432101000"), price), 3000L))
        assertEquals(667L, ScaleBarcodeParser.quantityMilli(item(withCheck("205432102000"), price), 3000L))
        assertEquals(1L, ScaleBarcodeParser.quantityMilli(item(withCheck("205432100001"), price), 2000L))
        assertEquals(0L, ScaleBarcodeParser.quantityMilli(item(withCheck("205432101000"), price), 0L))
        assertEquals(0L, ScaleBarcodeParser.quantityMilli(item(withCheck("205432101000"), price), -5L))
    }

    @Test
    fun onlyPrefixesInsideTheConfiguredRangeAreScaleBarcodes() {
        assertEquals(ScaleParse.NotScale, ScaleBarcodeParser.parse(withCheck("190012301250")))
        assertTrue(ScaleBarcodeParser.parse(withCheck("200012301250")) is ScaleParse.Item)
        assertTrue(ScaleBarcodeParser.parse(withCheck("290012301250")) is ScaleParse.Item)
        assertEquals(ScaleParse.NotScale, ScaleBarcodeParser.parse(withCheck("300012301250")))
        assertEquals(ScaleParse.NotScale, ScaleBarcodeParser.parse("4006381333931"))
    }

    @Test
    fun aWrongCheckDigitIsRejectedInsteadOfAddingAWrongQuantity() {
        val good = withCheck("210012301250")
        val wrong = good.dropLast(1) + ((good.last() - '0' + 1) % 10)
        assertEquals(ScaleParse.BadCheckDigit, ScaleBarcodeParser.parse(wrong))
        assertTrue(ScaleBarcodeParser.hasValidCheckDigit("4006381333931"))
        assertFalse(ScaleBarcodeParser.hasValidCheckDigit("4006381333932"))
    }

    @Test
    fun malformedInputIsNotAScaleBarcode() {
        for (bad in listOf("", "21001230125", "21001230125a0", "21001230125000", "abcdefghijklm")) {
            assertEquals(bad, ScaleParse.NotScale, ScaleBarcodeParser.parse(bad))
        }
        assertTrue(ScaleBarcodeParser.parse("  " + withCheck("210012301250") + " ") is ScaleParse.Item)
    }

    @Test
    fun aCustomLayoutChangesTheFieldWidths() {
        val config = ScaleBarcodeConfig(prefixFrom = 28, prefixTo = 28, pluDigits = 4, valueDigits = 6)
        val parsed = item(withCheck("280042001500"), config)
        assertEquals("0042", parsed.plu)
        assertEquals(1500L, parsed.value)
        assertEquals(ScaleParse.NotScale, ScaleBarcodeParser.parse(withCheck("290042001500"), config))
    }

    @Test
    fun aLayoutThatIsNotThirteenDigitsIsRejectedAtConstruction() {
        val failed = runCatching { ScaleBarcodeConfig(pluDigits = 6, valueDigits = 5) }.isFailure
        assertTrue(failed)
    }

    @Test
    fun productCodesMatchIgnoringLeadingZeros() {
        assertTrue(ScaleBarcodeParser.pluMatches("00123", "123"))
        assertTrue(ScaleBarcodeParser.pluMatches("0", "00000"))
        assertFalse(ScaleBarcodeParser.pluMatches("00124", "123"))
    }

    @Test
    fun randomBarcodesRoundTripTheirFields() {
        val random = Random(5)
        repeat(500) {
            val prefix = random.nextInt(20, 30)
            val plu = random.nextInt(0, 100_000).toString().padStart(5, '0')
            val value = random.nextInt(0, 100_000).toString().padStart(5, '0')
            val code = withCheck("$prefix$plu$value")
            assertEquals(ScaleParse.Item(plu, ScaleValueKind.WEIGHT, value.toLong()), ScaleBarcodeParser.parse(code))
            val tampered = code.dropLast(1) + ((code.last() - '0' + 1 + random.nextInt(9)) % 10)
            assertEquals(tampered != code, ScaleBarcodeParser.parse(tampered) == ScaleParse.BadCheckDigit)
        }
    }

    @Test
    fun settingsGiveTheDefaultConfigWhenUntouched() {
        assertEquals(ScaleBarcodeConfig(), ScaleBarcodeConfig.fromSettings(20, 29, 5, carriesPrice = false))
        assertEquals(ScaleValueKind.PRICE, ScaleBarcodeConfig.fromSettings(20, 29, 5, carriesPrice = true).valueKind)
    }

    @Test
    fun settingsAreClampedAndTheValueTakesWhatTheCodeLeaves() {
        val swapped = ScaleBarcodeConfig.fromSettings(prefixFrom = 39, prefixTo = 30, pluDigits = 6, carriesPrice = false)
        assertEquals(30, swapped.prefixFrom)
        assertEquals(39, swapped.prefixTo)
        assertEquals(4, swapped.valueDigits)
        val low = ScaleBarcodeConfig.fromSettings(-5, 250, 2, carriesPrice = false)
        assertEquals(0, low.prefixFrom)
        assertEquals(99, low.prefixTo)
        assertEquals(4, low.pluDigits)
        assertEquals(6, low.valueDigits)
        assertEquals(4, ScaleBarcodeConfig.fromSettings(20, 29, 9, carriesPrice = false).valueDigits)
    }

    @Test
    fun everyAllowedCodeLengthStillMakesA13DigitLabel() {
        (ScaleBarcodeConfig.MIN_PLU_DIGITS..ScaleBarcodeConfig.MAX_PLU_DIGITS).forEach { plu ->
            val config = ScaleBarcodeConfig.fromSettings(20, 29, plu, carriesPrice = false)
            val body = "21" + "1".repeat(plu) + "7".repeat(config.valueDigits)
            val parsed = item(withCheck(body), config)
            assertEquals("1".repeat(plu), parsed.plu)
            assertEquals("7".repeat(config.valueDigits).toLong(), parsed.value)
        }
    }
}
