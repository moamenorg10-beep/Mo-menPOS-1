package com.moamen.pos

import com.moamen.pos.data.model.Order
import com.moamen.pos.data.model.OrderItem
import com.moamen.pos.util.PrinterConfigManager
import com.moamen.pos.util.PrinterSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** إضافات المنتج لازم تفضل ظاهرة في فاتورة العميل وبون المطبخ، وتلف بدل ما تتقطع. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ReceiptAddonsDisplayTest {
    private val order = Order(orderNumber = "ORD-ADD", totalAmount = 30000L, taxAmount = 0L, customerName = "طاولة 1")
    private val shortAddons = "جبن زيادة|صلصة"
    private val longAddons = "جبن زيادة|صلصة ثوم|بيكون مدخن|مشروم مشوي|هالبينو حار"

    private fun crepe(
        addons: String,
        variant: String = "",
    ) = OrderItem(
        orderId = 1,
        productId = 1,
        productName = "كريب فراخ بانيه",
        quantity = 1000L,
        unitPrice = 12000L,
        addonsText = addons,
        variantName = variant,
    )

    private val fries = OrderItem(orderId = 1, productId = 2, productName = "بطاطس", quantity = 1000L, unitPrice = 8000L)

    /** يوحّد المسافات والأسطر عشان نقارن النص حتى لو لفّ على أكتر من سطر. */
    private fun flat(text: String) = text.split(Regex("\\s+")).filter { it.isNotEmpty() }.joinToString(" ")

    private fun addonsSentence(item: OrderItem) = flat("+ إضافات: " + item.addonNames.joinToString("، "))

    @Test
    fun customerPreview_80mm_showsAddonsRightUnderItsRow() {
        val item = crepe(shortAddons, "موتزاريلا")
        assertTrue(item.addonNames.isNotEmpty())
        val settings = PrinterSettings(paperWidth = 80, showLogo = false)
        val lines = PrinterConfigManager.generatePreviewText(order, listOf(item), settings).lines()

        val rowIndex = lines.indexOfFirst { it.contains("كريب فراخ بانيه موتزاريلا") }
        assertTrue(rowIndex >= 0)
        assertTrue(lines[rowIndex + 1].contains("+ إضافات: " + item.addonNames.joinToString("، ")))
    }

    @Test
    fun customerPreview_58mm_wrapsLongAddonsWithoutLosingAnyWord() {
        val item = crepe(longAddons)
        assertTrue(item.addonNames.size >= 2)
        val settings = PrinterSettings(paperWidth = 58, showLogo = false)
        val text = PrinterConfigManager.generatePreviewText(order, listOf(item), settings)
        val lines = text.lines()

        assertTrue(flat(text).contains(addonsSentence(item)))

        val start = lines.indexOfFirst { it.contains("+ إضافات:") }
        assertTrue(start >= 0)
        val block = listOf(lines[start]) + lines.drop(start + 1).takeWhile { it.startsWith("    ") }
        assertTrue(block.size > 1)
        assertTrue(block.all { it.length <= 32 })
    }

    @Test
    fun customerPreview_addonsHiddenWhenSettingIsOff() {
        val settings = PrinterSettings(paperWidth = 80, showLogo = false, receiptShowAddons = false)
        val text = PrinterConfigManager.generatePreviewText(order, listOf(crepe(shortAddons)), settings)
        assertFalse(text.contains("+ إضافات:"))
    }

    @Test
    fun customerPreview_addonsHiddenWhenSettingIsOff2() {
        val settings = PrinterSettings(paperWidth = 80, showLogo = false)
        val text = PrinterConfigManager.generatePreviewText(order, listOf(crepe("")), settings)
        assertFalse(text.contains("+ إضافات:"))
    }

    @Test
    fun customerPreview_addonsStayWithTheirOwnItem_separatorComesAfterThem() {
        val settings = PrinterSettings(paperWidth = 80, showLogo = false)
        val lines = PrinterConfigManager.generatePreviewText(order, listOf(crepe(shortAddons), fries), settings).lines()

        val addonsIndex = lines.indexOfFirst { it.contains("+ إضافات:") }
        assertTrue(addonsIndex >= 0)
        assertEquals("-".repeat(42), lines[addonsIndex + 1])
        assertTrue(lines[addonsIndex + 2].startsWith("بطاطس"))
    }

    @Test
    fun kitchenTicket_showsWrappedAddons() {
        val item = crepe(longAddons, "موتزاريلا")
        val settings = PrinterSettings(paperWidth = 58, showLogo = false)
        val text = PrinterConfigManager.generateKitchenTicketText(order, listOf(item), settings)

        assertTrue(flat(text).contains(addonsSentence(item)))
        assertTrue(text.lines().all { it.length <= 32 })
    }
}
