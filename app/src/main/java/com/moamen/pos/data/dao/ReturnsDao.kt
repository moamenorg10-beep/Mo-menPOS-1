package com.moamen.pos.data.dao

import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.moamen.pos.data.RefundCalculator
import com.moamen.pos.data.ReturnSettlement
import com.moamen.pos.data.model.AuditAction
import com.moamen.pos.data.model.AuditEntity
import com.moamen.pos.data.model.CashCategory
import com.moamen.pos.data.model.CashTransaction
import com.moamen.pos.data.model.CashTxType
import com.moamen.pos.data.model.DocType
import com.moamen.pos.data.model.OrderStatus
import com.moamen.pos.data.model.ReturnItem
import com.moamen.pos.data.model.ReturnTransaction
import com.moamen.pos.data.refundableTotal
import kotlinx.coroutines.flow.Flow

/** المرتجعات. جزء من PosDao (خطة التقسيم، المرحلة 3.1). */
interface ReturnsDao : OrderDao {
    // --- Returns & Refunds ---
    @Query("SELECT * FROM return_transactions ORDER BY createdAt DESC")
    fun getAllReturnTransactions(): Flow<List<ReturnTransaction>>

    @Query("SELECT * FROM return_transactions ORDER BY createdAt DESC")
    suspend fun getAllReturnTransactionsSync(): List<ReturnTransaction>

    @Query("SELECT * FROM return_transactions WHERE id = :returnId")
    suspend fun getReturnTransactionById(returnId: Long): ReturnTransaction?

    @Query("SELECT * FROM return_transactions WHERE orderId = :orderId ORDER BY createdAt DESC")
    suspend fun getReturnTransactionsForOrderSync(orderId: Long): List<ReturnTransaction>

    @Query("SELECT * FROM return_items WHERE returnTransactionId IN (:returnIds)")
    suspend fun getReturnItemsForReturnIdsSync(returnIds: List<Long>): List<ReturnItem>

    @Query("SELECT * FROM return_items WHERE returnTransactionId = :returnId")
    suspend fun getReturnItemsForReturnSync(returnId: Long): List<ReturnItem>

    @Query("SELECT * FROM return_items")
    suspend fun getAllReturnItemsSync(): List<ReturnItem>

    // ABORT (لا REPLACE): انظر OrderDao.insertOrder.
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertReturnTransaction(tx: ReturnTransaction): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReturnItems(items: List<ReturnItem>)

    @Query("DELETE FROM return_transactions")
    suspend fun deleteAllReturnTransactions()

    @Query("DELETE FROM return_items")
    suspend fun deleteAllReturnItems()

    /**
     * Atomic Return / Refund execution
     */
    @Transaction
    suspend fun executeReturnTransaction(
        returnTx: ReturnTransaction,
        itemsToReturn: List<ReturnItem>,
        shouldRestockBOM: Boolean,
    ): Long {
        val order = getOrderById(returnTx.orderId) ?: return -1L
        if (order.status != OrderStatus.COMPLETED && order.status != OrderStatus.PARTIALLY_REFUNDED) return -1L

        val orderItems = getOrderItemsForOrderSync(returnTx.orderId)
        if (orderItems.isEmpty() || itemsToReturn.isEmpty()) return -1L
        val orderItemsById = orderItems.associateBy { it.id }
        // رصيد العميل يحتاج عميلاً مسجلاً وإلا ضاع المبلغ
        if (ReturnSettlement.isCustomerCreditRefund(returnTx.refundMethod) && (order.customerId ?: 0L) <= 0L) return -1L

        val previousReturns = getReturnTransactionsForOrderSync(returnTx.orderId)
        val previousReturnIds = previousReturns.map { it.id }
        val previousItems = if (previousReturnIds.isNotEmpty()) getReturnItemsForReturnIdsSync(previousReturnIds) else emptyList()
        val soldByProduct = orderItems.groupBy { it.productId }.mapValues { (_, rows) -> rows.sumOf { it.quantity } }
        val returnedByProduct =
            previousItems
                .groupBy { it.productId }
                .mapValues { (_, rows) -> rows.sumOf { it.quantityReturned } }
        val requestedByProduct =
            itemsToReturn
                .groupBy { it.productId }
                .mapValues { (_, rows) -> rows.sumOf { it.quantityReturned } }
        val exactReturnsByOrderItem =
            previousItems
                .mapNotNull { item -> item.orderItemId?.let { orderItemId -> orderItemId to item } }
                .groupBy({ it.first }, { it.second })
                .mapValues { (_, rows) -> rows.sumOf { it.quantityReturned } }
        val legacyReturnsByProduct =
            previousItems
                .filter { it.orderItemId == null }
                .groupBy { it.productId }
                .mapValues { (_, rows) -> rows.sumOf { it.quantityReturned } }
        val legacyReturnsByOrderItem = mutableMapOf<Long, Long>()
        for ((productId, legacyQuantity) in legacyReturnsByProduct) {
            var remainingLegacyQuantity = legacyQuantity
            for (orderItem in orderItems.filter { it.productId == productId }.sortedBy { it.id }) {
                val availableQuantity =
                    (orderItem.quantity - (exactReturnsByOrderItem[orderItem.id] ?: 0L))
                        .coerceAtLeast(0L)
                val allocatedQuantity = minOf(remainingLegacyQuantity, availableQuantity)
                if (allocatedQuantity > 0L) legacyReturnsByOrderItem[orderItem.id] = allocatedQuantity
                remainingLegacyQuantity -= allocatedQuantity
            }
        }
        val requestedByOrderItem =
            itemsToReturn
                .mapNotNull { item -> item.orderItemId?.let { it to item } }
                .groupBy({ it.first }, { it.second })
                .mapValues { (_, rows) -> rows.sumOf { it.quantityReturned } }

        if (itemsToReturn.any {
                it.orderItemId == null || it.quantityReturned <= 0L ||
                    it.refundSubtotal < 0L ||
                    orderItemsById[it.orderItemId]?.productId != it.productId
            }
        ) {
            return -1L
        }
        if (requestedByProduct.any { (productId, quantity) ->
                val sold = soldByProduct[productId] ?: return@any true
                quantity > sold - (returnedByProduct[productId] ?: 0L)
            }
        ) {
            return -1L
        }
        if (requestedByOrderItem.any { (orderItemId, quantity) ->
                val orderItem = orderItemsById[orderItemId] ?: return@any true
                val alreadyReturned =
                    (exactReturnsByOrderItem[orderItemId] ?: 0L) +
                        (legacyReturnsByOrderItem[orderItemId] ?: 0L)
                quantity > orderItem.quantity - alreadyReturned
            }
        ) {
            return -1L
        }

        val previousRefundAmount = previousReturns.sumOf { it.totalRefundAmount }
        val remainingRefundAmount = (order.totalAmount - previousRefundAmount).coerceAtLeast(0L)
        if (returnTx.totalRefundAmount < 0L ||
            returnTx.totalRefundAmount > remainingRefundAmount ||
            itemsToReturn.sumOf { it.refundSubtotal } != returnTx.totalRefundAmount
        ) {
            return -1L
        }

        // تسوية المرتجع (المرحلة 7-د): الجزء الآجل من الفاتورة لم يُدفع، فالدين الملغي فيه لا يُرد كفلوس.
        // الاسترداد الفعلي = المرتجع − الدين الملغي، ويُحسب قبل أي كتابة كي يُرفض المرتجع كله عند عدم الاتساق.
        val creditCustomerId = order.customerId?.takeIf { order.creditAmount > 0L && it > 0L }
        if (creditCustomerId != null && getCustomerById(creditCustomerId) == null) return -1L
        val creditReversal =
            if (creditCustomerId != null) {
                ReturnSettlement.creditReversal(
                    creditAmount = order.creditAmount,
                    totalAmount = order.refundableTotal,
                    previouslyRefunded = previousRefundAmount,
                    refundNow = returnTx.totalRefundAmount,
                )
            } else {
                0L
            }
        val settledAmount = ReturnSettlement.settledAmount(returnTx.totalRefundAmount, creditReversal)
        if (settledAmount < 0L || settledAmount > returnTx.totalRefundAmount) return -1L

        // الترقيم: رقم المرتجع وdeviceId وseq تُسند هنا داخل نفس المعاملة (قيمة returnTx.returnNumber تُتجاهل).
        val issued = nextNumber(DocType.RETURN)
        val numberedTx =
            returnTx.copy(
                returnNumber = issued.number,
                deviceId = issued.deviceId,
                seq = issued.seq,
                branchId = issued.branchId,
                settledAmount = settledAmount,
            )
        val returnId = insertReturnTransaction(numberedTx)
        val populatedItems = itemsToReturn.map { it.copy(returnTransactionId = returnId) }
        insertReturnItems(populatedItems)

        // Restock inventory if restock is enabled
        if (shouldRestockBOM) {
            val snapshotsByItem =
                getOrderItemIngredientsForOrder(returnTx.orderId)
                    .groupBy { it.orderItemId }
            for (item in populatedItems) {
                val orderItemId = checkNotNull(item.orderItemId) { "return_order_item_missing" }
                val orderItem = orderItemsById.getValue(orderItemId)
                val lines = snapshotsByItem[orderItem.id].orEmpty()
                for (line in lines) {
                    val restockQty = (line.quantityPerUnit * item.quantityReturned) / 1000L
                    check(
                        restockToStock(line.stockItemId, restockQty, "RETURN", "RETURN", returnId, returnTx.orderId),
                    ) { "restock_failed:${line.stockItemId}" }
                }
            }
        }

        // النقد يخرج من الدرج بالمبلغ الفعلي فقط (settledAmount)، والدين الملغي لا يخرج منه شيء.
        // لا تُكتب حركة صفرية: فاتورة آجل بالكامل مرتجعها نقداً لا يوجد فيه نقد يُرد.
        if (ReturnSettlement.isCashRefund(returnTx.refundMethod)) {
            if (settledAmount > 0L) {
                insertCashTransaction(
                    CashTransaction(
                        type = CashTxType.OUT,
                        amount = settledAmount,
                        reason = "استرداد مرتجع مبيعات #${numberedTx.returnNumber} لفاتورة #${numberedTx.orderNumber}",
                        timestamp = returnTx.createdAt,
                        category = CashCategory.RETURN,
                        refId = returnId,
                        shiftId = returnTx.shiftId,
                        userId = returnTx.userId,
                    ),
                )
            }
        } else if (ReturnSettlement.isCustomerCreditRefund(returnTx.refundMethod)) {
            if (settledAmount > 0L) {
                order.customerId?.let { customerId ->
                    // الرصيد موقَّع: موجب = عليه (دين)، سالب = له. الاسترداد على حساب العميل يزيد ما له (ينقص الرصيد).
                    updateCustomerCreditBalance(customerId, -settledAmount)
                }
            }
        }

        // Revert customer loyalty points proportionally (10 EGP = 1000 Qirsh = 1 point)
        // يُعكس من لقطة order.pointsEarned (لا من إعادة الحساب) بفرق تراكمي كي لا يتراكم خطأ التقريب.
        // النقاط المستبدلة لا تُرد في المرتجع الجزئي؛ تُرد فقط عند إلغاء الفاتورة كاملة.
        if (order.customerId != null && order.customerId > 0 && order.pointsEarned > 0) {
            val customer = getCustomerById(order.customerId)
            if (customer != null) {
                val earnedBasis = (order.totalAmount - order.roundingAdjustment - order.taxAmount - order.deliveryFee).coerceAtLeast(0L)
                if (earnedBasis > 0L) {
                    val reversedBefore =
                        (
                            order.pointsEarned.toLong() *
                                RefundCalculator.calculateRefundAmountExcludingTax(order, previousRefundAmount) / earnedBasis
                        ).coerceIn(0L, order.pointsEarned.toLong())
                    val reversedAfter =
                        (
                            order.pointsEarned.toLong() *
                                RefundCalculator.calculateRefundAmountExcludingTax(
                                    order,
                                    previousRefundAmount + returnTx.totalRefundAmount,
                                ) /
                                earnedBasis
                        ).coerceIn(0L, order.pointsEarned.toLong())
                    val toReverse = (reversedAfter - reversedBefore).coerceAtLeast(0L).toInt()
                    updateCustomer(customer.copy(points = (customer.points - toReverse).coerceAtLeast(0)))
                }
            }
        }

        // B2: عكس الدين الآجل الملغي (المحسوب تناسبياً أعلاه). الرصيد موقَّع فلا حدّ أدنى: لو سدّد العميل جزءاً
        // من دينه ثم أُرجعت الفاتورة صار الفائض له (رصيد سالب) بدل أن يضيع بالقص عند الصفر.
        // القراءة تأتي بعد تحديث رصيد الاسترداد على الحساب أعلاه، فلا تُفقد أي كتابة سابقة.
        if (creditCustomerId != null && creditReversal > 0L) {
            getCustomerById(creditCustomerId)?.let { creditCustomer ->
                updateCustomer(
                    creditCustomer.copy(creditBalance = creditCustomer.creditBalance - creditReversal),
                )
            }
        }

        // Update original order status
        if (orderItems.all { orderItem ->
                val returned =
                    (exactReturnsByOrderItem[orderItem.id] ?: 0L) +
                        (legacyReturnsByOrderItem[orderItem.id] ?: 0L) +
                        (requestedByOrderItem[orderItem.id] ?: 0L)
                returned >= orderItem.quantity
            }
        ) {
            updateOrderStatus(returnTx.orderId, OrderStatus.REFUNDED)
        } else {
            updateOrderStatus(returnTx.orderId, OrderStatus.PARTIALLY_REFUNDED)
        }

        logAudit(
            action = AuditAction.SALE_RETURN,
            entityType = AuditEntity.RETURN,
            entityId = returnId,
            userId = returnTx.userId,
            after = "${returnTx.totalRefundAmount}",
            details =
                "مرتجع ${numberedTx.returnNumber} لفاتورة #${numberedTx.orderNumber} - ${returnTx.refundMethod}" +
                    " - مسترد فعلياً: $settledAmount من ${returnTx.totalRefundAmount}",
            shiftId = returnTx.shiftId,
        )
        return returnId
    }

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertReturnTransactions(transactions: List<ReturnTransaction>): List<Long>
}
