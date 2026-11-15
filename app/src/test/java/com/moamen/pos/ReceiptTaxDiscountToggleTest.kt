package com.moamen.pos

import com.moamen.pos.data.model.Order
import com.moamen.pos.data.model.OrderItem
import com.moamen.pos.util.PrinterConfigManager
import com.moamen.pos.util.PrinterSettings
import com.moamen.pos.util.ReceiptBitmapRenderer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * الضريبة والخصم يظهروا في الفاتورة (المعاينة والطباعة) فقط لو مفعّلين في الإعدادات،
 * والفاتورة المرسومة (الجدول) بتشتغل على ورق 58mm و80mm.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ReceiptTaxDiscountToggleTest {
    private val order =
        Order(
            orderNumber = "ORD-7",
            totalAmount = 7000L,
            taxAmount = 800L,
            discountAmount = 500L,
            customerName = "طاولة 3",
        )

    private val items =
        listOf(
            OrderItem(orderId = 1, productId = 1, productName = "ساندوتش شاورما", quantity = 1000L, unitPrice = 6700L),
        )

    @Test
    fun textReceipt_hidesTaxAndDiscount_whenDisabledInAppSettings() {
        val enabled = PrinterConfigManager.generatePreviewText(order, items, PrinterSettings(paperWidth = 80))
        assertTrue(enabled.contains("ضريبة القيمة المضافة"))
        assertTrue(enabled.contains("خصم الفاتورة"))

        val disabled =
            PrinterConfigManager.generatePreviewText(
                order,
                items,
                PrinterSettings(
                    paperWidth = 80,
                    receiptShowTax = false,
                    receiptShowDiscount = false,
                    appTaxEnabled = false,
                    appDiscountEnabled = false,
                ),
            )
        assertFalse(disabled.contains("ضريبة القيمة المضافة"))
        assertFalse(disabled.contains("خصم الفاتورة"))
    }

    @Test
    fun rowFlags_requireBothAppSettingAndReceiptSetting() {
        assertTrue(PrinterSettings().showTaxRow)
        assertTrue(PrinterSettings().showDiscountRow)
        assertFalse(PrinterSettings(appTaxEnabled = false).showTaxRow)
        assertFalse(PrinterSettings(receiptShowTax = false).showTaxRow)
        assertFalse(PrinterSettings(appDiscountEnabled = false).showDiscountRow)
        assertFalse(PrinterSettings(receiptShowDiscount = false).showDiscountRow)
    }

    @Test
    fun boxedReceipt_isShorterWhenTaxAndDiscountRowsAreHidden() {
        val all = ReceiptBitmapRenderer.render(order, items, PrinterSettings(paperWidth = 80), "ج.م", "ADMIN")
        val none =
            ReceiptBitmapRenderer.render(
                order,
                items,
                PrinterSettings(paperWidth = 80, appTaxEnabled = false, appDiscountEnabled = false),
                "ج.م",
                "ADMIN",
            )
        val taxOnly =
            ReceiptBitmapRenderer.render(
                order,
                items,
                PrinterSettings(paperWidth = 80, appDiscountEnabled = false),
                "ج.م",
                "ADMIN",
            )
        assertTrue("إخفاء الصفين لازم يقصّر الفاتورة", none.height < all.height)
        assertTrue("إخفاء صف واحد يقصّرها أقل من إخفاء الاتنين", none.height < taxOnly.height && taxOnly.height < all.height)
    }

    @Test
    fun boxedReceipt_rendersOn58mmAt384Dots() {
        val settings = PrinterSettings(paperWidth = 58, receiptStyle = "BOXED")
        assertEquals(384, ReceiptBitmapRenderer.widthPx(settings))
        val bmp = ReceiptBitmapRenderer.render(order, items, settings, "ج.م", "ADMIN")
        assertEquals(384, bmp.width)
        assertTrue(bmp.height > 100)
        assertTrue(PrinterConfigManager.generateReceiptBytes(order, items, settings).isNotEmpty())
    }
}
