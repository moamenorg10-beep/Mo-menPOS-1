package com.moamen.pos

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.moamen.pos.data.AppDatabase
import com.moamen.pos.data.ProductStockLinkValidator
import com.moamen.pos.data.model.Product
import com.moamen.pos.util.BackupHelper
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ProductStockIntegrityAuditTest {
    private lateinit var db: AppDatabase

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db =
            Room
                .inMemoryDatabaseBuilder(context, AppDatabase::class.java)
                .allowMainThreadQueries()
                .build()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `validateAll detects invalid products in database scan simulation`() =
        runTest {
            val invalidProduct =
                Product(
                    id = 10L,
                    name = "منتج بدون صنف مخزون",
                    price = 2000L,
                    trackingMode = "SIMPLE",
                    stockItemId = null,
                )
            db.posDao().insertProductNew(invalidProduct)

            val products = db.posDao().getAllProductsSync()
            val stockItems = db.posDao().getAllIngredientsSync().associateBy { it.id }
            val recipes = db.posDao().getAllRecipesSync().groupBy { it.productId }

            val violations = ProductStockLinkValidator.validateAll(products, stockItems, recipes)
            assertEquals(1, violations.size)
            assertEquals(ProductStockLinkValidator.RULE_STOCK_ITEM_REQUIRED, violations[0].rule)
            assertEquals(10L, violations[0].productId)
        }

    @Test
    fun `backup validation correctly rejects backups with stock link violations`() =
        runTest {
            val backupData =
                BackupHelper.FullBackupData(
                    products =
                        listOf(
                            Product(id = 1L, name = "منتج مخالف", price = 1000L, trackingMode = "SIMPLE", stockItemId = null),
                        ),
                    stockItems = emptyList(),
                    recipes = emptyList(),
                )

            val violations =
                ProductStockLinkValidator.validateAll(
                    backupData.products,
                    backupData.stockItems.associateBy { it.id },
                    backupData.recipes.groupBy { it.productId },
                )

            assertFalse("Backup must have violations", violations.isEmpty())
            assertEquals(ProductStockLinkValidator.RULE_STOCK_ITEM_REQUIRED, violations[0].rule)
        }
}
