package com.moamen.pos

import com.moamen.pos.data.DatabaseMaintenance
import com.moamen.pos.data.model.Category
import com.moamen.pos.data.model.OrderItem
import com.moamen.pos.data.repository.ExportRepository
import com.moamen.pos.data.repository.LookupRepository
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** خطة 3.3: القراءات التي كانت تمر عبر الـ Dao مباشرة من الواجهة صارت تمر عبر repositories، بالنتائج نفسها. */
class Phase3LookupRepositoriesTest : StockTestBase() {
    private val lookups by lazy { LookupRepository(dao) }
    private val exports by lazy { ExportRepository(dao) }

    @Test
    fun orderAndItemsAreReadThroughLookups() =
        runTest {
            val product = newSimpleProduct("lookup-product", opening = 5.0)
            val orderId = dao.insertOrder(newOrder(total = 40.0))
            dao.insertOrderItems(
                listOf(
                    OrderItem(
                        orderId = orderId,
                        productId = product.id,
                        productName = product.name,
                        quantity = q(2.0),
                        unitPrice = m(20.0),
                    ),
                ),
            )

            assertEquals(orderId, lookups.getOrderById(orderId)?.id)
            assertNull(lookups.getOrderById(orderId + 1_000))
            assertEquals(listOf(product.id), lookups.getOrderItemsForOrderSync(orderId).map { it.productId })
            assertTrue(lookups.getOrderItemsForOrderSync(orderId + 1_000).isEmpty())
            assertEquals(listOf(orderId), exports.getAllOrdersSync().map { it.id })
        }

    @Test
    fun categoryAndReturnLookupsReturnNullOrEmptyWhenMissing() =
        runTest {
            val categoryId = dao.insertCategory(Category(name = "lookup-category", allowDecimalQty = true))

            assertEquals(true, lookups.getCategoryById(categoryId)?.allowDecimalQty)
            assertNull(lookups.getCategoryById(categoryId + 1_000))
            assertNull(lookups.getReturnTransactionById(1L))
            assertTrue(lookups.getReturnTransactionsForOrderSync(1L).isEmpty())
            assertTrue(lookups.getReturnItemsForReturnIdsSync(listOf(1L, 2L)).isEmpty())
            assertTrue(lookups.getPurchaseReturnMovements(1L).isEmpty())
        }

    @Test
    fun exportRepositoryReadsWholeTablesInDaoOrder() =
        runTest {
            assertTrue(exports.getAllCustomersSync().isEmpty())
            assertTrue(exports.getAllSuppliersSync().isEmpty())
            assertTrue(exports.getAllExpensesSync().isEmpty())
            assertEquals(dao.getAllOrdersSync(), exports.getAllOrdersSync())
        }

    @Test
    fun maintenanceReportsNoProblemsAndClearsTables() =
        runTest {
            val maintenance = DatabaseMaintenance(db)
            val orderId = dao.insertOrder(newOrder())
            assertTrue(maintenance.integrityProblems().isEmpty())
            assertNotNull(lookups.getOrderById(orderId))

            maintenance.clearAllTables()

            assertEquals(0, count("orders"))
        }
}
