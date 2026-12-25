package com.moamen.pos.util

import com.moamen.pos.data.model.CashCategory
import com.moamen.pos.data.model.CashTransaction
import com.moamen.pos.data.model.CashTxType
import com.moamen.pos.data.model.DiscountType
import com.moamen.pos.data.model.Expense
import com.moamen.pos.data.model.HeldInvoice
import com.moamen.pos.data.model.HeldInvoiceItem
import com.moamen.pos.data.model.KitchenItemStatus
import com.moamen.pos.data.model.Order
import com.moamen.pos.data.model.OrderItem
import com.moamen.pos.data.model.OrderItemIngredient
import com.moamen.pos.data.model.OrderStatus
import com.moamen.pos.data.model.OrderType
import com.moamen.pos.data.model.PaymentMethod
import com.moamen.pos.data.model.ReturnItem
import com.moamen.pos.data.model.ReturnTransaction
import com.moamen.pos.data.model.Shift
import com.moamen.pos.data.model.ShiftStatus
import com.moamen.pos.data.model.TableNumbers
import org.json.JSONObject

/** قراءة أقسام المبيعات والورديات والمصروفات من JSON النسخة الاحتياطية (انظر [BackupRestorer.parseFullBackupJson]). */
internal fun readOrders(root: JSONObject): MutableList<Order> {
    val orders = mutableListOf<Order>()
    val ordArr = root.optJSONArray("orders")
    if (ordArr != null) {
        for (i in 0 until ordArr.length()) {
            val obj = ordArr.getJSONObject(i)
            orders.add(
                Order(
                    id = obj.optLong("id", 0),
                    orderNumber = numberOr(obj, "orderNumber", "ORD"),
                    customerId = if (obj.isNull("customerId")) null else obj.optLong("customerId"),
                    shiftId = if (obj.isNull("shiftId")) null else obj.optLong("shiftId"),
                    totalAmount = optMoney(obj, "totalAmount"),
                    taxAmount = optMoney(obj, "taxAmount"),
                    totalFoodCost = optMoney(obj, "totalFoodCost"),
                    status = OrderStatus.normalize(obj.optString("status", OrderStatus.COMPLETED)),
                    paymentMethod = PaymentMethod.normalize(obj.optString("paymentMethod", PaymentMethod.CASH)),
                    customerName = obj.optString("customerName", "عميل نقدي عام"),
                    customerPhone = obj.optString("customerPhone", ""),
                    customerAddress = obj.optString("customerAddress", ""),
                    orderType = OrderType.normalize(obj.optString("orderType", OrderType.DINE_IN)),
                    deliveryFee = optMoney(obj, "deliveryFee"),
                    discountAmount = optMoney(obj, "discountAmount"),
                    discountType = DiscountType.normalize(obj.optString("discountType", DiscountType.NONE)),
                    discountValue = obj.optDouble("discountValue", 0.0),
                    createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                    userId = if (obj.isNull("userId")) null else obj.optLong("userId"),
                    pointsEarned = if (obj.has("pointsEarned")) obj.optInt("pointsEarned", 0) else legacyEarnedPoints(obj),
                    pointsRedeemed = obj.optInt("pointsRedeemed", 0),
                    cashPaid = optMoney(obj, "cashPaid"),
                    cardPaid = optMoney(obj, "cardPaid"),
                    qrPaid = optMoney(obj, "qrPaid"),
                    creditAmount = optMoney(obj, "creditAmount"),
                    deviceId = optDeviceId(obj),
                    seq = optSeq(obj),
                    branchId = optStringOrNull(obj, "branchId"),
                    cancelledAt = optLongOrNull(obj, "cancelledAt"),
                    cancelledBy = optLongOrNull(obj, "cancelledBy"),
                    cancelReason = optStringOrNull(obj, "cancelReason"),
                    updatedAt = obj.optLong("updatedAt", System.currentTimeMillis()),
                    uuid = optUuid(obj),
                    deletedAt = optLongOrNull(obj, "deletedAt"),
                    tableNumber = TableNumbers.normalize(optStringOrNull(obj, "tableNumber")),
                    prepSecondsOverride = optNonNegativeIntOrNull(obj, "prepSecondsOverride"),
                    taxExempt = obj.optBoolean("taxExempt", false),
                    roundingAdjustment = obj.optLong("roundingAdjustment", 0L),
                    publicNote = obj.optString("publicNote", ""),
                    internalNote = obj.optString("internalNote", ""),
                ),
            )
        }
    }
    return orders
}

internal fun readOrderItems(root: JSONObject): MutableList<OrderItem> {
    val orderItems = mutableListOf<OrderItem>()
    val ordItemsArr = root.optJSONArray("orderItems")
    if (ordItemsArr != null) {
        for (i in 0 until ordItemsArr.length()) {
            val obj = ordItemsArr.getJSONObject(i)
            orderItems.add(
                OrderItem(
                    id = obj.optLong("id", 0),
                    orderId = obj.optLong("orderId", 0),
                    productId = obj.optLong("productId", 0),
                    productName = obj.optString("productName", ""),
                    quantity = optQty(obj, "quantity", 1000L),
                    unitPrice = optMoney(obj, "unitPrice"),
                    unitCostQirsh = optMoney(obj, "unitCost"),
                    discountAmount = optMoney(obj, "discountAmount"),
                    discountType = DiscountType.normalize(obj.optString("discountType", DiscountType.NONE)),
                    discountValue = obj.optDouble("discountValue", 0.0),
                    itemNote = obj.optString("itemNote", ""),
                    addonsText = obj.optString("addonsText", ""),
                    variantId = if (obj.isNull("variantId")) null else obj.optLong("variantId"),
                    variantName = obj.optString("variantName", ""),
                    uuid = optUuid(obj),
                    deletedAt = optLongOrNull(obj, "deletedAt"),
                    kitchenBatch = obj.optInt("kitchenBatch", 0).coerceAtLeast(0),
                    kitchenStatus = KitchenItemStatus.normalize(obj.optString("kitchenStatus", KitchenItemStatus.NEW)),
                    kitchenSentAt = optLongOrNull(obj, "kitchenSentAt"),
                    kitchenReadyAt = optLongOrNull(obj, "kitchenReadyAt"),
                    kitchenCancelledAt = optLongOrNull(obj, "kitchenCancelledAt"),
                    taxKind = obj.optString("taxKind", ""),
                    taxValue = obj.optLong("taxValue", 0L),
                    taxName = obj.optString("taxName", ""),
                    taxNetAmount = optMoney(obj, "taxNetAmount"),
                    taxAmount = optMoney(obj, "taxAmount"),
                    priceIncludesTax = obj.optBoolean("priceIncludesTax", false),
                    originalUnitPrice = optMoney(obj, "originalUnitPrice"),
                    promotionId = optLongOrNull(obj, "promotionId"),
                    promotionName = obj.optString("promotionName", ""),
                    promotionRule = obj.optString("promotionRule", ""),
                    promotionDiscountAmount = optMoney(obj, "promotionDiscountAmount"),
                    customerDiscountAmount = optMoney(obj, "customerDiscountAmount"),
                ),
            )
        }
    }
    return orderItems
}

internal fun readOrderItemIngredients(root: JSONObject): MutableList<OrderItemIngredient> {
    val orderItemIngredients = mutableListOf<OrderItemIngredient>()
    val orderItemIngredientsArr = root.optJSONArray("orderItemIngredients")
    if (orderItemIngredientsArr != null) {
        for (i in 0 until orderItemIngredientsArr.length()) {
            val obj = orderItemIngredientsArr.getJSONObject(i)
            orderItemIngredients.add(
                OrderItemIngredient(
                    id = obj.optLong("id", 0),
                    orderItemId = obj.optLong("orderItemId", 0),
                    stockItemId = obj.optLong("stockItemId", obj.optLong("ingredientId", 0)),
                    quantityPerUnit = optQty(obj, "quantityPerUnit"),
                    uuid = optUuid(obj),
                    deletedAt = optLongOrNull(obj, "deletedAt"),
                ),
            )
        }
    }
    return orderItemIngredients
}

internal fun readExpenses(root: JSONObject): MutableList<Expense> {
    val expenses = mutableListOf<Expense>()
    val expArr = root.optJSONArray("expenses")
    if (expArr != null) {
        for (i in 0 until expArr.length()) {
            val obj = expArr.getJSONObject(i)
            expenses.add(
                Expense(
                    id = obj.optLong("id", 0),
                    title = obj.optString("title", ""),
                    amount = optMoney(obj, "amount"),
                    category = obj.optString("category", "عام"),
                    date = obj.optLong("date", System.currentTimeMillis()),
                    notes = obj.optString("notes", ""),
                    shiftId = optLongOrNull(obj, "shiftId"),
                    userId = optLongOrNull(obj, "userId"),
                    supplierId = optLongOrNull(obj, "supplierId"),
                    deviceId = optDeviceId(obj),
                    branchId = optStringOrNull(obj, "branchId"),
                    uuid = optUuid(obj),
                    deletedAt = optLongOrNull(obj, "deletedAt"),
                ),
            )
        }
    }
    return expenses
}

internal fun readCashTx(root: JSONObject): MutableList<CashTransaction> {
    val cashTx = mutableListOf<CashTransaction>()
    val cashArr = root.optJSONArray("cashTransactions")
    if (cashArr != null) {
        for (i in 0 until cashArr.length()) {
            val obj = cashArr.getJSONObject(i)
            cashTx.add(
                CashTransaction(
                    id = obj.optLong("id", 0),
                    type = CashTxType.normalize(obj.optString("type", CashTxType.IN)),
                    amount = optMoney(obj, "amount"),
                    reason = obj.optString("reason", ""),
                    timestamp = obj.optLong("timestamp", System.currentTimeMillis()),
                    category =
                        CashCategory.normalize(
                            optStringOrNull(obj, "category"),
                            // الغائب (ملف مُعدَّل يدوياً): حركة SALE تُصنَّف SALE، والباقي MANUAL
                            if (obj.optString("type", "") == CashTxType.SALE) {
                                CashCategory.SALE
                            } else {
                                CashCategory.MANUAL
                            },
                        ),
                    refId = obj.optLong("refId", 0L),
                    shiftId = optLongOrNull(obj, "shiftId"),
                    userId = optLongOrNull(obj, "userId"),
                    deviceId = optDeviceId(obj),
                    branchId = optStringOrNull(obj, "branchId"),
                    uuid = optUuid(obj),
                    deletedAt = optLongOrNull(obj, "deletedAt"),
                    refUuid = optStringOrNull(obj, "refUuid"),
                ),
            )
        }
    }
    return cashTx
}

internal fun readHeldInvoices(root: JSONObject): MutableList<HeldInvoice> {
    val heldInvoices = mutableListOf<HeldInvoice>()
    val heldInvoicesArr = root.optJSONArray("heldInvoices")
    if (heldInvoicesArr != null) {
        for (i in 0 until heldInvoicesArr.length()) {
            val obj = heldInvoicesArr.getJSONObject(i)
            heldInvoices.add(
                HeldInvoice(
                    id = obj.optLong("id", 0),
                    referenceNote = obj.optString("referenceNote", ""),
                    orderType = OrderType.normalize(obj.optString("orderType", OrderType.DINE_IN)),
                    deliveryFee = optMoney(obj, "deliveryFee"),
                    discountType = DiscountType.normalize(obj.optString("discountType", DiscountType.NONE)),
                    discountValue = obj.optDouble("discountValue", 0.0),
                    customerId = if (obj.isNull("customerId")) null else obj.optLong("customerId"),
                    customerName = obj.optString("customerName", "عميل نقدي عام"),
                    customerPhone = obj.optString("customerPhone", ""),
                    customerAddress = obj.optString("customerAddress", ""),
                    createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                    tableNumber = TableNumbers.normalize(optStringOrNull(obj, "tableNumber")),
                    prepSecondsOverride = optNonNegativeIntOrNull(obj, "prepSecondsOverride"),
                    isWholesale = obj.optBoolean("isWholesale", false),
                ),
            )
        }
    }
    return heldInvoices
}

internal fun readHeldInvoiceItems(root: JSONObject): MutableList<HeldInvoiceItem> {
    val heldInvoiceItems = mutableListOf<HeldInvoiceItem>()
    val heldInvoiceItemsArr = root.optJSONArray("heldInvoiceItems")
    if (heldInvoiceItemsArr != null) {
        for (i in 0 until heldInvoiceItemsArr.length()) {
            val obj = heldInvoiceItemsArr.getJSONObject(i)
            heldInvoiceItems.add(
                HeldInvoiceItem(
                    id = obj.optLong("id", 0),
                    heldInvoiceId = obj.optLong("heldInvoiceId", 0),
                    productId = obj.optLong("productId", 0),
                    quantity = optQty(obj, "quantity", 1000L),
                    itemDiscountType = DiscountType.normalize(obj.optString("itemDiscountType", DiscountType.NONE)),
                    itemDiscountValue = obj.optDouble("itemDiscountValue", 0.0),
                    itemNote = obj.optString("itemNote", ""),
                    addonIds = obj.optString("addonIds", ""),
                    variantId = if (obj.isNull("variantId")) null else obj.optLong("variantId"),
                    variantName = obj.optString("variantName", ""),
                    kitchenBatch = obj.optInt("kitchenBatch", 0).coerceAtLeast(0),
                    kitchenStatus = KitchenItemStatus.normalize(obj.optString("kitchenStatus", KitchenItemStatus.NEW)),
                    kitchenSentAt = optLongOrNull(obj, "kitchenSentAt"),
                    kitchenReadyAt = optLongOrNull(obj, "kitchenReadyAt"),
                    kitchenCancelledAt = optLongOrNull(obj, "kitchenCancelledAt"),
                    manualUnitPrice = optLongOrNull(obj, "manualUnitPrice"),
                ),
            )
        }
    }
    return heldInvoiceItems
}

internal fun readShifts(root: JSONObject): MutableList<Shift> {
    val shifts = mutableListOf<Shift>()
    val shiftsArr = root.optJSONArray("shifts")
    if (shiftsArr != null) {
        for (i in 0 until shiftsArr.length()) {
            val obj = shiftsArr.getJSONObject(i)
            shifts.add(
                Shift(
                    id = obj.optLong("id", 0),
                    shiftNumber = numberOr(obj, "shiftNumber", "SH"),
                    cashierName = obj.optString("cashierName", ""),
                    startTime = obj.optLong("startTime", System.currentTimeMillis()),
                    endTime = if (obj.isNull("endTime")) null else obj.optLong("endTime"),
                    openingCash = optMoney(obj, "openingCash"),
                    expectedCash = optMoney(obj, "expectedCash"),
                    actualCash = if (obj.isNull("actualCash")) null else optMoney(obj, "actualCash"),
                    cashDifference = optMoney(obj, "cashDifference"),
                    totalCashSales = optMoney(obj, "totalCashSales"),
                    totalCardSales = optMoney(obj, "totalCardSales"),
                    totalQrSales = optMoney(obj, "totalQrSales"),
                    totalSales = optMoney(obj, "totalSales"),
                    totalReturns = optMoney(obj, "totalReturns"),
                    totalExpenses = optMoney(obj, "totalExpenses"),
                    totalTax = optMoney(obj, "totalTax"),
                    totalDiscounts = optMoney(obj, "totalDiscounts"),
                    orderCount = obj.optInt("orderCount", 0),
                    status = ShiftStatus.normalize(obj.optString("status", ShiftStatus.OPEN)),
                    notes = obj.optString("notes", ""),
                    closingNotes = obj.optString("closingNotes", ""),
                    deviceId = optDeviceId(obj),
                    seq = optSeq(obj),
                    branchId = optStringOrNull(obj, "branchId"),
                    uuid = optUuid(obj),
                    deletedAt = optLongOrNull(obj, "deletedAt"),
                    updatedAt = obj.optLong("updatedAt", System.currentTimeMillis()),
                    hlc = obj.optLong("hlc", 0L),
                ),
            )
        }
    }
    return shifts
}

internal fun readReturnTransactions(root: JSONObject): MutableList<ReturnTransaction> {
    val returnTransactions = mutableListOf<ReturnTransaction>()
    val returnTransactionsArr = root.optJSONArray("returnTransactions")
    if (returnTransactionsArr != null) {
        for (i in 0 until returnTransactionsArr.length()) {
            val obj = returnTransactionsArr.getJSONObject(i)
            val totalRefund = optMoney(obj, "totalRefundAmount")
            // الملف بلا الحقل = مرتجع بلا دين ملغي (الافتراضي)؛ قيمة خارج [0, المرتجع] دليل تلف فيُرفض الملف
            val settled = optMoney(obj, "settledAmount", default = totalRefund)
            require(settled in 0L..totalRefund) { "return_settled_out_of_range:${obj.optString("returnNumber")}" }
            returnTransactions.add(
                ReturnTransaction(
                    id = obj.optLong("id", 0),
                    returnNumber = numberOr(obj, "returnNumber", "RET"),
                    orderId = obj.optLong("orderId", 0),
                    orderNumber = obj.optString("orderNumber", "ORD-000"),
                    customerName = obj.optString("customerName", "عميل نقدي عام"),
                    totalRefundAmount = totalRefund,
                    settledAmount = settled,
                    reason = obj.optString("reason", "طلب العميل"),
                    refundMethod = obj.optString("refundMethod", "نقدي"),
                    restockedToInventory = obj.optBoolean("restockedToInventory", true),
                    createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                    deviceId = optDeviceId(obj),
                    seq = optSeq(obj),
                    shiftId = optLongOrNull(obj, "shiftId"),
                    userId = optLongOrNull(obj, "userId"),
                    branchId = optStringOrNull(obj, "branchId"),
                    uuid = optUuid(obj),
                    deletedAt = optLongOrNull(obj, "deletedAt"),
                ),
            )
        }
    }
    return returnTransactions
}

internal fun readReturnItems(root: JSONObject): MutableList<ReturnItem> {
    val returnItems = mutableListOf<ReturnItem>()
    val returnItemsArr = root.optJSONArray("returnItems")
    if (returnItemsArr != null) {
        for (i in 0 until returnItemsArr.length()) {
            val obj = returnItemsArr.getJSONObject(i)
            returnItems.add(
                ReturnItem(
                    id = obj.optLong("id", 0),
                    returnTransactionId = obj.optLong("returnTransactionId", 0),
                    productId = obj.optLong("productId", 0),
                    productName = obj.optString("productName", ""),
                    quantityReturned = optQty(obj, "quantityReturned"),
                    unitPrice = optMoney(obj, "unitPrice"),
                    refundSubtotal = optMoney(obj, "refundSubtotal"),
                    orderItemId = if (obj.isNull("orderItemId")) null else obj.optLong("orderItemId"),
                    variantId = if (obj.isNull("variantId")) null else obj.optLong("variantId"),
                    variantName = obj.optString("variantName", ""),
                    addonsText = obj.optString("addonsText", ""),
                    uuid = optUuid(obj),
                    deletedAt = optLongOrNull(obj, "deletedAt"),
                    refundTaxAmount = optMoney(obj, "refundTaxAmount"),
                    taxKind = obj.optString("taxKind", ""),
                    taxValue = obj.optLong("taxValue", 0L),
                    taxName = obj.optString("taxName", ""),
                ),
            )
        }
    }
    return returnItems
}
