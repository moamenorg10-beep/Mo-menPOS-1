package com.moamen.pos.util

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.moamen.pos.data.model.Order
import com.moamen.pos.data.model.OrderItem
import com.moamen.pos.data.model.OrderType
import com.moamen.pos.data.model.Product
import java.io.ByteArrayOutputStream
import java.util.Date
import java.util.Locale

private const val DEFAULT_EMPTY_STRING = ""

data class PrinterSettings(
    val connectionType: String = "NONE", // "NONE" (لا طابعة)، "BLUETOOTH", "NETWORK", "USB"
    val bluetoothDeviceName: String = "XP-58C Bluetooth Thermal",
    val bluetoothMacAddress: String = DEFAULT_EMPTY_STRING,
    val networkIpAddress: String = "192.168.1.100",
    val networkPort: Int = 9100,
    val paperWidth: Int = 80, // 80 mm (48 chars) or 58 mm (32 chars)
    val showLogo: Boolean = true,
    val logoUri: String = DEFAULT_EMPTY_STRING,
    val logoPreset: String = "RESTAURANT", // "RESTAURANT", "BURGER", "COFFEE", "CHEF"
    val storeName: String = "المتجر",
    val storeSubtitle: String = "مطعم وكافيه - مأكولات ومشروبات",
    val branchName: String = "الفرع الرئيسي",
    val taxNumber: String = DEFAULT_EMPTY_STRING,
    val phone: String = DEFAULT_EMPTY_STRING,
    val address: String = DEFAULT_EMPTY_STRING,
    val welcomeMessage: String = "أهلاً وسهلاً بكم في مطعمنا! نتشرف بخدمتكم دائماً",
    val footerMessage: String = "شكراً لزيارتكم! نتشرف بخدمتكم دائماً",
    val footerNote: String = DEFAULT_EMPTY_STRING,
    val autoPrintOnCheckout: Boolean = true,
    val openCashDrawer: Boolean = true,
    val autoCutPaper: Boolean = true,
    val printFoodCostMerchantCopy: Boolean = false,
    val copiesCount: Int = 1,
    /** "BOXED" = فاتورة بتصميم الجدول المتصل (صورة) لورق 58mm و80mm، "TEXT" = الفاتورة النصية القديمة. */
    val receiptStyle: String = "BOXED",
    /** عرض الصورة بالنقاط لورق 80mm: 576 (الأشهر) أو 512 لبعض الطابعات. */
    val rasterWidthDots: Int = 576,
    /** "GSV0" (GS v 0، الأشهر) أو "ESC_STAR" (ESC *، للطابعات القديمة). */
    val rasterMode: String = "GSV0",
    /** درجة الغمق: كل بكسل سطوعه أقل من القيمة يتطبع أسود (130 فاتح، 160 عادي، 190 غامق). */
    val rasterThreshold: Int = 160,
    // ---- ما يظهر على فاتورة العميل ----
    val receiptShowAddons: Boolean = true, // الإضافات (جبن زيادة، صلصة...)
    val receiptShowItemNotes: Boolean = false, // تعليقات المطبخ (خاصة بالمطبخ فلا تظهر للعميل افتراضياً)
    val receiptShowItemDiscount: Boolean = true,
    val receiptShowCustomerInfo: Boolean = true, // هاتف وعنوان العميل
    val receiptShowPaymentMethod: Boolean = true,
    val receiptShowTax: Boolean = true,
    val receiptShowDiscount: Boolean = true,
    // ---- فاتورة (بون) المطبخ ----
    val kitchenAutoPrint: Boolean = false, // طباعة بون المطبخ تلقائياً مع إنهاء الفاتورة
    val kitchenShowOrderNumber: Boolean = true,
    val kitchenShowDateTime: Boolean = true,
    val kitchenShowOrderType: Boolean = true,
    val kitchenShowCustomerName: Boolean = true, // العميل / الطاولة
    val kitchenShowDeliveryInfo: Boolean = false, // هاتف وعنوان التوصيل
    val kitchenShowAddons: Boolean = true,
    val kitchenShowItemNotes: Boolean = true,
    // ---- حالة إعدادات التطبيق (غير مخزّنة هنا؛ بتتملي من AppSettings وقت القراءة) ----
    /** الضريبة مفعّلة في إعدادات التطبيق؟ لو لأ، سطر الضريبة ما بيظهرش في الفاتورة. */
    val appTaxEnabled: Boolean = true,
    /** الخصم اليدوي مفعّل في إعدادات التطبيق؟ لو لأ، سطر الخصم ما بيظهرش في الفاتورة. */
    val appDiscountEnabled: Boolean = true,
) {
    /** سطر الضريبة يظهر فقط لو مفعّل في إعدادات التطبيق وفي إعدادات الفاتورة. */
    val showTaxRow: Boolean get() = receiptShowTax && appTaxEnabled

    /** سطر الخصم يظهر فقط لو مفعّل في إعدادات التطبيق وفي إعدادات الفاتورة. */
    val showDiscountRow: Boolean get() = receiptShowDiscount && appDiscountEnabled
}

object PrinterConfigManager {
    private const val PREFS_NAME = "momen_pos_printer_prefs"
    private const val SAMPLE_TAX_NUMBER = "300987654300003"
    private const val SAMPLE_PHONE = "01000000000"
    private const val SAMPLE_ADDRESS = "القاهرة - مصر"
    private const val SAMPLE_FOOTER_NOTE = "فاتورة ضريبية مبسطة صالحة للاسترجاع خلال 14 يوم"

    fun getSettings(context: Context): PrinterSettings {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return PrinterSettings(
            connectionType = prefs.getString("connectionType", "NONE") ?: "NONE",
            bluetoothDeviceName = prefs.getString("bluetoothDeviceName", "XP-58C Bluetooth Thermal") ?: "XP-58C Bluetooth Thermal",
            bluetoothMacAddress = prefs.getString("bluetoothMacAddress", "") ?: "",
            networkIpAddress = prefs.getString("networkIpAddress", "192.168.1.100") ?: "192.168.1.100",
            networkPort = prefs.getInt("networkPort", 9100).takeIf { it in 1..65535 } ?: 9100,
            paperWidth = prefs.getInt("paperWidth", 80).let { if (it == 58) 58 else 80 },
            showLogo = prefs.getBoolean("showLogo", true),
            logoUri =
                run {
                    val raw = prefs.getString("logoUri", "") ?: ""
                    var resolved = ImageStorage.resolveImagePath(context, raw, "invoice_logo")
                    if (resolved.isBlank()) {
                        val appLogo = AppSettingsManager.getSettings(context).storeLogoUri
                        resolved = ImageStorage.resolveImagePath(context, appLogo, "store_logo")
                    }
                    if (resolved != raw && resolved.isNotBlank()) {
                        prefs.edit().putString("logoUri", resolved).apply()
                    }
                    resolved
                },
            logoPreset = prefs.getString("logoPreset", "RESTAURANT") ?: "RESTAURANT",
            storeName = prefs.getString("storeName", "المتجر") ?: "المتجر",
            storeSubtitle = prefs.getString("storeSubtitle", "مطعم وكافيه - مأكولات ومشروبات") ?: "مطعم وكافيه - مأكولات ومشروبات",
            branchName = prefs.getString("branchName", "الفرع الرئيسي") ?: "الفرع الرئيسي",
            taxNumber = prefs.getString("taxNumber", "")?.takeUnless { it == SAMPLE_TAX_NUMBER }.orEmpty(),
            phone = prefs.getString("phone", "")?.takeUnless { it == SAMPLE_PHONE }.orEmpty(),
            address = prefs.getString("address", "")?.takeUnless { it == SAMPLE_ADDRESS }.orEmpty(),
            welcomeMessage =
                prefs.getString("welcomeMessage", "أهلاً وسهلاً بكم في مطعمنا! نتشرف بخدمتكم دائماً")
                    ?: "أهلاً وسهلاً بكم في مطعمنا! نتشرف بخدمتكم دائماً",
            footerMessage =
                prefs.getString("footerMessage", "شكراً لزيارتكم! نتشرف بخدمتكم دائماً") ?: "شكراً لزيارتكم! نتشرف بخدمتكم دائماً",
            footerNote = prefs.getString("footerNote", "")?.takeUnless { it == SAMPLE_FOOTER_NOTE }.orEmpty(),
            autoPrintOnCheckout = prefs.getBoolean("autoPrintOnCheckout", true),
            openCashDrawer = prefs.getBoolean("openCashDrawer", true),
            autoCutPaper = prefs.getBoolean("autoCutPaper", true),
            printFoodCostMerchantCopy = prefs.getBoolean("printFoodCostMerchantCopy", false),
            copiesCount = prefs.getInt("copiesCount", 1).coerceIn(1, 5),
            receiptStyle = if (prefs.getString("receiptStyle", "BOXED") == "TEXT") "TEXT" else "BOXED",
            rasterWidthDots = prefs.getInt("rasterWidthDots", 576).let { if (it == 512) 512 else 576 },
            rasterMode = if (prefs.getString("rasterMode", "GSV0") == "ESC_STAR") "ESC_STAR" else "GSV0",
            rasterThreshold = prefs.getInt("rasterThreshold", 160).coerceIn(100, 220),
            receiptShowAddons = prefs.getBoolean("receiptShowAddons", true),
            receiptShowItemNotes = prefs.getBoolean("receiptShowItemNotes", false),
            receiptShowItemDiscount = prefs.getBoolean("receiptShowItemDiscount", true),
            receiptShowCustomerInfo = prefs.getBoolean("receiptShowCustomerInfo", true),
            receiptShowPaymentMethod = prefs.getBoolean("receiptShowPaymentMethod", true),
            receiptShowTax = prefs.getBoolean("receiptShowTax", true),
            receiptShowDiscount = prefs.getBoolean("receiptShowDiscount", true),
            kitchenAutoPrint = prefs.getBoolean("kitchenAutoPrint", false),
            kitchenShowOrderNumber = prefs.getBoolean("kitchenShowOrderNumber", true),
            kitchenShowDateTime = prefs.getBoolean("kitchenShowDateTime", true),
            kitchenShowOrderType = prefs.getBoolean("kitchenShowOrderType", true),
            kitchenShowCustomerName = prefs.getBoolean("kitchenShowCustomerName", true),
            kitchenShowDeliveryInfo = prefs.getBoolean("kitchenShowDeliveryInfo", false),
            kitchenShowAddons = prefs.getBoolean("kitchenShowAddons", true),
            kitchenShowItemNotes = prefs.getBoolean("kitchenShowItemNotes", true),
            appTaxEnabled = AppSettingsManager.isTaxEnabled(context),
            appDiscountEnabled = AppSettingsManager.isManualDiscountEnabled(context),
        )
    }

    fun saveSettings(
        context: Context,
        settings: PrinterSettings,
    ) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().apply {
            putString("connectionType", settings.connectionType)
            putString("bluetoothDeviceName", settings.bluetoothDeviceName)
            putString("bluetoothMacAddress", settings.bluetoothMacAddress)
            putString("networkIpAddress", settings.networkIpAddress)
            putInt("networkPort", settings.networkPort)
            putInt("paperWidth", settings.paperWidth)
            putBoolean("showLogo", settings.showLogo)
            putString("logoUri", settings.logoUri)
            putString("logoPreset", settings.logoPreset)
            putString("storeName", settings.storeName)
            putString("storeSubtitle", settings.storeSubtitle)
            putString("branchName", settings.branchName)
            putString("taxNumber", settings.taxNumber)
            putString("phone", settings.phone)
            putString("address", settings.address)
            putString("welcomeMessage", settings.welcomeMessage)
            putString("footerMessage", settings.footerMessage)
            putString("footerNote", settings.footerNote)
            putBoolean("autoPrintOnCheckout", settings.autoPrintOnCheckout)
            putBoolean("openCashDrawer", settings.openCashDrawer)
            putBoolean("autoCutPaper", settings.autoCutPaper)
            putBoolean("printFoodCostMerchantCopy", settings.printFoodCostMerchantCopy)
            putInt("copiesCount", settings.copiesCount)
            putString("receiptStyle", settings.receiptStyle)
            putInt("rasterWidthDots", settings.rasterWidthDots)
            putString("rasterMode", settings.rasterMode)
            putInt("rasterThreshold", settings.rasterThreshold)
            putBoolean("receiptShowAddons", settings.receiptShowAddons)
            putBoolean("receiptShowItemNotes", settings.receiptShowItemNotes)
            putBoolean("receiptShowItemDiscount", settings.receiptShowItemDiscount)
            putBoolean("receiptShowCustomerInfo", settings.receiptShowCustomerInfo)
            putBoolean("receiptShowPaymentMethod", settings.receiptShowPaymentMethod)
            putBoolean("receiptShowTax", settings.receiptShowTax)
            putBoolean("receiptShowDiscount", settings.receiptShowDiscount)
            putBoolean("kitchenAutoPrint", settings.kitchenAutoPrint)
            putBoolean("kitchenShowOrderNumber", settings.kitchenShowOrderNumber)
            putBoolean("kitchenShowDateTime", settings.kitchenShowDateTime)
            putBoolean("kitchenShowOrderType", settings.kitchenShowOrderType)
            putBoolean("kitchenShowCustomerName", settings.kitchenShowCustomerName)
            putBoolean("kitchenShowDeliveryInfo", settings.kitchenShowDeliveryInfo)
            putBoolean("kitchenShowAddons", settings.kitchenShowAddons)
            putBoolean("kitchenShowItemNotes", settings.kitchenShowItemNotes)
            apply()
        }
    }

    // =========================================================================
    // ESC/POS COMMAND GENERATION WITH CUSTOMIZED PREFERENCES
    // =========================================================================

    private val ESC: Byte = 0x1B
    private val GS: Byte = 0x1D
    private val LF: Byte = 0x0A
    private const val SPACE = " "

    private val CMD_INIT = byteArrayOf(ESC, 0x40)
    private val CMD_ALIGN_LEFT = byteArrayOf(ESC, 0x61, 0x00)
    private val CMD_ALIGN_CENTER = byteArrayOf(ESC, 0x61, 0x01)
    private val CMD_ALIGN_RIGHT = byteArrayOf(ESC, 0x61, 0x02)

    private val CMD_BOLD_ON = byteArrayOf(ESC, 0x45, 0x01)
    private val CMD_BOLD_OFF = byteArrayOf(ESC, 0x45, 0x00)
    private val CMD_DOUBLE_SIZE_ON = byteArrayOf(GS, 0x21, 0x11)
    private val CMD_DOUBLE_SIZE_OFF = byteArrayOf(GS, 0x21, 0x00)

    val CMD_KICK_DRAWER = byteArrayOf(ESC, 0x70, 0x00, 0x19, (0xFA).toByte())
    val CMD_CUT_PAPER = byteArrayOf(GS, 0x56, 0x42, 0x00)
    private val CMD_SELECT_CODEPAGE_W1256 = byteArrayOf(ESC, 0x74, 70) // Windows-1256 (Arabic)
    private val CMD_SELECT_CODEPAGE_CP864 = byteArrayOf(ESC, 0x74, 22) // CP864 (Arabic)

    fun generateCustomizedEscPosBytes(
        order: Order,
        items: List<OrderItem>,
        settings: PrinterSettings,
        currencySymbol: String = "ج.م",
        cashierName: String = "",
    ): ByteArray {
        val out = ByteArrayOutputStream()
        val totalChars = if (settings.paperWidth == 58) 32 else 42
        val sdf = AppDateFormatter("yyyy/MM/dd HH:mm", Locale.US)
        val dateStr = sdf.format(Date(order.createdAt))

        fun writeBytes(b: ByteArray) = out.write(b)

        fun writeLine(text: String = "") {
            val processed = ArabicEscPosHelper.processForWindows1256(text)
            val bytes =
                try {
                    processed.toByteArray(
                        java.nio.charset.Charset
                            .forName("windows-1256"),
                    )
                } catch (_: java.nio.charset.UnsupportedCharsetException) {
                    processed.toByteArray(Charsets.UTF_8)
                }
            out.write(bytes)
            out.write(LF.toInt())
        }

        fun center(text: String): String {
            if (text.length >= totalChars) return text
            val leftPad = (totalChars - text.length) / 2
            val rightPad = totalChars - text.length - leftPad
            return SPACE.repeat(leftPad) + text + SPACE.repeat(rightPad)
        }

        fun columnsWidth(
            left: String,
            right: String,
            width: Int,
        ): String {
            val avail = (width - right.length).coerceAtLeast(1)
            val truncLeft = if (left.length > avail - 1) left.take((avail - 1).coerceAtLeast(0)) else left
            val pad = width - truncLeft.length - right.length
            return truncLeft + " ".repeat(maxOf(1, pad)) + right
        }

        fun columns(
            left: String,
            right: String,
        ): String = columnsWidth(left, right, totalChars)

        val sepLine = "-".repeat(totalChars)
        val doubleSepLine = "=".repeat(totalChars)

        for (copyIndex in 1..settings.copiesCount.coerceAtLeast(1)) {
            writeBytes(CMD_INIT)
            writeBytes(CMD_SELECT_CODEPAGE_W1256)

            // Open cash drawer if enabled
            if (settings.openCashDrawer &&
                (order.cashPaid > 0L || order.paymentMethod.contains("نقد", true) || order.paymentMethod.contains("CASH", true))
            ) {
                writeBytes(CMD_KICK_DRAWER)
            }

            // Header
            writeBytes(CMD_ALIGN_CENTER)
            if (settings.showLogo) {
                val logoHeader =
                    when (settings.logoPreset) {
                        "BURGER" -> "[ * شعار المطعم / برجر ووجبات * ]"
                        "COFFEE" -> "[ * شعار الكافيه ومشروبات القهوة * ]"
                        "CHEF" -> "[ * شعار الشيف والمطبخ * ]"
                        else -> "[ * شعار المطعم والكافيه المعتمد * ]"
                    }
                writeLine(logoHeader)
            }
            writeBytes(CMD_DOUBLE_SIZE_ON)
            writeBytes(CMD_BOLD_ON)
            writeLine(settings.storeName)
            writeBytes(CMD_DOUBLE_SIZE_OFF)
            writeBytes(CMD_BOLD_OFF)

            if (settings.storeSubtitle.isNotBlank()) writeLine(settings.storeSubtitle)
            if (settings.branchName.isNotBlank()) writeLine("فرع: ${settings.branchName}")
            if (settings.taxNumber.isNotBlank()) writeLine("الرقم الضريبي: ${settings.taxNumber}")
            if (settings.phone.isNotBlank()) writeLine("هاتف: ${settings.phone}")
            if (settings.address.isNotBlank()) writeLine("العنوان: ${settings.address}")
            if (settings.copiesCount > 1) writeLine("*** نسخة رقم $copyIndex من ${settings.copiesCount} ***")
            writeLine(doubleSepLine)

            // Order Metadata
            writeBytes(CMD_ALIGN_RIGHT)
            val typeLabel =
                when (order.orderType) {
                    OrderType.DELIVERY -> "دليفري (توصيل)"
                    OrderType.TAKEAWAY -> "سفري"
                    else -> "صالة"
                }
            writeLine("رقم الفاتورة:   ${order.orderNumber}")
            writeLine("تاريخ الطلب:   $dateStr")
            writeLine("نوع الطلب:     $typeLabel")
            writeLine("العميل/الطاولة: ${order.customerName}")
            if (settings.receiptShowCustomerInfo) {
                if (order.customerPhone.isNotBlank()) writeLine("رقم الهاتف:    ${order.customerPhone}")
                if (order.customerAddress.isNotBlank()) writeLine("عنوان التوصيل: ${order.customerAddress}")
            }
            if (settings.receiptShowPaymentMethod) writeLine("طريقة الدفع:   ${getPaymentName(order.paymentMethod)}")
            if (cashierName.isNotBlank()) writeLine("المستخدم:      $cashierName")
            writeLine(sepLine)

            // Items Table
            writeBytes(CMD_BOLD_ON)
            for (headerRow in ReceiptLayout.itemRows("الصنف", "الكمية", "الإجمالي", totalChars)) writeLine(headerRow)
            writeBytes(CMD_BOLD_OFF)
            writeLine(sepLine)

            for ((itemIndex, item) in items.withIndex()) {
                val finalPrice = Money.multiplyPriceByQty(item.unitPrice, item.quantity) - item.discountAmount
                val priceStr = Money.format(finalPrice)
                if (itemIndex > 0) writeLine(ReceiptLayout.itemSeparator(totalChars))
                // كل سطر يتكتب لوحده للطابعة عشان عكس الكلمات العربية يشتغل صح
                for (rowLine in ReceiptLayout.itemRows(
                    ReceiptLayout.itemTitle(item.productName, item.variantName),
                    item.quantity.formatQty(),
                    priceStr,
                    totalChars,
                )) {
                    writeLine(rowLine)
                }
                for (extra in receiptItemExtraLines(item, settings, currencySymbol, totalChars)) writeLine(extra)
            }
            writeLine(sepLine)

            // Calculations
            val itemsSubtotal = items.sumOf { Money.multiplyPriceByQty(it.unitPrice, it.quantity) - it.discountAmount }
            writeLine(columns("مجموع الأصناف:", "${Money.format(itemsSubtotal)} $currencySymbol"))
            if (order.discountAmount > 0) {
                writeLine(columns("خصم الفاتورة:", "-${Money.format(order.discountAmount)} $currencySymbol"))
            }
            if (order.deliveryFee > 0) {
                writeLine(columns("رسوم التوصيل:", "+${Money.format(order.deliveryFee)} $currencySymbol"))
            }
            if (settings.receiptShowTax) {
                writeLine(columns("ضريبة القيمة المضافة:", "${Money.format(order.taxAmount)} $currencySymbol"))
            }

            writeBytes(CMD_BOLD_ON)
            writeBytes(CMD_DOUBLE_SIZE_ON)
            // الخط المضاعف يشغل ضعف العرض، لذلك نستخدم نصف عدد الأعمدة
            writeLine(columnsWidth("الإجمالي:", "${Money.format(order.totalAmount)} $currencySymbol", totalChars / 2))
            writeBytes(CMD_DOUBLE_SIZE_OFF)
            writeBytes(CMD_BOLD_OFF)
            writeLine(doubleSepLine)

            // Footer
            writeBytes(CMD_ALIGN_CENTER)
            if (settings.welcomeMessage.isNotBlank()) writeLine(settings.welcomeMessage)
            if (settings.footerMessage.isNotBlank()) writeLine(settings.footerMessage)
            if (settings.footerNote.isNotBlank()) writeLine(settings.footerNote)
            writeLine("نظام مؤمن لإدارة المطاعم والكافيهات")
            writeLine("")
            writeLine("")

            // Auto cut
            if (settings.autoCutPaper) {
                writeBytes(CMD_CUT_PAPER)
            }
        }

        return out.toByteArray()
    }

    /**
     * نقطة الدخول الموحدة لطباعة فاتورة العميل: الشكل المرسوم (مربعات) أو النص القديم.
     * لو الرسم فشل لأي سبب بنرجع للنص عشان الطباعة ماتقفش.
     */
    fun generateReceiptBytes(
        order: Order,
        items: List<OrderItem>,
        settings: PrinterSettings,
        currencySymbol: String = "ج.م",
        cashierName: String = "",
    ): ByteArray {
        // الشكل المرسوم (جدول) لكل المقاسات (58mm و80mm)؛ النص فقط لو المستخدم اختار "نص عادي".
        if (settings.receiptStyle != "TEXT") {
            val boxed =
                runCatching {
                    ReceiptBitmapRenderer.buildPrintBytes(order, items, settings, currencySymbol, cashierName)
                }.getOrNull()
            if (boxed != null) return boxed
        }
        return generateCustomizedEscPosBytes(order, items, settings, currencySymbol, cashierName)
    }

    fun generatePreviewText(
        order: Order,
        items: List<OrderItem>,
        settings: PrinterSettings,
        currencySymbol: String = "ج.م",
        cashierName: String = "",
    ): String {
        val totalChars = if (settings.paperWidth == 58) 32 else 42
        val sdf = AppDateFormatter("yyyy/MM/dd HH:mm", Locale.US)
        val dateStr = sdf.format(Date(order.createdAt))

        fun center(text: String): String {
            if (text.length >= totalChars) return text
            val leftPad = (totalChars - text.length) / 2
            val rightPad = totalChars - text.length - leftPad
            return " ".repeat(leftPad) + text + " ".repeat(rightPad)
        }

        fun columns(
            left: String,
            right: String,
        ): String {
            val avail = totalChars - right.length
            val truncLeft = if (left.length > avail - 1) left.take(avail - 1) else left
            val pad = totalChars - truncLeft.length - right.length
            return truncLeft + " ".repeat(maxOf(1, pad)) + right
        }

        val sepLine = "-".repeat(totalChars)
        val doubleSepLine = "=".repeat(totalChars)

        val sb = StringBuilder()
        sb.appendLine(doubleSepLine)
        if (settings.showLogo) {
            val logoHeader =
                when (settings.logoPreset) {
                    "BURGER" -> "[ 🍔 شعار المطعم / الوجبات 🍔 ]"
                    "COFFEE" -> "[ ☕ شعار الكافيه والقهوة ☕ ]"
                    "CHEF" -> "[ 👨‍🍳 شعار الشيف والمطبخ 👨‍🍳 ]"
                    else -> "[ 🍽️ شعار المطعم المعتمد 🍽️ ]"
                }
            sb.appendLine(center(logoHeader))
        }
        sb.appendLine(center(settings.storeName))
        if (settings.storeSubtitle.isNotBlank()) sb.appendLine(center(settings.storeSubtitle))
        if (settings.branchName.isNotBlank()) sb.appendLine(center("فرع: ${settings.branchName}"))
        if (settings.taxNumber.isNotBlank()) sb.appendLine(center("الرقم الضريبي: ${settings.taxNumber}"))
        if (settings.phone.isNotBlank()) sb.appendLine(center("هاتف: ${settings.phone}"))
        if (settings.address.isNotBlank()) sb.appendLine(center("العنوان: ${settings.address}"))
        sb.appendLine(doubleSepLine)

        val typeLabel =
            when (order.orderType) {
                OrderType.DELIVERY -> "دليفري (توصيل)"
                OrderType.TAKEAWAY -> "سفري"
                else -> "صالة"
            }
        sb.appendLine("رقم الفاتورة:   ${order.orderNumber}")
        sb.appendLine("تاريخ الطلب:   $dateStr")
        sb.appendLine("نوع الطلب:     $typeLabel")
        sb.appendLine("العميل/الطاولة: ${order.customerName}")
        if (settings.receiptShowCustomerInfo) {
            if (order.customerPhone.isNotBlank()) sb.appendLine("رقم الهاتف:    ${order.customerPhone}")
            if (order.customerAddress.isNotBlank()) sb.appendLine("عنوان التوصيل: ${order.customerAddress}")
        }
        if (settings.receiptShowPaymentMethod) sb.appendLine("طريقة الدفع:   ${getPaymentName(order.paymentMethod)}")
        if (cashierName.isNotBlank()) sb.appendLine("المستخدم:      $cashierName")
        sb.appendLine(sepLine)

        for (headerRow in ReceiptLayout.itemRows("الصنف", "الكمية", "الإجمالي", totalChars)) sb.appendLine(headerRow)
        sb.appendLine(sepLine)
        for ((itemIndex, item) in items.withIndex()) {
            val finalPrice = Money.multiplyPriceByQty(item.unitPrice, item.quantity) - item.discountAmount
            val priceStr = Money.format(finalPrice)
            if (itemIndex > 0) sb.appendLine(ReceiptLayout.itemSeparator(totalChars))
            for (rowLine in ReceiptLayout.itemRows(
                ReceiptLayout.itemTitle(item.productName, item.variantName),
                item.quantity.formatQty(),
                priceStr,
                totalChars,
            )) {
                sb.appendLine(rowLine)
            }
            for (extra in receiptItemExtraLines(item, settings, currencySymbol, totalChars)) sb.appendLine(extra)
        }
        sb.appendLine(sepLine)

        val itemsSubtotal = items.sumOf { Money.multiplyPriceByQty(it.unitPrice, it.quantity) - it.discountAmount }
        sb.appendLine(columns("مجموع الأصناف:", "${Money.format(itemsSubtotal)} $currencySymbol"))
        if (settings.showDiscountRow && order.discountAmount > 0) {
            sb.appendLine(columns("خصم الفاتورة:", "-${Money.format(order.discountAmount)} $currencySymbol"))
        }
        if (order.deliveryFee > 0) {
            sb.appendLine(columns("رسوم التوصيل:", "+${Money.format(order.deliveryFee)} $currencySymbol"))
        }
        if (settings.showTaxRow) {
            sb.appendLine(columns("ضريبة القيمة المضافة:", "${Money.format(order.taxAmount)} $currencySymbol"))
        }
        sb.appendLine(columns("الإجمالي النهائي:", "${Money.format(order.totalAmount)} $currencySymbol"))
        sb.appendLine(doubleSepLine)

        if (settings.welcomeMessage.isNotBlank()) sb.appendLine(center(settings.welcomeMessage))
        if (settings.footerMessage.isNotBlank()) sb.appendLine(center(settings.footerMessage))
        if (settings.footerNote.isNotBlank()) sb.appendLine(center(settings.footerNote))
        sb.appendLine(doubleSepLine)

        return sb.toString()
    }

    /**
     * Generate thermal ESC/POS bytes for product barcode price label
     */
    fun generateProductBarcodeLabelBytes(
        product: Product,
        settings: PrinterSettings,
        storeName: String = "المتجر",
        currencySymbol: String = "ج.م",
        /** اسم فئة المنتج للعرض (المنتج يحمل معرّف الفئة فقط)؛ فارغ = لا يُطبع القسم. */
        categoryName: String = "",
    ): ByteArray {
        val stream = ByteArrayOutputStream()

        fun writeBytes(bytes: ByteArray) = stream.write(bytes)

        fun writeLine(text: String = "") {
            val processed = ArabicEscPosHelper.processForThermalPrinter(text)
            val bytes =
                try {
                    processed.toByteArray(
                        java.nio.charset.Charset
                            .forName("windows-1256"),
                    )
                } catch (_: java.nio.charset.UnsupportedCharsetException) {
                    processed.toByteArray(Charsets.UTF_8)
                }
            stream.write(bytes)
            stream.write(LF.toInt())
        }

        val totalChars = if (settings.paperWidth == 58) 32 else 42
        val sepLine = "-".repeat(totalChars)
        val doubleSepLine = "=".repeat(totalChars)

        writeBytes(CMD_INIT)
        writeBytes(CMD_SELECT_CODEPAGE_W1256)
        writeBytes(CMD_ALIGN_CENTER)

        writeLine(doubleSepLine)
        writeLine(storeName)
        writeBytes(CMD_BOLD_ON)
        writeBytes(CMD_DOUBLE_SIZE_ON)
        writeLine(product.name)
        writeBytes(CMD_DOUBLE_SIZE_OFF)
        writeBytes(CMD_BOLD_OFF)

        val categoryPart = if (categoryName.isNotBlank()) "القسم: $categoryName | " else ""
        writeLine("${categoryPart}الوحدة: ${product.unit}")
        writeLine(sepLine)

        writeBytes(CMD_BOLD_ON)
        writeBytes(CMD_DOUBLE_SIZE_ON)
        writeLine("السعر: ${Money.format(product.price)} $currencySymbol")
        writeBytes(CMD_DOUBLE_SIZE_OFF)
        writeBytes(CMD_BOLD_OFF)

        if (product.wholesalePrice > 0L) {
            writeLine("سعر الجملة: ${Money.format(product.wholesalePrice)} $currencySymbol")
        }

        writeLine(sepLine)
        if (!product.barcode.isNullOrBlank()) {
            writeLine("رقم الباركود: ${product.barcode}")
        }

        writeLine(doubleSepLine)
        writeBytes(byteArrayOf(LF, LF, LF))

        if (settings.autoCutPaper) {
            writeBytes(CMD_CUT_PAPER)
        }

        return stream.toByteArray()
    }

    fun generateProductBarcodeLabelText(
        product: Product,
        storeName: String = "المتجر",
        currencySymbol: String = "ج.م",
        categoryName: String = "",
    ): String {
        val totalChars = 32

        fun center(text: String): String {
            if (text.length >= totalChars) return text
            val leftPad = (totalChars - text.length) / 2
            val rightPad = totalChars - text.length - leftPad
            return " ".repeat(leftPad) + text + " ".repeat(rightPad)
        }
        val sb = StringBuilder()
        sb.appendLine("=".repeat(totalChars))
        sb.appendLine(center(storeName))
        sb.appendLine(center(product.name))
        val categoryLabelPart = if (categoryName.isNotBlank()) "القسم: $categoryName | " else ""
        sb.appendLine(center("${categoryLabelPart}${product.unit}"))
        sb.appendLine("-".repeat(totalChars))
        sb.appendLine(center("السعر: ${Money.format(product.price)} $currencySymbol"))
        if (product.wholesalePrice > 0L) {
            sb.appendLine(center("الجملة: ${Money.format(product.wholesalePrice)} $currencySymbol"))
        }
        sb.appendLine("-".repeat(totalChars))
        if (!product.barcode.isNullOrBlank()) {
            sb.appendLine(center("رقم الباركود: ${product.barcode}"))
        }
        sb.appendLine("=".repeat(totalChars))
        return sb.toString()
    }

    /** أسطر الإضافات / التعليقات / الخصم تحت كل صنف في فاتورة العميل حسب الإعدادات. */
    private fun receiptItemExtraLines(
        item: OrderItem,
        settings: PrinterSettings,
        currencySymbol: String,
        totalChars: Int,
    ): List<String> {
        val lines = mutableListOf<String>()
        if (settings.receiptShowAddons && item.addonNames.isNotEmpty()) {
            lines += ReceiptLayout.wrapWithPrefix("  + إضافات: ", item.addonNames.joinToString("، "), totalChars, continuationIndent = 4)
        }
        if (settings.receiptShowItemNotes && item.itemNote.isNotBlank()) {
            lines += ReceiptLayout.wrapWithPrefix("  • ملاحظة: ", item.itemNote, totalChars, continuationIndent = 4)
        }
        if (settings.receiptShowItemDiscount && item.discountAmount > 0L) {
            lines +=
                ReceiptLayout.wrapWithPrefix(
                    "  • ",
                    "(خصم صنف: -${Money.format(item.discountAmount)} $currencySymbol)",
                    totalChars,
                    continuationIndent = 4,
                )
        }
        return lines
    }

    // =========================================================================
    // فاتورة (بون) المطبخ
    // =========================================================================

    private data class KitchenLine(
        val text: String,
        val bold: Boolean = false,
        val big: Boolean = false,
        val center: Boolean = false,
    )

    private fun buildKitchenLines(
        order: Order,
        items: List<OrderItem>,
        settings: PrinterSettings,
    ): List<KitchenLine> {
        val totalChars = if (settings.paperWidth == 58) 32 else 42
        val sepLine = "-".repeat(totalChars)
        val doubleSepLine = "=".repeat(totalChars)
        val lines = mutableListOf<KitchenLine>()

        lines += KitchenLine(doubleSepLine)
        lines += KitchenLine("أوردر المطبخ / التحضير", bold = true, center = true)
        lines += KitchenLine(doubleSepLine)

        if (settings.kitchenShowOrderNumber) {
            lines += KitchenLine("رقم الطلب: ${order.orderNumber}", bold = true)
        }
        if (settings.kitchenShowDateTime) {
            val sdf = AppDateFormatter("yyyy/MM/dd HH:mm", Locale.US)
            lines += KitchenLine("التاريخ: ${sdf.format(Date(order.createdAt))}")
        }
        if (settings.kitchenShowOrderType) {
            val typeLabel =
                when (order.orderType) {
                    OrderType.DELIVERY -> "دليفري (توصيل)"
                    OrderType.TAKEAWAY -> "سفري (تيك أواي)"
                    else -> "صالة (محلي)"
                }
            lines += KitchenLine("نوع الطلب: $typeLabel", bold = true)
        }
        if (settings.kitchenShowCustomerName) {
            lines += KitchenLine("العميل/الطاولة: ${order.customerName}")
        }
        if (settings.kitchenShowDeliveryInfo) {
            if (order.customerPhone.isNotBlank()) lines += KitchenLine("الهاتف: ${order.customerPhone}")
            if (order.customerAddress.isNotBlank()) lines += KitchenLine("العنوان: ${order.customerAddress}")
        }
        lines += KitchenLine(sepLine)
        lines += KitchenLine("الأصناف المطلوبة للتحضير:", bold = true)
        lines += KitchenLine(sepLine)

        items.forEachIndexed { index, item ->
            val itemPrefix = "${index + 1}. [${item.quantity.formatQty()}×]  "
            for (rowLine in ReceiptLayout.wrapWithPrefix(
                itemPrefix,
                ReceiptLayout.itemTitle(item.productName, item.variantName),
                totalChars,
            )) {
                lines += KitchenLine(rowLine, bold = true)
            }
            if (settings.kitchenShowAddons && item.addonNames.isNotEmpty()) {
                for (rowLine in ReceiptLayout.wrapWithPrefix(
                    "   + إضافات: ",
                    item.addonNames.joinToString("، "),
                    totalChars,
                    continuationIndent = 6,
                )) {
                    lines += KitchenLine(rowLine, bold = true)
                }
            }
            if (settings.kitchenShowItemNotes && item.itemNote.isNotBlank()) {
                for (rowLine in ReceiptLayout.wrapWithPrefix("   ! ملاحظة: ", item.itemNote, totalChars, continuationIndent = 6)) {
                    lines += KitchenLine(rowLine, bold = true)
                }
            }
        }

        lines += KitchenLine(doubleSepLine)
        lines += KitchenLine("*** بون تحضير المطبخ ***", center = true)
        lines += KitchenLine(doubleSepLine)
        return lines
    }

    /** نص معاينة بون المطبخ (نفس المحتوى المطبوع تماماً). */
    fun generateKitchenTicketText(
        order: Order,
        items: List<OrderItem>,
        settings: PrinterSettings,
    ): String {
        val totalChars = if (settings.paperWidth == 58) 32 else 42

        fun center(text: String): String {
            if (text.length >= totalChars) return text
            val leftPad = (totalChars - text.length) / 2
            return " ".repeat(leftPad) + text
        }
        val sb = StringBuilder()
        for (l in buildKitchenLines(order, items, settings)) {
            sb.appendLine(if (l.center) center(l.text) else l.text)
        }
        return sb.toString()
    }

    /** بايتات ESC/POS لطباعة بون المطبخ. */
    fun generateKitchenEscPosBytes(
        order: Order,
        items: List<OrderItem>,
        settings: PrinterSettings,
    ): ByteArray {
        val out = ByteArrayOutputStream()

        fun writeBytes(b: ByteArray) = out.write(b)

        fun writeLine(text: String) {
            val processed = ArabicEscPosHelper.processForWindows1256(text)
            val bytes =
                try {
                    processed.toByteArray(
                        java.nio.charset.Charset
                            .forName("windows-1256"),
                    )
                } catch (_: java.nio.charset.UnsupportedCharsetException) {
                    processed.toByteArray(Charsets.UTF_8)
                }
            out.write(bytes)
            out.write(LF.toInt())
        }

        writeBytes(CMD_INIT)
        writeBytes(CMD_SELECT_CODEPAGE_W1256)
        for (l in buildKitchenLines(order, items, settings)) {
            writeBytes(if (l.center) CMD_ALIGN_CENTER else CMD_ALIGN_RIGHT)
            if (l.bold) writeBytes(CMD_BOLD_ON)
            if (l.big) writeBytes(CMD_DOUBLE_SIZE_ON)
            writeLine(l.text)
            if (l.big) writeBytes(CMD_DOUBLE_SIZE_OFF)
            if (l.bold) writeBytes(CMD_BOLD_OFF)
        }
        writeLine("")
        writeLine("")
        if (settings.autoCutPaper) writeBytes(CMD_CUT_PAPER)
        return out.toByteArray()
    }

    /**
     * Retrieves currently paired Bluetooth printers
     */
    fun getPairedBluetoothPrinters(context: Context): List<Pair<String, String>> {
        return try {
            val bluetoothManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager

            @Suppress("DEPRECATION") // fallback للأجهزة التي لا توفّر BluetoothManager.adapter
            val adapter = bluetoothManager?.adapter ?: BluetoothAdapter.getDefaultAdapter() ?: return emptyList()
            if (!adapter.isEnabled) return emptyList()

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) !=
                    PackageManager.PERMISSION_GRANTED
                ) {
                    return emptyList()
                }
            }

            val bonded = adapter.bondedDevices ?: return emptyList()
            bonded.map { device ->
                val name =
                    try {
                        device.name ?: "طابعة بلوتوث"
                    } catch (_: SecurityException) {
                        "طابعة حرارية"
                    }
                val mac = device.address ?: ""
                Pair(name, mac)
            }
        } catch (_: SecurityException) {
            emptyList()
        } catch (_: IllegalStateException) {
            emptyList()
        } catch (_: IllegalArgumentException) {
            emptyList()
        }
    }

    /**
     * Unified print job dispatcher for Network, Bluetooth and USB thermal printers
     */
    suspend fun printReceipt(
        context: Context,
        settings: PrinterSettings,
        bytes: ByteArray,
    ): Result<String> =
        when (settings.connectionType) {
            "NETWORK" -> PrinterTransport.sendNetworkPrintJob(settings.networkIpAddress, settings.networkPort, bytes)
            "BLUETOOTH" -> PrinterTransport.sendBluetoothPrintJob(context, settings.bluetoothMacAddress, bytes)
            "USB" -> PrinterTransport.sendUsbPrintJob(context, bytes)
            "NONE" -> Result.failure(IllegalStateException("لم يتم اختيار طابعة بعد. افتح إعدادات الطابعة واختر نوع الاتصال."))
            else -> Result.failure(IllegalArgumentException("نوع اتصال الطابعة غير مدعوم: ${settings.connectionType}"))
        }

    fun getPaymentName(method: String): String =
        when (method.uppercase()) {
            "CASH", "نقدي", "نقد" -> "نقدي (كاش)"
            "CARD", "بطاقة", "فيزا" -> "بطاقة بنكية"
            "QR", "محفظة" -> "محفظة إلكترونية"
            else -> method
        }
}
