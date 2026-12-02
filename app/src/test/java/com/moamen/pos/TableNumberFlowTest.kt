package com.moamen.pos

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.moamen.pos.data.model.CartItem
import com.moamen.pos.data.model.HeldInvoice
import com.moamen.pos.data.model.HeldInvoiceItem
import com.moamen.pos.data.model.HeldInvoiceWithDetails
import com.moamen.pos.data.model.Order
import com.moamen.pos.data.model.OrderItem
import com.moamen.pos.data.model.OrderType
import com.moamen.pos.data.model.TableNumberOutcome
import com.moamen.pos.data.model.TableNumbers
import com.moamen.pos.data.repository.LookupRepository
import com.moamen.pos.data.repository.PosRepository
import com.moamen.pos.ui.viewmodel.CartOperations
import com.moamen.pos.ui.viewmodel.CartState
import com.moamen.pos.ui.viewmodel.PermissionGate
import com.moamen.pos.ui.viewmodel.setTableNumber
import com.moamen.pos.util.AppSettings
import com.moamen.pos.util.PrinterConfigManager
import com.moamen.pos.util.PrinterSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * المرحلة 4: رقم الطاولة على الطلب المفتوح. طلبان مفتوحان على نفس الرقم (الحارس في القاعدة وفي السلة)،
 * وحفظ الطاولة مع الدفع للصالة بس، وسطر الطاولة على الإيصال وبون التحضير بزر التفعيل.
 */
class TableNumberFlowTest : StockTestBase() {
    private fun held(table: String?) = HeldInvoice(referenceNote = "x", tableNumber = table)

    private suspend fun heldItems(): List<HeldInvoiceItem> {
        val p = newSimpleProduct("شاي", 10.0)
        return listOf(HeldInvoiceItem(heldInvoiceId = 0, productId = p.id))
    }

    // ---------------------------------------------------------------- منع التكرار في القاعدة

    @Test
    fun secondOpenOrderOnSameTable_isRejected_andWritesNothing() =
        runBlocking {
            val items = heldItems()
            val first = dao.insertHeldInvoiceWithItemsIfTableFree(held("5"), items)
            assertTrue(first > 0)
            val dup = dao.insertHeldInvoiceWithItemsIfTableFree(held("٥"), items)
            assertEquals(TableNumbers.HELD_TABLE_TAKEN, dup)
            val dupCase = dao.insertHeldInvoiceWithItemsIfTableFree(held("5"), items)
            assertEquals(TableNumbers.HELD_TABLE_TAKEN, dupCase)
            assertEquals(1, count("held_invoices"))
            assertEquals(1, count("held_invoice_items"))
        }

    @Test
    fun differentTablesAndNoTable_areAllowed_andTableFreesAfterDelete() =
        runBlocking {
            val items = heldItems()
            val a = dao.insertHeldInvoiceWithItemsIfTableFree(held("5"), items)
            assertTrue(dao.insertHeldInvoiceWithItemsIfTableFree(held("6"), items) > 0)
            assertTrue(dao.insertHeldInvoiceWithItemsIfTableFree(held(null), items) > 0)
            assertTrue(dao.insertHeldInvoiceWithItemsIfTableFree(held(null), items) > 0)
            dao.deleteHeldInvoiceItems(a)
            dao.deleteHeldInvoice(a)
            assertTrue(dao.insertHeldInvoiceWithItemsIfTableFree(held("5"), items) > 0)
            assertEquals(listOf("5", "6"), dao.getHeldTableNumbers().sorted())
        }

    // ---------------------------------------------------------------- السلة

    private fun cartOps(
        state: CartState,
        enabled: Boolean,
        openTables: List<String?>,
    ): CartOperations {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val openOrders = openTables.map { HeldInvoiceWithDetails(held(it), emptyList<CartItem>()) }
        return CartOperations(
            scope = CoroutineScope(Dispatchers.Unconfined),
            repository = PosRepository(dao),
            lookups = LookupRepository(dao),
            permissions = PermissionGate { null },
            context = context,
            state = state,
            appSettings = { AppSettings(enableTableNumbers = enabled) },
            features = testFeatures { AppSettings(enableTableNumbers = enabled) },
            heldInvoices = { openOrders },
            allProductAddons = { emptyList() },
        )
    }

    @Test
    fun cart_setTableNumber_validatesAndBlocksOccupied() {
        val state = CartState()
        val ops = cartOps(state, enabled = true, openTables = listOf("5"))
        assertEquals(TableNumberOutcome.OCCUPIED, ops.setTableNumber("5"))
        assertNull(state.tableNumber.value)
        assertEquals(TableNumberOutcome.TOO_LONG, ops.setTableNumber("1234567890123"))
        assertEquals(TableNumberOutcome.INVALID_CHARS, ops.setTableNumber("5#"))
        assertEquals(TableNumberOutcome.OK, ops.setTableNumber(" vip 1 "))
        assertEquals("VIP1", state.tableNumber.value)
        assertEquals(TableNumberOutcome.CLEARED, ops.setTableNumber(""))
        assertNull(state.tableNumber.value)
    }

    @Test
    fun cart_setTableNumber_disabledOrEditing_isRefused() {
        val off = CartState()
        assertEquals(TableNumberOutcome.DISABLED, cartOps(off, enabled = false, openTables = emptyList()).setTableNumber("5"))
        assertNull(off.tableNumber.value)

        val editing = CartState().also { it.editingOrderId.value = 9L }
        assertEquals(TableNumberOutcome.EDITING, cartOps(editing, enabled = true, openTables = emptyList()).setTableNumber("5"))
        assertNull(editing.tableNumber.value)
    }

    @Test
    fun cart_clearCart_resetsTable() {
        val state = CartState()
        val ops = cartOps(state, enabled = true, openTables = emptyList())
        ops.setTableNumber("7")
        ops.clearCart()
        assertNull(state.tableNumber.value)
    }

    // ---------------------------------------------------------------- الدفع

    private suspend fun payWith(
        orderType: String,
        table: String?,
    ): Order {
        val repo = PosRepository(dao)
        val product = newSimpleProduct("بيتزا", 10.0)
        val cart = listOf(CartItem(product = product, quantity = 1000L))
        val total = expectedCheckoutTotal(cart, orderType = orderType)
        val id = repo.checkout(cartItems = cart, taxRate = 0.0, orderType = orderType, cashPaid = total, tableNumber = table)
        assertTrue(id > 0)
        return requireNotNull(dao.getOrderById(id))
    }

    @Test
    fun checkout_storesTable_forDineInOnly() =
        runBlocking {
            assertEquals("7", payWith(OrderType.DINE_IN, "7").tableNumber)
            assertNull(payWith(OrderType.TAKEAWAY, "7").tableNumber)
            assertNull(payWith(OrderType.DINE_IN, null).tableNumber)
            assertNull(payWith(OrderType.DINE_IN, "   ").tableNumber)
        }

    // ---------------------------------------------------------------- الإيصال وبون التحضير

    private val order = newOrder().copy(orderNumber = "ORD-1", tableNumber = "12", customerName = "عميل")
    private val items = listOf(OrderItem(orderId = 1, productId = 1, productName = "شاي", quantity = 1000L, unitPrice = 1000L))
    private val on = PrinterSettings(paperWidth = 80, appTableNumbersEnabled = true, tableLabel = "TBL")

    @Test
    fun receipt_showsTable_onlyWhenFeatureOnAndOrderHasTable() {
        assertTrue(PrinterConfigManager.generatePreviewText(order, items, on).contains("TBL:   12"))
        assertFalse(PrinterConfigManager.generatePreviewText(order, items, on.copy(appTableNumbersEnabled = false)).contains("TBL"))
        assertFalse(PrinterConfigManager.generatePreviewText(order.copy(tableNumber = null), items, on).contains("TBL"))
        assertFalse(PrinterConfigManager.generatePreviewText(order, items, on.copy(tableLabel = "")).contains(":   12"))
    }

    @Test
    fun kitchenTicket_showsTable_evenWithoutCustomerName() {
        val text = PrinterConfigManager.generateKitchenTicketText(order, items, on.copy(kitchenShowCustomerName = false))
        assertTrue(text.contains("TBL: 12"))
        assertFalse(PrinterConfigManager.generateKitchenTicketText(order, items, on.copy(appTableNumbersEnabled = false)).contains("TBL"))
    }

    @Test
    fun printerSettings_defaultsKeepOldBehaviour() {
        assertFalse(PrinterSettings().showTableRow)
        assertNull(PrinterSettings().tableNumberFor(order))
    }
}
