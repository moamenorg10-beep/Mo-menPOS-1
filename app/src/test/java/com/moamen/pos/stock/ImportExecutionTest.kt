package com.moamen.pos.stock

import com.moamen.pos.StockTestBase
import com.moamen.pos.domain.imports.CsvReader
import com.moamen.pos.domain.imports.DuplicatePolicy
import com.moamen.pos.domain.imports.ImportField
import com.moamen.pos.domain.imports.ImportRequest
import com.moamen.pos.domain.imports.ImportTarget
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

/** تنفيذ معالج الاستيراد (خطة Aronium 5ج) على قاعدة حقيقية: مكرر داخل الملف، تكلفة، رصيد افتتاحي، سياسة المكرر. */
class ImportExecutionTest : StockTestBase() {
    private val mapping =
        mapOf(ImportField.NAME to 0, ImportField.COST to 1, ImportField.UNIT to 2, ImportField.OPENING_QTY to 3)

    private fun request(
        csv: String,
        policy: DuplicatePolicy,
    ) = ImportRequest(
        target = ImportTarget.STOCK_ITEMS,
        policy = policy,
        mapping = mapping,
        table = CsvReader.parse(csv),
        createMissingTaxRates = false,
        defaultUnit = "pcs",
        userId = null,
    )

    @Test
    fun newRowsGetCostUnitAndOpeningBalanceAndDuplicatesInTheFileAreRejected() =
        runBlocking {
            val csv = "name,cost,unit,opening\nCoffee,12.5,kg,4\nTea,3,kg,2\nCoffee,9,kg,1\n"

            val outcome = dao.executeImport(request(csv, DuplicatePolicy.SKIP))

            assertEquals(2, outcome.created)
            assertEquals(1, outcome.failed)
            val coffee = dao.getAllIngredientsSync().single { it.name == "Coffee" }
            assertEquals(c(12.5), coffee.costPerUnitMilli)
            assertEquals(q(4.0), coffee.stockQuantity)
            assertLedger(coffee.id)
        }

    @Test
    fun existingItemIsSkippedOrUpdatedPerPolicyAndOpeningBalanceNeverOverwritesStock() =
        runBlocking {
            dao.executeImport(request("name,cost,unit,opening\nMilk,5,L,10\n", DuplicatePolicy.SKIP))

            val skipped = dao.executeImport(request("name,cost,unit,opening\nMilk,7,L,99\n", DuplicatePolicy.SKIP))
            assertEquals(0, skipped.changed)
            assertEquals(c(5.0), dao.getAllIngredientsSync().single { it.name == "Milk" }.costPerUnitMilli)

            val updated = dao.executeImport(request("name,cost,unit,opening\nMilk,7,L,99\n", DuplicatePolicy.UPDATE))
            assertEquals(1, updated.changed)
            val milk = dao.getAllIngredientsSync().single { it.name == "Milk" }
            assertEquals(c(7.0), milk.costPerUnitMilli)
            assertEquals(q(10.0), milk.stockQuantity)
            assertLedger(milk.id)
        }
}
