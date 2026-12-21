package com.moamen.pos.imports

import com.moamen.pos.domain.imports.ColumnMapper
import com.moamen.pos.domain.imports.CsvReader
import com.moamen.pos.domain.imports.ImportField
import com.moamen.pos.domain.imports.ImportNumbers
import com.moamen.pos.domain.imports.ImportTarget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** قارئ CSV وأرقام الاستيراد وتخمين الأعمدة (المرحلة 5ج). */
class CsvAndNumbersTest {
    @Test
    fun readsCommaSemicolonAndTabFiles() {
        assertEquals(listOf("a", "b"), CsvReader.parse("a,b\n1,2").header)
        assertEquals(listOf("a", "b"), CsvReader.parse("a;b\n1;2").header)
        assertEquals(listOf("a", "b"), CsvReader.parse("a\tb\n1\t2").header)
        assertEquals(listOf(listOf("1", "2")), CsvReader.parse("a;b\n1;2").rows)
    }

    @Test
    fun stripsTheExcelBomAndSkipsBlankLines() {
        val table = CsvReader.parse("\uFEFFname,price\n\nfoo,5\n,\n")
        assertEquals(listOf("name", "price"), table.header)
        assertEquals(listOf(listOf("foo", "5")), table.rows)
        assertEquals(listOf(3), table.rowNumbers)
    }

    @Test
    fun quotedFieldsKeepDelimitersQuotesAndNewlines() {
        val table = CsvReader.parse("name,note\n\"a,b\",\"say \"\"hi\"\"\"\n\"two\nlines\",x\nlast,y")
        assertEquals(listOf("a,b", "say \"hi\""), table.rows[0])
        assertEquals(listOf("two\nlines", "x"), table.rows[1])
        assertEquals(listOf(2, 3, 5), table.rowNumbers)
    }

    @Test
    fun numbersAcceptArabicDigitsAndDecimalSeparators() {
        assertEquals(1250L, ImportNumbers.scaled("12.5", 2))
        assertEquals(1250L, ImportNumbers.scaled("12,5", 2))
        assertEquals(1250L, ImportNumbers.scaled("١٢٫٥", 2))
        assertEquals(1_250_000L, ImportNumbers.scaled("12.5", 5))
        assertEquals(1500L, ImportNumbers.scaled("1.5", 3))
        assertEquals(123_400L, ImportNumbers.scaled("1,234.00", 2))
    }

    @Test
    fun ambiguousNegativeAndGarbageNumbersAreRejected() {
        assertNull(ImportNumbers.parse("1,250"))
        assertNull(ImportNumbers.parse("-5"))
        assertNull(ImportNumbers.parse("abc"))
        assertNull(ImportNumbers.parse("5 kg"))
        assertNull(ImportNumbers.parse("99999999999"))
        assertNull(ImportNumbers.parse(""))
    }

    @Test
    fun roundingIsHalfUpWithoutDouble() {
        assertEquals(1001L, ImportNumbers.scaled("10.005", 2))
        assertEquals(1000L, ImportNumbers.scaled("10.004", 2))
    }

    @Test
    fun percentSignIsIgnored() {
        assertEquals(1400L, ImportNumbers.scaled("14%", 2))
    }

    @Test
    fun mapperPrefersExactMatchesThenPrefixesAndNeverReusesAColumn() {
        val synonyms =
            mapOf(
                ImportField.NAME to listOf("name", "item"),
                ImportField.PRICE to listOf("price"),
                ImportField.COST to listOf("cost"),
                ImportField.BARCODE to listOf("barcode"),
            )
        val mapping = ColumnMapper.guess(listOf("Item Name", "Price (EGP)", "COST", "Barcode", "Price 2"), synonyms, ImportTarget.PRODUCTS)
        assertEquals(1, mapping[ImportField.PRICE])
        assertEquals(2, mapping[ImportField.COST])
        assertEquals(3, mapping[ImportField.BARCODE])
        assertEquals(0, mapping[ImportField.NAME])
    }

    @Test
    fun mapperHidesFieldsThatDoNotBelongToTheTarget() {
        val synonyms = mapOf(ImportField.PRICE to listOf("price"), ImportField.NAME to listOf("name"))
        val mapping = ColumnMapper.guess(listOf("name", "price"), synonyms, ImportTarget.STOCK_ITEMS)
        assertNull(mapping[ImportField.PRICE])
        assertEquals(0, mapping[ImportField.NAME])
    }

    @Test
    fun percentNameShowsWholeAndFractionalRates() {
        assertEquals("14%", ImportNumbers.percentName(1400))
        assertEquals("8.5%", ImportNumbers.percentName(850))
        assertEquals("2.25%", ImportNumbers.percentName(225))
    }
}
