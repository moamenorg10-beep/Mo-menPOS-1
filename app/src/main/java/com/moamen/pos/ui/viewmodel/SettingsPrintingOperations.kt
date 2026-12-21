package com.moamen.pos.ui.viewmodel

import android.content.Context
import com.moamen.pos.R
import com.moamen.pos.data.model.Order
import com.moamen.pos.data.model.OrderItem
import com.moamen.pos.data.model.OrderStatus
import com.moamen.pos.data.model.OrderType
import com.moamen.pos.data.model.PaymentMethod
import com.moamen.pos.data.model.Product
import com.moamen.pos.data.model.User
import com.moamen.pos.data.repository.LookupRepository
import com.moamen.pos.data.repository.PosRepository
import com.moamen.pos.util.AppDispatchers
import com.moamen.pos.util.AppSettings
import com.moamen.pos.util.ImagePrint
import com.moamen.pos.util.PrintDispatcher
import com.moamen.pos.util.PrintDocType
import com.moamen.pos.util.PrintRouter
import com.moamen.pos.util.PrinterConfigManager
import com.moamen.pos.util.PrinterSettings
import com.moamen.pos.util.ReturnVoucherDocument
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * الإعدادات والطباعة وتصيير الإيصال: تحديث إعدادات التطبيق والطابعة وحفظها، الطباعة التجريبية للفاتورة
 * وبون المطبخ، إعادة طباعة آخر فاتورة أو فاتورة محفوظة، طباعة بون المطبخ وملصق الباركود، ورسم صورة
 * الإيصال للمعاينة، وتغيير اسم الكاشير الحالي.
 *
 * يقرأ ويكتب إعدادات التطبيق والطابعة في [SettingsState] وحالة الإيصال والطباعة بعد البيع في [CheckoutState]؛
 * كلتاهما كائنات StateFlow نفسها التي يعرضها [PosViewModel] للشاشات، فلا تتغير الواجهة العامة.
 * المراجع _appSettings و_printerSettings و_lastCheckoutOrder... هنا مجرد أسماء لنفس الكائنات
 * كي تبقى أجسام الدوال كما كانت حرفياً.
 *
 * لا يعرف شيئاً عن الـViewModel: كل ما يحتاجه يصله عبر الـconstructor، ولا يحمل قيماً افتراضية
 * للمعاملات (القيم الافتراضية تبقى في الواجهة العامة لـ[PosViewModel]).
 *
 * @param currentUser تُستدعى وقت الحاجة لقراءة المستخدم الحالي (لا تُحفظ نتيجتها).
 */
internal class SettingsPrintingOperations(
    private val scope: CoroutineScope,
    private val repository: PosRepository,
    private val lookups: LookupRepository,
    private val context: Context,
    settingsState: SettingsState,
    checkoutState: CheckoutState,
    private val currentUser: () -> User?,
    private val store: AppSettingsStore,
) {
    private val _appSettings = settingsState.appSettings
    private val _printerSettings = settingsState.printerSettings

    private val _lastCheckoutReceipt = checkoutState.lastCheckoutReceipt
    private val _lastCheckoutOrder = checkoutState.lastCheckoutOrder
    private val _lastCheckoutItems = checkoutState.lastCheckoutItems
    private val _printErrorNotification = checkoutState.printErrorNotification

    /** تحديث إعدادات التطبيق وحفظها: المنطق في [AppSettingsStore]. */
    fun updateAppSettings(settings: AppSettings): Boolean = store.updateAppSettings(settings)

    fun toggleDarkMode() = store.toggleDarkMode()

    fun resetAppSettings() = store.resetAppSettings()

    private val receiptContext = ReceiptContext(settingsState, repository, currentUser, context.getString(R.string.receipt_table_label))

    /** إعدادات الطابعة + حالة تفعيل الضريبة/الخصم الحالية من إعدادات التطبيق (لإخفاء ما هو معطّل في الفاتورة). */
    fun receiptSettings(): PrinterSettings = receiptContext.receiptSettings()

    fun updatePrinterSettings(settings: PrinterSettings) = store.updatePrinterSettings(settings)

    /** اسم المستخدم (الكاشير) الذي أنشأ الطلب؛ وإن لم يوجد يُستخدم المستخدم الحالي. */
    suspend fun cashierNameFor(order: Order): String = receiptContext.cashierNameFor(order)

    fun testPrint(
        settings: PrinterSettings,
        onResult: (Boolean, String) -> Unit,
    ) {
        scope.launch {
            val sampleOrderId = 9999L
            val sampleOrder =
                Order(
                    id = sampleOrderId,
                    orderNumber = "ORD-TEST-01",
                    totalAmount = 8880L,
                    taxAmount = 1080L,
                    totalFoodCost = 3500L,
                    status = OrderStatus.COMPLETED,
                    paymentMethod = PaymentMethod.CASH,
                    customerName = "طاولة 4 - تجربة الطباعة",
                    createdAt = System.currentTimeMillis(),
                )
            val sampleItems =
                listOf(
                    OrderItem(id = 1L, orderId = sampleOrderId, productId = 1L, productName = "كافيه لاتيه", quantity = 2000L, unitPrice = 1600L, addonsText = "شوت إضافي", variantName = "كبير"),
                    OrderItem(id = 2L, orderId = sampleOrderId, productId = 2L, productName = "برجر كلاسيك بالجبن", quantity = 1000L, unitPrice = 3200L, itemNote = "بدون بصل", addonsText = "جبن زيادة|صلصة"),
                    OrderItem(id = 3L, orderId = sampleOrderId, productId = 3L, productName = "بطاطس مقلية مقرمشة", quantity = 1000L, unitPrice = 1400L),
                )

            val sampleCashier = currentUser()?.let { it.displayName.ifBlank { it.username } } ?: ""
            val bytes = PrinterConfigManager.generateReceiptBytes(sampleOrder, sampleItems, settings, cashierName = sampleCashier)
            // طباعة تجريبية لإعدادات الاتصال قبل الحفظ: مباشرة على الطابعة الحالية من غير توجيه ولا طابور
            val res = PrintRouter.sendDirect(context, settings, bytes)
            if (res.isSuccess) {
                val targetInfo =
                    if (settings.connectionType == "NETWORK") {
                        "طابعة الشبكة (${settings.networkIpAddress}:${settings.networkPort})"
                    } else {
                        "طابعة البلوتوث (${settings.bluetoothDeviceName} - ${settings.bluetoothMacAddress})"
                    }
                onResult(true, "تم إرسال أمر الطباعة التجريبية بنجاح إلى $targetInfo!")
            } else {
                onResult(false, "فشل الاتصال بالطابعة: ${res.exceptionOrNull()?.localizedMessage ?: "تحقق من تشغيل الطابعة وتوصيلها"}")
            }
        }
    }

    /** طباعة تجريبية لبون المطبخ بالإعدادات الحالية (قبل الحفظ). */
    fun testKitchenPrint(
        settings: PrinterSettings,
        onResult: (Boolean, String) -> Unit,
    ) {
        scope.launch(AppDispatchers.io) {
            val sampleOrder =
                Order(
                    id = 9999,
                    orderNumber = "ORD-TEST-01",
                    totalAmount = 8800L,
                    taxAmount = 1080L,
                    paymentMethod = PaymentMethod.CASH,
                    customerName = "طاولة 4",
                    orderType = OrderType.DINE_IN,
                    createdAt = System.currentTimeMillis(),
                )
            val sampleItems =
                listOf(
                    OrderItem(id = 1, orderId = 9999, productId = 1, productName = "كافيه لاتيه", quantity = 2000L, unitPrice = 1600L, addonsText = "شوت إضافي", variantName = "كبير"),
                    OrderItem(id = 2, orderId = 9999, productId = 2, productName = "برجر كلاسيك بالجبن", quantity = 1000L, unitPrice = 3200L, itemNote = "بدون بصل", addonsText = "جبن زيادة|صلصة"),
                )
            val bytes = PrinterConfigManager.generateKitchenEscPosBytes(sampleOrder, sampleItems, settings)
            val res = PrintRouter.sendDirect(context, settings, bytes)
            withContext(Dispatchers.Main) {
                if (res.isSuccess) {
                    onResult(true, "تم إرسال بون المطبخ التجريبي للطابعة")
                } else {
                    onResult(false, "فشل الاتصال بالطابعة: ${res.exceptionOrNull()?.localizedMessage ?: "تحقق من الطابعة"}")
                }
            }
        }
    }

    /** نص معاينة بون المطبخ لطلب محفوظ. */
    fun kitchenPreviewText(
        order: Order,
        items: List<OrderItem>,
    ): String = PrinterConfigManager.generateKitchenTicketText(order, items, receiptSettings())

    /** طباعة بون المطبخ لطلب محفوظ (يدوياً من سجل الفواتير أو من نافذة الفاتورة). */
    fun printKitchenTicket(
        order: Order,
        onResult: (Boolean, String) -> Unit,
    ) {
        scope.launch(AppDispatchers.io) {
            try {
                val items = lookups.getOrderItemsForOrderSync(order.id)
                val settings = receiptSettings()
                val categories = lookups.getProductCategoryIds(items.map { it.productId })
                val outcome =
                    PrintDispatcher.printKitchen(context, settings, items, categoryOf = { categories[it.productId] }) { s, part, title ->
                        PrinterConfigManager.generateKitchenEscPosBytes(order, part, s, title)
                    }
                val res = outcome.result
                val notice = outcome.notice(context)
                withContext(Dispatchers.Main) {
                    if (res.isSuccess) {
                        onResult(true, "تم إرسال بون المطبخ للطلب #${order.orderNumber}" + (notice?.let { "\n$it" } ?: ""))
                    } else {
                        onResult(
                            false,
                            "فشل طباعة بون المطبخ: ${res.exceptionOrNull()?.localizedMessage ?: "فشل الاتصال بالطابعة"}" +
                                (notice?.let { "\n$it" } ?: ""),
                        )
                    }
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: android.database.sqlite.SQLiteException) {
                withContext(Dispatchers.Main) { onResult(false, "خطأ: ${e.localizedMessage}") }
            }
        }
    }

    fun clearPrintErrorNotification() {
        _printErrorNotification.value = null
    }

    /** يرسم صورة فاتورة العميل (نفس اللي بتتطبع، بالشكل المختار: جدول أو نص) للمعاينة. بيشتغل على خيط خلفي. */
    suspend fun renderReceiptBitmap(
        order: Order,
        items: List<OrderItem>,
    ): android.graphics.Bitmap? {
        val settings = PrinterConfigManager.getSettings(context).also { _printerSettings.value = it }
        val cashier = cashierNameFor(order)
        val currency = _appSettings.value.currencySymbol
        return withContext(Dispatchers.Default) {
            runCatching {
                PrinterConfigManager.renderReceipt(order, items, settings, currency, cashier)
            }.getOrNull()
        }
    }

    /** نفس الدالة السابقة لكن بتجيب أصناف الفاتورة من قاعدة البيانات (لإعادة الطباعة من شاشة الطلبات). */
    suspend fun renderReceiptBitmap(order: Order): android.graphics.Bitmap? {
        val items = withContext(AppDispatchers.io) { lookups.getOrderItemsForOrderSync(order.id) }
        return renderReceiptBitmap(order, items)
    }

    /** يرسم صورة بون المطبخ (نفس اللي بتتطبع) للمعاينة. بيشتغل على خيط خلفي. */
    suspend fun renderKitchenBitmap(
        order: Order,
        items: List<OrderItem>,
    ): android.graphics.Bitmap? {
        val settings = receiptSettings()
        return withContext(Dispatchers.Default) {
            runCatching { PrinterConfigManager.renderKitchenTicket(order, items, settings) }.getOrNull()
        }
    }

    /** نفس الدالة السابقة لكن بتجيب أصناف الطلب من قاعدة البيانات. */
    suspend fun renderKitchenBitmap(order: Order): android.graphics.Bitmap? {
        val items = withContext(AppDispatchers.io) { lookups.getOrderItemsForOrderSync(order.id) }
        return renderKitchenBitmap(order, items)
    }

    /** يطبع إشعار مرتجع مبيعات محفوظ كصورة (نفس مسار فاتورة العميل: المحطة والاحتياطي والطابور). */
    fun printReturnVoucher(
        returnId: Long,
        onResult: (Boolean, String) -> Unit,
    ) {
        scope.launch(AppDispatchers.io) {
            try {
                val returnTx = lookups.getReturnTransactionById(returnId)
                if (returnTx == null) {
                    withContext(Dispatchers.Main) { onResult(false, "تعذر العثور على إشعار المرتجع") }
                    return@launch
                }
                val items = repository.getReturnItemsSync(returnId)
                val settings = PrinterConfigManager.getSettings(context).also { _printerSettings.value = it }
                val appSet = _appSettings.value
                val storeName = appSet.storeName.ifBlank { "Mo'men POS" }
                val outcome =
                    PrintDispatcher.print(context, PrintDocType.CUSTOMER_RECEIPT, settings) { s ->
                        ImagePrint.bytes(ReturnVoucherDocument.build(returnTx, items, storeName, appSet.currencySymbol), s)
                    }
                val printRes = outcome.result
                val notice = outcome.notice(context)
                withContext(Dispatchers.Main) {
                    if (printRes.isSuccess) {
                        onResult(true, "تم إرسال إشعار المرتجع #${returnTx.returnNumber} إلى الطابعة" + (notice?.let { "\n$it" } ?: ""))
                    } else {
                        val err = printRes.exceptionOrNull()?.localizedMessage ?: "فشل الاتصال بالطابعة"
                        onResult(false, "فشل طباعة إشعار المرتجع: $err" + (notice?.let { "\n$it" } ?: ""))
                    }
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: android.database.sqlite.SQLiteException) {
                withContext(Dispatchers.Main) { onResult(false, "خطأ: ${e.localizedMessage}") }
            }
        }
    }

    fun dismissReceipt() {
        _lastCheckoutReceipt.value = null
    }

    fun retryLastPrint(onResult: (Boolean, String) -> Unit) {
        val order = _lastCheckoutOrder.value
        val items = _lastCheckoutItems.value
        if (order == null || items.isEmpty()) {
            onResult(false, "لا توجد فاتورة سابقة لإعادة طباعتها")
            return
        }
        scope.launch(AppDispatchers.io) {
            val settings = PrinterConfigManager.getSettings(context).also { _printerSettings.value = it }
            val appSet = _appSettings.value
            val cashier = cashierNameFor(order)
            val outcome =
                PrintDispatcher.print(context, PrintDocType.CUSTOMER_RECEIPT, settings) { s ->
                    PrinterConfigManager.generateReceiptBytes(order, items, s, appSet.currencySymbol, cashier)
                }
            val printRes = outcome.result
            val notice = outcome.notice(context)
            val invoiceNumber = "#${order.orderNumber}"
            withContext(Dispatchers.Main) {
                if (printRes.isSuccess) {
                    _printErrorNotification.value = notice
                    onResult(true, "تمت إعادة إرسال أمر طباعة الفاتورة $invoiceNumber بنجاح!" + (notice?.let { "\n$it" } ?: ""))
                } else {
                    val err = printRes.exceptionOrNull()?.localizedMessage ?: "فشل الاتصال بالطابعة"
                    _printErrorNotification.value = "تنبيه: فشلت طباعة الفاتورة $invoiceNumber ($err)" + (notice?.let { "\n$it" } ?: "")
                    onResult(false, "فشل الطباعة: $err" + (notice?.let { "\n$it" } ?: ""))
                }
            }
        }
    }

    fun printLastOrderReceipt(onResult: (Boolean, String) -> Unit) {
        retryLastPrint(onResult)
    }

    fun printOrderDirectly(
        order: Order,
        onResult: (Boolean, String) -> Unit,
    ) {
        scope.launch(AppDispatchers.io) {
            try {
                val items = lookups.getOrderItemsForOrderSync(order.id)
                val settings = PrinterConfigManager.getSettings(context).also { _printerSettings.value = it }
                val appSet = _appSettings.value
                val cashier = cashierNameFor(order)
                val outcome =
                    PrintDispatcher.print(context, PrintDocType.CUSTOMER_RECEIPT, settings) { s ->
                        PrinterConfigManager.generateReceiptBytes(order, items, s, appSet.currencySymbol, cashier)
                    }
                val printRes = outcome.result
                val notice = outcome.notice(context)
                withContext(Dispatchers.Main) {
                    if (printRes.isSuccess) {
                        onResult(true, "تم إرسال الفاتورة #${order.orderNumber} إلى الطابعة بنجاح!" + (notice?.let { "\n$it" } ?: ""))
                    } else {
                        val err = printRes.exceptionOrNull()?.localizedMessage ?: "فشل الاتصال بالطابعة"
                        onResult(false, "فشل الطباعة: $err" + (notice?.let { "\n$it" } ?: ""))
                    }
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: android.database.sqlite.SQLiteException) {
                withContext(Dispatchers.Main) {
                    onResult(false, "خطأ: ${e.localizedMessage}")
                }
            }
        }
    }

    fun printProductBarcodeLabel(
        product: Product,
        onResult: (Boolean, String) -> Unit,
    ) {
        scope.launch(AppDispatchers.io) {
            val settings = _printerSettings.value
            val appSet = _appSettings.value
            val categoryName = product.categoryId?.let { lookups.getCategoryById(it)?.name }.orEmpty()
            val outcome =
                PrintDispatcher.print(context, PrintDocType.BARCODE_LABEL, settings) { s ->
                    PrinterConfigManager.generateProductBarcodeLabelBytes(
                        product = product,
                        settings = s,
                        storeName = appSet.storeName,
                        currencySymbol = appSet.currencySymbol,
                        categoryName = categoryName,
                    )
                }
            val printRes = outcome.result
            val notice = outcome.notice(context)
            withContext(Dispatchers.Main) {
                if (printRes.isSuccess) {
                    onResult(true, "تمت طباعة ملصق الباركود للصنف (${product.name}) بنجاح!" + (notice?.let { "\n$it" } ?: ""))
                } else {
                    val err = printRes.exceptionOrNull()?.localizedMessage ?: "فشل الاتصال بالطابعة"
                    onResult(false, "فشل طباعة الملصق: $err" + (notice?.let { "\n$it" } ?: ""))
                }
            }
        }
    }

    fun setCurrentCashierName(name: String) = store.setCurrentCashierName(name)

    fun updateCurrentCashierName(name: String) = store.updateCurrentCashierName(name)
}
