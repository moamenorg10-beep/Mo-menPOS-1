package com.moamen.pos.data.dao

import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.moamen.pos.data.StockAvailability
import com.moamen.pos.data.model.AuditAction
import com.moamen.pos.data.model.AuditEntity
import com.moamen.pos.data.model.CartItem
import com.moamen.pos.data.model.CashCategory
import com.moamen.pos.data.model.CashTransaction
import com.moamen.pos.data.model.CashTxType
import com.moamen.pos.data.model.DiscountType
import com.moamen.pos.data.model.DocType
import com.moamen.pos.data.model.Order
import com.moamen.pos.data.model.OrderItem
import com.moamen.pos.data.model.OrderItemIngredient
import com.moamen.pos.data.model.OrderStatus
import com.moamen.pos.data.model.VariantStockMode
import com.moamen.pos.data.paymentSplit
import com.moamen.pos.domain.payments.CustomPayment
import com.moamen.pos.domain.pricing.TaxLineResult
import com.moamen.pos.util.AppDateFormatter
import com.moamen.pos.util.Money
import kotlinx.coroutines.flow.Flow

/** الطلبات وبنودها وإتمام البيع والإلغاء. جزء من PosDao (خطة التقسيم، المرحلة 3.1). */
interface OrderDao :
    SaleMoneyDao,
    CustomerDao,
    ProductVariantDao {
    // --- Orders & Order Items ---
    // ABORT (لا REPLACE): مع الفهارس الفريدة على رقم الطلب، REPLACE كان سيحذف طلباً آخر
    // وبنوده (CASCADE) بصمت عند أي تعارض. التكرار يجب أن يفشل بوضوح.
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertOrder(order: Order): Long

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertOrders(orders: List<Order>): List<Long>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrderItems(items: List<OrderItem>): List<Long>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrderItemIngredients(items: List<OrderItemIngredient>)

    @Query("DELETE FROM order_item_ingredients")
    suspend fun deleteAllOrderItemIngredients()

    /** نافذة الطلبات للعرض (المرحلة 4.1): من تاريخ معيّن فصاعداً بدل تحميل كل التاريخ. يستعمل فهرس createdAt. */
    @Query("SELECT * FROM orders WHERE createdAt >= :fromMillis ORDER BY createdAt DESC")
    fun getOrdersFrom(fromMillis: Long): Flow<List<Order>>

    @Query("SELECT COUNT(*) FROM orders")
    fun observeOrdersCount(): Flow<Int>

    /** طلبات متصل: بمعرّف العميل أو بجزء من رقم الهاتف (نفس منطق المطابقة القديم لكن في SQL). */
    @Query(
        "SELECT * FROM orders WHERE (:customerId IS NOT NULL AND customerId = :customerId) " +
            "OR customerPhone LIKE '%' || :phone || '%' ORDER BY createdAt DESC",
    )
    suspend fun getOrdersForCallerSync(
        customerId: Long?,
        phone: String,
    ): List<Order>

    @Query("SELECT * FROM orders ORDER BY createdAt DESC")
    suspend fun getAllOrdersSync(): List<Order>

    @Query("SELECT * FROM orders WHERE id = :orderId")
    suspend fun getOrderById(orderId: Long): Order?

    @Query("SELECT * FROM order_items WHERE orderId = :orderId")
    suspend fun getOrderItemsForOrderSync(orderId: Long): List<OrderItem>

    @Query("SELECT * FROM order_items")
    suspend fun getAllOrderItemsSync(): List<OrderItem>

    @Query("SELECT * FROM order_item_ingredients WHERE orderItemId = :orderItemId")
    suspend fun getOrderItemIngredients(orderItemId: Long): List<OrderItemIngredient>

    @Query(
        "SELECT order_item_ingredients.* FROM order_item_ingredients INNER JOIN order_items ON order_items.id = order_item_ingredients.orderItemId WHERE order_items.orderId = :orderId",
    )
    suspend fun getOrderItemIngredientsForOrder(orderId: Long): List<OrderItemIngredient>

    @Query("SELECT * FROM order_item_ingredients")
    suspend fun getAllOrderItemIngredientsSync(): List<OrderItemIngredient>

    @Query("SELECT * FROM orders WHERE customerId = :customerId ORDER BY createdAt DESC")
    fun getOrdersForCustomer(customerId: Long): Flow<List<Order>>

    @Query("SELECT * FROM orders WHERE customerId = :customerId ORDER BY createdAt DESC")
    suspend fun getOrdersForCustomerSync(customerId: Long): List<Order>

    @Query("DELETE FROM orders")
    suspend fun deleteAllOrders()

    @Query("DELETE FROM order_items")
    suspend fun deleteAllOrderItems()

    @Query("UPDATE orders SET status = :status WHERE id = :orderId")
    suspend fun updateOrderStatus(
        orderId: Long,
        status: String,
    )

    /** يختم الإلغاء: الحالة + متى + من + لماذا (المرحلة 5-أ). يُستدعى من executeCancelOrderTransaction فقط. */
    @Query(
        "UPDATE orders SET status = 'CANCELLED', cancelledAt = :cancelledAt, cancelledBy = :cancelledBy, " +
            "cancelReason = :reason WHERE id = :orderId",
    )
    suspend fun markOrderCancelled(
        orderId: Long,
        cancelledAt: Long,
        cancelledBy: Long?,
        reason: String,
    )

    @Update
    suspend fun updateOrder(order: Order)

    /**
     * Atomic checkout transaction
     */
    @Transaction
    suspend fun executeCheckoutTransaction(
        order: Order,
        cartItems: List<CartItem>,
        pointsRedeemed: Int = 0,
        allowNegativeStock: Boolean = false,
        enableAutoBomDeduction: Boolean = true,
        blockExpiredSales: Boolean = false,
        enableLoyaltyPoints: Boolean = true,
        taxLines: List<TaxLineResult>? = null,
        taxExemptReason: String = "",
        customPayments: List<CustomPayment> = emptyList(),
    ): Long {
        if (cartItems.isEmpty() || order.totalAmount < 0L ||
            order.taxAmount < 0L ||
            order.deliveryFee < 0L ||
            order.discountAmount < 0L ||
            pointsRedeemed < 0
        ) {
            return -1L
        }
        if (cartItems.any { item ->
                item.quantity <= 0L || item.product.price < 0L ||
                    item.itemDiscountAmount < 0L
            }
        ) {
            return -1L
        }

        if (!taxLinesConsistent(taxLines, cartItems.size, order)) return -1L
        if (order.taxExempt && taxExemptReason.isBlank()) return -1L

        val loyaltyCustomer = order.customerId?.takeIf { it > 0L }?.let { getCustomerById(it) }
        // الآجل يحتاج عميلاً مسجلاً (حماية على مستوى المعاملة، لا الواجهة فقط)
        if (order.creditAmount > 0L && loyaltyCustomer == null) return -1L
        // نقاط الولاء معطّلة: لا استبدال هنا، ولا اكتساب لاحقاً
        if (!enableLoyaltyPoints && pointsRedeemed > 0) return -1L
        if (pointsRedeemed > 0) {
            val redemptionValueQirsh = pointsRedeemed * 10L
            val itemsSubtotal = cartItems.sumOf { it.subtotal }
            if (loyaltyCustomer == null || pointsRedeemed > loyaltyCustomer.points ||
                order.discountType != DiscountType.FIXED ||
                Money.fromPounds(order.discountValue) != redemptionValueQirsh ||
                redemptionValueQirsh > itemsSubtotal
            ) {
                return -1L
            }
        }

        // 1) المتطلبات: المنتج + الإضافات (لوحدة واحدة لكل بند)
        fun mergeReq(
            a: Map<Long, Long>,
            b: Map<Long, Long>,
        ): Map<Long, Long> {
            val m = LinkedHashMap<Long, Long>(a)
            for ((k, v) in b) m[k] = (m[k] ?: 0L) + v
            return m
        }
        // أساس كل بند (منتج / متغير) ثم الصنف المرتبط بالمتغير ثم الإضافات
        val baseReq = ArrayList<Map<Long, Long>>(cartItems.size)
        val baseFromRecipe = ArrayList<Boolean>(cartItems.size)
        val variantLinkedReq = ArrayList<Map<Long, Long>>(cartItems.size)
        for (cartItem in cartItems) {
            val variant = cartItem.variant
            if (variant == null) {
                if (cartItem.product.trackingMode in listOf("SIMPLE", "BATCH") && cartItem.product.stockItemId == null) {
                    return -1L
                }
                baseReq += perUnitRequirements(cartItem.product)
                baseFromRecipe += (cartItem.product.trackingMode == "RECIPE")
                variantLinkedReq += emptyMap<Long, Long>()
                continue
            }
            // نعتمد المتغير المحفوظ في القاعدة (لا نسخة السلة) كي لا يُخصم بوصفة قديمة
            val savedVariant = getProductVariant(variant.id) ?: return -1L
            if (!savedVariant.isActive || savedVariant.productId != cartItem.product.id) return -1L
            if (savedVariant.stockMode == VariantStockMode.OWN_ITEM &&
                savedVariant.stockItemId != variant.stockItemId
            ) {
                return -1L
            }
            val variantReq = variantPerUnitRequirements(cartItem.product, savedVariant) ?: return -1L
            baseReq += variantReq.base
            baseFromRecipe += variantReq.baseFromRecipe
            variantLinkedReq += variantReq.linked
        }
        val addonReq: List<Map<Long, Long>> = cartItems.map { it.addonRequirementsPerUnit }
        // للتكلفة: كل المتطلبات بغض النظر عن خصمها
        val costReq: List<Map<Long, Long>> =
            cartItems.indices.map { i ->
                mergeReq(mergeReq(baseReq[i], variantLinkedReq[i]), addonReq[i])
            }
        // للخصم واللقطة: مكونات الرسبي تُستبعد لو enableAutoBomDeduction = false (D1)،
        // أما الصنف المرتبط بالمتغير والإضافات فتُخصم دائماً
        val deductReq: List<Map<Long, Long>> =
            cartItems.indices.map { i ->
                val base = if (baseFromRecipe[i] && !enableAutoBomDeduction) emptyMap<Long, Long>() else baseReq[i]
                mergeReq(mergeReq(base, variantLinkedReq[i]), addonReq[i])
            }

        // 2) تكلفة الوحدة من متوسط تكلفة عناصر المخزون وقت البيع
        val costCache = HashMap<Long, Long>()

        suspend fun costOf(id: Long): Long? = costCache[id] ?: getStockItemById(id)?.costPerUnitMilli?.also { costCache[id] = it }
        val unitCosts = ArrayList<Long>(cartItems.size)
        for (req in costReq) {
            var c = 0L
            for ((id, q) in req) {
                val uCost = costOf(id) ?: return -1L
                c += Money.costForQty(q, uCost)
            }
            if (c < 0L) return -1L
            unitCosts += c
        }

        val required = LinkedHashMap<Long, Long>()
        cartItems.forEachIndexed { i, ci ->
            for ((id, q) in deductReq[i]) {
                val needed = (q * ci.quantity) / 1000L
                required[id] = (required[id] ?: 0L) + needed
            }
        }
        if (required.values.any { it < 0L }) return -1L
        required.entries.removeAll { it.value <= 0L }

        val current = HashMap<Long, Long>()
        for (id in required.keys) current[id] = (getStockItemById(id) ?: return -1L).stockQuantity
        if (!allowNegativeStock && !StockAvailability.canFulfill(current, required)) return -1L

        val today = AppDateFormatter("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date())
        if (blockExpiredSales) {
            for ((id, q) in required) {
                val it = getStockItemById(id) ?: return -1L
                if (it.trackingMode == "BATCH" && q > getUsableBatchQty(id, today)) return -1L
            }
        }

        val totalFoodCost =
            cartItems.indices.sumOf { i ->
                Money.multiplyPriceByQty(unitCosts[i] + cartItems[i].unlinkedAddonsCost, cartItems[i].quantity)
            }

        // لقطة نقاط الولاء على الفاتورة نفسها (تُستخدم لاحقاً لعكسها بدقة عند الإلغاء/المرتجع)
        val earnedPoints =
            if (loyaltyCustomer != null && enableLoyaltyPoints) {
                ((order.totalAmount - order.roundingAdjustment - order.taxAmount - order.deliveryFee).coerceAtLeast(0L) / 1000L)
                    .coerceAtMost(Int.MAX_VALUE.toLong())
                    .toInt()
            } else {
                0
            }
        val redeemedPoints = if (loyaltyCustomer != null) pointsRedeemed else 0
        // الترقيم: رقم الطلب وdeviceId وseq تُسند هنا داخل نفس المعاملة (قيمة order.orderNumber المُمرَّرة تُتجاهل).
        // هذا آخر موضع يمكن أن تُرجع منه الدالة قبل الكتابة، وكل فشل بعده استثناء (check) فيُتراجع العدّاد معه.
        val issued = nextNumber(DocType.ORDER)
        val numberedOrder =
            order.copy(
                orderNumber = issued.number,
                deviceId = issued.deviceId,
                seq = issued.seq,
                branchId = issued.branchId,
                totalFoodCost = totalFoodCost,
                pointsEarned = earnedPoints,
                pointsRedeemed = redeemedPoints,
            )
        val orderId = insertOrder(numberedOrder)
        if (numberedOrder.taxExempt) {
            logAudit(
                action = AuditAction.TAX_EXEMPT,
                entityType = AuditEntity.ORDER,
                entityId = orderId,
                userId = numberedOrder.userId,
                details = taxExemptReason.trim(),
                shiftId = numberedOrder.shiftId,
            )
        }
        val orderItems =
            cartItems.mapIndexed { i, ci ->
                val tax = taxLines?.get(i)
                OrderItem(
                    orderId = orderId,
                    productId = ci.product.id,
                    productName = ci.product.name,
                    quantity = ci.quantity,
                    unitPrice = ci.unitEffectivePrice,
                    unitCostQirsh = unitCosts[i] + ci.unlinkedAddonsCost,
                    discountAmount = ci.itemDiscountAmount,
                    discountType = ci.itemDiscountType,
                    discountValue = ci.itemDiscountValue,
                    itemNote = ci.itemNote,
                    addonsText = ci.addonsStorageText,
                    variantId = ci.variant?.id,
                    variantName = ci.variant?.name.orEmpty(),
                    kitchenBatch = ci.kitchenBatch,
                    kitchenStatus = ci.kitchenStatus,
                    kitchenSentAt = ci.kitchenSentAt,
                    kitchenReadyAt = ci.kitchenReadyAt,
                    kitchenCancelledAt = ci.kitchenCancelledAt,
                ).withTaxSnapshot(tax)
            }
        val orderItemIds = insertOrderItems(orderItems)

        // لقطة = بالظبط اللي هيتخصم (عشان المرتجع والإلغاء يرجّعوا نفس الشيء)
        val snapshots =
            cartItems.indices.flatMap { i ->
                deductReq[i].map { (id, q) ->
                    OrderItemIngredient(orderItemId = orderItemIds[i], stockItemId = id, quantityPerUnit = q)
                }
            }
        if (snapshots.isNotEmpty()) insertOrderItemIngredients(snapshots)
        recordOrderPayments(numberedOrder, orderId, customPayments)

        // 6) الخصم عبر البوابة، وأي فشل = rollback
        for ((id, q) in required) {
            check(
                stockOut(
                    id,
                    q,
                    "SALE",
                    "ORDER",
                    orderId,
                    allowNegativeStock,
                    skipExpiredBefore = if (blockExpiredSales) today else null,
                ),
            ) { "stock_out_failed:$id" }
        }

        val cashPortion = order.paymentSplit().cash
        if (cashPortion > 0L) {
            insertCashTransaction(
                CashTransaction(
                    type = CashTxType.SALE,
                    amount = cashPortion,
                    reason = "فاتورة #${numberedOrder.orderNumber} - مبيعات نقدية",
                    timestamp = order.createdAt,
                    category = CashCategory.SALE,
                    refId = orderId,
                    shiftId = numberedOrder.shiftId,
                    userId = numberedOrder.userId,
                ),
            )
        }

        // Link with Customer loyalty points and order count (10 EGP = 1000 Qirsh = 1 point)
        // الرصيد الآجل يُحدَّث هنا داخل نفس المعاملة (ذرياً) وفي نفس نسخة العميل لتفادي الكتابة فوقه.
        if (loyaltyCustomer != null) {
            val remainingPoints = (loyaltyCustomer.points - pointsRedeemed) + earnedPoints
            updateCustomer(
                loyaltyCustomer.copy(
                    totalOrders = loyaltyCustomer.totalOrders + 1,
                    points = remainingPoints,
                    creditBalance = loyaltyCustomer.creditBalance + order.creditAmount,
                ),
            )
        }

        return orderId
    }

    @Transaction
    suspend fun executeReplaceOrderCheckoutTransaction(
        oldOrderId: Long,
        newOrder: Order,
        cartItems: List<CartItem>,
        pointsRedeemed: Int = 0,
        allowNegativeStock: Boolean = false,
        enableAutoBomDeduction: Boolean = true,
        blockExpiredSales: Boolean = false,
        enableLoyaltyPoints: Boolean = true,
        userId: Long? = null,
        taxLines: List<TaxLineResult>? = null,
        taxExemptReason: String = "",
        customPayments: List<CustomPayment> = emptyList(),
    ): Long {
        if (!executeCancelOrderTransaction(oldOrderId, "تم استبدالها بعد تعديل الفاتورة", userId)) return -1L
        val newOrderId =
            executeCheckoutTransaction(
                order = newOrder,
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
        check(newOrderId > 0L) { "order_edit_checkout_failed" }
        return newOrderId
    }

    /**
     * Atomic cancel order transaction:
     * - Marks order status as 'CANCELLED'
     * - Restocks ingredients based on snapshot
     * - Reverts customer loyalty points and order count
     * - Inserts an OUT cash transaction if order was paid in cash
     */
    @Transaction
    suspend fun executeCancelOrderTransaction(
        orderId: Long,
        reason: String = "إلغاء بناء على طلب العميل",
        cancelledBy: Long? = null,
    ): Boolean {
        val order = getOrderById(orderId) ?: return false
        if (order.status != OrderStatus.COMPLETED) return false
        // فاتورة وردية مغلقة لا تُلغى ولا تُعدَّل (جرد الدرج يفسد)؛ استعمل المرتجع
        if (order.shiftId != null && order.shiftId != currentOpenShiftId()) return false

        val cancelledAt = System.currentTimeMillis()
        markOrderCancelled(orderId, cancelledAt, cancelledBy, reason)

        val orderItems = getOrderItemsForOrderSync(orderId)
        val ingredientsByOrderItem =
            getOrderItemIngredientsForOrder(orderId)
                .groupBy { it.orderItemId }
        for (item in orderItems) {
            val lines = ingredientsByOrderItem[item.id].orEmpty()
            for (line in lines) {
                val restockQty = (line.quantityPerUnit * item.quantity) / 1000L
                check(
                    restockToStock(line.stockItemId, restockQty, "CANCEL", "ORDER", orderId, orderId),
                ) { "restock_failed:${line.stockItemId}" }
            }
        }
        val cancelCashPortion = order.paymentSplit().cash
        if (cancelCashPortion > 0L) {
            insertCashTransaction(
                CashTransaction(
                    type = CashTxType.OUT,
                    amount = cancelCashPortion,
                    reason = "إلغاء فاتورة #${order.orderNumber} - $reason",
                    timestamp = cancelledAt,
                    category = CashCategory.SALE_CANCEL,
                    refId = orderId,
                    userId = cancelledBy,
                ),
            )
        }

        // Revert customer loyalty points and order count
        if (order.customerId != null && order.customerId > 0) {
            val customer = getCustomerById(order.customerId)
            if (customer != null) {
                val restoredPoints =
                    ((customer.points - order.pointsEarned).coerceAtLeast(0) + order.pointsRedeemed)
                        .coerceAtLeast(0)
                val restoredOrders = (customer.totalOrders - 1).coerceAtLeast(0)
                // عكس الدين الآجل كاملاً (لقطة الفاتورة) بحد أدنى صفر
                val restoredCredit = customer.creditBalance - order.creditAmount // موقَّع: لا قص عند الصفر
                updateCustomer(
                    customer.copy(
                        totalOrders = restoredOrders,
                        points = restoredPoints,
                        creditBalance = restoredCredit,
                    ),
                )
            }
        }

        logAudit(
            action = AuditAction.ORDER_CANCEL,
            entityType = AuditEntity.ORDER,
            entityId = orderId,
            userId = cancelledBy,
            before = "${order.status}: ${order.totalAmount}",
            after = OrderStatus.CANCELLED,
            details = "فاتورة #${order.orderNumber} - $reason",
        )
        return true
    }
}
