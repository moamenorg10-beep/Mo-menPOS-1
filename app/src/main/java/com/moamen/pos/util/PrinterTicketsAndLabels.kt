package com.moamen.pos.util

import com.moamen.pos.data.model.Order
import com.moamen.pos.data.model.OrderItem
import com.moamen.pos.data.model.OrderType
import com.moamen.pos.data.model.Product
import java.io.ByteArrayOutputStream
import java.util.Date
import java.util.Locale

/** معاينة الإيصال وملصقات الباركود وتذاكر المطبخ (مقتطعة من PrinterConfigManager دون تغيير سلوك). */
open class PrinterTicketsAndLabels : PrinterEscPosCommands() {
    internal fun generatePreviewText(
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
        settings.tableNumberFor(order)?.let { sb.appendLine("${settings.tableLabel}:   $it") }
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
    internal fun generateProductBarcodeLabelBytes(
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

    internal fun generateProductBarcodeLabelText(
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
    internal fun receiptItemExtraLines(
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

    internal data class KitchenLine(
        val text: String,
        val bold: Boolean = false,
        val big: Boolean = false,
        val center: Boolean = false,
    )

    internal fun buildKitchenLines(
        order: Order,
        items: List<OrderItem>,
        settings: PrinterSettings,
        sectionTitle: String = "",
    ): List<KitchenLine> {
        val totalChars = if (settings.paperWidth == 58) 32 else 42
        val sepLine = "-".repeat(totalChars)
        val doubleSepLine = "=".repeat(totalChars)
        val lines = mutableListOf<KitchenLine>()

        lines += KitchenLine(doubleSepLine)
        lines += KitchenLine("أوردر المطبخ / التحضير", bold = true, center = true)
        // لما البون يتقسم على أكتر من محطة، اسم المحطة بيبان فوق كل جزء
        if (sectionTitle.isNotBlank()) lines += KitchenLine(sectionTitle, bold = true, big = true, center = true)
        // الإرسال بدفعات (المرحلة 5): بون إلغاء أصناف، أو بون إضافة على طلب اتبعت قبل كده
        val kitchenBatch = items.maxOfOrNull { it.kitchenBatch } ?: 0
        val onlyCancelled = items.isNotEmpty() && items.all { it.kitchenCancelledAt != null }
        if (onlyCancelled && settings.kitchenCancelHeader.isNotBlank()) {
            lines += KitchenLine(settings.kitchenCancelHeader, bold = true, big = true, center = true)
        } else if (kitchenBatch > 1 && settings.kitchenAdditionLabel.isNotBlank()) {
            lines += KitchenLine("${settings.kitchenAdditionLabel} $kitchenBatch", bold = true, big = true, center = true)
        }
        lines += KitchenLine(doubleSepLine)

        // الطلب لسه ما اتدفعش (إرسال من السلة) ملوش رقم فاتورة: السطر بيتشال بدل ما يطلع فاضي
        if (settings.kitchenShowOrderNumber && order.orderNumber.isNotBlank()) {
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
        // رقم الطاولة أهم سطر للمطبخ، فبيظهر كبير ومن غير ما يتحكم فيه إعداد «إظهار اسم العميل»
        settings.tableNumberFor(order)?.let { lines += KitchenLine("${settings.tableLabel}: $it", bold = true, big = true) }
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
            val cancelMark =
                if (item.kitchenCancelledAt != null && settings.kitchenCancelledLabel.isNotBlank()) {
                    "${settings.kitchenCancelledLabel} "
                } else {
                    ""
                }
            val itemPrefix = "${index + 1}. $cancelMark[${item.quantity.formatQty()}×]  "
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
    internal fun generateKitchenTicketText(
        order: Order,
        items: List<OrderItem>,
        settings: PrinterSettings,
        sectionTitle: String = "",
    ): String {
        val totalChars = if (settings.paperWidth == 58) 32 else 42

        fun center(text: String): String {
            if (text.length >= totalChars) return text
            val leftPad = (totalChars - text.length) / 2
            return " ".repeat(leftPad) + text
        }
        val sb = StringBuilder()
        for (l in buildKitchenLines(order, items, settings, sectionTitle)) {
            sb.appendLine(if (l.center) center(l.text) else l.text)
        }
        return sb.toString()
    }

    /** بايتات ESC/POS لطباعة بون المطبخ. */
    internal fun generateKitchenEscPosBytes(
        order: Order,
        items: List<OrderItem>,
        settings: PrinterSettings,
        sectionTitle: String = "",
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
        for (l in buildKitchenLines(order, items, settings, sectionTitle)) {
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

    internal fun getPaymentName(method: String): String =
        when (method.uppercase()) {
            "CASH", "نقدي", "نقد" -> "نقدي (كاش)"
            "CARD", "بطاقة", "فيزا" -> "بطاقة بنكية"
            "QR", "محفظة" -> "محفظة إلكترونية"
            else -> method
        }
}
