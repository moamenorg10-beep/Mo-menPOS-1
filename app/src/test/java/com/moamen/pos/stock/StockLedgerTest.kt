package com.moamen.pos.stock

import com.moamen.pos.StockTestBase
import com.moamen.pos.checkoutPaid
import com.moamen.pos.data.SectorPresets
import com.moamen.pos.data.StockStrategyProvider
import com.moamen.pos.data.model.*
import com.moamen.pos.data.repository.PosRepository
import com.moamen.pos.util.Money
import com.moamen.pos.util.Qty
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

private const val OPENING_MOVEMENT_TYPE = "OPENING"
private const val TYPE_PURCHASE = "PURCHASE"
private const val TYPE_RETURN = "RETURN"
private const val PRODUCT_NOT_FOUND_PREFIX = "Product not found for id"
private const val PURCHASE = "PURCHASE"
private const val SALE = "SALE"
private const val ORDER = "ORDER"
private const val BATCH1 = "B1"
private const val BATCH2 = "B2"
private const val BATCH3 = "B3"
private const val ORDERS_TABLE = "orders"
private const val METHOD_CARD = "CARD"

class StockLedgerTest : StockTestBase() {
    @Test
    fun test1_openingStockCreatesMovementAndBatch() =
        runBlocking {
            val itemId =
                dao.createStockItemWithOpening(
                    StockItem(name = "Coffee Beans", unit = "kg", costPerUnitMilli = c(25.0), stockQuantity = 0L, minStockAlert = q(2.0), trackingMode = "BATCH"),
                    openingQty = q(10.0),
                    batchNumber = "INIT-01",
                    expiryDate = "2026-12-31",
                )

            val item = dao.getIngredientById(itemId)
            assertNotNull(item)
            assertEquals(q(10.0), item?.stockQuantity ?: q(0.0))

            val movements = dao.getMovementsForItem(itemId)
            assertEquals(1, movements.size)
            assertEquals(OPENING_MOVEMENT_TYPE, movements.first().type)
            assertEquals(q(10.0), movements.first().qtyDelta)

            assertLedger(itemId)
        }

    @Test
    fun test2_stockInStockOutAndReturnSequence() =
        runBlocking {
            val itemId =
                dao.createStockItemWithOpening(
                    StockItem(name = "Milk", unit = "L", costPerUnitMilli = c(5.0), stockQuantity = q(0.0), minStockAlert = 1L, trackingMode = "SIMPLE"),
                    openingQty = q(0.0),
                )

            dao.stockIn(itemId, q(10.0), unitCost = c(12.0), type = TYPE_PURCHASE, refType = TYPE_PURCHASE, refId = 1L)
            dao.stockOut(itemId, q(4.0), type = "SALE", refType = "ORDER", refId = 2L, allowNegative = false)
            dao.stockIn(itemId, q(1.0), unitCost = c(12.0), type = TYPE_RETURN, refType = TYPE_RETURN, refId = 3L)

            val item = dao.getStockItemById(itemId) ?: throw AssertionError("StockItem for id $itemId is null")
            assertEquals(q(7.0), item.stockQuantity)
            assertLedger(itemId)
        }

    @Test
    fun test2a_zeroQtyOperationsAreNoops() =
        runBlocking {
            val itemId =
                dao.createStockItemWithOpening(
                    StockItem(name = "Zero Qty Item", unit = "pcs", costPerUnitMilli = c(3.0), stockQuantity = q(0.0), minStockAlert = 0L, trackingMode = "SIMPLE"),
                    openingQty = q(5.0),
                )

            assertTrue(dao.stockIn(itemId, q(0.0), unitCost = c(3.0), type = "PURCHASE", refType = "PURCHASE", refId = 11L))
            assertTrue(dao.stockOut(itemId, q(0.0), type = "SALE", refType = "ORDER", refId = 12L, allowNegative = false))
            assertEquals(q(5.0), dao.getStockItemById(itemId)?.stockQuantity ?: q(0.0))
            assertEquals(1, dao.getMovementsForItem(itemId).count { it.type == "OPENING" })
            assertLedger(itemId)
        }

    @Test
    fun test3_weightedAverageCostCalculation() =
        runBlocking {
            val itemId =
                dao.createStockItemWithOpening(
                    StockItem(name = "Tea", unit = "box", costPerUnitMilli = c(10.0), stockQuantity = 0L, minStockAlert = q(1.0), trackingMode = "SIMPLE"),
                    openingQty = q(10.0),
                )

            dao.stockIn(itemId, q(10.0), unitCost = c(20.0), type = "PURCHASE", refType = "PURCHASE", refId = 1L)

            val item = dao.getStockItemById(itemId)
            assertEquals(q(20.0), item?.stockQuantity ?: q(0.0))
            assertEquals(c(15.0), item?.costPerUnitMilli ?: c(0.0))
            assertLedger(itemId)
        }

    @Test
    fun test4_checkoutPerProductTrackingMode() =
        runBlocking {
            val repo = PosRepository(dao)

            val prodSimple = newSimpleProduct("Water", 10.0, mode = "SIMPLE")
            val prodBatch = newSimpleProduct("Milk", 10.0, mode = "BATCH", batch = "B1", expiry = "2027-01-01")

            // Recipe product
            val rawId = dao.createStockItemWithOpening(StockItem(name = "Flour", unit = "kg", costPerUnitMilli = c(4.0), stockQuantity = q(0.0), minStockAlert = 0L), q(10.0))
            val recipeProdId =
                dao.createProductWithStock(
                    Product(name = "Bread", price = m(10.0), trackingMode = "RECIPE"),
                    null,
                    0L,
                    listOf(rawId to q(0.5)),
                )
            val prodRecipe = dao.getProductById(recipeProdId) ?: error("$PRODUCT_NOT_FOUND_PREFIX $recipeProdId")

            // Service product
            val serviceProdId = dao.insertProductNew(Product(name = "Delivery Service", price = m(15.0), trackingMode = "SERVICE"))
            val prodService = dao.getProductById(serviceProdId) ?: error("$PRODUCT_NOT_FOUND_PREFIX $serviceProdId")

            val orderId =
                repo.checkoutPaid(
                    cartItems =
                        listOf(
                            CartItem(prodSimple, q(1.0)),
                            CartItem(prodBatch, q(1.0)),
                            CartItem(prodRecipe, q(1.0)),
                            CartItem(prodService, q(1.0)),
                        ),
                    taxRate = 0.0,
                    paymentMethod = "CASH",
                )

            assertTrue(orderId > 0)
            assertEquals(q(9.0), dao.getStockItemById(prodSimple.stockItemId ?: 0L)?.stockQuantity ?: q(0.0))
            assertEquals(q(9.0), dao.getStockItemById(prodBatch.stockItemId ?: 0L)?.stockQuantity ?: q(0.0))
            assertEquals(q(9.5), dao.getStockItemById(rawId)?.stockQuantity ?: q(0.0))

            val items = dao.getOrderItemsForOrderSync(orderId)
            assertEquals(4, items.size)

            assertLedger(prodSimple.stockItemId ?: 0L)
            assertLedger(prodBatch.stockItemId ?: 0L)
            assertLedger(rawId)
        }

    @Test
    fun checkoutUsesEachVariantStockAndKeepsVariantLinesSeparate() =
        runBlocking {
            val productId =
                dao.insertProductNew(
                    Product(name = "قميص", price = m(20.0), trackingMode = "SIMPLE"),
                )
            val attributeId = dao.insertProductAttribute(ProductAttribute(name = "المقاس"))
            val mediumId =
                dao.insertProductAttributeValue(
                    ProductAttributeValue(attributeId = attributeId, value = "M"),
                )
            val largeId =
                dao.insertProductAttributeValue(
                    ProductAttributeValue(attributeId = attributeId, value = "L"),
                )
            val mediumVariantId =
                dao.createProductVariantWithStock(
                    productId = productId,
                    name = "M",
                    combinationKey = mediumId.toString(),
                    barcode = "SHIRT-M",
                    price = m(22.0),
                    wholesalePrice = null,
                    stockItem = StockItem(name = "قميص M", unit = "قطعة", costPerUnitMilli = c(8.0), stockQuantity = 0, minStockAlert = 0),
                    openingQty = q(4.0),
                    attributeValueIds = listOf(mediumId),
                )
            val largeVariantId =
                dao.createProductVariantWithStock(
                    productId = productId,
                    name = "L",
                    combinationKey = largeId.toString(),
                    barcode = "SHIRT-L",
                    price = m(24.0),
                    wholesalePrice = null,
                    stockItem = StockItem(name = "قميص L", unit = "قطعة", costPerUnitMilli = c(9.0), stockQuantity = 0, minStockAlert = 0),
                    openingQty = q(7.0),
                    attributeValueIds = listOf(largeId),
                )
            assertTrue(mediumVariantId > 0L)
            assertTrue(largeVariantId > 0L)

            val product = dao.getProductById(productId) ?: throw AssertionError("Product is null")
            val mediumVariant = dao.getProductVariant(mediumVariantId) ?: throw AssertionError("Medium variant is null")
            val largeVariant = dao.getProductVariant(largeVariantId) ?: throw AssertionError("Large variant is null")
            val orderId =
                PosRepository(dao).checkoutPaid(
                    cartItems =
                        listOf(
                            CartItem(product = product, quantity = q(2.0), variant = mediumVariant),
                            CartItem(product = product, quantity = q(3.0), variant = largeVariant),
                        ),
                    taxRate = 0.0,
                    paymentMethod = "CASH",
                )

            assertTrue(orderId > 0L)
            assertEquals(q(2.0), dao.getStockItemById(mediumVariant.stockItemId!!)?.stockQuantity ?: q(0.0))
            assertEquals(q(4.0), dao.getStockItemById(largeVariant.stockItemId!!)?.stockQuantity ?: q(0.0))
            val orderItems = dao.getOrderItemsForOrderSync(orderId)
            assertEquals(2, orderItems.size)
            assertEquals(setOf(mediumVariantId, largeVariantId), orderItems.map { it.variantId }.toSet())
            assertEquals(setOf("M", "L"), orderItems.map { it.variantName }.toSet())
            assertEquals(1, dao.getMovementsForItem(mediumVariant.stockItemId!!).count { it.type == "SALE" })
            assertEquals(1, dao.getMovementsForItem(largeVariant.stockItemId!!).count { it.type == "SALE" })
        }

    @Test
    fun test5_noDoubleDeductionOnCheckout() =
        runBlocking {
            val repo = PosRepository(dao)
            val prod = newSimpleProduct("Soda", 10.0)
            val itemId = prod.stockItemId ?: throw AssertionError("StockItemId is null")

            val orderId =
                repo.checkoutPaid(
                    cartItems = listOf(CartItem(prod, q(3.0))),
                    taxRate = 0.0,
                    paymentMethod = "CASH",
                    allowNegativeStock = false,
                )

            assertTrue(orderId > 0)
            assertEquals(q(7.0), dao.getStockItemById(itemId)?.stockQuantity ?: q(0.0))

            val saleMovements = dao.getMovementsForItem(itemId).filter { it.type == "SALE" }
            assertEquals(1, saleMovements.size)
            assertEquals(q(-3.0), saleMovements.first().qtyDelta)
            assertLedger(itemId)
        }

    @Test
    fun test6_partialReturnAndCancelPerMode() =
        runBlocking {
            val repo = PosRepository(dao)

            val prodSimple = newSimpleProduct("Apple", opening = 10.0, mode = "SIMPLE")
            val prodServiceId = dao.insertProductNew(Product(name = "Consulting", price = m(50.0), trackingMode = "SERVICE"))
            val prodService = dao.getProductById(prodServiceId) ?: error("Product not found")

            val orderId =
                repo.checkoutPaid(
                    cartItems = listOf(CartItem(prodSimple, q(4.0)), CartItem(prodService, q(1.0))),
                    taxRate = 0.0,
                    paymentMethod = "CASH",
                )

            assertEquals(q(6.0), dao.getStockItemById(prodSimple.stockItemId ?: 0L)?.stockQuantity ?: q(0.0))

            val order = dao.getOrderById(orderId) ?: error("Order not found")
            val orderItem = dao.getOrderItemsForOrderSync(orderId).first { it.productId == prodSimple.id }

            // Return 2 Apples with restock
            repo.processReturn(
                order = order,
                itemsToReturn = listOf(orderItem to q(2.0)),
                reason = "Returned 2",
                refundMethod = "CASH",
                shouldRestock = true,
            )

            assertEquals(q(8.0), dao.getStockItemById(prodSimple.stockItemId ?: 0L)?.stockQuantity ?: q(0.0))

            // Return Apple without restock
            repo.processReturn(
                order = order,
                itemsToReturn = listOf(orderItem to q(1.0)),
                reason = "Waste",
                refundMethod = "CASH",
                shouldRestock = false,
            )

            // Quantity should remain 8.0 because shouldRestock = false
            assertEquals(q(8.0), dao.getStockItemById(prodSimple.stockItemId ?: 0L)?.stockQuantity ?: q(0.0))
            assertLedger(prodSimple.stockItemId ?: 0L)
        }

    @Test
    fun test7_fefoBatchDeductionOrder() =
        runBlocking {
            val itemId =
                dao.createStockItemWithOpening(
                    StockItem(name = "Cheese", unit = "kg", costPerUnitMilli = c(10.0), stockQuantity = 0L, minStockAlert = 0L, trackingMode = "BATCH"),
                    openingQty = 0L,
                )

            // Batch 2: expires 2027-01-01 (10 units)
            dao.stockIn(itemId, q(10.0), unitCost = c(10.0), type = PURCHASE, refType = PURCHASE, refId = 1L, batchNumber = BATCH2, expiryDate = "2027-01-01")
            // Batch 1: expires 2026-12-01 (10 units) - older expiry!
            dao.stockIn(itemId, q(10.0), unitCost = c(10.0), type = PURCHASE, refType = PURCHASE, refId = 2L, batchNumber = BATCH1, expiryDate = "2026-12-01")
            // Batch 3: no expiry date (10 units)
            dao.stockIn(itemId, q(10.0), unitCost = c(10.0), type = PURCHASE, refType = PURCHASE, refId = 3L, batchNumber = BATCH3, expiryDate = "")

            // Total stock = 30. Deduct 15 units.
            val success = dao.stockOut(itemId, q(15.0), type = SALE, refType = ORDER, refId = 100L, allowNegative = false)
            assertTrue(success)

            val batches = dao.getAllBatchesForItem(itemId)
            val b1 = batches.first { it.batchNumber == BATCH1 }
            val b2 = batches.first { it.batchNumber == BATCH2 }
            val b3 = batches.first { it.batchNumber == BATCH3 }

            assertEquals(q(0.0), b1.qtyRemaining) // B1 consumed first (10 units)
            assertEquals(q(5.0), b2.qtyRemaining) // B2 consumed next (5 units)
            assertEquals(q(10.0), b3.qtyRemaining) // B3 untouched (no expiry date)

            val saleMovements = dao.getMovementsForItem(itemId).filter { it.type == SALE }
            assertEquals(2, saleMovements.size)
            assertEquals(b1.id, saleMovements[0].batchId)
            assertEquals(b2.id, saleMovements[1].batchId)
            assertLedger(itemId)
        }

    @Test
    fun test8_batchRestockRestoresToOriginalBatches() =
        runBlocking {
            val itemId =
                dao.createStockItemWithOpening(
                    StockItem(name = "Butter", unit = "kg", costPerUnitMilli = c(10.0), stockQuantity = 0L, minStockAlert = 0L, trackingMode = "BATCH"),
                    openingQty = 0L,
                )

            dao.stockIn(itemId, q(10.0), unitCost = c(10.0), type = "PURCHASE", refType = "PURCHASE", refId = 1L, batchNumber = "B1", expiryDate = "2026-12-01")
            dao.stockIn(itemId, q(10.0), unitCost = c(10.0), type = "PURCHASE", refType = "PURCHASE", refId = 2L, batchNumber = "B2", expiryDate = "2027-01-01")
            dao.stockIn(itemId, q(10.0), unitCost = c(10.0), type = "PURCHASE", refType = "PURCHASE", refId = 3L, batchNumber = "B3", expiryDate = "")

            val orderId = 100L
            dao.stockOut(itemId, q(15.0), type = "SALE", refType = "ORDER", refId = orderId, allowNegative = false)

            val restockSuccess = dao.restockToStock(itemId, q(15.0), "RETURN", "RETURN", 1L, orderId)
            assertTrue(restockSuccess)

            val batches = dao.getAllBatchesForItem(itemId)
            val b1 = batches.first { it.batchNumber == "B1" }
            val b2 = batches.first { it.batchNumber == "B2" }
            val b3 = batches.first { it.batchNumber == "B3" }

            assertEquals(q(10.0), b1.qtyRemaining)
            assertEquals(q(10.0), b2.qtyRemaining)
            assertEquals(q(10.0), b3.qtyRemaining)
            assertEquals(3, batches.size)
            assertLedger(itemId)
        }

    @Test
    fun test8b_consecutivePartialReturnsDoNotOverCreditBatch() =
        runBlocking {
            val itemId =
                dao.createStockItemWithOpening(
                    StockItem(name = "Yogurt", unit = "cup", costPerUnitMilli = c(2.0), stockQuantity = 0L, minStockAlert = 0L, trackingMode = "BATCH"),
                    openingQty = 0L,
                )

            dao.stockIn(itemId, q(5.0), unitCost = c(2.0), type = "PURCHASE", refType = "PURCHASE", refId = 1L, batchNumber = "B1", expiryDate = "2026-12-01")
            dao.stockIn(itemId, q(5.0), unitCost = c(2.0), type = "PURCHASE", refType = "PURCHASE", refId = 2L, batchNumber = "B2", expiryDate = "2027-01-01")

            val orderId = dao.insertOrder(newOrder(50.0))
            dao.stockOut(itemId, q(7.0), type = "SALE", refType = "ORDER", refId = orderId, allowNegative = false)

            // B1 consumed 5, B2 consumed 2.
            // Return 1: 4 units
            val ret1Id =
                dao.insertReturnTransaction(
                    ReturnTransaction(returnNumber = "RET-1", orderId = orderId, orderNumber = "ORD-1", totalRefundAmount = m(8.0)),
                )
            dao.restockToStock(itemId, q(4.0), "RETURN", "RETURN", ret1Id, orderId)

            // B1 gets restored 4 units (B1 was consumed 5).
            val b1After1 = dao.getAllBatchesForItem(itemId).first { it.batchNumber == "B1" }
            assertEquals(q(4.0), b1After1.qtyRemaining)

            // Return 2: 3 units
            val ret2Id =
                dao.insertReturnTransaction(
                    ReturnTransaction(returnNumber = "RET-2", orderId = orderId, orderNumber = "ORD-1", totalRefundAmount = m(6.0)),
                )
            dao.restockToStock(itemId, q(3.0), "RETURN", "RETURN", ret2Id, orderId)

            // B1 receives 1 more unit (reaches max 5), B2 receives remaining 2 units (reaches max 5).
            val b1After2 = dao.getAllBatchesForItem(itemId).first { it.batchNumber == "B1" }
            val b2After2 = dao.getAllBatchesForItem(itemId).first { it.batchNumber == "B2" }
            assertEquals(q(5.0), b1After2.qtyRemaining)
            assertEquals(q(5.0), b2After2.qtyRemaining)
            assertLedger(itemId)
        }

    @Test
    fun test9_blockExpiredSales() =
        runBlocking {
            val repo = PosRepository(dao)
            val prod = newSimpleProduct("Expired Milk", 5.0, mode = "BATCH", batch = "EXP-01", expiry = "2020-01-01")

            val orderId =
                repo.checkoutPaid(
                    cartItems = listOf(CartItem(prod, q(1.0))),
                    taxRate = 0.0,
                    paymentMethod = "CASH",
                    blockExpiredSales = true,
                )

            assertEquals(-1L, orderId)
            assertEquals(0, count(ORDERS_TABLE))
            assertEquals(q(5.0), dao.getStockItemById(prod.stockItemId ?: 0L)?.stockQuantity ?: q(0.0))
        }

    @Test
    fun test10_stockFailureRollsBackTransaction() =
        runBlocking {
            val repo = PosRepository(dao)
            val prod = newSimpleProduct("Limited Item", 2.0)
            val movementsBefore = count("stock_movements")

            val orderId =
                repo.checkoutPaid(
                    cartItems = listOf(CartItem(prod, q(5.0))),
                    taxRate = 0.0,
                    paymentMethod = "CASH",
                    allowNegativeStock = false,
                )

            assertEquals(-1L, orderId)
            assertEquals(0, count("orders"))
            assertEquals(movementsBefore, count("stock_movements"))
        }

    @Test
    fun test10b_stockOutFailureThrowsInTransaction() =
        runBlocking {
            val itemId =
                dao.createStockItemWithOpening(
                    StockItem(name = "Item", unit = "pcs", costPerUnitMilli = c(1.0), stockQuantity = q(2.0), minStockAlert = q(0.0)),
                    openingQty = q(2.0),
                )

            val result =
                try {
                    dao.executeCheckoutTransaction(
                        cartItems =
                            listOf(
                                CartItem(
                                    product = Product(id = 1, name = "Item", price = m(10.0), trackingMode = "SIMPLE", stockItemId = itemId),
                                    quantity = q(5.0),
                                ),
                            ),
                        order = newOrder(50.0),
                        allowNegativeStock = false,
                    )
                } catch (e: Exception) {
                    -1L
                }

            assertEquals(-1L, result)
            assertEquals(0, count("orders"))
            assertEquals(q(2.0), dao.getStockItemById(itemId)?.stockQuantity ?: q(0.0))
        }

    @Test
    fun test11_decimalQuantitiesSupported() =
        runBlocking {
            val repo = PosRepository(dao)
            val prod = newSimpleProduct("Deli Meat", opening = 2.5)
            val itemId = prod.stockItemId ?: 0

            val orderId =
                repo.checkoutPaid(
                    cartItems = listOf(CartItem(prod, q(0.75))),
                    taxRate = 0.0,
                    paymentMethod = "CASH",
                )

            assertTrue(orderId > 0)
            assertEquals(q(1.75), dao.getStockItemById(itemId)?.stockQuantity ?: q(0.0))
            assertLedger(itemId)
        }

    @Test
    fun test12_updateProductPreservesRecipes() =
        runBlocking {
            val repo = PosRepository(dao)
            val rawId = dao.createStockItemWithOpening(StockItem(name = "Coffee Powder", unit = "g", costPerUnitMilli = c(0.05), stockQuantity = q(1000.0), minStockAlert = 0L), q(1000.0))

            val prodId =
                dao.createProductWithStock(
                    Product(name = "Espresso", price = m(15.0), trackingMode = "RECIPE"),
                    null,
                    0L,
                    listOf(rawId to q(18.0)),
                )

            val prodBefore = dao.getProductById(prodId) ?: throw AssertionError("Expected product with ID $prodId to exist")
            val recipesBefore = dao.getRecipesForProductSync(prodId)
            assertEquals(1, recipesBefore.size)

            // Update price
            repo.updateProduct(prodBefore.copy(price = m(20.0)))

            val prodAfter = dao.getProductById(prodId) ?: throw AssertionError("Expected product with ID $prodId to exist")
            assertEquals(m(20.0), prodAfter.price)
            val recipesAfter = dao.getRecipesForProductSync(prodId)
            assertEquals(1, recipesAfter.size)
            assertEquals(q(18.0), recipesAfter.first().quantityRequired)
        }

    @Test
    fun test13_deleteStockItemIfUnusedGuard() =
        runBlocking {
            val itemIdUsed = dao.createStockItemWithOpening(StockItem(name = "Used Item", unit = "pcs", costPerUnitMilli = c(1.0), stockQuantity = q(10.0), minStockAlert = q(0.0)), q(10.0))
            dao.stockOut(itemIdUsed, q(2.0), type = "SALE", refType = "ORDER", refId = 1L, allowNegative = true)

            val canDeleteUsed = dao.deleteStockItemIfUnused(itemIdUsed)
            assertFalse(canDeleteUsed)
            assertNotNull(dao.getStockItemById(itemIdUsed))

            val itemIdUnused = dao.createStockItemWithOpening(StockItem(name = "Unused Item", unit = "pcs", costPerUnitMilli = c(1.0), stockQuantity = q(10.0), minStockAlert = 0L), q(10.0))
            val canDeleteUnused = dao.deleteStockItemIfUnused(itemIdUnused)
            assertTrue(canDeleteUnused)
            assertNull(dao.getStockItemById(itemIdUnused))
            assertEquals(0, dao.getMovementsForItem(itemIdUnused).size)
            assertEquals(0, dao.getAllBatchesForItem(itemIdUnused).size)
        }

    @Test
    fun test14_productAddonsTrackedInLedgerAndSnapshot() =
        runBlocking {
            val repo = PosRepository(dao)

            val addonItemId = dao.createStockItemWithOpening(StockItem(name = "Extra Cheese", unit = "slice", costPerUnitMilli = c(1.0), stockQuantity = q(50.0), minStockAlert = 0L), q(50.0))
            val prod = newSimpleProduct("Burger", opening = 10.0)

            val addon =
                ProductAddon(
                    id = 1,
                    name = "Extra Cheese",
                    price = m(3.0),
                    linkedStockItemId = addonItemId,
                    linkedStockItemQty = q(2.0),
                )

            val cartItem =
                CartItem(
                    product = prod,
                    quantity = q(3.0),
                    selectedAddons = listOf(addon),
                )

            val orderId =
                repo.checkoutPaid(
                    cartItems = listOf(cartItem),
                    taxRate = 0.0,
                    paymentMethod = "CASH",
                )

            assertTrue(orderId > 0)

            // Burger stock item (10 - 3 = 7)
            assertEquals(q(7.0), prod.stockItemId?.let { dao.getStockItemById(it)?.stockQuantity } ?: q(0.0))
            // Extra cheese stock item (50 - 3*2.0 = 44)
            assertEquals(q(44.0), dao.getStockItemById(addonItemId)?.stockQuantity ?: q(0.0))

            val order = dao.getOrderById(orderId) ?: throw IllegalStateException("Order not found with id $orderId")
            val orderItem = dao.getOrderItemsForOrderSync(orderId).first()

            // Full Return
            repo.processReturn(
                order = order,
                itemsToReturn = listOf(orderItem to q(3.0)),
                reason = "Return Burger + Addon",
                refundMethod = "CASH",
                shouldRestock = true,
            )

            assertEquals(q(10.0), prod.stockItemId?.let { dao.getStockItemById(it)?.stockQuantity } ?: q(0.0))
            assertEquals(q(50.0), dao.getStockItemById(addonItemId)?.stockQuantity ?: q(0.0))
            assertLedger(addonItemId)
        }

    @Test
    fun test15_recipeNoDeductionWhenAutoBomDisabled() =
        runBlocking {
            val repo = PosRepository(dao)
            val rawId = dao.createStockItemWithOpening(StockItem(name = "Beans", unit = "g", costPerUnitMilli = c(0.1), stockQuantity = q(1000.0), minStockAlert = 0L), q(1000.0))

            val prodId =
                dao.createProductWithStock(
                    Product(name = "Latte", price = m(25.0), trackingMode = "RECIPE"),
                    null,
                    0L,
                    listOf(rawId to q(20.0)),
                )
            val prod = dao.getProductById(prodId) ?: throw IllegalStateException("Product not found for id $prodId")

            val orderId =
                repo.checkoutPaid(
                    cartItems = listOf(CartItem(prod, q(2.0))),
                    taxRate = 0.0,
                    paymentMethod = "CASH",
                    enableAutoBomDeduction = false,
                )

            assertTrue(orderId > 0)
            assertEquals(q(1000.0), dao.getStockItemById(rawId)?.stockQuantity ?: q(0.0))

            val orderItem = dao.getOrderItemsForOrderSync(orderId).first()
            val snapshots = dao.getOrderItemIngredients(orderItem.id)
            assertEquals(0, snapshots.size)
        }

    @Test
    fun test16_sectorPresetsMatchExpectedDefaults() {
        val restaurant = SectorPresets.forSector("RESTAURANT")
        assertEquals("RECIPE", restaurant.defaultTrackingMode)
        assertFalse(restaurant.blockExpiredSales)

        val supermarket = SectorPresets.forSector("SUPERMARKET")
        assertEquals("SIMPLE", supermarket.defaultTrackingMode)
        assertFalse(supermarket.blockExpiredSales)

        val pharmacy = SectorPresets.forSector("PHARMACY")
        assertEquals("BATCH", pharmacy.defaultTrackingMode)
        assertEquals(SectorPresets.forSector("pharmacy"), pharmacy)
        assertTrue(pharmacy.blockExpiredSales)
    }

    @Test
    fun test17_stockStrategyProviderRequirements() =
        runBlocking {
            val prodSimple = Product(id = 1, name = "Item 1", price = m(10.0), trackingMode = "SIMPLE", stockItemId = 10L)
            val reqSimple = StockStrategyProvider.getStrategy("SIMPLE").requirements(prodSimple, q(2.0), emptyList())
            assertEquals(1, reqSimple.size)
            assertEquals(q(2.0), reqSimple[10L]!!)

            val prodRecipe = Product(id = 2, name = "Item 2", price = m(10.0), trackingMode = "RECIPE")
            val recipes =
                listOf(
                    Recipe(id = 1, productId = 2, stockItemId = 20L, quantityRequired = q(0.5)),
                    Recipe(id = 2, productId = 2, stockItemId = 20L, quantityRequired = q(0.3)),
                )
            val reqRecipe = StockStrategyProvider.getStrategy("RECIPE").requirements(prodRecipe, q(2.0), recipes)
            assertEquals(1, reqRecipe.size)
            assertEquals(q(1.6), reqRecipe[20L]!!)

            val prodService = Product(id = 3, name = "Item 3", price = m(10.0), trackingMode = "SERVICE")
            val reqService = StockStrategyProvider.getStrategy("SERVICE").requirements(prodService, q(5.0), emptyList())
            assertTrue(reqService.isEmpty())
        }

    @Test
    fun test18_shiftCloseIsAtomicAndCannotRecordCashTwice() =
        runBlocking {
            val shiftId = dao.insertShift(Shift(shiftNumber = "S-18", cashierName = "Cashier"))
            val openShift = dao.getShiftById(shiftId) ?: return@runBlocking
            val closedShift =
                openShift.copy(
                    endTime = System.currentTimeMillis(),
                    expectedCash = m(80.0),
                    actualCash = m(100.0),
                    cashDifference = m(20.0),
                    status = "CLOSED",
                )
            val closeCash =
                CashTransaction(
                    type = "OUT",
                    amount = m(100.0),
                    reason = "Shift close",
                    category = "SHIFT_CLOSE",
                    refId = shiftId,
                )

            assertTrue(dao.closeShiftTransaction(closedShift, closeCash))
            assertFalse(dao.closeShiftTransaction(closedShift, closeCash.copy(id = 0)))

            assertEquals(1, dao.getAllCashTransactionsSync().count { it.category == "SHIFT_CLOSE" })
            assertEquals("CLOSED", dao.getShiftById(shiftId)?.status)
        }

    @Test
    fun test19_returnRejectsNonFiniteQuantityWithoutWrites() =
        runBlocking {
            val repo = PosRepository(dao)
            val productId =
                dao.insertProductNew(
                    Product(name = "Service", price = m(10.0), trackingMode = "SERVICE"),
                )
            val product = dao.getProductById(productId) ?: error("$PRODUCT_NOT_FOUND_PREFIX $productId")
            val orderId =
                repo.checkoutPaid(
                    cartItems = listOf(CartItem(product)),
                    taxRate = 0.0,
                    paymentMethod = METHOD_CARD,
                )
            assertTrue("checkout must succeed for the setup order", orderId > 0L)
            val order = dao.getOrderById(orderId) ?: error("Order not found for id $orderId")
            val orderItem = dao.getOrderItemsForOrderSync(orderId).single()

            val returnId =
                repo.processReturn(
                    order = order,
                    itemsToReturn = listOf(orderItem to 0L),
                    reason = "Invalid quantity",
                    refundMethod = METHOD_CARD,
                )

            assertEquals(-1L, returnId)
            assertEquals(0, count("return_transactions"))
            assertEquals("COMPLETED", dao.getOrderById(orderId)?.status)
        }

    @Test
    fun test20_checkoutRejectsInsufficientStockByDefault() =
        runBlocking {
            val repo = PosRepository(dao)
            val product = newSimpleProduct("Limited stock", opening = 1.0)
            val stockItemId = product.stockItemId ?: 0L

            val orderId =
                repo.checkoutPaid(
                    cartItems = listOf(CartItem(product, quantity = q(2.0))),
                    taxRate = 0.0,
                    paymentMethod = "CARD",
                )

            assertEquals(-1L, orderId)
            assertEquals(0, count("orders"))
            assertEquals(q(1.0), dao.getStockItemById(stockItemId)?.stockQuantity ?: 0L)
        }

    @Test
    fun test21_openShiftAndOpeningCashAreAtomicAndSingle() =
        runBlocking {
            val firstShift =
                Shift(
                    shiftNumber = "S-21-A",
                    cashierName = "Cashier",
                    openingCash = m(100.0),
                    expectedCash = m(100.0),
                )

            val firstId = dao.startShiftTransaction(firstShift)
            val secondId = dao.startShiftTransaction(firstShift.copy(shiftNumber = "S-21-B"))

            assertTrue(firstId > 0L)
            assertEquals(-1L, secondId)
            assertEquals(1, count("shifts"))
            assertEquals(
                1,
                dao.getAllCashTransactionsSync().count {
                    it.category == "OPENING_FLOAT" && it.refId == firstId
                },
            )
        }

    @Test
    fun test22_purchaseOverflowRollsBackInvoiceAndStock() =
        runBlocking {
            val supplierId = dao.insertSupplier(Supplier(name = "Vendor"))
            val stockItemId =
                dao.insertStockItemNew(
                    StockItem(
                        name = "Overflow item",
                        unit = "pcs",
                        costPerUnitMilli = c(0.0),
                        stockQuantity = Long.MAX_VALUE,
                        minStockAlert = 0L,
                    ),
                )
            var transactionFailed = false

            try {
                val res =
                    dao.executePurchaseTransaction(
                        invoice =
                            PurchaseInvoice(
                                invoiceNumber = "PUR-OVERFLOW",
                                supplierId = supplierId,
                                supplierName = "Vendor",
                                totalAmount = m(10.0),
                                paidAmount = m(10.0),
                                paymentType = "CASH",
                                paymentStatus = "PAID",
                            ),
                        items =
                            listOf(
                                PurchaseItem(
                                    purchaseInvoiceId = 0,
                                    stockItemId = stockItemId,
                                    itemName = "Overflow item",
                                    unit = "pcs",
                                    quantity = q(1.0),
                                    unitCostMilli = c(10.0),
                                    totalCost = m(20.0),
                                ),
                            ),
                    )
                transactionFailed = res <= 0L
            } catch (_: Exception) {
                transactionFailed = true
            }

            assertTrue(transactionFailed)
            assertEquals(0, count("purchase_invoices"))
            assertEquals(0, count("purchase_items"))
            assertEquals(Long.MAX_VALUE, dao.getStockItemById(stockItemId)?.stockQuantity ?: 0L)
            assertEquals(0, dao.getMovementsForItem(stockItemId).size)
        }

    @Test
    fun test23_checkoutRejectsLoyaltyDiscountAboveCustomerBalance() =
        runBlocking {
            val repo = PosRepository(dao)
            val customerId = dao.insertCustomer(Customer(name = "Low balance", points = 5))
            val productId =
                dao.insertProductNew(
                    Product(name = "Service", price = m(20.0), trackingMode = "SERVICE"),
                )
            val product = dao.getProductById(productId)
            val orderId =
                product?.let {
                    repo.checkoutPaid(
                        cartItems = listOf(CartItem(it)),
                        taxRate = 0.0,
                        paymentMethod = "CARD",
                        customerId = customerId,
                        orderDiscountType = "FIXED",
                        orderDiscountValue = 10.0,
                        pointsRedeemed = 100,
                    )
                } ?: -1L

            assertEquals(-1L, orderId)
            assertEquals(0, count("orders"))
            assertEquals(5, dao.getCustomerById(customerId)?.points)
        }

    @Test
    fun test24_purchaseReturnsCannotExceedReceivedQuantityOrCancelAfterReturn() =
        runBlocking {
            val supplierId = dao.insertSupplier(Supplier(name = "Return vendor"))
            val stockItemId =
                dao.insertStockItemNew(
                    StockItem(name = "Return item", unit = "pcs", costPerUnitMilli = c(10.0), stockQuantity = 0L, minStockAlert = 0L),
                )
            val invoiceId =
                dao.executePurchaseTransaction(
                    PurchaseInvoice(
                        invoiceNumber = "PUR-RETURN-24",
                        supplierId = supplierId,
                        supplierName = "Return vendor",
                        totalAmount = m(100.0),
                        paidAmount = m(100.0),
                        paymentType = "CASH",
                        paymentStatus = "PAID",
                    ),
                    listOf(
                        PurchaseItem(
                            purchaseInvoiceId = 0,
                            stockItemId = stockItemId,
                            itemName = "Return item",
                            unit = "pcs",
                            quantity = q(10.0),
                            unitCostMilli = c(10.0),
                            totalCost = m(100.0),
                        ),
                    ),
                )
            val purchaseItem = dao.getPurchaseItemsForInvoiceSync(invoiceId).single()

            assertEquals(m(60.0), dao.executePurchaseReturnTransaction(invoiceId, mapOf(purchaseItem.id to q(6.0)), "CASH", "Damaged"))
            assertEquals(-1L, dao.executePurchaseReturnTransaction(invoiceId, mapOf(purchaseItem.id to q(5.0)), "CASH", "Repeat"))
            assertFalse(dao.executeCancelPurchaseInvoiceTransaction(invoiceId))

            assertEquals(q(4.0), dao.getStockItemById(stockItemId)?.stockQuantity ?: 0L)
            assertEquals(1, dao.getPurchaseReturnMovements(invoiceId).size)
            assertEquals("PAID", dao.getPurchaseInvoiceById(invoiceId)?.paymentStatus)
            assertEquals(1, dao.getAllCashTransactionsSync().count { it.category == "PURCHASE_RETURN" })
            assertLedger(stockItemId)
        }

    @Test
    fun test25_failedPurchaseEditRollsBackOriginalInvoiceCancellation() =
        runBlocking {
            val supplierId = dao.insertSupplier(Supplier(name = "Edit vendor"))
            val stockItemId =
                dao.insertStockItemNew(
                    StockItem(name = "Edit item", unit = "pcs", costPerUnitMilli = c(5.0), stockQuantity = 0L, minStockAlert = 0L),
                )
            val invoice =
                PurchaseInvoice(
                    invoiceNumber = "PUR-EDIT-25",
                    supplierId = supplierId,
                    supplierName = "Edit vendor",
                    totalAmount = m(50.0),
                    paidAmount = m(50.0),
                    paymentType = "CASH",
                    paymentStatus = "PAID",
                )
            val invoiceId =
                dao.executePurchaseTransaction(
                    invoice,
                    listOf(
                        PurchaseItem(
                            purchaseInvoiceId = 0,
                            stockItemId = stockItemId,
                            itemName = "Edit item",
                            unit = "pcs",
                            quantity = q(10.0),
                            unitCostMilli = c(5.0),
                            totalCost = m(50.0),
                        ),
                    ),
                )
            var editFailed = false

            try {
                dao.executeUpdatePurchaseInvoiceTransaction(
                    invoiceId,
                    invoice.copy(totalAmount = 0L, paidAmount = 0L, paymentStatus = "PAID"),
                    emptyList(),
                )
            } catch (_: IllegalStateException) {
                editFailed = true
            }

            assertTrue(editFailed)
            assertEquals("PAID", dao.getPurchaseInvoiceById(invoiceId)?.paymentStatus)
            assertEquals(q(10.0), dao.getStockItemById(stockItemId)?.stockQuantity ?: 0L)
            assertTrue(dao.getMovementsForItem(stockItemId).none { it.type == "PURCHASE_CANCEL" })
            assertEquals(1, count("purchase_invoices"))
            assertLedger(stockItemId)
        }

    @Test
    fun test26_purchaseReturnRollsBackWhenStockIsNoLongerAvailable() =
        runBlocking {
            val supplierId = dao.insertSupplier(Supplier(name = "Unavailable vendor"))
            val stockItemId =
                dao.insertStockItemNew(
                    StockItem(name = "Unavailable item", unit = "pcs", costPerUnitMilli = c(4.0), stockQuantity = 0L, minStockAlert = 0L),
                )
            val invoiceId =
                dao.executePurchaseTransaction(
                    PurchaseInvoice(
                        invoiceNumber = "PUR-UNAVAILABLE-26",
                        supplierId = supplierId,
                        supplierName = "Unavailable vendor",
                        totalAmount = m(40.0),
                        paidAmount = m(40.0),
                        paymentType = "CASH",
                        paymentStatus = "PAID",
                    ),
                    listOf(
                        PurchaseItem(
                            purchaseInvoiceId = 0,
                            stockItemId = stockItemId,
                            itemName = "Unavailable item",
                            unit = "pcs",
                            quantity = q(10.0),
                            unitCostMilli = c(4.0),
                            totalCost = m(40.0),
                        ),
                    ),
                )
            val purchaseItem = dao.getPurchaseItemsForInvoiceSync(invoiceId).single()
            assertTrue(dao.stockOut(stockItemId, q(10.0), "SALE", "ORDER", 260L, allowNegative = false))
            var returnFailed = false

            try {
                dao.executePurchaseReturnTransaction(invoiceId, mapOf(purchaseItem.id to q(2.0)), "CASH", "Unavailable")
            } catch (_: IllegalStateException) {
                returnFailed = true
            }

            assertTrue(returnFailed)
            assertTrue(dao.getPurchaseReturnMovements(invoiceId).isEmpty())
            assertEquals(0, dao.getAllCashTransactionsSync().count { it.category == "PURCHASE_RETURN" })
            assertFalse(dao.getPurchaseInvoiceById(invoiceId)?.notes?.contains("مرتجع") ?: true)
            assertEquals(q(0.0), dao.getStockItemById(stockItemId)?.stockQuantity ?: 0L)
            assertLedger(stockItemId)
        }

    @Test
    fun test27_zeroProductStockAdjustmentIsSuccessfulNoOp() =
        runBlocking {
            val product = newSimpleProduct("No-op adjustment", opening = 5.0)
            val stockItemId = product.stockItemId ?: 0L
            val movementsBefore = dao.getMovementsForItem(stockItemId).size

            assertTrue(dao.adjustProductStock(product.id, q(0.0)))
            assertFalse(dao.adjustProductStock(product.id, q(-10.0))) // Cannot reduce more than current stock (5.0)

            assertEquals(q(5.0), dao.getStockItemById(stockItemId)?.stockQuantity ?: 0L)
            assertEquals(movementsBefore, dao.getMovementsForItem(stockItemId).size)
            assertLedger(stockItemId)
        }

    @Test
    fun test28_saleInvoiceEditReplacesOriginalAtomically() =
        runBlocking {
            val repo = PosRepository(dao)
            val product = newSimpleProduct("Replace sale", opening = 5.0)
            val oldOrderId =
                repo.checkoutPaid(
                    cartItems = listOf(CartItem(product, q(1.0))),
                    taxRate = 0.0,
                    paymentMethod = "CASH",
                )

            val newOrderId =
                repo.checkoutPaid(
                    cartItems = listOf(CartItem(product, q(2.0))),
                    taxRate = 0.0,
                    paymentMethod = "CASH",
                    replaceOrderId = oldOrderId,
                )

            assertTrue(newOrderId > 0L)
            assertEquals("CANCELLED", dao.getOrderById(oldOrderId)?.status)
            assertEquals("COMPLETED", dao.getOrderById(newOrderId)?.status)
            assertEquals(q(3.0), product.stockItemId?.let { dao.getStockItemById(it)?.stockQuantity } ?: 0L)
            assertEquals(1, dao.getAllOrdersSync().count { it.status == "COMPLETED" })
            assertLedger(product.stockItemId ?: 0L)
        }

    @Test
    fun test29_failedSaleInvoiceEditKeepsOriginalAndStock() =
        runBlocking {
            val repo = PosRepository(dao)
            val product = newSimpleProduct("Rejected replacement", opening = 2.0)
            val oldOrderId =
                repo.checkoutPaid(
                    cartItems = listOf(CartItem(product, q(1.0))),
                    taxRate = 0.0,
                    paymentMethod = "CASH",
                )

            val replacementId =
                repo.checkoutPaid(
                    cartItems = listOf(CartItem(product, q(3.0))),
                    taxRate = 0.0,
                    paymentMethod = "CASH",
                    replaceOrderId = oldOrderId,
                )

            assertEquals(-1L, replacementId)
            assertEquals("COMPLETED", dao.getOrderById(oldOrderId)?.status)
            assertEquals(q(1.0), dao.getStockItemById(product.stockItemId ?: 0L)?.stockQuantity ?: 0L)
            assertEquals(1, dao.getAllOrdersSync().count { it.status == "COMPLETED" })
            assertEquals(0, dao.getMovementsForItem(product.stockItemId ?: 0L).count { it.type == "CANCEL" })
            assertLedger(product.stockItemId ?: 0L)
        }

    @Test
    fun test30_recordWasteWritesWasteMovementAndReducesStock() =
        runBlocking {
            val product = newSimpleProduct("Waste item", opening = 5.0, cost = 10.0)
            val itemId = product.stockItemId ?: 0L

            assertTrue(dao.recordWaste(itemId, q(2.0), "expired", null))

            assertQty(3.0, dao.getStockItemById(itemId)?.stockQuantity)
            val waste = dao.getMovementsForItem(itemId).filter { it.type == "WASTE" }
            assertEquals(1, waste.size)
            assertEquals(-q(2.0), waste.first().qtyDelta)
            assertEquals("expired", waste.first().note)
            val rows = dao.getWasteRows(0L, Long.MAX_VALUE)
            assertEquals(1, rows.size)
            assertEquals("Waste item", rows.first().itemName)
            assertEquals(c(10.0), rows.first().unitCostMilli)
            assertLedger(itemId)
        }

    @Test
    fun test31_recordWasteRejectsOverBalanceAndNonPositive() =
        runBlocking {
            val product = newSimpleProduct("Waste limit", opening = 1.0)
            val itemId = product.stockItemId ?: throw IllegalStateException("stockItemId was null")

            assertFalse(dao.recordWaste(itemId, q(2.0), "x", null))
            assertFalse(dao.recordWaste(itemId, 0L, "x", null))
            assertFalse(dao.recordWaste(itemId, -1L, "x", null))

            assertQty(1.0, dao.getStockItemById(itemId)?.stockQuantity)
            assertEquals(0, dao.getMovementsForItem(itemId).count { it.type == "WASTE" })
        }
}
