package com.moamen.pos.ui.viewmodel

import android.content.Context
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
import com.moamen.pos.util.AppSettingsManager
import com.moamen.pos.util.AutoBackupManager
import com.moamen.pos.util.PrinterConfigManager
import com.moamen.pos.util.PrinterSettings
import com.moamen.pos.util.ReceiptBitmapRenderer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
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
    private val permissions: PermissionGate,
    private val context: Context,
    settingsState: SettingsState,
    checkoutState: CheckoutState,
    private val currentUser: () -> User?,
) {
    private val _appSettings = settingsState.appSettings
    private val _printerSettings = settingsState.printerSettings

    private val _lastCheckoutReceipt = checkoutState.lastCheckoutReceipt
    private val _lastCheckoutOrder = checkoutState.lastCheckoutOrder
    private val _lastCheckoutItems = checkoutState.lastCheckoutItems
    private val _printErrorNotification = checkoutState.printErrorNotification

    /**
     * يحفظ إعدادات التطبيق من شاشة الإعدادات. للمدير فقط.
     * @return true إذا قُبل التعديل وحُفظ، false إذا رُفض لعدم الصلاحية (كي لا تعرض الواجهة نجاحاً كاذباً).
     */
    fun updateAppSettings(settings: AppSettings): Boolean {
        if (!permissions.has(Permission.SETTINGS) || !permissions.isAdmin()) {
            return false
        }
        persistAppSettings(settings)
        return true
    }

    /** تحديث الذاكرة ثم الحفظ على القرص بدون فحص صلاحية: للتغييرات التي يطلقها النظام أو تفضيلات العرض العامة. */
    private val settingsSaveMutex = Mutex()

    private fun persistAppSettings(settings: AppSettings) {
        _appSettings.value = settings
        scope.launch(AppDispatchers.io) {
            // كل حفظ كان يعمل في كوروتين مستقل بلا ترتيب، فقد تصل كتابة قديمة بعد أحدث منها (خصوصاً مع الكتابة
            // الحرف بحرف في حقول الضريبة والاسم) فتُفقد آخر قيمة على القرص. نسلسل الكتابة ونحفظ آخر قيمة في الذاكرة.
            settingsSaveMutex.withLock {
                AppSettingsManager.saveSettings(context, _appSettings.value)
                AutoBackupManager.schedule(context)
            }
        }
    }

    /** الوضع الداكن تفضيل عرض: يعمل لأي مستخدم مسجّل (كان يُتجاهل بصمت لغير المدير). */
    fun toggleDarkMode() {
        if (currentUser() == null) return
        val current = _appSettings.value
        persistAppSettings(current.copy(isDarkMode = !current.isDarkMode))
    }

    fun resetAppSettings() {
        if (!permissions.has(Permission.SETTINGS) || !permissions.isAdmin()) {
            return
        }
        val defaults = AppSettingsManager.resetToDefaults(context)
        _appSettings.value = defaults
    }

    /** إعدادات الطابعة + حالة تفعيل الضريبة/الخصم الحالية من إعدادات التطبيق (لإخفاء ما هو معطّل في الفاتورة). */
    fun receiptSettings(): PrinterSettings =
        _printerSettings.value.copy(
            appTaxEnabled = _appSettings.value.enableVatTax,
            appDiscountEnabled = _appSettings.value.enableManualDiscount,
        )

    fun updatePrinterSettings(settings: PrinterSettings) {
        _printerSettings.value = settings
        scope.launch(AppDispatchers.io) {
            PrinterConfigManager.saveSettings(context, settings)
        }
    }

    /** اسم المستخدم (الكاشير) الذي أنشأ الطلب؛ وإن لم يوجد يُستخدم المستخدم الحالي. */
    suspend fun cashierNameFor(order: Order): String {
        val u = order.userId?.let { repository.getUserById(it) } ?: currentUser()
        return if (u == null) "" else u.displayName.ifBlank { u.username }
    }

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
            val res = PrinterConfigManager.printReceipt(context, settings, bytes)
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
            val res = PrinterConfigManager.printReceipt(context, settings, bytes)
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
    ): String = PrinterConfigManager.generateKitchenTicketText(order, items, _printerSettings.value)

    /** طباعة بون المطبخ لطلب محفوظ (يدوياً من سجل الفواتير أو من نافذة الفاتورة). */
    fun printKitchenTicket(
        order: Order,
        onResult: (Boolean, String) -> Unit,
    ) {
        scope.launch(AppDispatchers.io) {
            try {
                val items = lookups.getOrderItemsForOrderSync(order.id)
                val settings = _printerSettings.value
                val bytes = PrinterConfigManager.generateKitchenEscPosBytes(order, items, settings)
                val res = PrinterConfigManager.printReceipt(context, settings, bytes)
                withContext(Dispatchers.Main) {
                    if (res.isSuccess) {
                        onResult(true, "تم إرسال بون المطبخ للطلب #${order.orderNumber}")
                    } else {
                        onResult(false, "فشل طباعة بون المطبخ: ${res.exceptionOrNull()?.localizedMessage ?: "فشل الاتصال بالطابعة"}")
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

    /** يرسم صورة فاتورة العميل (نفس اللي بتتطبع) للمعاينة. بيشتغل على خيط خلفي. */
    suspend fun renderReceiptBitmap(
        order: Order,
        items: List<OrderItem>,
    ): android.graphics.Bitmap? {
        val settings = PrinterConfigManager.getSettings(context).also { _printerSettings.value = it }
        // الصورة (الجدول) لكل المقاسات؛ النص فقط لو المستخدم اختار "نص عادي".
        if (settings.receiptStyle == "TEXT") return null
        val currency = _appSettings.value.currencySymbol
        val cashier = cashierNameFor(order)
        return withContext(Dispatchers.Default) {
            runCatching {
                ReceiptBitmapRenderer.render(order, items, settings, currency, cashier)
            }.getOrNull()
        }
    }

    /** نفس الدالة السابقة لكن بتجيب أصناف الفاتورة من قاعدة البيانات (لإعادة الطباعة من شاشة الطلبات). */
    suspend fun renderReceiptBitmap(order: Order): android.graphics.Bitmap? {
        val items = withContext(AppDispatchers.io) { lookups.getOrderItemsForOrderSync(order.id) }
        return renderReceiptBitmap(order, items)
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
            val bytes = PrinterConfigManager.generateReceiptBytes(order, items, settings, appSet.currencySymbol, cashierNameFor(order))
            val printRes = PrinterConfigManager.printReceipt(context, settings, bytes)
            val invoiceNumber = "#${order.orderNumber}"
            withContext(Dispatchers.Main) {
                if (printRes.isSuccess) {
                    _printErrorNotification.value = null
                    onResult(true, "تمت إعادة إرسال أمر طباعة الفاتورة $invoiceNumber بنجاح!")
                } else {
                    val err = printRes.exceptionOrNull()?.localizedMessage ?: "فشل الاتصال بالطابعة"
                    _printErrorNotification.value = "تنبيه: فشلت طباعة الفاتورة $invoiceNumber ($err)"
                    onResult(false, "فشل الطباعة: $err")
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
                val bytes = PrinterConfigManager.generateReceiptBytes(order, items, settings, appSet.currencySymbol, cashierNameFor(order))
                val printRes = PrinterConfigManager.printReceipt(context, settings, bytes)
                withContext(Dispatchers.Main) {
                    if (printRes.isSuccess) {
                        onResult(true, "تم إرسال الفاتورة #${order.orderNumber} إلى الطابعة بنجاح!")
                    } else {
                        val err = printRes.exceptionOrNull()?.localizedMessage ?: "فشل الاتصال بالطابعة"
                        onResult(false, "فشل الطباعة: $err")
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
            val bytes =
                PrinterConfigManager.generateProductBarcodeLabelBytes(
                    product = product,
                    settings = settings,
                    storeName = appSet.storeName,
                    currencySymbol = appSet.currencySymbol,
                    categoryName = categoryName,
                )
            val printRes = PrinterConfigManager.printReceipt(context, settings, bytes)
            withContext(Dispatchers.Main) {
                if (printRes.isSuccess) {
                    onResult(true, "تمت طباعة ملصق الباركود للصنف (${product.name}) بنجاح!")
                } else {
                    val err = printRes.exceptionOrNull()?.localizedMessage ?: "فشل الاتصال بالطابعة"
                    onResult(false, "فشل طباعة الملصق: $err")
                }
            }
        }
    }

    /**
     * يضبط اسم الكاشير الحالي عند تسجيل الدخول أو التبديل أو بدء وردية. تغيير يطلقه النظام فلا يخضع لشرط المدير
     * (كان يُرفض بصمت فيبقى اسم المدير السابق ظاهراً للكاشير).
     */
    fun setCurrentCashierName(name: String) {
        if (name.isBlank() || name == _appSettings.value.currentCashierName) return
        persistAppSettings(_appSettings.value.copy(currentCashierName = name))
    }

    fun updateCurrentCashierName(name: String) {
        if (!permissions.has(Permission.SETTINGS) || !permissions.isAdmin()) return
        setCurrentCashierName(name)
    }
}
