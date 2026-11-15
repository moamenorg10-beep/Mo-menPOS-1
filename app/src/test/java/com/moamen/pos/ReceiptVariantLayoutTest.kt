package com.moamen.pos

import com.moamen.pos.data.model.Order
import com.moamen.pos.data.model.OrderItem
import com.moamen.pos.data.model.ReturnItem
import com.moamen.pos.data.model.ReturnTransaction
import com.moamen.pos.util.EscPosHelper
import com.moamen.pos.util.PrinterConfigManager
import com.moamen.pos.util.PrinterSettings
import com.moamen.pos.util.ReceiptLayout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** اختبارات وحدة نقية لمنطق تخطيط الأسطر المشترك (بدون Android). */
class ReceiptLayoutTest {
    @Test
    fun itemTitle_appendsVariantOnlyWhenPresent() {
        assertEquals("كريب فراخ بانيه موتزاريلا", ReceiptLayout.itemTitle("كريب فراخ بانيه", "موتزاريلا"))
        assertEquals("كريب فراخ", ReceiptLayout.itemTitle("كريب فراخ", ""))
        assertEquals("كريب فراخ", ReceiptLayout.itemTitle("كريب فراخ", "   "))
    }

    @Test
    fun itemRows_everyLineIsExactlyPaperWidth() {
        for (width in listOf(32, 42)) {
            val rows = ReceiptLayout.itemRows("كريب فراخ بانيه موتزاريلا", "2", "125.50", width)
            assertTrue(rows.all { it.length == width })
        }
    }

    @Test
    fun itemRows_80mmKeepsNameWithVariantOnOneLine_58mmWrapsByWords() {
        assertEquals(1, ReceiptLayout.itemRows("كريب فراخ بانيه موتزاريلا", "2", "125.50", 42).size)
        assertEquals(3, ReceiptLayout.itemRows("كريب فراخ بانيه موتزاريلا", "2", "125.50", 32).size)
    }

    @Test
    fun itemRows_headerFitsOneLine() {
        for (width in listOf(32, 42)) {
            assertEquals(1, ReceiptLayout.itemRows("الصنف", "الكمية", "الإجمالي", width).size)
        }
    }

    @Test
    fun itemRows_oversizedQtyOrPriceNeverOverflowsPaper() {
        val rows = ReceiptLayout.itemRows("صنف", "1234567.5", "12345678.90", 42)
        assertTrue(rows.all { it.length == 42 })
    }

    @Test
    fun wrap_keepsWordOrderAndNeverExceedsWidth() {
        val text = "واحد اتنين تلاتة اربعة خمسة ستة سبعة تمانية"
        val lines = ReceiptLayout.wrap(text, 13)
        assertEquals(text, lines.joinToString(" "))
        assertTrue(lines.all { it.length <= 13 })
    }

    @Test
    fun wrap_splitsWordLongerThanWidth() {
        val word = "س".repeat(40)
        val lines = ReceiptLayout.wrap(word, 13)
        assertEquals(word, lines.joinToString(""))
        assertTrue(lines.all { it.length <= 13 })
    }

    @Test
    fun wrap_emptyTextGivesSingleEmptyLine() {
        assertEquals(listOf(""), ReceiptLayout.wrap("", 10))
    }

    @Test
    fun wrapWithPrefix_alignsContinuationUnderText() {
        val prefix = "1. [2×]  "
        val lines = ReceiptLayout.wrapWithPrefix(prefix, "كريب فراخ بانيه موتزاريلا", 32)
        assertTrue(lines.size > 1)
        assertTrue(lines.all { it.length <= 32 })
        assertTrue(lines.drop(1).all { it.startsWith(" ".repeat(prefix.length)) })
    }

    @Test
    fun labelAmountRows_firstLineIsFullWidthAndSuffixStaysWithItsNumber() {
        val rows = ReceiptLayout.labelAmountRows("كريب فراخ بانيه موتزاريلا بصوص إضافي", "× 2", "125.50 ج.م", 32)
        assertEquals(32, rows[0].length)
        assertTrue(rows.all { it.length <= 32 })
        assertTrue(rows.none { it.trim() == "×" })
    }
}

/** معاينة الفاتورة وبون المطبخ وإيصال المرتجع تعرض اسم المتغير بجانب الصنف. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ReceiptVariantDisplayTest {
    private val order = Order(orderNumber = "ORD-VAR", totalAmount = 30000L, taxAmount = 0L, customerName = "طاولة 1")
    private val items =
        listOf(
            OrderItem(
                orderId = 1,
                productId = 1,
                productName = "كريب فراخ بانيه",
                quantity = 1000L,
                unitPrice = 12000L,
                variantName = "موتزاريلا",
            ),
            OrderItem(orderId = 1, productId = 2, productName = "بطاطس", quantity = 1000L, unitPrice = 8000L),
            OrderItem(orderId = 1, productId = 3, productName = "كافيه لاتيه", quantity = 2000L, unitPrice = 5000L, variantName = "كبير"),
        )

    @Test
    fun customerPreview_80mm_showsVariantOnOneLine_andOneSeparatorBetweenItems() {
        val settings = PrinterSettings(paperWidth = 80, showLogo = false)
        val lines = PrinterConfigManager.generatePreviewText(order, items, settings).lines()

        assertTrue(lines.any { it.contains("كريب فراخ بانيه موتزاريلا") })
        assertTrue(lines.any { it.contains("كافيه لاتيه كبير") })
        // بعد بيانات الفاتورة + بعد الترويسة + بين كل بندين + بعد آخر بند
        assertEquals(3 + (items.size - 1), lines.count { it == "-".repeat(42) })
    }

    @Test
    fun customerPreview_58mm_wrapsLongNameAndNothingExceedsPaper() {
        val settings = PrinterSettings(paperWidth = 58, showLogo = false)
        val lines = PrinterConfigManager.generatePreviewText(order, items, settings).lines()
        val tableStart = lines.indexOfFirst { it.contains("الكمية") }
        val tableEnd = lines.indexOfLast { it == "-".repeat(32) }

        assertTrue(lines.subList(tableStart, tableEnd).all { it.length <= 32 })
        assertTrue(lines.any { it.contains("بانيه") })
        assertTrue(lines.any { it.contains("موتزاريلا") })
    }

    @Test
    fun customerPreview_itemWithoutVariantIsUnchanged() {
        val settings = PrinterSettings(paperWidth = 80, showLogo = false)
        val plain = listOf(items[1])
        val text = PrinterConfigManager.generatePreviewText(order, plain, settings)
        assertTrue(text.lines().any { it.startsWith("بطاطس ") })
    }

    @Test
    fun kitchenTicket_showsVariantInNormalFont() {
        val settings = PrinterSettings(paperWidth = 58, showLogo = false)
        val text = PrinterConfigManager.generateKitchenTicketText(order, items, settings)

        assertTrue(text.contains("موتزاريلا"))
        assertTrue(text.contains("كبير"))
        assertTrue(text.lines().filter { it.contains("[") }.all { it.length <= 32 })
    }

    @Test
    fun returnReceipt_showsVariantAndWrapsInsteadOfTruncating() {
        val returnTx =
            ReturnTransaction(
                returnNumber = "RET-1",
                orderId = 1,
                orderNumber = "ORD-VAR",
                customerName = "طاولة 1",
                totalRefundAmount = 12000L,
            )
        val returned =
            listOf(
                ReturnItem(
                    returnTransactionId = 1,
                    productId = 1,
                    productName = "كريب فراخ بانيه",
                    quantityReturned = 1000L,
                    unitPrice = 12000L,
                    refundSubtotal = 12000L,
                    variantName = "موتزاريلا",
                ),
            )
        val text = EscPosHelper.buildReturnReceiptText(returnTx, returned)

        assertTrue(text.contains("موتزاريلا"))
    }
}
