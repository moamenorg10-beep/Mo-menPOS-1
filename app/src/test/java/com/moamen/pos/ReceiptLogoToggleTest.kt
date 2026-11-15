package com.moamen.pos

import android.graphics.Bitmap
import android.graphics.Color
import com.moamen.pos.data.model.Order
import com.moamen.pos.data.model.OrderItem
import com.moamen.pos.util.PrinterConfigManager
import com.moamen.pos.util.PrinterSettings
import com.moamen.pos.util.ReceiptBitmapRenderer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.FileOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ReceiptLogoToggleTest {
    private val testOrder =
        Order(
            orderNumber = "ORD-101",
            totalAmount = 5000L,
            taxAmount = 0L,
            customerName = "عميل تجربة",
        )

    private val testItems =
        listOf(
            OrderItem(
                orderId = 1,
                productId = 1,
                productName = "ساندوتش شاورما",
                quantity = 1000L,
                unitPrice = 5000L,
            ),
        )

    @Test
    fun previewText_whenShowLogoFalse_doesNotContainLogoHeader() {
        val settings =
            PrinterSettings(
                paperWidth = 80,
                showLogo = false,
                logoPreset = "BURGER",
            )
        val text = PrinterConfigManager.generatePreviewText(testOrder, testItems, settings)

        assertFalse(text.contains("شعار المطعم"))
        assertFalse(text.contains("🍔"))
    }

    @Test
    fun previewText_whenShowLogoTrue_containsLogoHeader() {
        val settingsBurger =
            PrinterSettings(
                paperWidth = 80,
                showLogo = true,
                logoPreset = "BURGER",
            )
        val textBurger = PrinterConfigManager.generatePreviewText(testOrder, testItems, settingsBurger)
        assertTrue(textBurger.contains("شعار المطعم / الوجبات"))
        assertTrue(textBurger.contains("🍔"))

        val settingsCoffee =
            PrinterSettings(
                paperWidth = 80,
                showLogo = true,
                logoPreset = "COFFEE",
            )
        val textCoffee = PrinterConfigManager.generatePreviewText(testOrder, testItems, settingsCoffee)
        assertTrue(textCoffee.contains("شعار الكافيه والقهوة"))
        assertTrue(textCoffee.contains("☕"))
    }

    @Test
    fun bitmapRenderer_whenShowLogoFalse_rendersValidBitmap() {
        val settings =
            PrinterSettings(
                showLogo = false,
                paperWidth = 80,
                rasterWidthDots = 576,
                receiptStyle = "BOXED",
            )
        val bitmap =
            ReceiptBitmapRenderer.render(
                order = testOrder,
                items = testItems,
                settings = settings,
                currencySymbol = "ج.م",
                cashierName = "كاشير 1",
            )

        assertNotNull(bitmap)
        assertEquals(576, bitmap.width)
        assertTrue(bitmap.height > 100)
    }

    @Test
    fun bitmapRenderer_whenShowLogoTrue_withFallbackPresetBadge_rendersSuccessfully() {
        val settings =
            PrinterSettings(
                showLogo = true,
                logoUri = "", // بدون صورة مرفوعة -> يظهر البادج
                logoPreset = "BURGER",
                paperWidth = 80,
                rasterWidthDots = 576,
                receiptStyle = "BOXED",
            )
        val bitmap =
            ReceiptBitmapRenderer.render(
                order = testOrder,
                items = testItems,
                settings = settings,
                currencySymbol = "ج.م",
                cashierName = "كاشير 1",
            )

        assertNotNull(bitmap)
        assertEquals(576, bitmap.width)
        assertTrue(bitmap.height > 100)
    }

    @Test
    fun bitmapRenderer_whenShowLogoTrue_withValidImageFile_rendersSuccessfully() {
        val tempFile = File.createTempFile("test_logo", ".png")
        try {
            val sampleBmp =
                Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888).apply {
                    eraseColor(Color.BLACK)
                }
            FileOutputStream(tempFile).use { out ->
                sampleBmp.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            sampleBmp.recycle()

            val settings =
                PrinterSettings(
                    showLogo = true,
                    logoUri = tempFile.absolutePath,
                    paperWidth = 80,
                    rasterWidthDots = 576,
                    receiptStyle = "BOXED",
                )
            val bitmap =
                ReceiptBitmapRenderer.render(
                    order = testOrder,
                    items = testItems,
                    settings = settings,
                    currencySymbol = "ج.م",
                    cashierName = "كاشير 1",
                )

            assertNotNull(bitmap)
            assertEquals(576, bitmap.width)
            assertTrue(bitmap.height > 100)
        } finally {
            tempFile.delete()
        }
    }

    @Test
    fun buildPrintBytes_bothModesGenerateValidBytes() {
        val settingsDisabled = PrinterSettings(showLogo = false, receiptStyle = "BOXED")
        val bytesDisabled =
            ReceiptBitmapRenderer.buildPrintBytes(
                testOrder,
                testItems,
                settingsDisabled,
                "ج.م",
                "كاشير 1",
            )
        assertTrue(bytesDisabled.isNotEmpty())

        val settingsEnabled = PrinterSettings(showLogo = true, receiptStyle = "BOXED")
        val bytesEnabled =
            ReceiptBitmapRenderer.buildPrintBytes(
                testOrder,
                testItems,
                settingsEnabled,
                "ج.م",
                "كاشير 1",
            )
        assertTrue(bytesEnabled.isNotEmpty())
    }
}
