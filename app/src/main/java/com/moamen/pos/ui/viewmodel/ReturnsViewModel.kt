package com.moamen.pos.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.moamen.pos.R
import com.moamen.pos.data.model.Order
import com.moamen.pos.data.model.OrderItem
import com.moamen.pos.data.model.ReturnItem
import com.moamen.pos.data.model.ReturnTransaction
import com.moamen.pos.data.repository.LookupRepository
import com.moamen.pos.data.repository.PosRepository
import com.moamen.pos.util.Money
import com.moamen.pos.util.Qty

/**
 * الطلبات المحفوظة والمرتجعات (خطة 3.2): إعادة طباعة الفاتورة وإشعار المرتجع، إلغاء الطلب، تنفيذ المرتجع،
 * تحميل بنود الطلب والكميات القابلة للإرجاع، وحساب مبلغ الاسترداد.
 *
 * كانت هذه الدوال في [PosViewModel]؛ نُقلت حرفياً مع [OrderOperations] (المنطق نفسه). المستخدم الحالي وإعدادات
 * التطبيق والطابعة تأتي من [SessionState] و[SettingsState] المشتركَين مع بقية الـViewModels.
 * تحميل الطلب للتعديل (loadOrderForEdit) بقي في [PosViewModel] لأنه يكتب حالة السلة.
 */
class ReturnsViewModel(
    application: Application,
    private val repository: PosRepository,
    lookups: LookupRepository,
    sessionState: SessionState,
    settingsState: SettingsState,
) : AndroidViewModel(application) {
    private val permissions = sessionState.gate { settingsState.appSettings.value.enableActionPermissions }
    private val receipt =
        ReceiptContext(settingsState, repository, { sessionState.currentUser.value }, application.getString(R.string.receipt_table_label))

    private val orderOps =
        OrderOperations(
            scope = viewModelScope,
            context = application,
            repository = repository,
            lookups = lookups,
            permissions = permissions,
            appSettings = { receipt.appSettings() },
            receiptSettings = { receipt.receiptSettings() },
            cashierNameFor = { order -> receipt.cashierNameFor(order) },
            currentUserId = { receipt.currentUserId() },
        )

    fun reprintOrder(
        order: Order,
        onReady: (String) -> Unit,
    ) = orderOps.reprintOrder(order, onReady)

    /** معاينة فاتورة العميل + بون المطبخ لطلب محفوظ. */
    fun reprintOrderWithKitchen(
        order: Order,
        onReady: (customerText: String, kitchenText: String) -> Unit,
    ) = orderOps.reprintOrderWithKitchen(order, onReady)

    /**
     * Cancels an order, restocks inventory ingredients and reverses cash safe
     */
    fun cancelOrder(
        orderId: Long,
        reason: String = "طلب العميل",
        onResult: (Boolean, String) -> Unit,
    ) = orderOps.cancelOrder(orderId, reason, onResult)

    fun processReturn(
        order: Order,
        itemsToReturn: List<Pair<OrderItem, Long>>,
        reason: String,
        refundMethod: String,
        shouldRestockBOM: Boolean,
        onResult: (Boolean, String, ReturnTransaction?, List<ReturnItem>?) -> Unit,
    ) = orderOps.processReturn(order, itemsToReturn, reason, refundMethod, shouldRestockBOM, onResult)

    @JvmName("processReturnDouble")
    fun processReturn(
        order: Order,
        itemsToReturn: List<Pair<OrderItem, Double>>,
        reason: String,
        refundMethod: String,
        shouldRestockBOM: Boolean,
        onResult: (Boolean, String, ReturnTransaction?, List<ReturnItem>?) -> Unit,
    ) = processReturn(
        order = order,
        itemsToReturn = itemsToReturn.map { (item, qty) -> item to Qty.fromDouble(qty) },
        reason = reason,
        refundMethod = refundMethod,
        shouldRestockBOM = shouldRestockBOM,
        onResult = onResult,
    )

    fun reprintReturnReceipt(
        returnTx: ReturnTransaction,
        onReady: (String) -> Unit,
    ) = orderOps.reprintReturnReceipt(returnTx, onReady)

    fun loadReturnItems(
        returnId: Long,
        onLoaded: (List<ReturnItem>) -> Unit,
    ) = orderOps.loadReturnItems(returnId, onLoaded)

    fun loadOrderItems(
        orderId: Long,
        onLoaded: (List<OrderItem>) -> Unit,
    ) = orderOps.loadOrderItems(orderId, onLoaded)

    /** بنود الفاتورة التي يسمح تصنيفها بالكميات الكسرية (لإظهار حقل الإدخال الدقيق في المرتجعات). */
    fun loadDecimalQtyOrderItemIds(
        orderId: Long,
        onLoaded: (Set<Long>) -> Unit,
    ) = orderOps.loadDecimalQtyOrderItemIds(orderId, onLoaded)

    /** الكمية (بالألف) المتبقية للإرجاع لكل بند في الفاتورة = المباع − المرتجع سابقاً. */
    fun loadReturnableQuantities(
        orderId: Long,
        onLoaded: (Map<Long, Long>) -> Unit,
    ) = orderOps.loadReturnableQuantities(orderId, onLoaded)

    fun calculateReturnRefundAmount(
        order: Order,
        orderItems: List<OrderItem>,
        quantities: Map<Long, Long>,
        alreadyReturned: Map<Long, Long> = emptyMap(),
    ): Long = orderOps.calculateReturnRefundAmount(order, orderItems, quantities, alreadyReturned)

    @JvmName("calculateReturnRefundAmountInt")
    fun calculateReturnRefundAmount(
        order: Order,
        orderItems: List<OrderItem>,
        quantities: Map<Long, Int>,
    ): Double = Money.toPounds(repository.calculateReturnRefundAmount(order, orderItems, quantities.mapValues { it.value * 1000L }))
}
