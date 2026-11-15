package com.moamen.pos.stock

import com.moamen.pos.StockTestBase
import com.moamen.pos.checkoutPaid
import com.moamen.pos.data.model.*
import com.moamen.pos.data.repository.PosRepository
import com.moamen.pos.util.BackupHelper
import com.moamen.pos.util.Money
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

/**
 * متغيرات المنتج بوصفة/مخزون خاص (كريب بانيه: جبنة موتزاريلا / رومي / خضروات ...).
 */
class VariantRecipeTest : StockTestBase() {
    private class Crepe(
        val product: Product,
        val dough: Long,
        val breading: Long,
        val mozzarella: Long,
        val roumi: Long,
        val veg: Long,
    )

    private suspend fun stockItem(
        name: String,
        unit: String,
        cost: Double,
        opening: Double,
    ): Long =
        dao.createStockItemWithOpening(
            StockItem(name = name, unit = unit, costPerUnitMilli = c(cost), stockQuantity = 0L, minStockAlert = 0L),
            q(opening),
        )

    /** كريب بانيه: وصفة المنتج = عجينة 0.1 + بقسماط 0.02. */
    private suspend fun newCrepe(mozzarellaStock: Double = 5.0): Crepe {
        val dough = stockItem("عجينة", "كجم", 10.0, 10.0)
        val breading = stockItem("بقسماط", "كجم", 20.0, 10.0)
        val mozzarella = stockItem("جبنة موتزاريلا", "كجم", 100.0, mozzarellaStock)
        val roumi = stockItem("جبنة رومي", "كجم", 80.0, 5.0)
        val veg = stockItem("خضروات", "كجم", 15.0, 5.0)
        val productId =
            dao.createProductWithStock(
                Product(name = "كريب بانيه", price = m(50.0), trackingMode = "RECIPE"),
                null,
                0L,
                listOf(dough to q(0.1), breading to q(0.02)),
            )
        return Crepe(dao.getProductById(productId)!!, dough, breading, mozzarella, roumi, veg)
    }

    private suspend fun stock(id: Long): Long = dao.getStockItemById(id)!!.stockQuantity

    @Test
    fun variantUsesProductRecipePlusItsOwnLinkedItem() =
        runBlocking {
            val crepe = newCrepe()
            val variantId =
                dao.saveRecipeVariant(
                    crepe.product.id,
                    0L,
                    "جبنة موتزاريلا",
                    "",
                    m(55.0),
                    VariantStockMode.PRODUCT_RECIPE,
                    crepe.mozzarella,
                    q(0.05),
                    emptyList(),
                )
            assertTrue(variantId > 0L)
            val variant = dao.getProductVariant(variantId)!!

            val orderId =
                PosRepository(dao).checkoutPaid(
                    cartItems = listOf(CartItem(product = crepe.product, quantity = q(2.0), variant = variant)),
                    taxRate = 0.0,
                    paymentMethod = "CASH",
                )
            assertTrue(orderId > 0L)

            // وصفة المنتج x2 + الجبنة المرتبطة بالمتغير x2
            assertEquals(q(10.0) - q(0.2), stock(crepe.dough))
            assertEquals(q(10.0) - q(0.04), stock(crepe.breading))
            assertEquals(q(5.0) - q(0.1), stock(crepe.mozzarella))
            assertEquals(q(5.0), stock(crepe.roumi))
            assertEquals(q(5.0), stock(crepe.veg))

            val item = dao.getOrderItemsForOrderSync(orderId).single()
            assertEquals(variantId, item.variantId)
            assertEquals("جبنة موتزاريلا", item.variantName)
            assertEquals(m(55.0), item.unitPrice)
            val expectedUnitCost =
                Money.costForQty(q(0.1), c(10.0)) +
                    Money.costForQty(q(0.02), c(20.0)) + Money.costForQty(q(0.05), c(100.0))
            assertEquals(expectedUnitCost, item.unitCostQirsh)

            listOf(crepe.dough, crepe.breading, crepe.mozzarella).forEach { assertLedger(it) }
        }

    @Test
    fun variantWithOwnRecipeReplacesProductRecipe() =
        runBlocking {
            val crepe = newCrepe()
            val variantId =
                dao.saveRecipeVariant(
                    crepe.product.id,
                    0L,
                    "خضروات",
                    "",
                    null,
                    VariantStockMode.OWN_RECIPE,
                    null,
                    q(1.0),
                    listOf(crepe.dough to q(0.1), crepe.veg to q(0.08)),
                )
            assertTrue(variantId > 0L)
            val variant = dao.getProductVariant(variantId)!!

            val orderId =
                PosRepository(dao).checkoutPaid(
                    cartItems = listOf(CartItem(product = crepe.product, quantity = q(1.0), variant = variant)),
                    taxRate = 0.0,
                    paymentMethod = "CASH",
                )
            assertTrue(orderId > 0L)

            assertEquals(q(10.0) - q(0.1), stock(crepe.dough))
            assertEquals(q(5.0) - q(0.08), stock(crepe.veg))
            // وصفة المنتج لا تُطبّق: البقسماط لم يُمس
            assertEquals(q(10.0), stock(crepe.breading))
            // السعر فارغ => سعر المنتج
            assertEquals(m(50.0), dao.getOrderItemsForOrderSync(orderId).single().unitPrice)
        }

    @Test
    fun cancelAndReturnRestoreVariantStock() =
        runBlocking {
            val crepe = newCrepe()
            val variantId =
                dao.saveRecipeVariant(
                    crepe.product.id,
                    0L,
                    "جبنة رومي",
                    "",
                    null,
                    VariantStockMode.PRODUCT_RECIPE,
                    crepe.roumi,
                    q(0.06),
                    emptyList(),
                )
            val variant = dao.getProductVariant(variantId)!!
            val repo = PosRepository(dao)
            val orderId =
                repo.checkoutPaid(
                    cartItems = listOf(CartItem(product = crepe.product, quantity = q(3.0), variant = variant)),
                    taxRate = 0.0,
                    paymentMethod = "CASH",
                )
            assertTrue(orderId > 0L)
            assertEquals(q(5.0) - q(0.18), stock(crepe.roumi))

            assertTrue(dao.executeCancelOrderTransaction(orderId))
            assertEquals(q(5.0), stock(crepe.roumi))
            assertEquals(q(10.0), stock(crepe.dough))
            assertEquals(q(10.0), stock(crepe.breading))
            assertLedger(crepe.roumi)
        }

    @Test
    fun insufficientLinkedStockRejectsWholeSaleWithoutPartialWrites() =
        runBlocking {
            val crepe = newCrepe(mozzarellaStock = 0.04) // أقل من 0.05 المطلوبة لوحدة واحدة
            val variantId =
                dao.saveRecipeVariant(
                    crepe.product.id,
                    0L,
                    "جبنة موتزاريلا",
                    "",
                    null,
                    VariantStockMode.PRODUCT_RECIPE,
                    crepe.mozzarella,
                    q(0.05),
                    emptyList(),
                )
            val variant = dao.getProductVariant(variantId)!!

            val orderId =
                PosRepository(dao).checkoutPaid(
                    cartItems = listOf(CartItem(product = crepe.product, quantity = q(1.0), variant = variant)),
                    taxRate = 0.0,
                    paymentMethod = "CASH",
                )
            assertTrue(orderId <= 0L)
            assertEquals(q(10.0), stock(crepe.dough))
            assertEquals(q(0.04), stock(crepe.mozzarella))
            assertEquals(0, count("orders"))
        }

    @Test
    fun disablingAutoRecipeDeductionStillDeductsVariantLinkedItem() =
        runBlocking {
            val crepe = newCrepe()
            val variantId =
                dao.saveRecipeVariant(
                    crepe.product.id,
                    0L,
                    "جبنة موتزاريلا",
                    "",
                    null,
                    VariantStockMode.PRODUCT_RECIPE,
                    crepe.mozzarella,
                    q(0.05),
                    emptyList(),
                )
            val variant = dao.getProductVariant(variantId)!!

            val orderId =
                PosRepository(dao).checkoutPaid(
                    cartItems = listOf(CartItem(product = crepe.product, quantity = q(1.0), variant = variant)),
                    taxRate = 0.0,
                    paymentMethod = "CASH",
                    enableAutoBomDeduction = false,
                )
            assertTrue(orderId > 0L)
            assertEquals(q(10.0), stock(crepe.dough))
            assertEquals(q(10.0), stock(crepe.breading))
            assertEquals(q(5.0) - q(0.05), stock(crepe.mozzarella))
        }

    @Test
    fun variantAvailabilityIsLimitedByTightestIngredientInWholePortions() =
        runBlocking {
            val crepe = newCrepe(mozzarellaStock = 0.12) // 0.12 / 0.05 = 2.4 => وحدتان
            dao.saveRecipeVariant(
                crepe.product.id,
                0L,
                "جبنة موتزاريلا",
                "",
                null,
                VariantStockMode.PRODUCT_RECIPE,
                crepe.mozzarella,
                q(0.05),
                emptyList(),
            )
            dao.saveRecipeVariant(
                crepe.product.id,
                0L,
                "خضروات",
                "",
                null,
                VariantStockMode.OWN_RECIPE,
                null,
                q(1.0),
                listOf(crepe.veg to q(0.08)),
            )

            val views = dao.getActiveProductVariantViews(crepe.product.id).associateBy { it.variant.name }
            assertEquals(q(2.0), views.getValue("جبنة موتزاريلا").stockQuantity)
            assertTrue(views.getValue("جبنة موتزاريلا").isAvailable)
            // 5 / 0.08 = 62.5 => 62 وحدة
            assertEquals(q(62.0), views.getValue("خضروات").stockQuantity)
        }

    @Test
    fun variantWithoutAnyStockIsUnavailable() =
        runBlocking {
            val crepe = newCrepe(mozzarellaStock = 0.0)
            dao.saveRecipeVariant(
                crepe.product.id,
                0L,
                "جبنة موتزاريلا",
                "",
                null,
                VariantStockMode.PRODUCT_RECIPE,
                crepe.mozzarella,
                q(0.05),
                emptyList(),
            )
            val view = dao.getActiveProductVariantViews(crepe.product.id).single()
            assertEquals(0L, view.stockQuantity)
            assertFalse(view.isAvailable)
        }

    @Test
    fun saveRecipeVariantValidatesInputAndSupportsEditing() =
        runBlocking {
            val crepe = newCrepe()
            val id =
                dao.saveRecipeVariant(
                    crepe.product.id,
                    0L,
                    "شيدر",
                    "",
                    null,
                    VariantStockMode.OWN_RECIPE,
                    null,
                    q(1.0),
                    listOf(crepe.dough to q(0.1)),
                )
            assertTrue(id > 0L)

            // اسم مكرر / كمية صفرية / صنف غير موجود / مكون مكرر / منتج غير موجود
            assertEquals(
                -1L,
                dao.saveRecipeVariant(
                    crepe.product.id,
                    0L,
                    " شيدر ",
                    "",
                    null,
                    VariantStockMode.PRODUCT_RECIPE,
                    null,
                    q(1.0),
                    emptyList(),
                ),
            )
            assertEquals(
                -1L,
                dao.saveRecipeVariant(
                    crepe.product.id,
                    0L,
                    "رومي",
                    "",
                    null,
                    VariantStockMode.OWN_RECIPE,
                    null,
                    q(1.0),
                    listOf(crepe.dough to 0L),
                ),
            )
            assertEquals(
                -1L,
                dao.saveRecipeVariant(
                    crepe.product.id,
                    0L,
                    "رومي",
                    "",
                    null,
                    VariantStockMode.OWN_RECIPE,
                    null,
                    q(1.0),
                    listOf(9999L to q(1.0)),
                ),
            )
            assertEquals(
                -1L,
                dao.saveRecipeVariant(
                    crepe.product.id,
                    0L,
                    "رومي",
                    "",
                    null,
                    VariantStockMode.OWN_RECIPE,
                    null,
                    q(1.0),
                    listOf(crepe.dough to q(1.0), crepe.dough to q(2.0)),
                ),
            )
            assertEquals(
                -1L,
                dao.saveRecipeVariant(
                    crepe.product.id,
                    0L,
                    "رومي",
                    "",
                    null,
                    VariantStockMode.PRODUCT_RECIPE,
                    crepe.roumi,
                    0L,
                    emptyList(),
                ),
            )
            assertEquals(
                -1L,
                dao.saveRecipeVariant(
                    9999L,
                    0L,
                    "رومي",
                    "",
                    null,
                    VariantStockMode.PRODUCT_RECIPE,
                    null,
                    q(1.0),
                    emptyList(),
                ),
            )
            assertEquals(
                -1L,
                dao.saveRecipeVariant(
                    crepe.product.id,
                    0L,
                    "رومي",
                    "",
                    -5L,
                    VariantStockMode.PRODUCT_RECIPE,
                    null,
                    q(1.0),
                    emptyList(),
                ),
            )
            assertEquals(1, dao.getProductVariants(crepe.product.id).size)

            // تعديل: نفس المتغير يتحول إلى وصفة المنتج + صنف مرتبط ولا تبقى وصفته الخاصة
            assertEquals(
                id,
                dao.saveRecipeVariant(
                    crepe.product.id,
                    id,
                    "شيدر",
                    "",
                    m(60.0),
                    VariantStockMode.PRODUCT_RECIPE,
                    crepe.roumi,
                    q(0.07),
                    emptyList(),
                ),
            )
            val edited = dao.getProductVariant(id)!!
            assertEquals(VariantStockMode.PRODUCT_RECIPE, edited.stockMode)
            assertEquals(crepe.roumi, edited.linkedStockItemId)
            assertEquals(q(0.07), edited.linkedStockItemQty)
            assertEquals(m(60.0), edited.price)
            assertTrue(dao.getVariantRecipesSync(id).isEmpty())
        }

    @Test
    fun legacyOwnItemVariantsAreNotEditableThroughRecipeSave() =
        runBlocking {
            val productId = dao.insertProductNew(Product(name = "قميص", price = m(20.0), trackingMode = "SIMPLE"))
            val attrId = dao.insertProductAttribute(ProductAttribute(name = "المقاس"))
            val valueId = dao.insertProductAttributeValue(ProductAttributeValue(attributeId = attrId, value = "M"))
            val legacyId =
                dao.createProductVariantWithStock(
                    productId,
                    "M",
                    valueId.toString(),
                    "",
                    null,
                    null,
                    StockItem(name = "قميص M", unit = "قطعة", costPerUnitMilli = c(8.0), stockQuantity = 0, minStockAlert = 0),
                    q(4.0),
                    listOf(valueId),
                )
            assertTrue(legacyId > 0L)
            assertEquals(VariantStockMode.OWN_ITEM, dao.getProductVariant(legacyId)!!.stockMode)
            assertEquals(
                -1L,
                dao.saveRecipeVariant(
                    productId,
                    legacyId,
                    "M",
                    "",
                    null,
                    VariantStockMode.PRODUCT_RECIPE,
                    null,
                    q(1.0),
                    emptyList(),
                ),
            )
            assertFalse(dao.deleteRecipeVariantIfUnused(legacyId))
            // السلوك القديم: المتاح = رصيد صنف المتغير
            val view = dao.getActiveProductVariantViews(productId).single()
            assertEquals(q(4.0), view.stockQuantity)
        }

    @Test
    fun soldVariantCannotBeDeletedAndStockItemsInUseCannotBeDeleted() =
        runBlocking {
            val crepe = newCrepe()
            val variantId =
                dao.saveRecipeVariant(
                    crepe.product.id,
                    0L,
                    "جبنة موتزاريلا",
                    "",
                    null,
                    VariantStockMode.OWN_RECIPE,
                    crepe.mozzarella,
                    q(0.05),
                    listOf(crepe.veg to q(0.08)),
                )
            // الأصناف المستخدمة في متغير لا تُحذف
            assertFalse(dao.deleteStockItemIfUnused(crepe.mozzarella))
            assertFalse(dao.deleteStockItemIfUnused(crepe.veg))

            val variant = dao.getProductVariant(variantId)!!
            val orderId =
                PosRepository(dao).checkoutPaid(
                    cartItems = listOf(CartItem(product = crepe.product, quantity = q(1.0), variant = variant)),
                    taxRate = 0.0,
                    paymentMethod = "CASH",
                )
            assertTrue(orderId > 0L)
            assertFalse(dao.deleteRecipeVariantIfUnused(variantId))
            assertNotNull(dao.getProductVariant(variantId))

            val unusedId =
                dao.saveRecipeVariant(
                    crepe.product.id,
                    0L,
                    "رومي",
                    "",
                    null,
                    VariantStockMode.PRODUCT_RECIPE,
                    null,
                    q(1.0),
                    emptyList(),
                )
            assertTrue(dao.deleteRecipeVariantIfUnused(unusedId))
            assertNull(dao.getProductVariant(unusedId))
        }

    @Test
    fun staleCartVariantUsesTheSavedRecipeAtCheckout() =
        runBlocking {
            val crepe = newCrepe()
            val variantId =
                dao.saveRecipeVariant(
                    crepe.product.id,
                    0L,
                    "جبنة",
                    "",
                    null,
                    VariantStockMode.PRODUCT_RECIPE,
                    crepe.mozzarella,
                    q(0.05),
                    emptyList(),
                )
            val inCart = dao.getProductVariant(variantId)!!
            // الوصفة تتغير بعد وضع المتغير في السلة
            dao.saveRecipeVariant(
                crepe.product.id,
                variantId,
                "جبنة",
                "",
                null,
                VariantStockMode.PRODUCT_RECIPE,
                crepe.mozzarella,
                q(0.2),
                emptyList(),
            )

            val orderId =
                PosRepository(dao).checkoutPaid(
                    cartItems = listOf(CartItem(product = crepe.product, quantity = q(1.0), variant = inCart)),
                    taxRate = 0.0,
                    paymentMethod = "CASH",
                )
            assertTrue(orderId > 0L)
            assertEquals(q(5.0) - q(0.2), stock(crepe.mozzarella))
        }

    @Test
    fun backupRoundTripKeepsVariantModeLinkedItemAndRecipes() {
        val backup =
            BackupHelper.FullBackupData(
                productVariants =
                    listOf(
                        ProductVariant(
                            id = 1,
                            productId = 2,
                            name = "خضروات",
                            combinationKey = "N:خضروات",
                            stockItemId = null,
                            stockMode = VariantStockMode.OWN_RECIPE,
                            linkedStockItemId = 7,
                            linkedStockItemQty = 50,
                        ),
                        ProductVariant(id = 2, productId = 2, name = "قديم", combinationKey = "9", stockItemId = 5),
                    ),
                variantRecipes = listOf(VariantRecipe(id = 3, variantId = 1, stockItemId = 8, quantityRequired = 80)),
            )
        val restored = BackupHelper.parseFullBackupJson(BackupHelper.createFullBackupJson(backup))
        assertEquals(backup.productVariants, restored.productVariants)
        assertEquals(backup.variantRecipes, restored.variantRecipes)
        assertEquals(BackupHelper.FORMAT_VERSION, restored.version)
    }

    @Test
    fun legacyBackupVariantsDefaultToOwnItemMode() {
        val json = """{"version":1,"productVariants":[{"id":1,"productId":2,"name":"M","combinationKey":"3","barcode":"","stockItemId":5,"isActive":true,"sortOrder":0}]}"""
        val restored = BackupHelper.parseFullBackupJson(json)
        val v = restored.productVariants.single()
        assertEquals(VariantStockMode.OWN_ITEM, v.stockMode)
        assertEquals(5L, v.stockItemId)
        assertNull(v.linkedStockItemId)
        assertTrue(restored.variantRecipes.isEmpty())
    }

    @Test
    fun fullRestoreBringsBackVariantRecipes() =
        runBlocking {
            val crepe = newCrepe()
            val variantId =
                dao.saveRecipeVariant(
                    crepe.product.id,
                    0L,
                    "خضروات",
                    "",
                    null,
                    VariantStockMode.OWN_RECIPE,
                    crepe.mozzarella,
                    q(0.05),
                    listOf(crepe.veg to q(0.08)),
                )
            val repo = PosRepository(dao)
            val json = BackupHelper.createFullBackupJson(repo.exportFullBackupData())
            repo.restoreFullDatabase(BackupHelper.parseFullBackupJson(json, requireAllSections = true))

            val variant = dao.getProductVariant(variantId)!!
            assertEquals(VariantStockMode.OWN_RECIPE, variant.stockMode)
            assertEquals(crepe.mozzarella, variant.linkedStockItemId)
            val lines = dao.getVariantRecipesSync(variantId)
            assertEquals(1, lines.size)
            assertEquals(crepe.veg, lines.single().stockItemId)
            assertEquals(q(0.08), lines.single().quantityRequired)
        }
}
