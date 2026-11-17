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
import java.io.ByteArrayOutputStream
import java.util.Date
import java.util.Locale

internal const val DEFAULT_EMPTY_STRING = ""

object PrinterConfigManager : PrinterTicketsAndLabels() {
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
}
