package com.moamen.pos

import com.moamen.pos.data.model.Order
import com.moamen.pos.data.model.OrderItem
import com.moamen.pos.data.model.ReturnItem
import com.moamen.pos.data.model.ReturnTransaction
import com.moamen.pos.ui.viewmodel.ShiftReport
import com.moamen.pos.ui.viewmodel.ShiftReportRow
import com.moamen.pos.util.DocLine
import com.moamen.pos.util.DocSize
import com.moamen.pos.util.ImagePrint
import com.moamen.pos.util.KitchenTicketDocument
import com.moamen.pos.util.PrinterConfigManager
import com.moamen.pos.util.PrinterSettings
import com.moamen.pos.util.RasterEncoder
import com.moamen.pos.util.ReturnVoucherDocument
import com.moamen.pos.util.RuleKind
import com.moamen.pos.util.printDocument
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * نظام الطباعة بالصور: تشفير Raster، إطار الطباعة، وبناة المستندات (بون المطبخ، إشعار المرتجع، تقرير الوردية).
 * كل ده نقي، فبيتجرب من غير طابعة ولا رسم فعلي.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ImagePrintTest {
    private val black = 0xFF000000.toInt()
    private val white = 0xFFFFFFFF.toInt()

    // ---------- RasterEncoder ----------

    @Test
    fun gsV0_headerAndBitPacking() {
        // صورة 10×2: أول بكسل وآخر بكسل أسود في الصف الأول، والصف التاني أبيض
        val px = IntArray(20) { white }
        px[0] = black
        px[9] = black
        val out = RasterEncoder.encode(px, 10, 2)
        // GS v 0 m=0 xL xH yL yH: العرض 10 بكسل = 2 بايت، الارتفاع 2
        assertArrayEquals(byteArrayOf(0x1D, 0x76, 0x30, 0x00, 2, 0, 2, 0), out.copyOfRange(0, 8))
        // الصف الأول: 10000000 01000000 (البكسل 9 هو تاني بت في البايت التاني)
        assertEquals(0x80.toByte(), out[8])
        assertEquals(0x40.toByte(), out[9])
        assertEquals(0.toByte(), out[10])
        assertEquals(0.toByte(), out[11])
        assertEquals(12, out.size)
    }

    @Test
    fun gsV0_splitsIntoBands() {
        val px = IntArray(8 * 150) { white }
        val out = RasterEncoder.encode(px, 8, 150, bandHeight = 64)
        // 3 شرائح: 64 + 64 + 22، كل واحدة بهيدر 8 بايت وصفوفها
        assertEquals(3 * 8 + 150, out.size)
        assertEquals(64.toByte(), out[6])
        assertEquals(64.toByte(), out[8 + 64 + 6])
        assertEquals(22.toByte(), out[2 * (8 + 64) + 6])
    }

    @Test
    fun transparentPixelsPrintWhite_andThresholdDecidesGray() {
        val gray = 0xFF8C8C8C.toInt() // سطوع 140
        val transparentBlack = 0x00000000
        val px = intArrayOf(gray, transparentBlack, gray, white, white, white, white, white)
        val normal = RasterEncoder.encode(px, 8, 1, threshold = 160)
        val light = RasterEncoder.encode(px, 8, 1, threshold = 130)
        // عند 160 الرمادي أسود (البت 0 والبت 2)، والشفاف أبيض دايماً
        assertEquals(0b10100000.toByte(), normal[8])
        // عند 130 الرمادي أبيض
        assertEquals(0.toByte(), light[8])
    }

    @Test
    fun escStar_emitsDotColumns() {
        val px = IntArray(4 * 24) { white }
        px[0] = black // أول عمود، أول نقطة (البت الأعلى من أول بايت)
        val out = RasterEncoder.encode(px, 4, 24, mode = "ESC_STAR")
        // ESC 3 24، ثم ESC * 33 nL nH، 4 أعمدة × 3 بايت، LF، ثم ESC 2
        assertArrayEquals(byteArrayOf(0x1B, 0x33, 24, 0x1B, 0x2A, 33, 4, 0), out.copyOfRange(0, 8))
        assertEquals(0x80.toByte(), out[8])
        assertEquals(0x0A.toByte(), out[8 + 12])
        assertArrayEquals(byteArrayOf(0x1B, 0x32), out.copyOfRange(out.size - 2, out.size))
    }

    @Test
    fun emptyImage_producesNoRaster() {
        assertEquals(0, RasterEncoder.encode(IntArray(0), 8, 0).size)
    }

    // ---------- ImagePrint.frame ----------

    @Test
    fun frame_initCenterRasterFeedCut() {
        val raster = byteArrayOf(1, 2, 3)
        val out = ImagePrint.frame(raster, PrinterSettings(autoCutPaper = true))
        val expected =
            byteArrayOf(0x1B, 0x40, 0x1B, 0x61, 0x01) + raster + byteArrayOf(0x1B, 0x64, 4) + byteArrayOf(0x1D, 0x56, 0x42, 0x00)
        assertArrayEquals(expected, out)
    }

    @Test
    fun frame_noCutWhenDisabled_drawerWhenAsked_copiesRepeat() {
        val raster = byteArrayOf(9)
        val one = ImagePrint.frame(raster, PrinterSettings(autoCutPaper = false), ImagePrint.Job(openDrawer = true))
        assertTrue(one.toList().windowed(5).any { it == listOf<Byte>(0x1B, 0x70, 0x00, 0x19, 0xFA.toByte()) })
        assertFalse(one.toList().windowed(2).any { it == listOf<Byte>(0x1D, 0x56) })
        val three = ImagePrint.frame(raster, PrinterSettings(autoCutPaper = false), ImagePrint.Job(copies = 3))
        assertEquals(3 * (2 + 3 + 1 + 3), three.size)
        // نسخ أقل من 1 بتتعامل كنسخة واحدة
        assertEquals(1 * (2 + 3 + 1 + 3), ImagePrint.frame(raster, PrinterSettings(autoCutPaper = false), ImagePrint.Job(copies = 0)).size)
    }

    @Test
    fun drawer_opensOnCashOnly_andOnlyWhenEnabled() {
        val cash = Order(orderNumber = "1", cashPaid = 500L)
        val card = Order(orderNumber = "2", paymentMethod = "CARD")
        assertTrue(ImagePrint.shouldOpenDrawer(cash, PrinterSettings(openCashDrawer = true)))
        assertFalse(ImagePrint.shouldOpenDrawer(card.copy(cashPaid = 0L), PrinterSettings(openCashDrawer = true)))
        assertFalse(ImagePrint.shouldOpenDrawer(cash, PrinterSettings(openCashDrawer = false)))
    }

    // ---------- بون المطبخ ----------

    private fun item(
        name: String,
        qty: Long = 2000L,
        note: String = "",
        batch: Int = 1,
    ) = OrderItem(orderId = 1, productId = 1, productName = name, quantity = qty, unitPrice = 1000L, itemNote = note, kitchenBatch = batch)

    @Test
    fun kitchenDocument_matchesTextGeneratorContent() {
        val order =
            Order(
                orderNumber = "A-17",
                customerName = "سامي",
                orderType = "DELIVERY",
                customerPhone = "0100",
                customerAddress = "شارع 9",
            )
        val items = listOf(item("برجر دجاج", note = "بدون بصل"), item("بيبسي"))
        val settings = PrinterSettings(kitchenShowItemNotes = true, kitchenShowDeliveryInfo = true)
        val doc = KitchenTicketDocument.build(order, items, settings)
        val text = doc.plainText()
        val legacy = PrinterConfigManager.generateKitchenTicketText(order, items, settings)
        // كل معلومة في النص المرجعي لازم تبقى في الصورة
        for (needle in listOf("A-17", "سامي", "0100", "شارع 9", "برجر دجاج", "بيبسي", "بدون بصل", "دليفري")) {
            assertTrue("$needle missing in image doc", text.contains(needle))
            assertTrue("$needle missing in text", legacy.contains(needle))
        }
    }

    @Test
    fun kitchenDocument_respectsToggles_andSectionTitle() {
        val order = Order(orderNumber = "A-18", customerPhone = "0100")
        val items = listOf(item("شاي", note = "سكر زيادة"))
        val off =
            PrinterSettings(
                kitchenShowOrderNumber = false,
                kitchenShowDateTime = false,
                kitchenShowItemNotes = false,
                kitchenShowDeliveryInfo = false,
            )
        val text = KitchenTicketDocument.build(order, items, off, sectionTitle = "محطة الشاي").plainText()
        assertFalse(text.contains("A-18"))
        assertFalse(text.contains("التاريخ"))
        assertFalse(text.contains("سكر زيادة"))
        assertFalse(text.contains("0100"))
        assertTrue(text.contains("محطة الشاي"))
    }

    @Test
    fun kitchenDocument_blankOrderNumberOmitsLine() {
        val text = KitchenTicketDocument.build(Order(orderNumber = ""), listOf(item("قهوة")), PrinterSettings()).plainText()
        assertFalse(text.contains("رقم الطلب"))
    }

    @Test
    fun kitchenDocument_quantityColumnIsBigAndShrinks() {
        val doc = KitchenTicketDocument.build(Order(orderNumber = "1"), listOf(item("بيتزا")), PrinterSettings())
        val row = doc.lines.filterIsInstance<DocLine.Columns>().single()
        val qty = row.cells.first()
        assertEquals(DocSize.LARGE, qty.size)
        assertTrue(qty.shrink)
        // الصنف جنب الكمية مش بيصغر: بيلتف
        assertFalse(row.cells.last().shrink)
    }

    // ---------- إشعار المرتجع ----------

    @Test
    fun returnVoucher_showsCancelledCreditOnlyWhenPresent() {
        val returnItem =
            ReturnItem(
                returnTransactionId = 1,
                productId = 1,
                productName = "وجبة",
                quantityReturned = 1000L,
                unitPrice = 5000L,
                refundSubtotal = 5000L,
            )
        val items = listOf(returnItem)
        val full = ReturnTransaction(returnNumber = "R1", orderId = 1, orderNumber = "A1", totalRefundAmount = 5000L)
        val partial = full.copy(settledAmount = 3000L)
        val t1 = ReturnVoucherDocument.build(full, items, "متجري", "ج.م").plainText()
        val t2 = ReturnVoucherDocument.build(partial, items, "متجري", "ج.م").plainText()
        assertFalse(t1.contains("ملغى من الآجل"))
        assertTrue(t2.contains("ملغى من الآجل"))
        assertTrue(t1.contains("R1") && t1.contains("A1") && t1.contains("وجبة") && t1.contains("متجري"))
    }

    // ---------- تقرير الوردية ----------

    @Test
    fun shiftReport_textAndDocumentCarrySameRows() {
        val report =
            ShiftReport(
                listOf(
                    ShiftReportRow.Title("المتجر", pad = 2, big = true),
                    ShiftReportRow.Rule(double = true),
                    ShiftReportRow.Section("المبيعات"),
                    ShiftReportRow.Item("نقدي", "100"),
                    ShiftReportRow.Line("الإجمالي", "100"),
                    ShiftReportRow.Note("ملاحظة"),
                    ShiftReportRow.Signature("توقيع"),
                ),
            )
        val text = report.toText()
        val doc = report.toDocument()
        for (needle in listOf("المتجر", "المبيعات", "نقدي", "الإجمالي", "ملاحظة", "توقيع")) {
            assertTrue(text.contains(needle))
            assertTrue(doc.plainText().contains(needle))
        }
        assertEquals(1, doc.lines.count { it is DocLine.Rule && it.kind == RuleKind.DOUBLE })
    }

    @Test
    fun docBuilder_plainTextJoinsColumnsAndSkipsDecor() {
        val doc =
            printDocument {
                center("عنوان")
                rule()
                gap()
                pair("أ", "1")
                barcode("12345")
            }
        assertEquals(listOf("عنوان", "أ: 1", "12345"), doc.plainLines())
    }

    // ---------- الرسم الفعلي (Robolectric) ----------

    @Test
    fun kitchenTicket_rendersAtPaperWidth_andPrintsAsRaster() {
        val order = Order(orderNumber = "A-1")
        val items = listOf(item("برجر"), item("بيتزا"))
        val s58 = PrinterSettings(paperWidth = 58)
        val s80 = PrinterSettings(paperWidth = 80, rasterWidthDots = 576)
        val b58 = PrinterConfigManager.renderKitchenTicket(order, items, s58)
        val b80 = PrinterConfigManager.renderKitchenTicket(order, items, s80)
        assertEquals(384, b58.width)
        assertEquals(576, b80.width)
        assertTrue(b58.height > 100 && b80.height > 100)
        val bytes = PrinterConfigManager.generateKitchenEscPosBytes(order, items, s58)
        // إطار الطباعة: ESC @ في الأول، وبعدها محاذاة وسط، وبعدها أمر GS v 0 مباشرة (من غير أي نص)
        assertArrayEquals(byteArrayOf(0x1B, 0x40, 0x1B, 0x61, 0x01, 0x1D, 0x76, 0x30, 0x00), bytes.copyOfRange(0, 9))
        assertEquals(384 / 8, (bytes[9].toInt() and 0xFF) or ((bytes[10].toInt() and 0xFF) shl 8))
    }

    @Test
    fun longDocument_isSplitIntoChunksButPrintsAsOneStream() {
        val doc = printDocument { repeat(400) { text("سطر رقم $it في مستند طويل جداً") } }
        var chunks = 0
        com.moamen.pos.util.DocumentBitmapRenderer.forEachChunk(doc, PrinterSettings(paperWidth = 58)) { bmp ->
            chunks++
            assertTrue(bmp.height <= com.moamen.pos.util.DocumentBitmapRenderer.CHUNK_PX + 64)
        }
        assertTrue("المستند الطويل لازم يتقسم", chunks > 1)
        assertTrue(ImagePrint.bytes(doc, PrinterSettings(paperWidth = 58)).isNotEmpty())
    }
}
