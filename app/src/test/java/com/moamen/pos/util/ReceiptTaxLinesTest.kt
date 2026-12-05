package com.moamen.pos.util

import com.moamen.pos.data.model.Order
import com.moamen.pos.data.model.OrderItem
import org.junit.Assert.assertEquals
import org.junit.Test

/** الإيصال: نسبة واحدة أو فاتورة قديمة = سطر واحد كما كان، ونسبتان فأكثر = سطر لكل نسبة بمجموع يساوي ضريبة الفاتورة. */
class ReceiptTaxLinesTest {
    @Suppress("LongParameterList") // أداة اختبار تبني بنداً بلقطة ضريبة كاملة
    private fun item(
        id: Long,
        name: String,
        value: Long,
        net: Long,
        tax: Long,
        kind: String = "PERCENT",
    ) = OrderItem(
        id = id,
        orderId = 1L,
        productId = id,
        productName = "p$id",
        quantity = 1000L,
        unitPrice = net,
        taxKind = kind,
        taxValue = value,
        taxName = name,
        taxNetAmount = net,
        taxAmount = tax,
    )

    @Test
    fun singleRateKeepsTheLegacyLine() {
        val order = Order(orderNumber = "R-1", taxAmount = 2800L)
        val lines = receiptTaxLines(order, listOf(item(1, "VAT", 1400, 10000, 1400), item(2, "VAT", 1400, 10000, 1400)), "TAX:")
        assertEquals(listOf(ReceiptTaxLine("TAX:", 2800L)), lines)
    }

    @Test
    fun legacyOrderWithoutSnapshotKeepsTheLegacyLine() {
        val order = Order(orderNumber = "R-2", taxAmount = 1400L)
        val legacy = OrderItem(id = 1, orderId = 1, productId = 1, productName = "old", quantity = 1000L, unitPrice = 10000L)
        assertEquals(listOf(ReceiptTaxLine("TAX:", 1400L)), receiptTaxLines(order, listOf(legacy), "TAX:"))
    }

    @Test
    fun mixedRatesAreListedPerRateAndSumToInvoiceTax() {
        val order = Order(orderNumber = "R-3", taxAmount = 2400L)
        val items =
            listOf(
                item(1, "VAT", 1400, 10000, 1400),
                item(2, "REDUCED", 500, 20000, 1000),
                item(3, "ZERO", 0, 5000, 0),
            )
        val lines = receiptTaxLines(order, items, "TAX:")
        assertEquals(listOf(ReceiptTaxLine("VAT (14%):", 1400L), ReceiptTaxLine("REDUCED (5%):", 1000L)), lines)
        assertEquals(order.taxAmount, lines.sumOf { it.amount })
    }

    @Test
    fun inconsistentSnapshotFallsBackToTheInvoiceTotal() {
        val order = Order(orderNumber = "R-4", taxAmount = 9999L)
        val items = listOf(item(1, "VAT", 1400, 10000, 1400), item(2, "REDUCED", 500, 20000, 1000))
        assertEquals(listOf(ReceiptTaxLine("TAX:", 9999L)), receiptTaxLines(order, items, "TAX:"))
    }
}
