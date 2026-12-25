package com.moamen.pos.data.repository

import com.moamen.pos.data.OrderPaymentSplit
import com.moamen.pos.data.RefundCalculator
import com.moamen.pos.data.ReturnSettlement
import com.moamen.pos.data.dao.PosDao
import com.moamen.pos.data.model.CartItem
import com.moamen.pos.data.model.DiscountType
import com.moamen.pos.data.model.GapPlanTables
import com.moamen.pos.data.model.Order
import com.moamen.pos.data.model.OrderItem
import com.moamen.pos.data.model.OrderStatus
import com.moamen.pos.data.model.OrderType
import com.moamen.pos.data.model.PaymentMethod
import com.moamen.pos.data.model.ReturnItem
import com.moamen.pos.data.model.ReturnTransaction
import com.moamen.pos.data.model.TableNumbers
import com.moamen.pos.data.refundableTotal
import com.moamen.pos.domain.payments.CustomPayment
import com.moamen.pos.domain.pricing.CartPricing
import com.moamen.pos.domain.pricing.TaxCatalog
import com.moamen.pos.domain.pricing.TaxContext
import com.moamen.pos.util.BackupHelper

// عمليات PosRepository الثقيلة (البيع والمرتجع والنسخ الاحتياطي) مقتطعة دون تغيير سلوك.
private const val DISCOUNT_TYPE_NONE = DiscountType.NONE
private const val DISCOUNT_TYPE_FIXED = DiscountType.FIXED
private const val DISCOUNT_TYPE_PERCENTAGE = DiscountType.PERCENTAGE
private val VALID_ORDER_DISCOUNT_TYPES =
    setOf(
        DISCOUNT_TYPE_NONE,
        DISCOUNT_TYPE_FIXED,
        DISCOUNT_TYPE_PERCENTAGE,
    )

internal suspend fun runCheckout(
    dao: PosDao,
    cartItems: List<CartItem>,
    taxRate: Double,
    paymentMethod: String,
    customerId: Long?,
    shiftId: Long?,
    customerName: String,
    customerPhone: String,
    customerAddress: String,
    orderType: String,
    deliveryFee: Long,
    orderDiscountType: String,
    orderDiscountValue: Double,
    pointsRedeemed: Int,
    cashPaid: Long,
    cardPaid: Long,
    qrPaid: Long,
    creditAmount: Long,
    requireShift: Boolean,
    allowNegativeStock: Boolean,
    enableAutoBomDeduction: Boolean,
    blockExpiredSales: Boolean,
    userId: Long?,
    replaceOrderId: Long?,
    enableLoyaltyPoints: Boolean,
    tableNumber: String?,
    prepSecondsOverride: Int?,
    taxContext: TaxContext? = null,
    taxExemptReason: String = "",
    customPayments: List<CustomPayment> = emptyList(),
): Long {
    if (cartItems.isEmpty()) return -1L
    if (!taxRate.isFinite() || taxRate !in 0.0..1.0 ||
        deliveryFee < 0L ||
        !orderDiscountValue.isFinite() || orderDiscountValue < 0.0 ||
        orderDiscountType !in VALID_ORDER_DISCOUNT_TYPES ||
        (orderDiscountType == DiscountType.PERCENTAGE && orderDiscountValue > 100.0) ||
        cashPaid < 0L || cardPaid < 0L || qrPaid < 0L || creditAmount < 0L ||
        cartItems.any { item ->
            item.quantity <= 0L || item.product.price < 0L ||
                !item.itemDiscountValue.isFinite() || item.itemDiscountValue < 0.0 ||
                item.itemDiscountType !in VALID_ORDER_DISCOUNT_TYPES ||
                (item.itemDiscountType == DiscountType.PERCENTAGE && item.itemDiscountValue > 100.0)
        }
    ) {
        return -1L
    }

    // مصدر الحساب الوحيد: CartPricing. بلا سياق صريح تُحسب نسبة عامة واحدة (السلوك القديم بالقرش).
    val context = taxContext ?: TaxContext(TaxCatalog.singleRate(taxRate * 100.0))
    val taxExempt = context.exempt && context.enabled
    // الإعفاء الضريبي يحتاج سبباً مكتوباً (يُحفظ في سجل التدقيق داخل المعاملة)
    if (taxExempt && taxExemptReason.isBlank()) return -1L
    val finalDeliveryFee = if (orderType == OrderType.DELIVERY) deliveryFee.coerceAtLeast(0L) else 0L
    val totals = CartPricing.price(cartItems, orderDiscountType, orderDiscountValue, finalDeliveryFee, context.copy(exempt = taxExempt))
    val orderDiscountAmount = totals.orderDiscount
    val tax = totals.taxAmount
    val total = totals.total

    if (total != (cashPaid + cardPaid + qrPaid + creditAmount)) return -1L
    // الآجل يحتاج عميلاً مسجلاً (فرض على مستوى المستودع لا الواجهة فقط)
    if (creditAmount > 0L && (customerId == null || customerId <= 0L)) return -1L

    val resolvedShiftId = shiftId ?: dao.getActiveShiftSync()?.id
    if (requireShift && (resolvedShiftId == null || resolvedShiftId <= 0L)) {
        return -1L
    }
    // رقم الفاتورة وdeviceId وseq تُسند داخل معاملة الحفظ (NumberingDao.nextNumber) فتُتجاهل القيمة هنا.
    // لا نولّده في المستودع: التوليد خارج المعاملة هو ما كان يسمح بالتكرار (التاريخ + رقم عشوائي).
    val order =
        Order(
            orderNumber = "",
            customerId = customerId,
            shiftId = resolvedShiftId,
            totalAmount = total,
            taxAmount = tax,
            totalFoodCost = 0L,
            status = OrderStatus.COMPLETED,
            // طريقة الدفع المحفوظة تُشتق من الأجزاء الفعلية لا من بطاقة الكاشير
            paymentMethod =
                OrderPaymentSplit.deriveMethod(
                    cashPaid,
                    cardPaid,
                    qrPaid,
                    creditAmount,
                    PaymentMethod.normalize(paymentMethod),
                ),
            customerName = customerName.ifBlank { "عميل نقدي عام" },
            customerPhone = customerPhone,
            customerAddress = customerAddress,
            orderType = orderType,
            deliveryFee = finalDeliveryFee,
            discountAmount = orderDiscountAmount,
            discountType = orderDiscountType,
            discountValue = orderDiscountValue,
            createdAt = System.currentTimeMillis(),
            userId = userId,
            cashPaid = cashPaid,
            cardPaid = cardPaid,
            qrPaid = qrPaid,
            creditAmount = creditAmount,
            // الطاولة للصالة بس (السفري والدليفري بيعرضوا الاسم أو رقم الفاتورة)
            tableNumber = if (orderType == OrderType.DINE_IN) TableNumbers.normalize(tableNumber) else null,
            prepSecondsOverride = prepSecondsOverride?.takeIf { it > 0 },
            taxExempt = taxExempt,
            roundingAdjustment = totals.roundingAdjustment,
        )
    val taxLines = totals.invoice.lines

    return try {
        if (replaceOrderId == null) {
            dao.executeCheckoutTransaction(
                order = order,
                cartItems = cartItems,
                pointsRedeemed = pointsRedeemed,
                allowNegativeStock = allowNegativeStock,
                enableAutoBomDeduction = enableAutoBomDeduction,
                blockExpiredSales = blockExpiredSales,
                enableLoyaltyPoints = enableLoyaltyPoints,
                taxLines = taxLines,
                taxExemptReason = taxExemptReason,
                customPayments = customPayments,
            )
        } else {
            dao.executeReplaceOrderCheckoutTransaction(
                oldOrderId = replaceOrderId,
                newOrder = order,
                cartItems = cartItems,
                pointsRedeemed = pointsRedeemed,
                allowNegativeStock = allowNegativeStock,
                enableAutoBomDeduction = enableAutoBomDeduction,
                blockExpiredSales = blockExpiredSales,
                enableLoyaltyPoints = enableLoyaltyPoints,
                userId = userId,
                taxLines = taxLines,
                taxExemptReason = taxExemptReason,
                customPayments = customPayments,
            )
        }
    } catch (e: IllegalStateException) {
        -1L
    }
}

private fun isValidReturnRequest(
    requested: Map<Long, Long>,
    orderItemsById: Map<Long, OrderItem>,
): Boolean =
    requested.all { (itemId, quantity) ->
        val item = orderItemsById[itemId]
        item != null && quantity > 0L && quantity <= item.quantity
    }

/** المرتجع سابقاً لكل بند: أساس الفرق التراكمي في استرداد بنود لقطة الضريبة. */
private suspend fun loadReturnedQuantities(
    dao: PosDao,
    previousReturnIds: List<Long>,
): Map<Long, Long> =
    if (previousReturnIds.isEmpty()) {
        emptyMap()
    } else {
        dao
            .getReturnItemsForReturnIdsSync(previousReturnIds)
            .mapNotNull { row -> row.orderItemId?.let { it to row.quantityReturned } }
            .groupBy({ it.first }, { it.second })
            .mapValues { (_, quantities) -> quantities.sum() }
    }

private fun buildReturnItems(
    order: Order,
    orderItems: List<OrderItem>,
    requested: Map<Long, Long>,
    alreadyReturned: Map<Long, Long>,
    maxRefund: Long,
): List<ReturnItem> {
    val orderItemsById = orderItems.associateBy { it.id }
    var refundLeft = maxRefund
    return requested.map { (itemId, qtyToReturn) ->
        val orderItem = orderItemsById.getValue(itemId)
        val calculated = RefundCalculator.calculate(order, orderItems, mapOf(itemId to qtyToReturn), alreadyReturned)
        val subtotal = if (order.roundingAdjustment < 0L) minOf(calculated, refundLeft) else calculated
        refundLeft -= subtotal
        ReturnItem(
            returnTransactionId = 0L,
            productId = orderItem.productId,
            productName = orderItem.productName,
            quantityReturned = qtyToReturn,
            unitPrice = if (qtyToReturn > 0L) (subtotal * 1000L) / qtyToReturn else orderItem.unitPrice,
            refundSubtotal = subtotal,
            orderItemId = orderItem.id,
            variantId = orderItem.variantId,
            variantName = orderItem.variantName,
            addonsText = orderItem.addonsText,
            refundTaxAmount =
                RefundCalculator.refundTax(order, orderItem, qtyToReturn, subtotal, alreadyReturned).coerceAtMost(subtotal),
            taxKind = orderItem.taxKind,
            taxValue = orderItem.taxValue,
            taxName = orderItem.taxName,
        )
    }
}

internal suspend fun runProcessReturn(
    dao: PosDao,
    order: Order,
    itemsToReturn: List<Pair<OrderItem, Long>>,
    reason: String,
    refundMethod: String,
    shouldRestock: Boolean,
    shiftId: Long?,
    userId: Long?,
): Long {
    if (itemsToReturn.isEmpty()) return -1L

    val orderItems = dao.getOrderItemsForOrderSync(order.id)
    val orderItemsById = orderItems.associateBy { it.id }
    val requestedQuantities =
        itemsToReturn
            .groupBy { it.first.id }
            .mapValues { (_, items) -> items.sumOf { it.second } }
    if (!isValidReturnRequest(requestedQuantities, orderItemsById)) return -1L

    val previousReturns = dao.getReturnTransactionsForOrderSync(order.id)
    val alreadyReturned = loadReturnedQuantities(dao, previousReturns.map { it.id })
    // التقريب لأسفل: مجموع الأصناف قد يزيد قرشاً على المدفوع فلا يُرد أكثر منه
    val refundLeft = (order.refundableTotal - previousReturns.sumOf { it.totalRefundAmount }).coerceAtLeast(0L)
    val returnItems = buildReturnItems(order, orderItems, requestedQuantities, alreadyReturned, refundLeft)

    val totalRefundAmount = returnItems.sumOf { it.refundSubtotal }
    if (totalRefundAmount < 0L || totalRefundAmount > order.totalAmount) {
        return -1L
    }

    // المرتجع يخص الوردية التي خرج منها النقد (المفتوحة الآن)، لا وردية البيع
    val openShiftId = dao.getActiveShiftSync()?.id
    val cashWithoutShift =
        shiftId == null && openShiftId == null && order.shiftId != null && ReturnSettlement.isCashRefund(refundMethod)
    if (cashWithoutShift) return -1L
    val effectiveShiftId = shiftId ?: openShiftId ?: order.shiftId
    val returnTx =
        ReturnTransaction(
            // يُسنده DAO داخل معاملة المرتجع (قيمة مؤقتة تُتجاهل)
            returnNumber = "",
            orderId = order.id,
            orderNumber = order.orderNumber,
            customerName = order.customerName,
            totalRefundAmount = totalRefundAmount,
            reason = reason,
            refundMethod = refundMethod,
            restockedToInventory = shouldRestock,
            createdAt = System.currentTimeMillis(),
            shiftId = effectiveShiftId,
            userId = userId,
        )

    return try {
        dao.executeReturnTransaction(
            returnTx = returnTx,
            itemsToReturn = returnItems,
            shouldRestockBOM = shouldRestock,
        )
    } catch (e: IllegalStateException) {
        -1L
    }
}

internal suspend fun buildFullBackupData(dao: PosDao): BackupHelper.FullBackupData =
    BackupHelper.FullBackupData(
        version = BackupHelper.FORMAT_VERSION,
        appName = "Mo'men POS",
        timestamp = System.currentTimeMillis(),
        stockItems = dao.getAllIngredientsSync(),
        stockMovements = dao.getAllStockMovementsSync(),
        stockBatches = dao.getAllStockBatchesSync(),
        categories = dao.getAllCategoriesSync(),
        products = dao.getAllProductsSync(),
        recipes = dao.getAllRecipesSync(),
        orders = dao.getAllOrdersSync(),
        orderItems = dao.getAllOrderItemsSync(),
        expenses = dao.getAllExpensesSync(),
        cashTransactions = dao.getAllCashTransactionsSync(),
        customers = dao.getAllCustomersSync(),
        suppliers = dao.getAllSuppliersSync(),
        purchaseInvoices = dao.getAllPurchaseInvoicesSync(),
        purchaseItems = dao.getAllPurchaseItemsSync(),
        returnTransactions = dao.getAllReturnTransactionsSync(),
        returnItems = dao.getAllReturnItemsSync(),
        shifts = dao.getAllShiftsSync(),
        users = dao.getAllUsersSync(),
        heldInvoices = dao.getAllHeldInvoicesSync(),
        heldInvoiceItems = dao.getAllHeldInvoiceItemsSync(),
        orderItemIngredients = dao.getAllOrderItemIngredientsSync(),
        productAddons = dao.getAllProductAddonsSync(),
        productAttributes = dao.getProductAttributes(),
        productAttributeValues = dao.getAllProductAttributeValuesSync(),
        productVariants = dao.getAllProductVariantsSync(),
        variantAttributeValues = dao.getAllVariantAttributeValuesSync(),
        variantRecipes = dao.getAllVariantRecipesSync(),
        customerPayments = dao.getAllCustomerPaymentsSync(),
        customerPhones = dao.getAllCustomerPhonesSync(),
        customerAddresses = dao.getAllCustomerAddressesSync(),
        taxRates = dao.getAllTaxRatesSync(),
        purchaseReturnTransactions = dao.getAllPurchaseReturnsSync(),
        purchaseReturnItems = dao.getAllPurchaseReturnItemsSync(),
        auditLogs = dao.getAllAuditLogSync(),
        stockCounts = dao.getAllStockCountsSync(),
        stockCountLines = dao.getAllStockCountLinesSync(),
        gapPlan =
            GapPlanTables(
                promotions = dao.getAllPromotionsSync(),
                promotionItems = dao.getAllPromotionItemsSync(),
                customerDiscounts = dao.getAllCustomerDiscountsSync(),
                priceLists = dao.getAllPriceListsSync(),
                priceListItems = dao.getAllPriceListItemsSync(),
                paymentTypes = dao.getAllPaymentTypesSync(),
                orderPayments = dao.getAllOrderPaymentsSync(),
                customerPaymentAllocations = dao.getAllCustomerPaymentAllocationsSync(),
                customerGroups = dao.getAllCustomerGroupsSync(),
                loyaltyTiers = dao.getAllLoyaltyTiersSync(),
                tableClaims = dao.getAllTableClaimsSync(),
            ),
        productBarcodes = dao.getAllProductBarcodesSync(),
        unitConversions = dao.getAllUnitConversionsSync(),
    )

internal suspend fun applyFullRestore(
    dao: PosDao,
    backupData: BackupHelper.FullBackupData,
) {
    dao.restoreFullDatabase(
        ingredients = backupData.ingredients,
        products = backupData.products,
        recipes = backupData.recipes,
        orders = backupData.orders,
        orderItems = backupData.orderItems,
        expenses = backupData.expenses,
        cashTransactions = backupData.cashTransactions,
        customers = backupData.customers,
        suppliers = backupData.suppliers,
        purchaseInvoices = backupData.purchaseInvoices,
        purchaseItems = backupData.purchaseItems,
        returnTransactions = backupData.returnTransactions,
        returnItems = backupData.returnItems,
        shifts = backupData.shifts,
        users = backupData.users,
        heldInvoices = backupData.heldInvoices,
        heldInvoiceItems = backupData.heldInvoiceItems,
        orderItemIngredients = backupData.orderItemIngredients,
        productAddons = backupData.productAddons,
        productAttributes = backupData.productAttributes,
        productAttributeValues = backupData.productAttributeValues,
        productVariants = backupData.productVariants,
        variantAttributeValues = backupData.variantAttributeValues,
        variantRecipes = backupData.variantRecipes,
        stockMovements = backupData.stockMovements,
        stockBatches = backupData.stockBatches,
        categories = backupData.categories,
        unitConversions = backupData.unitConversions,
        taxRates = backupData.taxRates,
        customerPayments = backupData.customerPayments,
        customerPhones = backupData.customerPhones,
        customerAddresses = backupData.customerAddresses,
        purchaseReturnTransactions = backupData.purchaseReturnTransactions,
        purchaseReturnItems = backupData.purchaseReturnItems,
        auditLogs = backupData.auditLogs,
        stockCounts = backupData.stockCounts,
        stockCountLines = backupData.stockCountLines,
        gapPlan = backupData.gapPlan,
        productBarcodes = backupData.productBarcodes,
        restoreExtendedData = true,
    )
}
