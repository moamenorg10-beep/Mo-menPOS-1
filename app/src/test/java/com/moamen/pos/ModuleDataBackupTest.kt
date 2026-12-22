package com.moamen.pos

import com.moamen.pos.data.SyncPolicy
import com.moamen.pos.data.model.OrderItemIngredient
import com.moamen.pos.data.model.ProductBarcode
import com.moamen.pos.data.model.Recipe
import com.moamen.pos.data.model.StockBatch
import com.moamen.pos.data.model.VariantRecipe
import com.moamen.pos.data.repository.PosRepository
import com.moamen.pos.domain.feature.FeatureId
import com.moamen.pos.domain.feature.FeatureRegistry
import com.moamen.pos.util.AppSettings
import com.moamen.pos.util.BackupHelper
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * المرحلة 0: بيانات وحدة معطّلة تبقى في النسخة الاحتياطية وتُستعاد كاملة. التصدير والاستعادة لا يقرآن الإعدادات
 * ولا الخطة، فإيقاف الوحدة (أو خروجها من الخطة) لا يُسقط جداولها من النسخة. ويضمن الاختبار الأخير أن كل جدول
 * جديد لوحدة متزامنة له قسم في النسخة، فلا تُضاف وحدة بياناتها خارج النسخ الاحتياطي.
 */
class ModuleDataBackupTest : StockTestBase() {
    /** جدول الوحدة ← مفتاح قسمه في JSON. الجداول المحلية فقط (المزامنة) لا تدخل النسخة عمداً. */
    private val backupKeys =
        mapOf(
            "recipes" to "recipes",
            "variant_recipes" to "variantRecipes",
            "order_item_ingredients" to "orderItemIngredients",
            "stock_batches" to "stockBatches",
            "loyalty_tiers" to "loyaltyTiers",
            "table_claims" to "tableClaims",
            "product_barcodes" to "productBarcodes",
            "promotions" to "promotions",
            "promotion_items" to "promotionItems",
            "customer_discounts" to "customerDiscounts",
            "price_lists" to "priceLists",
            "price_list_items" to "priceListItems",
        )

    private fun backupWithModuleData() =
        BackupHelper.FullBackupData(
            version = BackupHelper.FORMAT_VERSION,
            productBarcodes = listOf(ProductBarcode(id = 1, productId = 10, barcode = "EX-1", uuid = "pb-uuid-1", updatedAt = 5L)),
            recipes = listOf(Recipe(id = 1, productId = 10, stockItemId = 20, quantityRequired = 1500)),
            variantRecipes = listOf(VariantRecipe(id = 1, variantId = 30, stockItemId = 20, quantityRequired = 250)),
            orderItemIngredients = listOf(OrderItemIngredient(id = 1, orderItemId = 40, stockItemId = 20, quantityPerUnit = 500)),
            stockBatches =
                listOf(
                    StockBatch(
                        id = 1,
                        itemId = 20,
                        batchNumber = "B1",
                        expiryDate = "2027-01-31",
                        qtyRemaining = 4000,
                        unitCostMilli = 1250,
                    ),
                ),
        )

    @Test
    fun recipesAndBatchesOfDisabledModulesSurviveExportAndRestoreOnARealDatabase() =
        runBlocking {
            val repo = PosRepository(dao)
            val settings = AppSettings(enableRecipes = false, enableBatchTracking = false)
            assertFalse(settings.enableRecipes || settings.enableBatchTracking)

            val sugar = newSimpleProduct("Sugar", 100.0, mode = "BATCH", batch = "B-01", expiry = "2027-01-01")
            val flour = newSimpleProduct("Flour", 50.0)
            dao.insertRecipe(Recipe(productId = sugar.id, stockItemId = flour.stockItemId ?: 0L, quantityRequired = q(1.5)))

            val sugarItem = sugar.stockItemId ?: 0L
            val recipesBefore = dao.getAllRecipesSync().map { Triple(it.productId, it.stockItemId, it.quantityRequired) }
            val batchesBefore = dao.getAllBatchesForItem(sugarItem).map { it.batchNumber to it.qtyRemaining }
            assertTrue("setup must create module data", recipesBefore.isNotEmpty() && batchesBefore.isNotEmpty())

            val json = BackupHelper.createFullBackupJson(repo.exportFullBackupData())
            repo.restoreFullDatabase(BackupHelper.parseFullBackupJson(json))

            assertEquals(recipesBefore, dao.getAllRecipesSync().map { Triple(it.productId, it.stockItemId, it.quantityRequired) })
            assertEquals(batchesBefore, dao.getAllBatchesForItem(sugarItem).map { it.batchNumber to it.qtyRemaining })
            assertLedger(sugarItem)
        }

    @Test
    fun moduleDataSurvivesAJsonRoundTrip() {
        val original = backupWithModuleData()
        val restored = BackupHelper.parseFullBackupJson(BackupHelper.createFullBackupJson(original))
        assertEquals(original.recipes.map { it.copy(updatedAt = 0) }, restored.recipes.map { it.copy(updatedAt = 0) })
        assertEquals(original.variantRecipes.map { it.copy(updatedAt = 0) }, restored.variantRecipes.map { it.copy(updatedAt = 0) })
        assertEquals(original.orderItemIngredients, restored.orderItemIngredients)
        assertEquals(original.stockBatches, restored.stockBatches)
        assertEquals(original.productBarcodes, restored.productBarcodes)
    }

    @Test
    fun everySyncedModuleTableHasASectionInTheBackup() {
        val json = JSONObject(BackupHelper.createFullBackupJson(backupWithModuleData()))
        val synced =
            FeatureRegistry.default.all
                .flatMap { it.tables }
                .filter { SyncPolicy.tables.getValue(it).scope == SyncPolicy.Scope.SYNCED }
        assertTrue("module tables without a backup key mapping: ${synced - backupKeys.keys}", backupKeys.keys.containsAll(synced))
        backupKeys.values.forEach { assertTrue("backup has no '$it' section", json.has(it)) }
    }

    @Test
    fun syncInfrastructureIsTheOnlyModuleDataLeftOutOfTheBackup() {
        val local =
            FeatureRegistry.default.all
                .flatMap { it.tables }
                .filter { SyncPolicy.tables.getValue(it).scope == SyncPolicy.Scope.LOCAL_ONLY }
                .toSet()
        val localModuleData =
            setOf(FeatureId.SYNC, FeatureId.STOCK_COUNT)
                .flatMap { FeatureRegistry.default[it].tables }
                .toSet()
        assertEquals(localModuleData, local)
    }
}
