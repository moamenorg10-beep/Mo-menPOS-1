package com.moamen.pos.util

import com.moamen.pos.data.model.Order
import com.moamen.pos.data.model.OrderItem
import com.moamen.pos.data.model.OrderType
import com.moamen.pos.data.model.PurchaseInvoice
import com.moamen.pos.data.model.PurchaseItem
import com.moamen.pos.data.model.PurchasePaymentType
import com.moamen.pos.data.model.ReturnItem
import com.moamen.pos.data.model.ReturnTransaction
import java.util.Date
import java.util.Locale

/**
 * منسق الفواتير الحرارية ESC/POS باللغة العربية
 * متوافق مع طابعات الإيصالات الحرارية عبر البلوتوث والشبكة (LAN / WiFi / Bluetooth)
 */
object EscPosHelper {
    private const val DEFAULT_STORE_NAME = "مطعم وكافيه Mo'men POS"
    private const val DEFAULT_CURRENCY_SYMBOL = "ج.م"
    private const val SEPARATOR = "--------------------------------"
    private const val EQUALS_LINE = "================================"
    private const val RECEIPT_TITLE = "فاتورة ضريبية مبسطة"

    fun buildTextReceipt(
        order: Order,
        items: List<OrderItem>,
        storeName: String = DEFAULT_STORE_NAME,
        currencySymbol: String = DEFAULT_CURRENCY_SYMBOL,
        settings: PrinterSettings? = null,
    ): String {
        val sb = StringBuilder()
        sb.appendTextHeader(order, storeName, settings)
        sb.appendLine(SEPARATOR)
        sb.appendLine(formatColumns("الصنف والكمية", "السعر", RECEIPT_TEXT_WIDTH))
        sb.appendLine(SEPARATOR)
        sb.appendTextItems(items, currencySymbol)
        sb.appendLine(SEPARATOR)
        val itemsSubtotal = items.sumOf { Money.multiplyPriceByQty(it.unitPrice, it.quantity) - it.discountAmount }
        sb.appendLine(formatColumns("مجموع الأصناف:", "${Money.format(itemsSubtotal)} $currencySymbol", RECEIPT_TEXT_WIDTH))
        if (order.discountAmount > 0L) {
            sb.appendLine(formatColumns("خصم الفاتورة:", "-${Money.format(order.discountAmount)} $currencySymbol", RECEIPT_TEXT_WIDTH))
        }
        if (order.deliveryFee > 0L) {
            sb.appendLine(formatColumns("رسوم التوصيل:", "+${Money.format(order.deliveryFee)} $currencySymbol", RECEIPT_TEXT_WIDTH))
        }
        for (line in receiptTaxLines(order, items, "الضريبة:")) {
            sb.appendLine(formatColumns(line.label, "${Money.format(line.amount)} $currencySymbol", RECEIPT_TEXT_WIDTH))
        }
        roundingReceiptRow(order, settings?.discountLabels?.rounding.orEmpty())?.let { (label, value) ->
            sb.appendLine(formatColumns(label, value, RECEIPT_TEXT_WIDTH))
        }
        sb.appendLine("--------------------------------")
        sb.appendLine(formatColumns("الإجمالي المطلوب:", "${Money.format(order.totalAmount)} $currencySymbol", RECEIPT_TEXT_WIDTH))
        sb.appendLine("================================")
        sb.appendLine(centerText("شكراً لزيارتكم! نتشرف بكم دائماً", RECEIPT_TEXT_WIDTH))
        return sb.toString()
    }

    private fun StringBuilder.appendTextHeader(
        order: Order,
        storeName: String,
        settings: PrinterSettings?,
    ) {
        val sdf = AppDateFormatter("yyyy/MM/dd HH:mm", Locale.forLanguageTag("ar"))
        val dateStr = sdf.format(Date(order.createdAt))
        val typeLabel =
            when (order.orderType) {
                OrderType.DELIVERY -> "دليفري (توصيل)"
                OrderType.TAKEAWAY -> "سفري"
                else -> "صالة"
            }

        appendLine(EQUALS_LINE)
        appendLine(centerText(storeName, RECEIPT_TEXT_WIDTH))
        appendLine(centerText(RECEIPT_TITLE, RECEIPT_TEXT_WIDTH))
        appendLine(SEPARATOR)
        appendLine("رقم الفاتورة:  ${order.orderNumber}")
        appendLine("التاريخ:       $dateStr")
        appendLine("نوع الطلب:     $typeLabel")
        settings?.tableNumberFor(order)?.let { appendLine("${settings.tableLabel}:   $it") }
        appendLine("العميل/الطاولة: ${order.customerName}")
        if (order.customerPhone.isNotBlank()) appendLine("رقم الهاتف:    ${order.customerPhone}")
        if (order.customerAddress.isNotBlank()) appendLine("عنوان التوصيل: ${order.customerAddress}")
        appendLine("طريقة الدفع:   ${getPaymentLabel(order.paymentMethod)}")
    }

    private fun StringBuilder.appendTextItems(
        items: List<OrderItem>,
        currencySymbol: String,
    ) {
        for ((itemIndex, item) in items.withIndex()) {
            val finalPrice = Money.multiplyPriceByQty(item.unitPrice, item.quantity) - item.discountAmount
            val price = "${Money.format(finalPrice)} $currencySymbol"
            if (itemIndex > 0) appendLine(SEPARATOR)
            for (row in ReceiptLayout.labelAmountRows(
                ReceiptLayout.itemTitle(item.productName, item.variantName),
                "× ${item.quantity.formatQty()}",
                price,
                RECEIPT_TEXT_WIDTH,
            )) {
                appendLine(row)
            }
            if (item.promotionName.isNotBlank()) {
                appendLine("  • ${item.promotionName}")
            }
            if (item.discountAmount > 0L) {
                appendLine("  • (خصم: -${Money.format(item.discountAmount)} $currencySymbol)")
            }
        }
    }

    private const val EQUALS_SEPARATOR = "================================"
    private const val DASHES_SEPARATOR = "--------------------------------"
    private const val RETURN_REFUND_VOUCHER_TITLE_AR = "إشعار دائن - مرتجع مبيعات"
    private const val RETURN_REFUND_VOUCHER_TITLE_EN = "RETURN / REFUND VOUCHER"
    private const val RETURN_REFUND_SETTLEMENT_SUCCESS_MESSAGE = "تمت تسوية الحساب وإصدار الإشعار بنجاح"
    private const val OFFICIAL_RETURN_VOUCHER_NOTICE = "*** إشعار مرتجع رسمي ***"

    fun buildReturnReceiptText(
        returnTx: ReturnTransaction,
        items: List<ReturnItem>,
        storeName: String = DEFAULT_STORE_NAME,
        currencySymbol: String = DEFAULT_CURRENCY_SYMBOL,
    ): String {
        val sdf = AppDateFormatter("yyyy/MM/dd HH:mm", Locale.forLanguageTag("ar"))
        val dateStr = sdf.format(Date(returnTx.createdAt))

        val sb = StringBuilder()
        sb.appendLine(EQUALS_SEPARATOR)
        sb.appendLine(centerText(storeName, RECEIPT_TEXT_WIDTH))
        sb.appendLine(centerText(RETURN_REFUND_VOUCHER_TITLE_AR, RECEIPT_TEXT_WIDTH))
        sb.appendLine(centerText(RETURN_REFUND_VOUCHER_TITLE_EN, RECEIPT_TEXT_WIDTH))
        sb.appendLine(DASHES_SEPARATOR)
        sb.appendLine("رقم إشعار المرتجع: #${returnTx.returnNumber}")
        sb.appendLine("رقم الفاتورة الأصلية: #${returnTx.orderNumber}")
        sb.appendLine("التاريخ والوقت:    $dateStr")
        sb.appendLine("العميل:           ${returnTx.customerName}")
        sb.appendLine("طريقة الاسترداد:   ${getPaymentLabel(returnTx.refundMethod)}")
        sb.appendLine("سبب الإرجاع:       ${returnTx.reason}")
        val restockStr = if (returnTx.restockedToInventory) "نعم (تمت استعادة المكونات)" else "لا (تالف/إتلاف)"
        sb.appendLine("إعادة للمخزون:     $restockStr")
        sb.appendLine(DASHES_SEPARATOR)
        sb.appendLine(formatColumns("الأصناف المسترجعة", "المبلغ", RECEIPT_TEXT_WIDTH))
        sb.appendLine(DASHES_SEPARATOR)
        for (item in items) {
            val price = "${Money.format(item.refundSubtotal)} $currencySymbol"
            for (row in ReceiptLayout.labelAmountRows(
                ReceiptLayout.itemTitle(item.productName, item.variantName),
                "× ${item.quantityReturned.formatQty()}",
                price,
                RECEIPT_TEXT_WIDTH,
            )) {
                sb.appendLine(row)
            }
            if (item.addonsText.isNotBlank()) {
                sb.appendLine("  • ${item.addonsText}")
            }
        }
        sb.appendLine(DASHES_SEPARATOR)
        // المسترد فعلياً للعميل = المرتجع ناقص الجزء الآجل الذي أُلغي من دينه (لم يُدفع أصلاً)
        val cancelledCredit = returnTx.totalRefundAmount - returnTx.settledAmount
        if (cancelledCredit > 0L) {
            sb.appendLine(formatColumns("قيمة المرتجع:", "${Money.format(returnTx.totalRefundAmount)} $currencySymbol", RECEIPT_TEXT_WIDTH))
            sb.appendLine(formatColumns("ملغى من الآجل:", "${Money.format(cancelledCredit)} $currencySymbol", RECEIPT_TEXT_WIDTH))
        }
        sb.appendLine(
            formatColumns(
                "إجمالي المبلغ المسترد:",
                "${Money.format(returnTx.settledAmount)} $currencySymbol",
                RECEIPT_TEXT_WIDTH,
            ),
        )
        sb.appendLine(EQUALS_SEPARATOR)
        sb.appendLine(centerText(RETURN_REFUND_SETTLEMENT_SUCCESS_MESSAGE, RECEIPT_TEXT_WIDTH))
        sb.appendLine(centerText(OFFICIAL_RETURN_VOUCHER_NOTICE, RECEIPT_TEXT_WIDTH))
        return sb.toString()
    }

    private const val FULL_SEPARATOR = "================================"
    private const val DASH_SEPARATOR = "--------------------------------"

    private const val RECEIPT_TEXT_WIDTH = 32

    fun buildPurchaseReceiptText(
        invoice: PurchaseInvoice,
        items: List<PurchaseItem>,
        storeName: String = DEFAULT_STORE_NAME,
        currencySymbol: String = DEFAULT_CURRENCY_SYMBOL,
    ): String {
        val sdf = AppDateFormatter("yyyy/MM/dd HH:mm", Locale.forLanguageTag("ar"))
        val dateStr = sdf.format(Date(invoice.createdAt))
        val paymentLabel =
            when (invoice.paymentType) {
                PurchasePaymentType.CASH -> "نقدي"
                PurchasePaymentType.CREDIT -> "آجل (على الحساب)"
                PurchasePaymentType.BANK -> "تحويل بنكي / شبكة"
                else -> invoice.paymentType
            }

        val sb = StringBuilder()
        sb.appendLine(FULL_SEPARATOR)
        sb.appendLine(centerText(storeName, RECEIPT_TEXT_WIDTH))
        sb.appendLine(centerText("فاتورة توريد / مشتريات", RECEIPT_TEXT_WIDTH))
        sb.appendLine(centerText("PURCHASE INVOICE", RECEIPT_TEXT_WIDTH))
        sb.appendLine(DASH_SEPARATOR)
        sb.appendLine("رقم فاتورة التوريد: #${invoice.invoiceNumber}")
        sb.appendLine("التاريخ والوقت:    $dateStr")
        sb.appendLine("اسم المورّد:      ${invoice.supplierName}")
        sb.appendLine("طريقة الدفع:      $paymentLabel")
        sb.appendLine(DASH_SEPARATOR)
        sb.appendLine(formatColumns("الخامات / المواد الموردة", "المبلغ", RECEIPT_TEXT_WIDTH))
        sb.appendLine(DASH_SEPARATOR)
        for (item in items) {
            val price = "${Money.format(item.totalCost)} $currencySymbol"
            for (row in ReceiptLayout.labelAmountRows(
                item.itemName,
                "× ${item.quantity.formatQty()} ${item.unit}",
                price,
                RECEIPT_TEXT_WIDTH,
            )) {
                sb.appendLine(row)
            }
            sb.appendLine("  • (سعر الوحدة: ${Money.formatCost(item.unitCostMilli)} $currencySymbol)")
        }
        sb.appendLine(DASH_SEPARATOR)
        sb.appendLine(formatColumns("إجمالي الفاتورة:", "${Money.format(invoice.totalAmount)} $currencySymbol", RECEIPT_TEXT_WIDTH))
        sb.appendLine(formatColumns("المبلغ المسدد:", "${Money.format(invoice.paidAmount)} $currencySymbol", RECEIPT_TEXT_WIDTH))
        val unpaid = (invoice.totalAmount - invoice.paidAmount).coerceAtLeast(0L)
        sb.appendLine(formatColumns("المتبقي الآجل:", "${Money.format(unpaid)} $currencySymbol", RECEIPT_TEXT_WIDTH))
        if (invoice.notes.isNotBlank()) {
            sb.appendLine(DASH_SEPARATOR)
            sb.appendLine("ملاحظات: ${invoice.notes}")
        }
        sb.appendLine(FULL_SEPARATOR)
        sb.appendLine(centerText("تم تسجيل التوريد للمخازن بنجاح", RECEIPT_TEXT_WIDTH))
        sb.appendLine(centerText("*** فاتورة توريد رسمية ***", RECEIPT_TEXT_WIDTH))
        return sb.toString()
    }

    private fun getPaymentLabel(method: String): String =
        when (method.uppercase()) {
            "CASH", "نقدي", "نقد" -> "نقدي (كاش)"
            "CARD", "بطاقة", "فيزا" -> "بطاقة بنكية / فيزا"
            "QR", "باركود", "محفظة" -> "محفظة إلكترونية (كود سريع)"
            else -> method
        }

    private fun formatColumns(
        left: String,
        right: String,
        totalWidth: Int = RECEIPT_TEXT_WIDTH,
    ): String {
        val available = totalWidth - right.length
        val truncatedLeft = if (left.length > available - 1) left.take(available - 1) else left
        val padding = totalWidth - truncatedLeft.length - right.length
        return truncatedLeft + " ".repeat(maxOf(1, padding)) + right
    }

    private fun centerText(
        text: String,
        width: Int,
    ): String {
        if (text.length >= width) return text
        val leftPad = (width - text.length) / 2
        val rightPad = width - text.length - leftPad
        return " ".repeat(leftPad) + text + " ".repeat(rightPad)
    }
}
