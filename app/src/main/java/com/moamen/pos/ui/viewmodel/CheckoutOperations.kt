package com.moamen.pos.ui.viewmodel

import android.content.Context
import com.moamen.pos.R
import com.moamen.pos.data.model.DiscountType
import com.moamen.pos.data.model.Order
import com.moamen.pos.data.model.OrderItem
import com.moamen.pos.data.model.OrderType
import com.moamen.pos.data.repository.CustomerContactsRepository
import com.moamen.pos.data.repository.LookupRepository
import com.moamen.pos.data.repository.PosRepository
import com.moamen.pos.domain.feature.FeatureGate
import com.moamen.pos.domain.feature.FeatureId
import com.moamen.pos.domain.kitchen.KitchenBatches
import com.moamen.pos.domain.payments.CustomPayment
import com.moamen.pos.domain.permission.ActionPermission
import com.moamen.pos.domain.stock.OutOfStockRule
import com.moamen.pos.util.AppDispatchers
import com.moamen.pos.util.AppSettings
import com.moamen.pos.util.PrintDispatcher
import com.moamen.pos.util.PrintDocType
import com.moamen.pos.util.PrinterConfigManager
import com.moamen.pos.util.PrinterSettings
import com.moamen.pos.util.withKitchenLabels
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val PRINTER_CONNECTION_FAILED = "فشل الاتصال بالطابعة"
private const val RECEIPT_PREP_FAILED_MESSAGE = "تم تسجيل البيع، لكن تعذر تجهيز الإيصال. لا تعِد تنفيذ الدفع؛ راجع سجل الفواتير."

/**
 * إتمام البيع (checkout): التحقق من الصلاحيات والإعدادات والوردية، تنفيذ معاملة البيع في المستودع،
 * تفريغ حالة السلة بعد النجاح، تجهيز الإيصال والطباعة التلقائية وحفظ العنوان الأساسي للعميل.
 *
 * يقرأ حالة السلة المشتركة من [CartState] ويكتب حالة الإيصال والطباعة في [CheckoutState]؛ كلتاهما
 * كائنات StateFlow نفسها التي يعرضها [PosViewModel] للشاشات، فلا تتغير الواجهة العامة.
 * المراجع _cart و_orderType... و_lastCheckoutOrder... هنا مجرد أسماء لنفس الكائنات كي يبقى جسم
 * الدالة كما كان حرفياً.
 *
 * لا يعرف شيئاً عن الـViewModel: كل ما يحتاجه يصله عبر الـconstructor، ولا يحمل قيماً افتراضية
 * للمعاملات (القيم الافتراضية تبقى في الواجهة العامة لـ[PosViewModel]).
 *
 * @param appSettings تُستدعى وقت الدفع لقراءة إعدادات التطبيق الحالية (لا تُحفظ نتيجتها).
 * @param features بوابة الوحدات الاختيارية (البيع الآجل ونقاط الولاء) المشتركة مع بقية التطبيق.
 * @param receiptSettings تُستدعى لقراءة إعدادات الإيصال الحالية (الطابعة مع حالتي الضريبة والخصم).
 * @param cashierNameFor تحدد اسم الكاشير الذي يظهر على إيصال الطلب.
 * @param currentUserId تُستدعى وقت الدفع لمعرفة المستخدم الحالي (لا تُحفظ نتيجتها).
 */
internal class CheckoutOperations(
    private val scope: CoroutineScope,
    private val repository: PosRepository,
    private val lookups: LookupRepository,
    private val permissions: PermissionGate,
    private val context: Context,
    private val customerContactsRepository: CustomerContactsRepository,
    cartState: CartState,
    checkoutState: CheckoutState,
    private val appSettings: () -> AppSettings,
    private val features: FeatureGate,
    private val receiptSettings: () -> PrinterSettings,
    private val cashierNameFor: suspend (Order) -> String,
    private val currentUserId: () -> Long?,
    /** يعيد تسعير السلة قبل الحفظ؛ true إن تغيّرت الأسعار. */
    private val repriceCart: () -> Boolean,
) {
    private val draftState = cartState

    /** الإعفاء الضريبي مأذون: أُذن به وقت تفعيله (صلاحية أو إذن مدير) أو يملك المستخدم الحالي صلاحيته الآن. */
    private fun taxExemptAllowed(): Boolean = draftState.taxExemptApproved.value || permissions.can(ActionPermission.TAX_EXEMPT)

    private val _cart = cartState.cart
    private val _editingOrderId = cartState.editingOrderId
    private val _orderType = cartState.orderType
    private val _deliveryFee = cartState.deliveryFee
    private val _orderDiscountType = cartState.orderDiscountType
    private val _orderDiscountValue = cartState.orderDiscountValue
    private val _redeemedPoints = cartState.redeemedPoints
    private val _customerPhone = cartState.customerPhone
    private val _customerAddress = cartState.customerAddress
    private val _selectedCustomer = cartState.selectedCustomer
    private val _tableNumber = cartState.tableNumber
    private val _prepSecondsOverride = cartState.prepSecondsOverride

    private val _lastCheckoutReceipt = checkoutState.lastCheckoutReceipt
    private val _checkoutInProgress = checkoutState.checkoutInProgress
    private val _lastCheckoutOrder = checkoutState.lastCheckoutOrder
    private val _lastCheckoutItems = checkoutState.lastCheckoutItems
    private val _printErrorNotification = checkoutState.printErrorNotification

    fun checkout(
        paymentMethod: String,
        cashPaid: Long,
        cardPaid: Long,
        qrPaid: Long,
        creditAmount: Long,
        customerName: String,
        customerPhone: String,
        customerAddress: String,
        customPayments: List<CustomPayment>,
        onFailure: (String) -> Unit,
        onSuccess: (Order, List<OrderItem>) -> Unit,
    ) {
        if (!permissions.has(Permission.POS)) {
            onFailure(PERMISSION_DENIED_MESSAGE)
            return
        }
        scope.launch {
            if (_checkoutInProgress.value) return@launch
            _checkoutInProgress.value = true
            var transactionCommitted = false
            var checkoutResult: Pair<Order, List<OrderItem>>? = null
            var failureMessage: String? = null
            try {
                // الأصناف الملغية بعد إرسالها للمطبخ بتفضل ظاهرة في السلة بس ما بتدخلش الفاتورة (المرحلة 5)
                val pricesChanged = repriceCart()
                val currentCart = KitchenBatches.activeLines(_cart.value)
                val customerId = _selectedCustomer.value?.id
                val gateSettings = appSettings()
                val paidPartsCount = listOf(cashPaid, cardPaid, qrPaid).count { it > 0L }
                if (pricesChanged) {
                    failureMessage = context.getString(R.string.checkout_prices_changed)
                } else if (currentCart.isEmpty()) {
                    failureMessage = "السلة فارغة."
                } else if (creditAmount > 0 && !features.isOn(FeatureId.CREDIT_SALES, gateSettings)) {
                    failureMessage = "البيع الآجل معطّل من الإعدادات."
                } else if (creditAmount > 0 && !permissions.has(Permission.CREDIT_SALES)) {
                    failureMessage = "ليست لديك صلاحية البيع الآجل."
                } else if (!gateSettings.enableSplitPayment && paidPartsCount > 1) {
                    failureMessage = "الدفع المجزّأ معطّل من الإعدادات. اختر طريقة دفع واحدة."
                } else if (_orderType.value == OrderType.DELIVERY && !gateSettings.enableDeliveryOrder) {
                    failureMessage = "طلبات الدليفري معطّلة من الإعدادات."
                } else if (_orderType.value == OrderType.TAKEAWAY && !gateSettings.enableTakeawayOrder) {
                    failureMessage = "الطلبات السفري معطّلة من الإعدادات."
                } else if (!features.isOn(FeatureId.LOYALTY_POINTS, gateSettings) && _redeemedPoints.value > 0) {
                    failureMessage = "نقاط الولاء معطّلة من الإعدادات. ألغِ استبدال النقاط."
                } else if (draftState.taxExempt.value && !gateSettings.enableTaxExemption) {
                    failureMessage = context.getString(R.string.tax_exempt_disabled_at_checkout)
                } else if (draftState.taxExempt.value && !taxExemptAllowed()) {
                    failureMessage = context.getString(R.string.tax_exempt_admin_only_at_checkout)
                } else if (creditAmount > 0 && customerId == null) {
                    failureMessage = "لا يمكن تسجيل بيع آجل لعميل نقدي عام. يرجى اختيار عميل مسجل."
                } else {
                    val currentShift = repository.getActiveShiftSync()
                    if (currentShift == null) {
                        failureMessage = "عفواً، لا يمكن إتمام عملية البيع لعدم وجود وردية مفتوحة حالياً!"
                    } else {
                        val appSet = appSettings()
                        val effectiveTaxRate = appSet.taxRate
                        val taxContext = buildTaxContext(draftState.taxRates.value, appSet, draftState.taxExempt.value)
                        val pointsToRedeem = _redeemedPoints.value
                        // الخصم اليدوي معطّل: يُهمل أي خصم على الفاتورة لم ينشأ من استبدال نقاط الولاء
                        val manualDiscountBlocked = !appSet.enableManualDiscount && pointsToRedeem == 0
                        val effectiveDiscountType = if (manualDiscountBlocked) DiscountType.NONE else _orderDiscountType.value
                        val effectiveDiscountValue = if (manualDiscountBlocked) 0.0 else _orderDiscountValue.value

                        // الإرسال بدفعات: الأصناف اللي لسه ما اتبعتتش بتتختم دفعة أخيرة لو بون التحضير هيتطبع مع الفاتورة
                        val printPlan = receiptSettings()
                        val kitchenBatchesOn = features.isOn(FeatureId.KITCHEN_BATCHES, appSet) && _editingOrderId.value == null
                        val kitchenWillPrint =
                            printPlan.connectionType != "NONE" && printPlan.kitchenAutoPrint
                        val finalBatch =
                            if (kitchenBatchesOn && kitchenWillPrint && KitchenBatches.hasPending(currentCart)) {
                                KitchenBatches.nextBatch(currentCart)
                            } else {
                                0
                            }
                        val checkoutCart =
                            if (finalBatch > 0) {
                                KitchenBatches.stampPending(currentCart, finalBatch, System.currentTimeMillis())
                            } else {
                                currentCart
                            }

                        // نظام صلاحيات العمليات المفعّل يحل محل المفتاح العام: بيع الرصيد غير الكافي لمن يملك الصلاحية أو بإذن مدير حيّ
                        // وسياسة المتجر الثلاثية (مسموح / ممنوع / بإذن مدير) تحدد متى تُستعمل الصلاحية أصلاً (OutOfStockRule)
                        val sellOutAction = ActionPermission.SELL_OUT_OF_STOCK
                        val outOfStock =
                            OutOfStockRule.decide(appSet.outOfStockPolicy, permissions.actionsEnforced(), appSet.allowNegativeStock) {
                                permissions.isAuthorized(setOf(sellOutAction))
                            }
                        val allowNegativeStock = outOfStock.allowed
                        val usedSellOutGrant = outOfStock.usesPermission && !permissions.can(sellOutAction)

                        val orderId =
                            repository.checkout(
                                cartItems = checkoutCart,
                                taxRate = effectiveTaxRate,
                                paymentMethod = paymentMethod,
                                customerId = customerId,
                                shiftId = currentShift.id,
                                customerName = customerName.ifBlank { "عميل نقدي عام" },
                                customerPhone = customerPhone.ifBlank { _customerPhone.value },
                                customerAddress = customerAddress.ifBlank { _customerAddress.value },
                                orderType = _orderType.value,
                                deliveryFee = if (_orderType.value == OrderType.DELIVERY) _deliveryFee.value else 0L,
                                orderDiscountType = effectiveDiscountType,
                                orderDiscountValue = effectiveDiscountValue,
                                pointsRedeemed = pointsToRedeem,
                                cashPaid = cashPaid,
                                cardPaid = cardPaid,
                                qrPaid = qrPaid,
                                creditAmount = creditAmount,
                                allowNegativeStock = allowNegativeStock,
                                enableAutoBomDeduction = appSet.enableAutoBomDeduction,
                                blockExpiredSales = appSet.blockExpiredSales,
                                userId = currentUserId(),
                                replaceOrderId = _editingOrderId.value,
                                enableLoyaltyPoints = features.isOn(FeatureId.LOYALTY_POINTS, appSet),
                                tableNumber = _tableNumber.value,
                                prepSecondsOverride = _prepSecondsOverride.value,
                                taxContext = taxContext,
                                taxExemptReason = draftState.taxExemptReason.value,
                                customPayments = customPayments,
                            )

                        if (orderId <= 0) {
                            failureMessage =
                                "تعذر إتمام البيع. تحقق من توفر المخزون والأسعار والخصومات." +
                                if (usedSellOutGrant) context.getString(R.string.checkout_sell_out_hint) else ""
                        } else {
                            // الرصيد الآجل يُحدَّث الآن داخل معاملة البيع نفسها (PosDao.executeCheckoutTransaction)
                            transactionCommitted = true
                            if (usedSellOutGrant) permissions.authorize(sellOutAction) // استهلاك إذن المدير بعد نجاح البيع فقط
                            val wasEdit = _editingOrderId.value != null
                            _editingOrderId.value = null
                            _cart.value = emptyList()
                            _orderDiscountType.value = DiscountType.NONE
                            _orderDiscountValue.value = 0.0
                            _redeemedPoints.value = 0
                            _selectedCustomer.value = null
                            _customerPhone.value = ""
                            _customerAddress.value = ""
                            _tableNumber.value = null
                            _prepSecondsOverride.value = null
                            draftState.clearTaxExempt()
                            draftState.wholesale.value = false
                            _lastCheckoutReceipt.value = null
                            // مسح المسودة فوراً مع نجاح الدفع (مش بعد تأخير الحفظ التلقائي): الفاتورة المدفوعة ما ترجعش سلة مفتوحة
                            draftState.draftClear()

                            val order = lookups.getOrderById(orderId)
                            val items = lookups.getOrderItemsForOrderSync(orderId)
                            if (order != null) {
                                _lastCheckoutOrder.value = order
                                _lastCheckoutItems.value = items
                                val settings = receiptSettings()
                                val cashier = cashierNameFor(order)
                                val receiptText =
                                    runCatching {
                                        PrinterConfigManager.generatePreviewText(order, items, settings, appSet.currencySymbol, cashier)
                                    }.getOrNull()
                                if (appSet.autoShowReceiptDialog && receiptText != null) {
                                    _lastCheckoutReceipt.value = receiptText
                                }

                                // فاتورة العميل وبون المطبخ كل واحد بمفتاحه: ينفع يتطبع البون لوحده من غير الفاتورة
                                val autoReceipt = settings.autoPrintOnCheckout
                                if ((autoReceipt || settings.kitchenAutoPrint) && settings.connectionType != "NONE") {
                                    launch(AppDispatchers.io) {
                                        if (autoReceipt) {
                                            val printOutcome =
                                                PrintDispatcher.print(context, PrintDocType.CUSTOMER_RECEIPT, settings) { s ->
                                                    PrinterConfigManager.generateReceiptBytes(
                                                        order,
                                                        items,
                                                        s,
                                                        appSet.currencySymbol,
                                                        cashier,
                                                    )
                                                }
                                            val printRes = printOutcome.result
                                            if (printRes.isFailure) {
                                                withContext(Dispatchers.Main) {
                                                    val err = printRes.exceptionOrNull()?.localizedMessage ?: PRINTER_CONNECTION_FAILED
                                                    _printErrorNotification.value =
                                                        "تنبيه: فشلت الطباعة التلقائية للفاتورة #${order.orderNumber} ($err)" +
                                                        (printOutcome.notice(context)?.let { "\n$it" } ?: "")
                                                }
                                            } else {
                                                printOutcome.notice(context)?.let { notice ->
                                                    withContext(Dispatchers.Main) { _printErrorNotification.value = notice }
                                                }
                                            }
                                        }
                                        // بدفعات: بون الدفعة الأخيرة بس (اللي اتبعت قبل كده ما بيتكررش)
                                        val kitchenItems =
                                            if (kitchenBatchesOn) {
                                                items.filter { finalBatch > 0 && it.kitchenBatch == finalBatch }
                                            } else {
                                                items
                                            }
                                        if (settings.kitchenAutoPrint && kitchenItems.isNotEmpty()) {
                                            val categories = lookups.getProductCategoryIds(kitchenItems.map { it.productId })
                                            val kOutcome =
                                                PrintDispatcher.printKitchen(
                                                    context,
                                                    settings.withKitchenLabels(context),
                                                    kitchenItems,
                                                    categoryOf = { categories[it.productId] },
                                                ) { s, part, title ->
                                                    val heading =
                                                        if (wasEdit) {
                                                            "${context.getString(R.string.kitchen_edited_order)} $title".trim()
                                                        } else {
                                                            title
                                                        }
                                                    PrinterConfigManager.generateKitchenEscPosBytes(order, part, s, heading)
                                                }
                                            val kRes = kOutcome.result
                                            if (kRes.isFailure) {
                                                withContext(Dispatchers.Main) {
                                                    val err = kRes.exceptionOrNull()?.localizedMessage ?: PRINTER_CONNECTION_FAILED
                                                    _printErrorNotification.value =
                                                        "تنبيه: فشلت طباعة بون المطبخ للفاتورة #${order.orderNumber} ($err)" +
                                                        (kOutcome.notice(context)?.let { "\n$it" } ?: "")
                                                }
                                            } else {
                                                kOutcome.notice(context)?.let { notice ->
                                                    withContext(Dispatchers.Main) { _printErrorNotification.value = notice }
                                                }
                                            }
                                        }
                                    }
                                }

                                if (order.customerId != null && order.customerId > 0L && order.customerAddress.isNotBlank()) {
                                    customerContactsRepository.setPrimaryAddress(order.customerId, order.customerAddress)
                                }
                                checkoutResult = order to items
                            } else {
                                failureMessage = "تم حفظ البيع، لكن تعذر تحميل الفاتورة. لا تعِد الدفع وراجع سجل الفواتير."
                            }
                        }
                    }
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: android.database.sqlite.SQLiteException) {
                failureMessage =
                    if (transactionCommitted) {
                        RECEIPT_PREP_FAILED_MESSAGE
                    } else {
                        saleErrorMessage(e)
                    }
            } catch (e: IllegalArgumentException) {
                failureMessage =
                    if (transactionCommitted) {
                        RECEIPT_PREP_FAILED_MESSAGE
                    } else {
                        saleErrorMessage(e)
                    }
            } catch (e: IllegalStateException) {
                failureMessage =
                    if (transactionCommitted) {
                        RECEIPT_PREP_FAILED_MESSAGE
                    } else {
                        saleErrorMessage(e)
                    }
            } finally {
                _checkoutInProgress.value = false
            }

            checkoutResult?.let { (order, items) -> onSuccess(order, items) }
            failureMessage?.let(onFailure)
        }
    }
}

private fun saleErrorMessage(e: Throwable): String = "حدث خطأ أثناء إتمام البيع: ${e.localizedMessage ?: "حاول مرة أخرى"}"
