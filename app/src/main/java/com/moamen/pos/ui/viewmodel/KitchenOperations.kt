package com.moamen.pos.ui.viewmodel

import android.content.Context
import com.moamen.pos.R
import com.moamen.pos.data.model.CartItem
import com.moamen.pos.data.model.Order
import com.moamen.pos.data.model.OrderItem
import com.moamen.pos.data.model.OrderType
import com.moamen.pos.data.repository.LookupRepository
import com.moamen.pos.data.repository.PosRepository
import com.moamen.pos.domain.feature.FeatureGate
import com.moamen.pos.domain.feature.FeatureId
import com.moamen.pos.domain.kitchen.KitchenBatches
import com.moamen.pos.domain.permission.ActionPermission
import com.moamen.pos.util.PrintDispatcher
import com.moamen.pos.util.PrintOutcome
import com.moamen.pos.util.PrinterConfigManager
import com.moamen.pos.util.PrinterSettings
import com.moamen.pos.util.formatQty
import com.moamen.pos.util.withKitchenLabels
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * الإرسال للمطبخ بدفعات من السلة، والإلغاء بعد الإرسال (خطة الطاولات، المرحلة 5).
 *
 * الحالة (السلة) في [CartState] ومنطق الدفعات في `KitchenBatches`؛ هنا الصلاحيات والطباعة وسجل التدقيق بس.
 * **ما بيلمسش المخزون خالص**: الخصم بيحصل عند الدفع في معاملة البيع زي ما كان.
 * الإرسال والإلغاء مقفولين ما لم تكن وحدة `KITCHEN_BATCHES` تعمل (مفتاح المتجر والخطة).
 *
 * @param features بوابة الوحدات الاختيارية المشتركة مع بقية التطبيق.
 * @param receiptSettings إعدادات الطابعة الحالية (بتتقرا وقت الاستدعاء).
 * @param currentUserId المستخدم الحالي (بيتقرا وقت الاستدعاء) لسجل التدقيق.
 */
internal class KitchenOperations(
    private val scope: CoroutineScope,
    private val repository: PosRepository,
    private val lookups: LookupRepository,
    private val permissions: PermissionGate,
    private val context: Context,
    private val state: CartState,
    private val features: FeatureGate,
    private val receiptSettings: () -> PrinterSettings,
    private val currentUserId: () -> Long?,
) {
    private var sendInProgress = false

    /** يبعت الأصناف المعلّقة في السلة للمطبخ كدفعة جديدة، ويطبع بون الدفعة (الإضافة بس). */
    fun sendToKitchen(onResult: (Boolean, String) -> Unit) {
        val blocked = sendBlockedMessage()
        if (blocked != null) {
            onResult(false, blocked)
            return
        }
        if (sendInProgress) return
        sendInProgress = true
        scope.launch {
            try {
                val (success, message) = sendPending()
                onResult(success, message)
            } finally {
                sendInProgress = false
            }
        }
    }

    private suspend fun sendPending(): Pair<Boolean, String> {
        val cart = state.cart.value
        val snapshot = KitchenBatches.pending(cart)
        if (snapshot.isEmpty()) return false to context.getString(R.string.kitchen_error_nothing)

        // المسودة على القرص قبل الطباعة: لو التطبيق اتقفل أثناءها الأصناف ما تضيعش
        state.draftFlush()
        val batch = KitchenBatches.nextBatch(cart)
        val now = System.currentTimeMillis()
        val toPrint = KitchenBatches.stampPending(cart, batch, now).filter { it.kitchenBatch == batch && !it.isCancelled }
        val outcome = printTicket(toPrint.map { it.toOrderItem(0L) })

        // اتبعتت لو اتطبعت، أو دخلت طابور إعادة الطباعة (الميزة متعددة المحطات)
        if (!(outcome.result.isSuccess || outcome.queuedStations.isNotEmpty())) {
            val err = outcome.result.exceptionOrNull()?.localizedMessage ?: context.getString(R.string.kitchen_error_printer_unknown)
            return false to context.getString(R.string.kitchen_error_print_failed, err)
        }
        // السلة ممكن اتغيّرت وقت الطباعة: بنختم بس الأسطر اللي اتطبعت بنفس الكمية
        state.cart.value = KitchenBatches.stampPending(state.cart.value, batch, now, only = snapshot)
        state.draftFlush()
        return true to context.getString(R.string.kitchen_msg_sent, batch) + noticeSuffix(outcome)
    }

    /**
     * يلغي سطر اتبعت للمطبخ (بيفضل ظاهر ملغي). محتاج صلاحية المرتجعات وسبب، ويتسجّل في سجل التدقيق،
     * وبيتطبع بون إلغاء للمطبخ (فشل الطباعة ما بيمنعش الإلغاء، بس بيتنبّه).
     */
    fun cancelSentItem(
        lineId: String,
        reason: String,
        onResult: (Boolean, String) -> Unit,
    ) {
        val blocked = cancelBlockedMessage(reason)
        if (blocked != null) {
            onResult(false, blocked)
            return
        }
        scope.launch {
            val line = KitchenBatches.findSent(state.cart.value, lineId)
            if (line == null) {
                onResult(false, context.getString(R.string.kitchen_error_line_missing))
                return@launch
            }
            // التدقيق الأول: لو فشل التسجيل ما بنلغيش (مفيش إلغاء من غير أثر)
            val audited =
                runCatching {
                    repository.logKitchenItemCancelled(
                        userId = currentUserId(),
                        itemText = describe(line),
                        details =
                            context.getString(
                                R.string.kitchen_audit_cancel_details,
                                line.kitchenBatch,
                                reason.trim(),
                            ) + tableSuffix(),
                    )
                }
            if (audited.isFailure) {
                onResult(false, context.getString(R.string.kitchen_error_audit_failed))
                return@launch
            }
            val updated = KitchenBatches.cancelSent(state.cart.value, lineId, System.currentTimeMillis())
            if (updated == null) {
                onResult(false, context.getString(R.string.kitchen_error_line_missing))
                return@launch
            }
            state.cart.value = updated
            state.draftFlush()
            val outcome = printTicket(listOf(line.copy(kitchenCancelledAt = System.currentTimeMillis()).toOrderItem(0L)))
            val printError = outcome.result.exceptionOrNull()
            if (printError != null && outcome.queuedStations.isEmpty()) {
                val err = printError.localizedMessage ?: context.getString(R.string.kitchen_error_printer_unknown)
                onResult(true, context.getString(R.string.kitchen_msg_cancelled_print_failed, err))
            } else {
                onResult(true, context.getString(R.string.kitchen_msg_cancelled) + noticeSuffix(outcome))
            }
        }
    }

    /** يسجّل في سجل التدقيق حذف طلب مفتوح (فاتورة معلّقة) فيه أصناف اتبعتت للمطبخ. مفيش حاجة لو مفيش أصناف مبعوتة. */
    suspend fun logDiscardedOpenOrder(
        lines: List<CartItem>,
        tableNumber: String?,
    ) {
        val sent = lines.filter { it.isSent && !it.isCancelled }
        if (sent.isEmpty()) return
        runCatching {
            repository.logKitchenOrderDiscarded(
                userId = currentUserId(),
                itemsText = sent.joinToString(context.getString(R.string.table_list_separator)) { describe(it) },
                details = context.getString(R.string.kitchen_audit_discard_details, tableNumber.orEmpty()),
            )
        }
    }

    private suspend fun printTicket(items: List<OrderItem>): PrintOutcome {
        val settings = receiptSettings().withKitchenLabels(context)
        val order = ticketOrder()
        val categories = lookups.getProductCategoryIds(items.map { it.productId })
        return PrintDispatcher.printKitchen(
            context,
            settings,
            items,
            categoryOf = { categories[it.productId] },
        ) { s, part, title ->
            PrinterConfigManager.generateKitchenEscPosBytes(order, part, s, title)
        }
    }

    /** طلب مؤقت لبون السلة (لسه ما اتدفعش، فمفيش رقم فاتورة): نوع الطلب والعميل والطاولة بس. */
    private fun ticketOrder(): Order {
        val base = Order(orderNumber = "")
        return base.copy(
            customerName = state.selectedCustomer.value?.name ?: base.customerName,
            customerPhone = state.customerPhone.value,
            customerAddress = state.customerAddress.value,
            orderType = state.orderType.value,
            createdAt = System.currentTimeMillis(),
            tableNumber = persistedTable(),
        )
    }

    private fun persistedTable(): String? = state.tableNumber.value?.takeIf { state.orderType.value == OrderType.DINE_IN }

    private fun sendBlockedMessage(): String? =
        when {
            !permissions.has(Permission.POS) -> PERMISSION_DENIED_MESSAGE
            !features.isOn(FeatureId.KITCHEN_BATCHES) -> context.getString(R.string.kitchen_error_disabled)
            state.editingOrderId.value != null -> context.getString(R.string.kitchen_error_editing)
            !KitchenBatches.hasPending(state.cart.value) -> context.getString(R.string.kitchen_error_nothing)
            else -> null
        }

    private fun cancelBlockedMessage(reason: String): String? =
        when {
            !features.isOn(FeatureId.KITCHEN_BATCHES) -> {
                context.getString(R.string.kitchen_error_disabled)
            }

            !permissions.has(Permission.RETURNS) || !permissions.authorize(ActionPermission.INVOICE_CANCEL) -> {
                context.getString(R.string.kitchen_error_cancel_permission)
            }

            reason.isBlank() -> {
                context.getString(R.string.kitchen_error_reason_required)
            }

            else -> {
                null
            }
        }

    private fun describe(line: CartItem): String = listOfNotNull(line.product.name, line.variant?.name).joinToString(" / ") + " × " + line.quantity.formatQty()

    private fun tableSuffix(): String = persistedTable()?.let { " | $it" }.orEmpty()

    private fun noticeSuffix(outcome: PrintOutcome): String = outcome.notice(context)?.let { "\n$it" }.orEmpty()
}
