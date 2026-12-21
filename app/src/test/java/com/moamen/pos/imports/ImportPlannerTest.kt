package com.moamen.pos.imports

import com.moamen.pos.domain.imports.CsvReader
import com.moamen.pos.domain.imports.DuplicatePolicy
import com.moamen.pos.domain.imports.ExistingItem
import com.moamen.pos.domain.imports.ImportError
import com.moamen.pos.domain.imports.ImportField
import com.moamen.pos.domain.imports.ImportPlan
import com.moamen.pos.domain.imports.ImportPlanner
import com.moamen.pos.domain.imports.ImportSnapshot
import com.moamen.pos.domain.imports.ImportTarget
import com.moamen.pos.domain.imports.RowAction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** تخطيط الاستيراد (المرحلة 5ج): ملف فيه مكررات وتكلفة وضريبة، بلا كتابة. */
class ImportPlannerTest {
    private val productMapping =
        mapOf(
            ImportField.NAME to 0,
            ImportField.BARCODE to 1,
            ImportField.PRICE to 2,
            ImportField.COST to 3,
            ImportField.OPENING_QTY to 4,
            ImportField.TAX_RATE to 5,
            ImportField.MIN_ALERT to 6,
        )

    private val header = "name,barcode,price,cost,opening,tax,min\n"

    private fun snapshot(
        items: List<ExistingItem> = emptyList(),
        usedBarcodes: Set<String> = emptySet(),
        taxByBp: Map<Long, Long> = mapOf(1400L to 7L),
        taxByName: Map<String, Long> = mapOf("vat" to 7L),
    ) = ImportSnapshot(items, usedBarcodes + items.mapNotNull { it.barcode }, taxByBp, taxByName)

    private fun plan(
        csv: String,
        policy: DuplicatePolicy = DuplicatePolicy.SKIP,
        target: ImportTarget = ImportTarget.PRODUCTS,
        snapshot: ImportSnapshot = snapshot(),
        mapping: Map<ImportField, Int> = productMapping,
    ): ImportPlan =
        ImportPlanner(target, policy, mapping) { raw -> raw.trim().ifEmpty { null } }
            .plan(CsvReader.parse(header + csv), snapshot)

    @Test
    fun newRowsAreCreatedWithValuesInStoredUnits() {
        val row = plan("Tea,6221,12.5,7.25,10,14,2").rows.single()
        assertEquals(RowAction.CREATE, row.action)
        assertEquals(1250L, row.values.price)
        assertEquals(725_000L, row.values.costMilli) // 7.25 جنيه = 725 قرش = 725000 ميلي-قرش
        assertEquals(10_000L, row.values.openingQty)
        assertEquals(2000L, row.values.minAlert)
        assertEquals(7L, row.values.taxRateId)
        assertNull(row.values.newTaxBasisPoints)
    }

    @Test
    fun unknownTaxRateIsPlannedForCreationNotCreatedSilently() {
        val result = plan("A,1,5,,,5\nB,2,5,,,5\nC,3,5,,,8.5")
        assertEquals(listOf(500L, 850L), result.newTaxRates)
        assertNull(result.rows[0].values.taxRateId)
    }

    @Test
    fun taxRateMatchesByNameToo() {
        val row = plan("A,1,5,,,VAT").rows.single()
        assertEquals(7L, row.values.taxRateId)
    }

    @Test
    fun badTaxValueIsAnError() {
        val row = plan("A,1,5,,,abc").rows.single()
        assertEquals(ImportError.BAD_NUMBER, row.error)
        assertEquals(ImportField.TAX_RATE, row.errorField)
        assertEquals(ImportError.BAD_NUMBER, plan("A,1,5,,,150").rows.single().error)
    }

    @Test
    fun duplicatesInsideTheFileAreFlaggedOnTheSecondRow() {
        val rows = plan("Tea,6221,5\nTea 2,6221,6\nCoffee,,7\n coffee ,,8").rows
        assertEquals(RowAction.CREATE, rows[0].action)
        assertEquals(ImportError.DUPLICATE_IN_FILE, rows[1].error)
        assertEquals(RowAction.CREATE, rows[2].action)
        assertEquals(ImportError.DUPLICATE_IN_FILE, rows[3].error)
    }

    @Test
    fun barcodeOwnedByAnotherTableIsRejected() {
        val result = plan("Tea,6221,5", snapshot = snapshot(usedBarcodes = setOf("6221")))
        assertEquals(ImportError.BARCODE_TAKEN, result.rows.single().error)
    }

    @Test
    fun missingNameAndMissingPriceAreErrors() {
        val rows = plan(",1,5\nTea,,").rows
        assertEquals(ImportError.MISSING_NAME, rows[0].error)
        assertEquals(ImportError.MISSING_PRICE, rows[1].error)
    }

    @Test
    fun stockItemsDoNotNeedAPrice() {
        val mapping = mapOf(ImportField.NAME to 0, ImportField.COST to 3, ImportField.OPENING_QTY to 4)
        val row = plan("Flour,,,2,50", target = ImportTarget.STOCK_ITEMS, mapping = mapping).rows.single()
        assertEquals(RowAction.CREATE, row.action)
        assertEquals(200_000L, row.values.costMilli)
        assertNull(row.values.price)
    }

    private val existing =
        ExistingItem(id = 5L, name = "Tea", barcode = "6221", price = 1000L, costMilli = 0L, hasCategory = false)

    @Test
    fun skipPolicyLeavesExistingRowsUntouchedAndNeverTouchesTheirBalance() {
        val row = plan("Tea,6221,20,9,40", DuplicatePolicy.SKIP, snapshot = snapshot(listOf(existing))).rows.single()
        assertEquals(RowAction.SKIP, row.action)
        assertEquals(5L, row.existingId)
        assertTrue(row.openingIgnored)
    }

    @Test
    fun mergeFillsOnlyEmptyFields() {
        val row = plan("Tea,6221,20,9,40", DuplicatePolicy.MERGE, snapshot = snapshot(listOf(existing))).rows.single()
        assertEquals(RowAction.CHANGE, row.action)
        assertNull(row.values.price) // السعر الموجود لا يُستبدل
        assertEquals(900_000L, row.values.costMilli) // التكلفة كانت فارغة
        assertNull(row.values.openingQty)
        assertTrue(row.openingIgnored)
    }

    @Test
    fun updateReplacesDifferingValuesAndDropsEqualOnes() {
        val same = plan("Tea,6221,10,,", DuplicatePolicy.UPDATE, snapshot = snapshot(listOf(existing))).rows.single()
        assertEquals(RowAction.SKIP, same.action)
        val changed = plan("Tea,6221,20,,", DuplicatePolicy.UPDATE, snapshot = snapshot(listOf(existing))).rows.single()
        assertEquals(RowAction.CHANGE, changed.action)
        assertEquals(2000L, changed.values.price)
        assertNull(changed.values.unit)
        assertNull(changed.values.openingQty)
    }

    @Test
    fun matchesByNameWhenTheRowHasNoBarcode() {
        val row = plan(" tea ,,20", DuplicatePolicy.UPDATE, snapshot = snapshot(listOf(existing))).rows.single()
        assertEquals(5L, row.existingId)
        assertEquals(RowAction.CHANGE, row.action)
    }

    @Test
    fun aRowWithABarcodeDoesNotMatchANamesakeThatHasADifferentBarcode() {
        val row = plan("Tea,9999,20", DuplicatePolicy.UPDATE, snapshot = snapshot(listOf(existing))).rows.single()
        assertEquals(RowAction.CREATE, row.action)
    }

    @Test
    fun twoExistingItemsWithTheSameNameAreAmbiguous() {
        val twin = existing.copy(id = 6L, barcode = null)
        val other = existing.copy(id = 7L, barcode = null)
        val row = plan("Tea,,20", DuplicatePolicy.UPDATE, snapshot = snapshot(listOf(twin, other))).rows.single()
        assertEquals(ImportError.AMBIGUOUS_NAME, row.error)
    }

    @Test
    fun costAndStockLimitsAreSkippedForProductsWithoutStock() {
        val noStock = existing.copy(hasStock = false)
        val row = plan("Tea,6221,20,9,,,5", DuplicatePolicy.UPDATE, snapshot = snapshot(listOf(noStock))).rows.single()
        assertNull(row.values.costMilli)
        assertNull(row.values.minAlert)
        assertFalse(row.values.touchesStock)
    }

    @Test
    fun planCountsAndStockTouchFlag() {
        val result = plan("A,1,5,2,3\nB,,\nC,3,x")
        assertEquals(1, result.count(RowAction.CREATE))
        assertEquals(2, result.count(RowAction.ERROR))
        assertTrue(result.touchesStock)
        assertEquals(0, result.openingIgnoredCount)
    }
}
