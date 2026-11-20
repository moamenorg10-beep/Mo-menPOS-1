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
    private val ESC: Byte = 0x1B
    private val GS: Byte = 0x1D
    private val LF: Byte = 0x0A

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

    private const val DEFAULT_STORE_NAME = "مطعم وكافيه Mo'men POS"
    private const val DEFAULT_CURRENCY_SYMBOL = "ج.م"
    private const val SEPARATOR = "--------------------------------"
    private const val EQUALS_LINE = "================================"
    private const val RECEIPT_TITLE = "فاتورة ضريبية مبسطة"

    fun buildEscPosBytes(
        order: Order,
        items: List<OrderItem>,
        storeName: String = DEFAULT_STORE_NAME,
        currencySymbol: String = DEFAULT_CURRENCY_SYMBOL,
    ): ByteArray {
        val settings = PrinterSettings(storeName = storeName)
        return PrinterConfigManager.generateCustomizedEscPosBytes(order, items, settings, currencySymbol)
    }

    fun buildTextReceipt(
        order: Order,
        items: List<OrderItem>,
        storeName: String = DEFAULT_STORE_NAME,
        currencySymbol: String = DEFAULT_CURRENCY_SYMBOL,
        settings: PrinterSettings? = null,
    ): String {
        val sdf = AppDateFormatter("yyyy/MM/dd HH:mm", Locale.forLanguageTag("ar"))
        val dateStr = sdf.format(Date(order.createdAt))
        val typeLabel =
            when (order.orderType) {
                OrderType.DELIVERY -> "دليفري (توصيل)"
                OrderType.TAKEAWAY -> "سفري"
                else -> "صالة"
            }

        val sb = StringBuilder()
        sb.appendLine(EQUALS_LINE)
        sb.appendLine(centerText(storeName, 32))
        sb.appendLine(centerText(RECEIPT_TITLE, 32))
        sb.appendLine(SEPARATOR)
        sb.appendLine("رقم الفاتورة:  ${order.orderNumber}")
        sb.appendLine("التاريخ:       $dateStr")
        sb.appendLine("نوع الطلب:     $typeLabel")
        settings?.tableNumberFor(order)?.let { sb.appendLine("${settings.tableLabel}:   $it") }
        sb.appendLine("العميل/الطاولة: ${order.customerName}")
        if (order.customerPhone.isNotBlank()) sb.appendLine("رقم الهاتف:    ${order.customerPhone}")
        if (order.customerAddress.isNotBlank()) sb.appendLine("عنوان التوصيل: ${order.customerAddress}")
        sb.appendLine("طريقة الدفع:   ${getPaymentLabel(order.paymentMethod)}")
        sb.appendLine(SEPARATOR)
        sb.appendLine(formatColumns("الصنف والكمية", "السعر", 32))
        sb.appendLine(SEPARATOR)
        for ((itemIndex, item) in items.withIndex()) {
            val finalPrice = Money.multiplyPriceByQty(item.unitPrice, item.quantity) - item.discountAmount
            val price = "${Money.format(finalPrice)} $currencySymbol"
            if (itemIndex > 0) sb.appendLine(SEPARATOR)
            for (row in ReceiptLayout.labelAmountRows(
                ReceiptLayout.itemTitle(item.productName, item.variantName),
                "× ${item.quantity.formatQty()}",
                price,
                32,
            )) {
                sb.appendLine(row)
            }
            if (item.discountAmount > 0L) {
                sb.appendLine("  • (خصم: -${Money.format(item.discountAmount)} $currencySymbol)")
            }
        }
        sb.appendLine(SEPARATOR)
        val itemsSubtotal = items.sumOf { Money.multiplyPriceByQty(it.unitPrice, it.quantity) - it.discountAmount }
        sb.appendLine(formatColumns("مجموع الأصناف:", "${Money.format(itemsSubtotal)} $currencySymbol", 32))
        if (order.discountAmount > 0L) {
            sb.appendLine(formatColumns("خصم الفاتورة:", "-${Money.format(order.discountAmount)} $currencySymbol", 32))
        }
        if (order.deliveryFee > 0L) {
            sb.appendLine(formatColumns("رسوم التوصيل:", "+${Money.format(order.deliveryFee)} $currencySymbol", 32))
        }
        sb.appendLine(formatColumns("الضريبة:", "${Money.format(order.taxAmount)} $currencySymbol", 32))
        sb.appendLine("--------------------------------")
        sb.appendLine(formatColumns("الإجمالي المطلوب:", "${Money.format(order.totalAmount)} $currencySymbol", 32))
        sb.appendLine("================================")
        sb.appendLine(centerText("شكراً لزيارتكم! نتشرف بكم دائماً", 32))
        return sb.toString()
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
        sb.appendLine(centerText(storeName, 32))
        sb.appendLine(centerText(RETURN_REFUND_VOUCHER_TITLE_AR, 32))
        sb.appendLine(centerText(RETURN_REFUND_VOUCHER_TITLE_EN, 32))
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
        sb.appendLine(formatColumns("الأصناف المسترجعة", "المبلغ", 32))
        sb.appendLine(DASHES_SEPARATOR)
        for (item in items) {
            val price = "${Money.format(item.refundSubtotal)} $currencySymbol"
            for (row in ReceiptLayout.labelAmountRows(
                ReceiptLayout.itemTitle(item.productName, item.variantName),
                "× ${item.quantityReturned.formatQty()}",
                price,
                32,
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
            sb.appendLine(formatColumns("قيمة المرتجع:", "${Money.format(returnTx.totalRefundAmount)} $currencySymbol", 32))
            sb.appendLine(formatColumns("ملغى من الآجل:", "${Money.format(cancelledCredit)} $currencySymbol", 32))
        }
        sb.appendLine(formatColumns("إجمالي المبلغ المسترد:", "${Money.format(returnTx.settledAmount)} $currencySymbol", 32))
        sb.appendLine(EQUALS_SEPARATOR)
        sb.appendLine(centerText(RETURN_REFUND_SETTLEMENT_SUCCESS_MESSAGE, 32))
        sb.appendLine(centerText(OFFICIAL_RETURN_VOUCHER_NOTICE, 32))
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

    fun buildPurchaseReturnReceiptText(
        invoice: PurchaseInvoice,
        returnedItems: List<Pair<PurchaseItem, Long>>,
        totalRefund: Long,
        reason: String,
        refundMethod: String,
        storeName: String = "Mo'men POS",
        currencySymbol: String = "ج.م",
    ): String {
        val sdf = AppDateFormatter("yyyy/MM/dd HH:mm", Locale.forLanguageTag("ar"))
        val dateStr = sdf.format(Date())

        val sb = StringBuilder()
        sb.appendLine("================================")
        sb.appendLine(centerText(storeName, 32))
        sb.appendLine(centerText("إشعار مدين - مرتجع مشتريات", 32))
        sb.appendLine(centerText("PURCHASE RETURN DEBIT NOTE", 32))
        sb.appendLine("--------------------------------")
        sb.appendLine("رقم فاتورة التوريد: #${invoice.invoiceNumber}")
        sb.appendLine("التاريخ والوقت:    $dateStr")
        sb.appendLine("اسم المورّد:      ${invoice.supplierName}")
        sb.appendLine("طريقة الاسترداد:   $refundMethod")
        sb.appendLine("سبب الإرجاع:       $reason")
        sb.appendLine("--------------------------------")
        sb.appendLine(formatColumns("المواد المرتجعة", "المبلغ", 32))
        sb.appendLine("--------------------------------")
        for ((item, qty) in returnedItems) {
            val subtotal = Money.costForQty(qty, item.unitCostMilli)
            val price = "${Money.format(subtotal)} $currencySymbol"
            for (row in ReceiptLayout.labelAmountRows(item.itemName, "× ${qty.formatQty()} ${item.unit}", price, 32)) sb.appendLine(row)
        }
        sb.appendLine("--------------------------------")
        sb.appendLine(formatColumns("إجمالي قيمة المرتجع:", "${Money.format(totalRefund)} $currencySymbol", 32))
        sb.appendLine("================================")
        sb.appendLine(centerText("تم خصم المواد من المخزون وتسوية الحساب", 32))
        sb.appendLine(centerText("*** إشعار مرتجع مشتريات معتمد ***", 32))
        return sb.toString()
    }

    fun buildFinancialReportReceiptText(
        storeName: String = "Mo'men POS",
        branchName: String = "الفرع الرئيسي",
        taxNumber: String = "",
        periodTitle: String = "اليوم",
        fromDateTimeStr: String = "",
        toDateTimeStr: String = "",
        generatedAtStr: String = "",
        cashierName: String = "المسؤول",
        currencySymbol: String = "ج.م",
        ordersCount: Int = 0,
        grossSales: Long = 0L,
        totalDiscounts: Long = 0L,
        totalDelivery: Long = 0L,
        taxAmount: Long = 0L,
        foodCost: Long = 0L,
        grossProfit: Long = 0L,
        expensesTotal: Long = 0L,
        netProfit: Long = 0L,
        purchasesTotal: Long = 0L,
        returnsTotal: Long = 0L,
        purchaseReturnsTotal: Long = 0L,
        cancelledSalesTotal: Long = 0L,
        cancelledPurchasesTotal: Long = 0L,
        cashSales: Long = 0L,
        cardSales: Long = 0L,
        qrSales: Long = 0L,
        dineInCount: Int = 0,
        takeawayCount: Int = 0,
        deliveryCount: Int = 0,
    ): String {
        val sb = StringBuilder()
        sb.appendLine("================================")
        sb.appendLine(centerText(storeName, 32))
        if (branchName.isNotBlank()) sb.appendLine(centerText(branchName, 32))
        sb.appendLine(centerText("تقرير الاستعلامات والمبيعات الشامل", 32))
        sb.appendLine(centerText("PERIOD FINANCIAL REPORT", 32))
        sb.appendLine("================================")
        if (taxNumber.isNotBlank()) sb.appendLine("الرقم الضريبي: $taxNumber")
        sb.appendLine("الفترة المحددة: $periodTitle")
        if (fromDateTimeStr.isNotBlank()) sb.appendLine("من:  $fromDateTimeStr")
        if (toDateTimeStr.isNotBlank()) sb.appendLine("إلى: $toDateTimeStr")
        sb.appendLine("تاريخ الطباعة: $generatedAtStr")
        sb.appendLine("المسؤول:       $cashierName")
        sb.appendLine("--------------------------------")
        sb.appendLine(centerText("--- ملخص المبيعات والإيرادات ---", 32))
        sb.appendLine(formatColumns("عدد الفواتير:", "$ordersCount فاتورة", 32))
        sb.appendLine(formatColumns("إجمالي المبيعات:", "${Money.format(grossSales)} $currencySymbol", 32))
        if (totalDiscounts > 0L) {
            sb.appendLine(formatColumns("إجمالي الخصومات:", "-${Money.format(totalDiscounts)} $currencySymbol", 32))
        }
        if (totalDelivery > 0L) {
            sb.appendLine(formatColumns("رسوم التوصيل:", "+${Money.format(totalDelivery)} $currencySymbol", 32))
        }
        sb.appendLine(formatColumns("الضريبة المحصلة:", "${Money.format(taxAmount)} $currencySymbol", 32))
        val avgOrder = if (ordersCount > 0) grossSales / ordersCount else 0L
        sb.appendLine(formatColumns("متوسط الفاتورة:", "${Money.format(avgOrder)} $currencySymbol", 32))

        sb.appendLine("--------------------------------")
        sb.appendLine(centerText("--- الأرباح وتكلفة التشغيل ---", 32))
        sb.appendLine(formatColumns("تكلفة المواد (COGS):", "-${Money.format(foodCost)} $currencySymbol", 32))
        sb.appendLine(formatColumns("إجمالي الربح التشغيلي:", "${Money.format(grossProfit)} $currencySymbol", 32))
        sb.appendLine(formatColumns("المصروفات التشغيلية:", "-${Money.format(expensesTotal)} $currencySymbol", 32))
        sb.appendLine("--------------------------------")
        val netSymbol = if (netProfit >= 0L) "+" else ""
        sb.appendLine(formatColumns("صافي الربح النهائي:", "$netSymbol${Money.format(netProfit)} $currencySymbol", 32))

        sb.appendLine("--------------------------------")
        sb.appendLine(centerText("--- المرتجعات والملغيات ---", 32))
        sb.appendLine(formatColumns("مرتجعات المبيعات:", "${Money.format(returnsTotal)} $currencySymbol", 32))
        sb.appendLine(formatColumns("فواتير مبيعات ملغاة:", "${Money.format(cancelledSalesTotal)} $currencySymbol", 32))
        sb.appendLine("--------------------------------")
        sb.appendLine(centerText("--- المشتريات ---", 32))
        sb.appendLine(formatColumns("مشتريات التوريد:", "${Money.format(purchasesTotal)} $currencySymbol", 32))
        sb.appendLine(formatColumns("مرتجعات المشتريات:", "-${Money.format(purchaseReturnsTotal)} $currencySymbol", 32))
        sb.appendLine(formatColumns("فواتير مشتريات ملغاة:", "${Money.format(cancelledPurchasesTotal)} $currencySymbol", 32))

        sb.appendLine("--------------------------------")
        sb.appendLine(centerText("--- طرق الدفع والتوزيع ---", 32))
        sb.appendLine(formatColumns("مبيعات نقدية (كاش):", "${Money.format(cashSales)} $currencySymbol", 32))
        sb.appendLine(formatColumns("مبيعات بطاقة/شبكة:", "${Money.format(cardSales)} $currencySymbol", 32))
        sb.appendLine(formatColumns("مبيعات إلكترونية/QR:", "${Money.format(qrSales)} $currencySymbol", 32))

        sb.appendLine("--------------------------------")
        sb.appendLine(centerText("--- توزيع أنواع الطلبات ---", 32))
        sb.appendLine(formatColumns("صالة (محلي):", "$dineInCount طلب", 32))
        sb.appendLine(formatColumns("سفري (تيك أواي):", "$takeawayCount طلب", 32))
        sb.appendLine(formatColumns("دليفري (توصيل):", "$deliveryCount طلب", 32))

        sb.appendLine("================================")
        sb.appendLine(centerText("تم إنشاء التقرير بنجاح عبر النظام", 32))
        sb.appendLine(centerText("*** تقرير إداري معتمد ***", 32))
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
        totalWidth: Int = 32,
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
