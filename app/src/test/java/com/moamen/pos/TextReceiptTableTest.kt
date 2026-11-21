package com.moamen.pos

import com.moamen.pos.data.model.Order
import com.moamen.pos.data.model.OrderItem
import com.moamen.pos.util.EscPosHelper
import com.moamen.pos.util.PrinterSettings
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** الإيصال النصي القديم: سطر الطاولة يظهر فقط لو الميزة مفعّلة والطلب عليه رقم طاولة. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class TextReceiptTableTest {
    private val items =
        listOf(OrderItem(orderId = 1, productId = 1, productName = "شاي", quantity = 1000L, unitPrice = 1000L))

    private val withTable = Order(orderNumber = "ORD-1", totalAmount = 1000L, tableNumber = "7")

    private val enabled = PrinterSettings(appTableNumbersEnabled = true, tableLabel = "طاولة")

    @Test
    fun showsTableLine_whenEnabledAndOrderHasTable() {
        val text = EscPosHelper.buildTextReceipt(withTable, items, settings = enabled)
        assertTrue(text.contains("طاولة:   7"))
    }

    @Test
    fun hidesTableLine_whenFeatureDisabled() {
        val off = enabled.copy(appTableNumbersEnabled = false)
        assertFalse(hasTableLine(EscPosHelper.buildTextReceipt(withTable, items, settings = off)))
    }

    @Test
    fun hidesTableLine_whenNoSettingsPassed() {
        assertFalse(hasTableLine(EscPosHelper.buildTextReceipt(withTable, items)))
    }

    @Test
    fun hidesTableLine_whenOrderHasNoTable() {
        val order = withTable.copy(tableNumber = null)
        assertFalse(hasTableLine(EscPosHelper.buildTextReceipt(order, items, settings = enabled)))
    }

    /** سطر الطاولة بيبدأ بالعنوان؛ سطر «العميل/الطاولة:» القديم بيحتوي نفس الكلمة فمنقارنش بـ contains. */
    private fun hasTableLine(text: String): Boolean = text.lines().any { it.trim().startsWith("طاولة:") }
}
