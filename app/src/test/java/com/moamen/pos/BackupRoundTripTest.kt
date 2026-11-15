package com.moamen.pos

import com.moamen.pos.data.model.*
import com.moamen.pos.data.repository.PosRepository
import com.moamen.pos.util.BackupHelper
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class BackupRoundTripTest : StockTestBase() {
    @Test
    fun heldInvoiceAndAddonIdsArePersistedTogether() =
        runBlocking {
            val product = newSimpleProduct("Coffee", 5.0)
            val addonId = dao.insertProductAddon(ProductAddon(name = "Oat milk", price = m(2.0)))
            val repository = PosRepository(dao)

            repository.insertHeldInvoiceWithItems(
                HeldInvoice(referenceNote = "Table 7"),
                listOf(
                    HeldInvoiceItem(
                        heldInvoiceId = 0,
                        productId = product.id,
                        addonIds = addonId.toString(),
                    ),
                ),
            )

            val visibleHeldInvoices = repository.allHeldInvoices.first { it.isNotEmpty() }
            val held = visibleHeldInvoices.single()
            val heldItem = dao.getHeldInvoiceItems(held.id).single()

            assertEquals("Table 7", held.referenceNote)
            assertEquals(addonId.toString(), heldItem.addonIds)
        }

    @Test
    fun variantMetadataAndLineSnapshotsRoundTripAndLegacyBackupDefaultsEmpty() {
        val backup =
            BackupHelper.FullBackupData(
                version = BackupHelper.FORMAT_VERSION,
                productAttributes = listOf(ProductAttribute(id = 11, name = "المقاس")),
                productAttributeValues = listOf(ProductAttributeValue(id = 21, attributeId = 11, value = "M")),
                productVariants =
                    listOf(
                        ProductVariant(
                            id = 31,
                            productId = 41,
                            name = "M",
                            combinationKey = "21",
                            barcode = "VAR-31",
                            stockItemId = 51,
                        ),
                    ),
                variantAttributeValues = listOf(VariantAttributeValue(variantId = 31, valueId = 21)),
                orderItems =
                    listOf(
                        OrderItem(
                            id = 61,
                            orderId = 71,
                            productId = 41,
                            productName = "قميص",
                            quantity = 1000,
                            unitPrice = 1200,
                            variantId = 31,
                            variantName = "M",
                        ),
                    ),
                returnItems =
                    listOf(
                        ReturnItem(
                            id = 81,
                            returnTransactionId = 91,
                            productId = 41,
                            productName = "قميص",
                            quantityReturned = 1000,
                            unitPrice = 1200,
                            refundSubtotal = 1200,
                            orderItemId = 61,
                            variantId = 31,
                            variantName = "M",
                        ),
                    ),
                heldInvoiceItems =
                    listOf(
                        HeldInvoiceItem(
                            id = 101,
                            heldInvoiceId = 111,
                            productId = 41,
                            variantId = 31,
                            variantName = "M",
                        ),
                    ),
            )

        val restored = BackupHelper.parseFullBackupJson(BackupHelper.createFullBackupJson(backup))

        assertEquals(BackupHelper.FORMAT_VERSION, restored.version)
        assertEquals(backup.productAttributes, restored.productAttributes)
        assertEquals(backup.productAttributeValues, restored.productAttributeValues)
        assertEquals(backup.productVariants, restored.productVariants)
        assertEquals(backup.variantAttributeValues, restored.variantAttributeValues)
        assertEquals(31L, restored.orderItems.single().variantId)
        assertEquals("M", restored.returnItems.single().variantName)
        assertEquals(31L, restored.heldInvoiceItems.single().variantId)

        val minimal = BackupHelper.parseFullBackupJson("""{"version":1,"orders":[],"orderItems":[]}""")
        assertTrue(minimal.productAttributes.isEmpty())
        assertTrue(minimal.productVariants.isEmpty())
    }

    @Test
    fun backupAndRestorePreservesLedgerAndBatches() =
        runBlocking {
            val repo = PosRepository(dao)

            val prod = newSimpleProduct("Sugar", 100.0, cost = 10.0, mode = "BATCH", batch = "B-01", expiry = "2027-01-01")
            val itemId = prod.stockItemId ?: 0L

            dao.stockIn(itemId, q(50.0), unitCost = c(12.0), type = "PURCHASE", refType = "PURCHASE", refId = 10L, batchNumber = "B-02", expiryDate = "2027-06-01")

            val orderId =
                repo.checkoutPaid(
                    cartItems = listOf(CartItem(product = prod, quantity = q(20.0))),
                    taxRate = 0.0,
                    paymentMethod = "CASH",
                )
            assertTrue("setup sale must succeed", orderId > 0L)

            val balanceBefore = dao.getStockItemById(itemId)?.stockQuantity ?: 0.0
            val deltaBefore = dao.sumMovementDelta(itemId)
            val batchesBefore = dao.getAllBatchesForItem(itemId).size

            val backupData = repo.exportFullBackupData()
            val json = BackupHelper.createFullBackupJson(backupData)

            repo.restoreFullDatabase(BackupHelper.parseFullBackupJson(json))

            val balanceAfter = dao.getStockItemById(itemId)?.stockQuantity ?: 0.0
            val deltaAfter = dao.sumMovementDelta(itemId)
            val batchesAfter = dao.getAllBatchesForItem(itemId).size

            assertEquals(balanceBefore, balanceAfter)
            assertEquals(deltaBefore, deltaAfter)
            assertEquals(batchesBefore, batchesAfter)
            assertLedger(itemId)
        }

    @Test
    fun backupWithOlderVersionIsRejected() {
        val oldJson = """{"version": 15, "stockItems": []}"""
        try {
            BackupHelper.parseFullBackupJson(oldJson)
            fail("Expected IllegalArgumentException for backup version < 16")
        } catch (e: IllegalArgumentException) {
            assertTrue(e.message?.contains("v16") == true || e.message?.contains("15") == true)
        }
    }
}
