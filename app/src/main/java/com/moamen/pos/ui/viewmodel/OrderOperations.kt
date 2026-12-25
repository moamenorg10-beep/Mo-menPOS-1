package com.moamen.pos.ui.viewmodel

import android.content.Context
import com.moamen.pos.R
import com.moamen.pos.data.ReturnSettlement
import com.moamen.pos.data.computeReturnableQuantities
import com.moamen.pos.data.model.AppResult
import com.moamen.pos.data.model.Order
import com.moamen.pos.data.model.OrderItem
import com.moamen.pos.data.model.ReturnItem
import com.moamen.pos.data.model.ReturnTransaction
import com.moamen.pos.data.repository.LookupRepository
import com.moamen.pos.data.repository.PosRepository
import com.moamen.pos.domain.permission.ActionPermission
import com.moamen.pos.util.AppLog
import com.moamen.pos.util.AppSettings
import com.moamen.pos.util.EscPosHelper
import com.moamen.pos.util.PrinterConfigManager
import com.moamen.pos.util.PrinterSettings
import com.moamen.pos.util.appErrorMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * منطق الطلبات والمرتجعات: إعادة طباعة فاتورة الطلب (مع بون المطبخ)، إلغاء الطلب، تنفيذ المرتجع
 * وإعادة طباعة إشعاره، تحميل بنود الطلب والمرتجع، وحساب مبلغ الاسترداد.
 *
 * لا يعرف شيئاً عن الـViewModel: كل ما يحتاجه يصله عبر الـconstructor، ولا يحمل قيماً افتراضية
 * للمعاملات (القيم الافتراضية تبقى في الواجهة العامة لـ[PosViewModel]).
 * تحميل الطلب للتعديل (loadOrderForEdit) ليس هنا لأنه يكتب حالة السلة المشتركة.
 *
 * @param appSettings تُستدعى وقت الطباعة لقراءة إعدادات التطبيق الحالية (لا تُحفظ نتيجتها).
 * @param receiptSettings تُستدعى لقراءة إعدادات الإيصال الحالية (الطابعة مع حالتي الضريبة والخصم).
 * @param cashierNameFor تحدد اسم الكاشير الذي يظهر على إيصال الطلب.
 * @param currentUserId تُستدعى وقت المرتجع لمعرفة المستخدم الحالي (لا تُحفظ نتيجتها).
 */
@Suppress("LongParameterList") // تبعيات تفويض PosViewModel؛ دمجها في حامل لا يضيف معنى سلوكياً
internal class OrderOperations(
    private val scope: CoroutineScope,
    private val context: Context,
    private val repository: PosRepository,
    private val lookups: LookupRepository,
    private val permissions: PermissionGate,
    private val appSettings: () -> AppSettings,
    private val receiptSettings: () -> PrinterSettings,
    private val cashierNameFor: suspend (Order) -> String,
    private val currentUserId: () -> Long?,
) {
    fun reprintOrder(
        order: Order,
        onReady: (String) -> Unit,
    ) {
        scope.launch {
            val items = lookups.getOrderItemsForOrderSync(order.id)
            val currency = appSettings().currencySymbol
            val receipt = PrinterConfigManager.generatePreviewText(order, items, receiptSettings(), currency, cashierNameFor(order))
            onReady(receipt)
        }
    }

    /** معاينة فاتورة العميل + بون المطبخ لطلب محفوظ. */
    fun reprintOrderWithKitchen(
        order: Order,
        onReady: (customerText: String, kitchenText: String) -> Unit,
    ) {
        scope.launch {
            val items = lookups.getOrderItemsForOrderSync(order.id)
            val currency = appSettings().currencySymbol
            val settings = receiptSettings()
            onReady(
                PrinterConfigManager.generatePreviewText(order, items, settings, currency, cashierNameFor(order)),
                PrinterConfigManager.generateKitchenTicketText(order, items, settings),
            )
        }
    }

    /**
     * Cancels an order, restocks inventory ingredients and reverses cash safe
     */
    fun cancelOrder(
        orderId: Long,
        reason: String,
        onResult: (Boolean, String) -> Unit,
    ) {
        // صلاحية الوحدة (المرتجعات) ثم صلاحية العملية (إلغاء فاتورة، منفصلة عن الاسترجاع) أو إذن مدير لهذه الفاتورة
        if (!permissions.has(Permission.RETURNS) || !permissions.authorize(ActionPermission.INVOICE_CANCEL, orderId)) {
            onResult(false, PERMISSION_DENIED_MESSAGE)
            return
        }
        scope.launch {
            val saleShiftId = repository.getSaleById(orderId)?.shiftId
            if (saleShiftId != null && saleShiftId != repository.getActiveShiftSync()?.id) {
                onResult(false, context.getString(R.string.closed_shift_invoice))
                return@launch
            }
            when (val result = repository.cancelOrder(orderId, reason, currentUserId())) {
                is AppResult.Success -> {
                    if (result.value) {
                        onResult(true, "تم إلغاء الفاتورة بنجاح واسترجاع كميات المخزون وتسوية الصندوق")
                    } else {
                        onResult(false, "تعذر إلغاء الفاتورة أو أنها ملغاة مسبقاً")
                    }
                }

                is AppResult.Failure -> {
                    onResult(false, context.appErrorMessage(result.error))
                }
            }
        }
    }

    fun processReturn(
        order: Order,
        itemsToReturn: List<Pair<OrderItem, Long>>,
        reason: String,
        refundMethod: String,
        shouldRestockBOM: Boolean,
        onResult: (Boolean, String, ReturnTransaction?, List<ReturnItem>?) -> Unit,
    ) {
        if (!permissions.has(Permission.RETURNS) || !permissions.authorize(ActionPermission.SALE_RETURN, order.id)) {
            onResult(false, PERMISSION_DENIED_MESSAGE, null, null)
            return
        }
        scope.launch {
            try {
                if (itemsToReturn.isEmpty() || itemsToReturn.all { it.second <= 0L }) {
                    onResult(false, "يرجى تحديد صنف واحد على الأقل لإرجاعه بكمية أكبر من صفر", null, null)
                    return@launch
                }

                if (ReturnSettlement.isCustomerCreditRefund(refundMethod) && (order.customerId ?: 0L) <= 0L) {
                    onResult(false, context.getString(R.string.return_credit_needs_customer), null, null)
                    return@launch
                }
                if (ReturnSettlement.isCashRefund(refundMethod) && order.shiftId != null &&
                    repository.getActiveShiftSync() == null
                ) {
                    onResult(false, context.getString(R.string.return_cash_needs_shift), null, null)
                    return@launch
                }

                val returnId =
                    repository.processReturn(
                        order = order,
                        itemsToReturn = itemsToReturn.filter { it.second > 0L },
                        reason = reason.ifBlank { "طلب العميل" },
                        refundMethod = refundMethod,
                        shouldRestock = shouldRestockBOM,
                        userId = currentUserId(),
                    )

                if (returnId > 0) {
                    val returnTx = lookups.getReturnTransactionById(returnId)
                    val returnItems = repository.getReturnItemsSync(returnId)
                    onResult(true, "تمت عملية استرجاع المبيعات وإصدار الإشعار بنجاح!", returnTx, returnItems)
                } else {
                    onResult(false, "تعذر تنفيذ المرتجع، يرجى المحاولة لاحقاً", null, null)
                }
            } catch (e: android.database.sqlite.SQLiteException) {
                AppLog.w("PosViewModel", "Return processing failed: ${e.javaClass.simpleName}")
                onResult(false, "حدث خطأ أثناء معالجة المرتجع. يرجى المحاولة لاحقاً.", null, null)
            }
        }
    }

    fun reprintReturnReceipt(
        returnTx: ReturnTransaction,
        onReady: (String) -> Unit,
    ) {
        scope.launch {
            val items = repository.getReturnItemsSync(returnTx.id)
            val storeName = appSettings().storeName.ifBlank { "Mo'men POS" }
            val currency = appSettings().currencySymbol
            val receipt = EscPosHelper.buildReturnReceiptText(returnTx, items, storeName, currency)
            onReady(receipt)
        }
    }

    fun loadReturnItems(
        returnId: Long,
        onLoaded: (List<ReturnItem>) -> Unit,
    ) {
        scope.launch {
            val items = repository.getReturnItemsSync(returnId)
            onLoaded(items)
        }
    }

    fun loadOrderItems(
        orderId: Long,
        onLoaded: (List<OrderItem>) -> Unit,
    ) {
        scope.launch {
            onLoaded(lookups.getOrderItemsForOrderSync(orderId))
        }
    }

    /**
     * بنود الفاتورة التي تسمح تصنيفاتها بالكميات الكسرية (إعداد allowDecimalQty على التصنيف)،
     * حتى تعرض شاشة المرتجعات حقل إدخال دقيق لها حتى لو بيعت بكمية صحيحة (مثل 2 كجم).
     */
    fun loadDecimalQtyOrderItemIds(
        orderId: Long,
        onLoaded: (Set<Long>) -> Unit,
    ) {
        scope.launch {
            val orderItems = lookups.getOrderItemsForOrderSync(orderId)
            val decimalCategories =
                repository
                    .getAllCategoriesSync()
                    .filter { it.allowDecimalQty }
                    .map { it.id }
                    .toSet()
            val ids =
                if (decimalCategories.isEmpty()) {
                    emptySet()
                } else {
                    orderItems
                        .filter { item ->
                            val categoryId = repository.getProductById(item.productId)?.categoryId
                            categoryId != null && categoryId in decimalCategories
                        }.map { it.id }
                        .toSet()
                }
            onLoaded(ids)
        }
    }

    /** الكمية (بالألف) المتبقية للإرجاع لكل بند في الفاتورة = المباع − المرتجع سابقاً. */
    fun loadReturnableQuantities(
        orderId: Long,
        onLoaded: (Map<Long, Long>) -> Unit,
    ) {
        scope.launch {
            val orderItems = lookups.getOrderItemsForOrderSync(orderId)
            val previousReturnIds = lookups.getReturnTransactionsForOrderSync(orderId).map { it.id }
            val previousItems =
                if (previousReturnIds.isEmpty()) {
                    emptyList()
                } else {
                    lookups.getReturnItemsForReturnIdsSync(previousReturnIds)
                }
            onLoaded(computeReturnableQuantities(orderItems, previousItems))
        }
    }

    fun calculateReturnRefundAmount(
        order: Order,
        orderItems: List<OrderItem>,
        quantities: Map<Long, Long>,
        alreadyReturned: Map<Long, Long> = emptyMap(),
    ): Long = repository.calculateReturnRefundAmount(order, orderItems, quantities, alreadyReturned)
}
