package com.moamen.pos.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.moamen.pos.data.AppDatabase
import com.moamen.pos.data.CategoryNames
import com.moamen.pos.data.DatabaseIntegrity
import com.moamen.pos.data.ProductStockViolation
import com.moamen.pos.data.ReportData
import com.moamen.pos.data.dao.ReconciliationDao
import com.moamen.pos.data.dao.ReportDao
import com.moamen.pos.data.model.CartItem
import com.moamen.pos.data.model.CashTransaction
import com.moamen.pos.data.model.Category
import com.moamen.pos.data.model.Customer
import com.moamen.pos.data.model.CustomerAddress
import com.moamen.pos.data.model.CustomerPayment
import com.moamen.pos.data.model.CustomerPhone
import com.moamen.pos.data.model.Expense
import com.moamen.pos.data.model.HeldInvoiceWithDetails
import com.moamen.pos.data.model.Order
import com.moamen.pos.data.model.OrderItem
import com.moamen.pos.data.model.PaymentMethod
import com.moamen.pos.data.model.Product
import com.moamen.pos.data.model.ProductAddon
import com.moamen.pos.data.model.ProductCostAnalysis
import com.moamen.pos.data.model.ProductVariant
import com.moamen.pos.data.model.ProductVariantDraft
import com.moamen.pos.data.model.ProductVariantView
import com.moamen.pos.data.model.ProductView
import com.moamen.pos.data.model.PurchaseInvoice
import com.moamen.pos.data.model.PurchaseItem
import com.moamen.pos.data.model.Recipe
import com.moamen.pos.data.model.ReturnItem
import com.moamen.pos.data.model.ReturnTransaction
import com.moamen.pos.data.model.Shift
import com.moamen.pos.data.model.ShiftLiveStats
import com.moamen.pos.data.model.StockBatch
import com.moamen.pos.data.model.StockItem
import com.moamen.pos.data.model.StockMovement
import com.moamen.pos.data.model.Supplier
import com.moamen.pos.data.model.UnitConversion
import com.moamen.pos.data.model.User
import com.moamen.pos.data.model.VariantRecipeDetail
import com.moamen.pos.data.model.WasteRow
import com.moamen.pos.data.repository.CustomerContactsRepository
import com.moamen.pos.data.repository.PosRepository
import com.moamen.pos.sync.SyncManager
import com.moamen.pos.util.AppDateFormatter
import com.moamen.pos.util.AppLog
import com.moamen.pos.util.AppSettings
import com.moamen.pos.util.AppSettingsManager
import com.moamen.pos.util.CallReceiver
import com.moamen.pos.util.Money
import com.moamen.pos.util.PrinterConfigManager
import com.moamen.pos.util.PrinterSettings
import com.moamen.pos.util.Qty
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

internal const val PERMISSION_DENIED_MESSAGE = "ليست لديك صلاحية تنفيذ هذه العملية."

class PosViewModel(
    application: Application,
) : AndroidViewModel(application) {
    private val db = AppDatabase.getDatabase(application)
    private val repository = PosRepository(db.posDao())
    private val customerContactsRepository = CustomerContactsRepository(db.customerContactsDao())

    // --- Users, Authentication & Permissions ---
    val allUsers: StateFlow<List<User>> =
        repository.allUsers
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeUsers: StateFlow<List<User>> =
        repository.activeUsers
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _currentUser = MutableStateFlow<User?>(null)
    val currentUser: StateFlow<User?> = _currentUser.asStateFlow()

    // الصلاحيات في PermissionGate؛ هذه الدالة تفوّض إليه فتبقى كل نقاط الاستدعاء كما هي.
    private val permissions = PermissionGate { _currentUser.value }

    private fun hasPermission(vararg anyOf: Permission): Boolean = permissions.has(*anyOf)

    companion object {
        private const val TAG = "PosViewModel"
        private const val DEFAULT_ITEM_TYPE = "RAW"
        private const val DEFAULT_TRACKING_MODE = "SIMPLE"
    }

    private fun isCurrentUserAdmin(): Boolean = permissions.isAdmin()

    private fun logFailure(e: Throwable) = AppLog.w(TAG, "operation failed: ${e.javaClass.simpleName}")

    private fun userMessage(
        e: Throwable?,
        fallback: String = "حدث خطأ غير متوقع. حاول مرة أخرى.",
    ): String {
        if (e == null) return fallback
        val authored =
            (e is IllegalArgumentException || e is IllegalStateException) &&
                e.message?.any { it in '\u0600'..'\u06FF' } == true
        return if (authored) e.message ?: fallback else fallback
    }

    // --- Product Add-ons & Modifiers Management (Moved up to prevent uninitialized property Flow combine NPE) ---
    private val _allProductAddons = MutableStateFlow<List<ProductAddon>>(emptyList())
    val allProductAddons: StateFlow<List<ProductAddon>> = _allProductAddons.asStateFlow()

    // --- Held Invoices State (Moved up to prevent uninitialized property Flow combine NPE) ---
    private val _heldInvoicesWithDetails = MutableStateFlow<List<HeldInvoiceWithDetails>>(emptyList())
    val heldInvoicesWithDetails: StateFlow<List<HeldInvoiceWithDetails>> = _heldInvoicesWithDetails.asStateFlow()

    init {
        CallReceiver.onIncomingCallListener = { incomingNumber ->
            handleIncomingCall(incomingNumber)
        }

        viewModelScope.launch {
            repository.allProductAddons.collect { addons ->
                _allProductAddons.value = addons
            }
        }

        viewModelScope.launch {
            combine(repository.allHeldInvoices, repository.allProducts, allProductAddons) { heldList, productsList, addonsList ->
                val resultList = mutableListOf<HeldInvoiceWithDetails>()
                for (held in heldList) {
                    val items = repository.getHeldInvoiceItems(held.id)
                    val cartItems =
                        items.mapNotNull { item ->
                            val product = productsList.firstOrNull { it.id == item.productId }
                            if (product != null) {
                                val storedAddonIds =
                                    item.addonIds
                                        .split(',')
                                        .mapNotNull { it.toLongOrNull() }
                                        .toSet()
                                val matchedAddons =
                                    if (storedAddonIds.isNotEmpty()) {
                                        addonsList.filter { it.id in storedAddonIds }
                                    } else {
                                        addonsList.filter { item.itemNote.contains(it.name, ignoreCase = true) }
                                    }
                                CartItem(
                                    product = product,
                                    quantity = item.quantity,
                                    itemDiscountType = item.itemDiscountType,
                                    itemDiscountValue = item.itemDiscountValue,
                                    itemNote = item.itemNote,
                                    selectedAddons = matchedAddons,
                                    variant = item.variantId?.let { repository.getProductVariant(it) },
                                )
                            } else {
                                null
                            }
                        }
                    if (cartItems.isNotEmpty()) {
                        resultList.add(HeldInvoiceWithDetails(held, cartItems))
                    }
                }
                resultList
            }.collect { list ->
                _heldInvoicesWithDetails.value = list
            }
        }
    }

    // --- Inventory & Products ---
    val allStockItems: StateFlow<List<StockItem>> =
        repository.allStockItems
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allIngredients: StateFlow<List<StockItem>> get() = allStockItems

    val lowStockItems: StateFlow<List<StockItem>> =
        repository.lowStockItems
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val lowStockIngredients: StateFlow<List<StockItem>> get() = lowStockItems

    val expiringBatches: StateFlow<List<StockBatch>> =
        run {
            val thirtyDaysAhead =
                AppDateFormatter("yyyy-MM-dd", java.util.Locale.US).format(
                    java.util.Date(System.currentTimeMillis() + 30L * 86400000L),
                )
            repository
                .getBatchesExpiringBefore(thirtyDaysAhead)
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
        }

    val nearExpiryProducts: StateFlow<List<ProductView>> =
        expiringBatches
            .combine(repository.allProductViews) { batches: List<StockBatch>, pvs: List<ProductView> ->
                val expiringItemIds = batches.map { it.itemId }.toSet()
                pvs.filter { pv -> pv.product.stockItemId?.let { it in expiringItemIds } == true }
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allProducts: StateFlow<List<Product>> =
        repository.allProducts
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allProductViews: StateFlow<List<ProductView>> =
        repository.allProductViews
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allExpenses: StateFlow<List<Expense>> =
        repository.allExpenses
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allCashTransactions: StateFlow<List<CashTransaction>> =
        repository.allCashTransactions
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allCustomers: StateFlow<List<Customer>> =
        repository.allCustomers
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allCustomerPayments: StateFlow<List<CustomerPayment>> =
        repository.allCustomerPayments
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allSuppliers: StateFlow<List<Supplier>> =
        repository.allSuppliers
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allPurchaseInvoices: StateFlow<List<PurchaseInvoice>> =
        repository.allPurchaseInvoices
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allReturnTransactions: StateFlow<List<ReturnTransaction>> =
        repository.allReturnTransactions
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allReturnItems: StateFlow<List<ReturnItem>> =
        repository.allReturnItems
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** تقرير الفترة [from, to]: أرقام مجمّعة بـ SQL + قوائم الفترة فقط (المرحلة 7-أ). */
    fun observeReport(
        from: Long,
        to: Long,
    ): Flow<ReportData> = repository.observeReport(from, to)

    /** استعلامات التقارير (قراءة فقط) التي تبني منها صفحة الاستعلامات جداول صفوفها. */
    val reportDao: ReportDao get() = repository.reports

    /** مطابقة الأرصدة مع دفتر الحركات (قراءة فقط) لتقرير مطابقة حساب العميل. */
    val reconciliationDao: ReconciliationDao get() = repository.reconciliation

    suspend fun getPurchaseInvoiceById(id: Long): PurchaseInvoice? = repository.getPurchaseInvoiceById(id)

    // --- Shifts & Z-Report Management ---
    val allShifts: StateFlow<List<Shift>> =
        repository.allShifts
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeShift: StateFlow<Shift?> =
        repository.activeShift
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    // الطلبات المحمَّلة للعرض = نافذة (آخر 90 يوماً + الوردية الحالية + ما تطلبه الشاشة)، لا كل التاريخ (المرحلة 4.1).
    internal val ordersWindow = OrdersWindow(viewModelScope, repository, activeShift)
    val loadedOrders: StateFlow<List<Order>> = ordersWindow.orders

    // --- App Features & General Settings ---
    // الحالة (إعدادات التطبيق والطابعة) في SettingsState (كائنات StateFlow نفسها، فتبقى مشتركة مع بقية الدوال هنا)،
    // والمنطق في SettingsPrintingOperations؛ الاسمان _appSettings و_printerSettings مجرد مراجع لنفس الكائنات.
    private val settingsState =
        SettingsState(
            AppSettingsManager.getSettings(application),
            PrinterConfigManager.getSettings(application),
        )

    private val _appSettings = settingsState.appSettings
    val appSettings: StateFlow<AppSettings> = _appSettings.asStateFlow()

    fun updateAppSettings(settings: AppSettings) = settingsPrinting.updateAppSettings(settings)

    fun toggleDarkMode() = settingsPrinting.toggleDarkMode()

    fun resetAppSettings() = settingsPrinting.resetAppSettings()

    // --- Thermal Printer Settings (ESC/POS Bluetooth & Network) ---
    private val _printerSettings = settingsState.printerSettings
    val printerSettings: StateFlow<PrinterSettings> = _printerSettings.asStateFlow()

    private fun receiptSettings(): PrinterSettings = settingsPrinting.receiptSettings()

    fun updatePrinterSettings(settings: PrinterSettings) = settingsPrinting.updatePrinterSettings(settings)

    /** اسم المستخدم (الكاشير) الذي أنشأ الطلب؛ وإن لم يوجد يُستخدم المستخدم الحالي. */
    private suspend fun cashierNameFor(order: Order): String = settingsPrinting.cashierNameFor(order)

    fun testPrint(
        settings: PrinterSettings,
        onResult: (Boolean, String) -> Unit,
    ) = settingsPrinting.testPrint(settings, onResult)

    /** طباعة تجريبية لبون المطبخ بالإعدادات الحالية (قبل الحفظ). */
    fun testKitchenPrint(
        settings: PrinterSettings,
        onResult: (Boolean, String) -> Unit,
    ) = settingsPrinting.testKitchenPrint(settings, onResult)

    /** نص معاينة بون المطبخ لطلب محفوظ. */
    fun kitchenPreviewText(
        order: Order,
        items: List<OrderItem>,
    ): String = settingsPrinting.kitchenPreviewText(order, items)

    /** طباعة بون المطبخ لطلب محفوظ (يدوياً من سجل الفواتير أو من نافذة الفاتورة). */
    fun printKitchenTicket(
        order: Order,
        onResult: (Boolean, String) -> Unit = { _, _ -> },
    ) = settingsPrinting.printKitchenTicket(order, onResult)

    // --- POS Search & Category Filter ---
    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedCategory = MutableStateFlow("الكل")
    val selectedCategory: StateFlow<String> = _selectedCategory.asStateFlow()

    private val _selectedProductsTab = MutableStateFlow(0)
    val selectedProductsTab: StateFlow<Int> = _selectedProductsTab.asStateFlow()

    fun setSelectedProductsTab(tab: Int) {
        _selectedProductsTab.value = tab
    }

    val filteredProducts: StateFlow<List<Product>> =
        combine(
            allProducts,
            _searchQuery,
            _selectedCategory,
            repository.allCategories,
        ) { products, query, category, categoryRows ->
            val selectedCategoryId =
                categoryRows
                    .firstOrNull { CategoryNames.key(it.name) == CategoryNames.key(category) }
                    ?.id
            products.filter { product ->
                val matchesCategory = (
                    category == "All" || category == "الكل" ||
                        (selectedCategoryId != null && product.categoryId == selectedCategoryId)
                )
                val matchesQuery =
                    query.isBlank() ||
                        product.name.contains(query, ignoreCase = true) ||
                        product.barcode.orEmpty().contains(query, ignoreCase = true)
                matchesCategory && matchesQuery
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setSelectedCategory(category: String) {
        _selectedCategory.value = category
    }

    // --- Cart State ---
    // الحالة كلها في CartState (كائنات StateFlow نفسها، فتبقى مشتركة مع الدفع وبقية الدوال هنا)،
    // والمنطق في CartOperations؛ هنا واجهة عامة ثابتة تفوّض إليه. الأسماء _cart و_orderType... مجرد مراجع لنفس الكائنات.
    private val cartState = CartState()

    private val cartOps =
        CartOperations(
            scope = viewModelScope,
            repository = repository,
            dao = db.posDao(),
            permissions = permissions,
            context = application,
            state = cartState,
            appSettings = { _appSettings.value },
            heldInvoices = { _heldInvoicesWithDetails.value },
            allProductAddons = { _allProductAddons.value },
            allCustomers = { allCustomers.value },
        )

    private val _cart = cartState.cart
    val cart: StateFlow<List<CartItem>> = _cart.asStateFlow()

    private val _productVariantSelection = cartState.productVariantSelection
    val productVariantSelection: StateFlow<ProductVariantSelection?> = _productVariantSelection.asStateFlow()

    fun requestAddProduct(product: Product) = cartOps.requestAddProduct(product)

    fun addSelectedProductVariant(variant: ProductVariantView) = cartOps.addSelectedProductVariant(variant)

    fun dismissProductVariantSelection() = cartOps.dismissProductVariantSelection()

    private val _editingOrderId = cartState.editingOrderId
    val editingOrderId: StateFlow<Long?> = _editingOrderId.asStateFlow()

    fun cancelOrderEdit() = cartOps.cancelOrderEdit()

    val cartTotal: StateFlow<Long> =
        _cart
            .combine(_cart) { cartList, _ ->
                cartList.sumOf { it.subtotal }
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0L)

    val cartItemCount: StateFlow<Int> =
        _cart
            .combine(_cart) { cartList, _ ->
                cartList.sumOf { (it.quantity / 1000L).coerceAtLeast(1L) }.toInt()
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    // --- Delivery, Discounts & Customer State ---
    private val _orderType = cartState.orderType
    val orderType: StateFlow<String> = _orderType.asStateFlow()

    private val _deliveryFee = cartState.deliveryFee
    val deliveryFee: StateFlow<Long> = _deliveryFee.asStateFlow()

    private val _orderDiscountType = cartState.orderDiscountType
    val orderDiscountType: StateFlow<String> = _orderDiscountType.asStateFlow()

    private val _orderDiscountValue = cartState.orderDiscountValue
    val orderDiscountValue: StateFlow<Double> = _orderDiscountValue.asStateFlow()

    private val _redeemedPoints = cartState.redeemedPoints
    val redeemedPoints: StateFlow<Int> = _redeemedPoints.asStateFlow()

    private val _customerPhone = cartState.customerPhone
    val customerPhone: StateFlow<String> = _customerPhone.asStateFlow()

    private val _customerAddress = cartState.customerAddress
    val customerAddress: StateFlow<String> = _customerAddress.asStateFlow()

    fun setOrderType(type: String) = cartOps.setOrderType(type)

    fun setDeliveryFee(fee: Long) = cartOps.setDeliveryFee(fee)

    fun setDeliveryFee(fee: Double) {
        _deliveryFee.value = Money.fromPounds(fee).coerceAtLeast(0L)
    }

    fun setOrderDiscount(
        type: String,
        value: Double,
    ) = cartOps.setOrderDiscount(type, value)

    fun clearOrderDiscount() = cartOps.clearOrderDiscount()

    fun setItemDiscount(
        productId: Long,
        type: String,
        value: Double,
        variantId: Long? = null,
    ) = cartOps.setItemDiscount(productId, type, value, variantId)

    fun removeItemDiscount(
        productId: Long,
        variantId: Long? = null,
    ) = cartOps.removeItemDiscount(productId, variantId)

    // --- Customer Selection in POS ---
    private val _selectedCustomer = cartState.selectedCustomer
    val selectedCustomer: StateFlow<Customer?> = _selectedCustomer.asStateFlow()

    fun setCustomerDetails(
        phone: String,
        address: String,
    ) = cartOps.setCustomerDetails(phone, address)

    fun selectCustomer(customer: Customer?) = cartOps.selectCustomer(customer)

    fun createAndSaveCustomer(
        name: String,
        phone: String,
        address: String,
        onCreated: ((Customer) -> Unit)? = null,
    ) = cartOps.createAndSaveCustomer(name, phone, address, onCreated)

    fun addToCart(
        product: Product,
        playSound: Boolean = true,
        variant: ProductVariant? = null,
    ) = cartOps.addToCart(product, playSound, variant)

    fun updateCartQuantity(
        productId: Long,
        quantity: Long,
        variantId: Long? = null,
    ) = cartOps.updateCartQuantity(productId, quantity, variantId)

    fun updateCartQuantity(
        productId: Long,
        quantity: Double,
        variantId: Long? = null,
    ) = updateCartQuantity(productId, Qty.fromDouble(quantity), variantId)

    fun updateCartQuantity(
        productId: Long,
        quantity: Int,
        variantId: Long? = null,
    ) = updateCartQuantity(productId, quantity * 1000L, variantId)

    fun updateCartItemNote(
        productId: Long,
        note: String,
        variantId: Long? = null,
    ) = cartOps.updateCartItemNote(productId, note, variantId)

    fun updateCartItemAddons(
        productId: Long,
        addons: List<ProductAddon>,
        variantId: Long? = null,
    ) = cartOps.updateCartItemAddons(productId, addons, variantId)

    fun updateCartItemCustomization(
        productId: Long,
        note: String,
        addons: List<ProductAddon>,
        variantId: Long? = null,
    ) = cartOps.updateCartItemCustomization(productId, note, addons, variantId)

    fun removeFromCart(
        productId: Long,
        variantId: Long? = null,
    ) = cartOps.removeFromCart(productId, variantId)

    fun clearCart() = cartOps.clearCart()

    // --- Hold / Suspend Invoice Actions ---

    fun holdCurrentCart(
        referenceNote: String,
        onSuccess: () -> Unit,
        onFailure: (String) -> Unit = {},
    ) = cartOps.holdCurrentCart(referenceNote, onSuccess, onFailure)

    fun restoreHeldInvoice(
        details: HeldInvoiceWithDetails,
        autoHoldCurrentCartFirst: Boolean = false,
        onComplete: () -> Unit,
    ) = cartOps.restoreHeldInvoice(details, autoHoldCurrentCartFirst, onComplete)

    fun deleteHeldInvoice(heldInvoiceId: Long) = cartOps.deleteHeldInvoice(heldInvoiceId)

    // Barcode quick add
    fun onBarcodeScanned(
        barcode: String,
        onResult: (Boolean, String) -> Unit,
    ) = cartOps.onBarcodeScanned(barcode, onResult)

    // --- Checkout & Printing ---
    // حالة الإيصال والطباعة كلها في CheckoutState (كائنات StateFlow نفسها، فتبقى مشتركة مع إعادة الطباعة هنا)،
    // وإتمام البيع في CheckoutOperations؛ الأسماء _lastCheckoutReceipt و_checkoutInProgress... مجرد مراجع لنفس الكائنات.
    private val checkoutState = CheckoutState()

    private val _lastCheckoutReceipt = checkoutState.lastCheckoutReceipt
    val lastCheckoutReceipt: StateFlow<String?> = _lastCheckoutReceipt.asStateFlow()
    private val _checkoutInProgress = checkoutState.checkoutInProgress
    val checkoutInProgress: StateFlow<Boolean> = _checkoutInProgress.asStateFlow()

    private val _lastCheckoutOrder = checkoutState.lastCheckoutOrder
    val lastCheckoutOrder: StateFlow<Order?> = _lastCheckoutOrder.asStateFlow()
    private val _lastCheckoutItems = checkoutState.lastCheckoutItems
    val lastCheckoutItems: StateFlow<List<OrderItem>> = _lastCheckoutItems.asStateFlow()

    private val _printErrorNotification = checkoutState.printErrorNotification
    val printErrorNotification: StateFlow<String?> = _printErrorNotification.asStateFlow()

    // المنطق كله في SettingsPrintingOperations؛ هنا واجهة عامة ثابتة تفوّض إليه.
    private val settingsPrinting =
        SettingsPrintingOperations(
            scope = viewModelScope,
            dao = db.posDao(),
            permissions = permissions,
            context = application,
            settingsState = settingsState,
            checkoutState = checkoutState,
            currentUser = { _currentUser.value },
        )

    fun clearPrintErrorNotification() = settingsPrinting.clearPrintErrorNotification()

    /**
     * استبدال نقاط العميل برصيد خصم مالي مباشر (كل 10 نقاط = 1 وحدة نقدية)
     */
    fun redeemPointsForDiscount(points: Int) = cartOps.redeemPointsForDiscount(points)

    fun exportEncryptedBackup(
        password: String,
        onResult: (String?, String) -> Unit,
    ) = backup.exportEncryptedBackup(password, onResult)

    fun restoreEncryptedBackup(
        encryptedData: String,
        password: String,
        onResult: (Boolean, String) -> Unit,
    ) = backup.restoreEncryptedBackup(encryptedData, password, onResult)

    /** يرسم صورة فاتورة العميل (نفس اللي بتتطبع) للمعاينة. بيشتغل على خيط خلفي. */
    suspend fun renderReceiptBitmap(
        order: Order,
        items: List<OrderItem>,
    ): android.graphics.Bitmap? = settingsPrinting.renderReceiptBitmap(order, items)

    /** نفس الدالة السابقة لكن بتجيب أصناف الفاتورة من قاعدة البيانات (لإعادة الطباعة من شاشة الطلبات). */
    suspend fun renderReceiptBitmap(order: Order): android.graphics.Bitmap? = settingsPrinting.renderReceiptBitmap(order)

    fun dismissReceipt() = settingsPrinting.dismissReceipt()

    fun retryLastPrint(onResult: (Boolean, String) -> Unit = { _, _ -> }) = settingsPrinting.retryLastPrint(onResult)

    fun printLastOrderReceipt(onResult: (Boolean, String) -> Unit = { _, _ -> }) = settingsPrinting.printLastOrderReceipt(onResult)

    fun printOrderDirectly(
        order: Order,
        onResult: (Boolean, String) -> Unit = { _, _ -> },
    ) = settingsPrinting.printOrderDirectly(order, onResult)

    // المنطق كله في CheckoutOperations؛ هنا واجهة عامة ثابتة تفوّض إليه.
    private val checkoutOps =
        CheckoutOperations(
            scope = viewModelScope,
            repository = repository,
            dao = db.posDao(),
            permissions = permissions,
            context = application,
            customerContactsRepository = customerContactsRepository,
            cartState = cartState,
            checkoutState = checkoutState,
            appSettings = { _appSettings.value },
            receiptSettings = { receiptSettings() },
            cashierNameFor = { order -> cashierNameFor(order) },
            currentUserId = { _currentUser.value?.id },
        )

    fun checkout(
        paymentMethod: String = PaymentMethod.CASH,
        cashPaid: Long = 0L,
        cardPaid: Long = 0L,
        qrPaid: Long = 0L,
        creditAmount: Long = 0L,
        customerName: String = "عميل نقدي عام",
        customerPhone: String = "",
        customerAddress: String = "",
        onFailure: (String) -> Unit = {},
        onSuccess: (Order, List<OrderItem>) -> Unit,
    ) = checkoutOps.checkout(
        paymentMethod,
        cashPaid,
        cardPaid,
        qrPaid,
        creditAmount,
        customerName,
        customerPhone,
        customerAddress,
        onFailure,
        onSuccess,
    )

    // --- Recipe BOM & Food Cost Analysis ---
    private val _selectedProductCostAnalysis = MutableStateFlow<ProductCostAnalysis?>(null)
    val selectedProductCostAnalysis: StateFlow<ProductCostAnalysis?> = _selectedProductCostAnalysis.asStateFlow()

    fun loadProductCostAnalysis(product: Product) {
        viewModelScope.launch {
            val analysis = repository.getProductCostAnalysis(product)
            _selectedProductCostAnalysis.value = analysis
        }
    }

    fun clearProductCostAnalysis() {
        _selectedProductCostAnalysis.value = null
    }

    // --- Add / Update Stock Items ---
    // المنطق كله في StockOperations؛ هنا واجهة عامة ثابتة تفوّض إليه.
    private val stock =
        StockOperations(
            scope = viewModelScope,
            repository = repository,
            permissions = permissions,
            currentUserId = { _currentUser.value?.id },
        )

    fun addStockItem(
        name: String,
        unit: String,
        costPerUnit: Long,
        stockQuantity: Long,
        minStockAlert: Long,
        itemType: String = DEFAULT_ITEM_TYPE,
        trackingMode: String = DEFAULT_TRACKING_MODE,
        category: String = "",
    ) = stock.addStockItem(name, unit, costPerUnit, stockQuantity, minStockAlert, itemType, trackingMode, category)

    fun addStockItem(
        name: String,
        unit: String,
        costPerUnit: Double,
        stockQuantity: Double,
        minStockAlert: Double,
        itemType: String = "RAW",
        trackingMode: String = "SIMPLE",
        category: String = "",
    ) {
        if (!hasPermission(Permission.INVENTORY)) return
        addStockItem(
            name = name,
            unit = unit,
            costPerUnit = Money.costFromPounds(costPerUnit),
            stockQuantity = Qty.fromDouble(stockQuantity),
            minStockAlert = Qty.fromDouble(minStockAlert),
            itemType = itemType,
            trackingMode = trackingMode,
            category = category,
        )
    }

    fun updateStockItem(item: StockItem) = stock.updateStockItem(item)

    fun restockStockItem(
        id: Long,
        addedStock: Long,
        totalCost: Long = 0L,
        onComplete: (Boolean) -> Unit = {},
    ) = stock.restockStockItem(id, addedStock, totalCost, onComplete)

    fun restockStockItem(
        id: Long,
        addedStock: Double,
        cost: Double = 0.0,
        onComplete: (Boolean) -> Unit = {},
    ) = restockStockItem(
        id = id,
        addedStock = Qty.fromDouble(addedStock),
        totalCost = Money.fromPounds(cost * addedStock),
        onComplete = onComplete,
    )

    fun deleteStockItem(
        id: Long,
        onComplete: (Boolean) -> Unit = {},
    ) = stock.deleteStockItem(id, onComplete)

    // --- Unit conversions (WP-E) ---

    fun getUnitConversions(stockItemId: Long): kotlinx.coroutines.flow.Flow<List<UnitConversion>> = stock.getUnitConversions(stockItemId)

    fun saveUnitConversion(
        conversion: UnitConversion,
        onComplete: (Boolean, String) -> Unit = { _, _ -> },
    ) = stock.saveUnitConversion(conversion, onComplete)

    fun deleteUnitConversion(
        id: Long,
        onComplete: (Boolean) -> Unit = {},
    ) = stock.deleteUnitConversion(id, onComplete)

    fun addIngredient(
        name: String,
        unit: String,
        costPerUnit: Double,
        stockQuantity: Double,
        minStockAlert: Double,
        itemType: String = "RAW",
        trackingMode: String = "SIMPLE",
        category: String = "",
    ) {
        if (!hasPermission(Permission.INVENTORY)) return
        addStockItem(name, unit, costPerUnit, stockQuantity, minStockAlert, itemType, trackingMode, category)
    }

    fun updateIngredient(item: StockItem) = updateStockItem(item)

    fun restockIngredient(
        id: Long,
        addedStock: Double,
        cost: Double = 0.0,
        onComplete: (Boolean) -> Unit = {},
    ) = restockStockItem(id, addedStock, cost, onComplete)

    fun deleteIngredient(
        id: Long,
        onComplete: (Boolean) -> Unit = {},
    ) = deleteStockItem(id, onComplete)

    fun forceDeleteIngredient(
        id: Long,
        onComplete: (Boolean) -> Unit = {},
    ) = stock.forceDeleteIngredient(id, onComplete)

    // --- Products, Categories & Add-ons ---
    // المنطق كله في CatalogOperations؛ هنا واجهة عامة ثابتة تفوّض إليه.
    private val catalog =
        CatalogOperations(
            scope = viewModelScope,
            repository = repository,
            permissions = permissions,
            categories = { allCategories.value },
            appSettings = { _appSettings.value },
            updateAppSettings = { updateAppSettings(it) },
            currentUserId = { _currentUser.value?.id },
        )

    // --- Products & Recipes ---
    fun addProduct(
        name: String,
        category: String,
        price: Long,
        barcode: String = "",
        description: String = "",
        wholesalePrice: Long = 0L,
        stockQuantity: Long = 0L,
        minStockAlert: Long = 5000L,
        unit: String = "قطعة",
        trackingMode: String = "SIMPLE",
        costPrice: Long = 0L,
        expiryDate: String = "",
        batchNumber: String = "",
        businessType: String = "GENERAL",
        recipeIngredients: List<Pair<Long, Long>> = emptyList(),
        imageUri: String = "",
        onResult: (Boolean, String?) -> Unit = { _, _ -> },
    ) = catalog.addProduct(
        name,
        category,
        price,
        barcode,
        description,
        wholesalePrice,
        stockQuantity,
        minStockAlert,
        unit,
        trackingMode,
        costPrice,
        expiryDate,
        batchNumber,
        recipeIngredients,
        imageUri,
        onResult,
    )

    // --- المتغيرات والوصفات ---
    // المنطق كله في VariantRecipeOperations؛ هنا واجهة عامة ثابتة تفوّض إليه.
    // تحليل تكلفة الوصفة (selectedProductCostAnalysis) يبقى حالة في الـViewModel وتُحدَّث عبر loadProductCostAnalysis.
    private val variantRecipes =
        VariantRecipeOperations(
            scope = viewModelScope,
            repository = repository,
            permissions = permissions,
            getProductById = { id -> db.posDao().getProductById(id) },
            loadProductCostAnalysis = { loadProductCostAnalysis(it) },
            logFailure = { logFailure(it) },
            userMessage = { e, fallback -> userMessage(e, fallback) },
        )

    // --- متغيرات بوصفة/مخزون خاص (كريب بانيه: جبنة موتزاريلا، رومي، خضروات...) ---
    fun loadProductVariantsForManagement(
        productId: Long,
        onLoaded: (List<ProductVariantView>) -> Unit,
    ) = variantRecipes.loadProductVariantsForManagement(productId, onLoaded)

    fun loadVariantRecipe(
        variantId: Long,
        onLoaded: (List<VariantRecipeDetail>) -> Unit,
    ) = variantRecipes.loadVariantRecipe(variantId, onLoaded)

    /**
     * يحفظ متغيراً يخصم من المخزون عبر وصفة المنتج أو وصفة خاصة به، مع صنف مرتبط اختياري (مثل الإضافة).
     * [variantId] = 0 للإضافة. الأسعار بالقروش والكميات بالميلي وحدة.
     */
    fun saveRecipeVariant(
        productId: Long,
        variantId: Long,
        name: String,
        barcode: String,
        price: Long?,
        stockMode: String,
        linkedStockItemId: Long?,
        linkedStockItemQty: Long,
        recipeLines: List<Pair<Long, Long>>,
        onResult: (Boolean, String) -> Unit,
    ) = variantRecipes.saveRecipeVariant(
        productId,
        variantId,
        name,
        barcode,
        price,
        stockMode,
        linkedStockItemId,
        linkedStockItemQty,
        recipeLines,
        onResult,
    )

    fun setProductVariantActive(
        variantId: Long,
        isActive: Boolean,
        onResult: (Boolean) -> Unit,
    ) = variantRecipes.setProductVariantActive(variantId, isActive, onResult)

    fun deleteRecipeVariant(
        variantId: Long,
        onResult: (Boolean, String) -> Unit,
    ) = variantRecipes.deleteRecipeVariant(variantId, onResult)

    fun addProductWithVariants(
        product: Product,
        attributes: List<Pair<String, List<String>>>,
        variants: List<ProductVariantDraft>,
        categoryName: String = "",
        onResult: (Boolean, String) -> Unit,
    ) = variantRecipes.addProductWithVariants(product, attributes, variants, categoryName, onResult)

    fun addProduct(
        name: String,
        category: String,
        price: Double,
        barcode: String = "",
        description: String = "",
        wholesalePrice: Double = 0.0,
        stockQuantity: Double = 0.0,
        minStockAlert: Double = 5.0,
        unit: String = "قطعة",
        trackingMode: String = "SIMPLE",
        costPrice: Double = 0.0,
        expiryDate: String = "",
        batchNumber: String = "",
        businessType: String = "GENERAL",
        recipeIngredients: List<Pair<Long, Double>> = emptyList(),
        imageUri: String = "",
        onResult: (Boolean, String?) -> Unit = { _, _ -> },
    ) {
        if (!hasPermission(Permission.INVENTORY)) return
        addProduct(
            name = name,
            category = category,
            price = Money.fromPounds(price),
            barcode = barcode,
            description = description,
            wholesalePrice = Money.fromPounds(wholesalePrice),
            stockQuantity = Qty.fromDouble(stockQuantity),
            minStockAlert = Qty.fromDouble(minStockAlert),
            unit = unit,
            trackingMode = trackingMode,
            costPrice = Money.costFromPounds(costPrice),
            expiryDate = expiryDate,
            batchNumber = batchNumber,
            businessType = businessType,
            recipeIngredients = recipeIngredients.map { (id, q) -> id to Qty.fromDouble(q) },
            imageUri = imageUri,
            onResult = onResult,
        )
    }

    /** @param categoryName null = إبقاء فئة المنتج الحالية، "" = بلا فئة، أو اسم الفئة الجديدة. */
    fun updateProduct(
        product: Product,
        onResult: (Boolean, String?) -> Unit = { _, _ -> },
        categoryName: String? = null,
    ) = catalog.updateProduct(product, onResult, categoryName)

    fun auditProductStockIntegrity(onResult: (List<ProductStockViolation>) -> Unit) = stock.auditProductStockIntegrity(onResult)

    fun updateProductStock(
        productId: Long,
        newStock: Long,
    ) = stock.updateProductStock(productId, newStock)

    fun updateProductStock(
        productId: Long,
        newStock: Double,
    ) = updateProductStock(productId, Qty.fromDouble(newStock))

    fun adjustProductStock(
        productId: Long,
        delta: Long,
    ) = stock.adjustProductStock(productId, delta)

    fun adjustProductStock(
        productId: Long,
        delta: Double,
    ) = adjustProductStock(productId, Qty.fromDouble(delta))

    fun recordWaste(
        itemId: Long,
        qty: Long,
        reason: String,
        onComplete: (Boolean) -> Unit = {},
    ) = stock.recordWaste(itemId, qty, reason, onComplete)

    fun loadWasteRows(
        fromMs: Long,
        toMs: Long,
        onResult: (List<WasteRow>) -> Unit,
    ) = stock.loadWasteRows(fromMs, toMs, onResult)

    fun reconcileStock(
        itemId: Long,
        actualQty: Long,
        reason: String = "",
        onComplete: (Boolean) -> Unit = {},
    ) = stock.reconcileStock(itemId, actualQty, reason, onComplete)

    fun loadMovementsForItem(
        itemId: Long,
        onResult: (List<StockMovement>) -> Unit,
    ) = stock.loadMovementsForItem(itemId, onResult)

    // --- Category Management ---
    val allCategories: StateFlow<List<Category>> =
        repository.allCategories
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allCategoryNames: StateFlow<List<String>> =
        repository.allCategories
            .combine(repository.allProducts) { categories, _ ->
                val fromDb = categories.map { it.name.trim() }.filter { it.isNotEmpty() }
                val fromCustom =
                    _appSettings.value.customCategories
                        .map { it.trim() }
                        .filter { it.isNotEmpty() }
                (listOf("الكل") + fromDb + fromCustom).distinct()
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), listOf("الكل"))

    fun addCategory(
        categoryName: String,
        onComplete: (Boolean) -> Unit = {},
    ) = catalog.addCategory(categoryName, onComplete)

    fun addCategoryWithFlags(
        name: String,
        allowDecimals: Boolean,
        hasAddons: Boolean,
        onComplete: (Boolean) -> Unit = {},
    ) = catalog.addCategoryWithFlags(name, allowDecimals, hasAddons, onComplete)

    fun renameCategory(
        oldCategory: String,
        newCategory: String,
        onComplete: (Int) -> Unit = {},
    ) = catalog.renameCategory(oldCategory, newCategory, onComplete)

    fun deleteCategory(
        categoryName: String,
        onComplete: (Int) -> Unit = {},
    ) = catalog.deleteCategory(categoryName, onComplete)

    private fun loadInitialAddons(): List<ProductAddon> = emptyList()

    fun addProductAddon(
        name: String,
        categoryName: String,
        price: Long,
        costPrice: Long = 0L,
        linkedIngredientId: Long? = null,
        linkedIngredientQty: Long = 1000L,
        onComplete: (Boolean) -> Unit = {},
    ) = catalog.addProductAddon(name, categoryName, price, costPrice, linkedIngredientId, linkedIngredientQty, onComplete)

    fun addProductAddon(
        name: String,
        categoryName: String,
        price: Double,
        costPrice: Double = 0.0,
        linkedIngredientId: Long? = null,
        linkedIngredientQty: Double = 1.0,
        onComplete: (Boolean) -> Unit = {},
    ) {
        if (!hasPermission(Permission.INVENTORY)) {
            onComplete(false)
            return
        }
        addProductAddon(
            name = name,
            categoryName = categoryName,
            price = Money.fromPounds(price),
            costPrice = Money.fromPounds(costPrice),
            linkedIngredientId = linkedIngredientId,
            linkedIngredientQty = Qty.fromDouble(linkedIngredientQty),
            onComplete = onComplete,
        )
    }

    fun updateProductAddon(
        addon: ProductAddon,
        onComplete: () -> Unit = {},
    ) = catalog.updateProductAddon(addon, onComplete)

    fun deleteProductAddon(
        id: Long,
        onComplete: () -> Unit = {},
    ) = catalog.deleteProductAddon(id, onComplete)

    fun toggleProductAddonAvailability(addon: ProductAddon) = catalog.toggleProductAddonAvailability(addon)

    fun generateRandomBarcode(prefix: String = "622"): String {
        val randomDigits = (100000000..999999999).random().toString()
        val raw = "$prefix$randomDigits".take(12)
        // Calculate EAN-13 checksum
        var sum = 0
        for (i in 0 until 12) {
            val digit = raw[i].toString().toInt()
            sum += if (i % 2 == 0) digit else digit * 3
        }
        val checksum = (10 - (sum % 10)) % 10
        return "$raw$checksum"
    }

    fun printProductBarcodeLabel(
        product: Product,
        onResult: (Boolean, String) -> Unit = { _, _ -> },
    ) = settingsPrinting.printProductBarcodeLabel(product, onResult)

    fun seedBusinessPreset(
        sector: String,
        onDone: (Int) -> Unit = {},
    ) = catalog.seedBusinessPreset(sector, onDone)

    fun exportProductsCsv(onReady: (String) -> Unit) = dataTransfer.exportProductsCsv(onReady)

    fun importProductsCsv(
        csvContent: String,
        onResult: (Boolean, String) -> Unit,
    ) = dataTransfer.importProductsCsv(csvContent, onResult)

    fun deleteProduct(id: Long) = catalog.deleteProduct(id)

    fun updateProductRecipe(
        productId: Long,
        recipeIngredients: List<Pair<Long, Long>>,
    ) = variantRecipes.updateProductRecipe(productId, recipeIngredients)

    @JvmName("updateProductRecipeDouble")
    fun updateProductRecipe(
        productId: Long,
        recipeIngredients: List<Pair<Long, Double>>,
    ) = updateProductRecipe(productId, recipeIngredients.map { (id, q) -> id to Qty.fromDouble(q) })

    fun addRecipeIngredient(
        productId: Long,
        stockItemId: Long,
        quantity: Long,
    ) = variantRecipes.addRecipeIngredient(productId, stockItemId, quantity)

    fun addRecipeIngredient(
        productId: Long,
        stockItemId: Long,
        quantity: Double,
    ) = addRecipeIngredient(productId, stockItemId, Qty.fromDouble(quantity))

    fun removeRecipeIngredient(
        productId: Long,
        stockItemId: Long,
    ) = variantRecipes.removeRecipeIngredient(productId, stockItemId)

    // --- Expenses & Cash Drawer ---
    // المنطق كله في FinanceOperations؛ هنا واجهة عامة ثابتة تفوّض إليه.
    private val finance =
        FinanceOperations(
            scope = viewModelScope,
            repository = repository,
            permissions = permissions,
            currentUserId = { _currentUser.value?.id },
        )

    fun addExpense(
        title: String,
        amount: Long,
        category: String,
        notes: String = "",
        onComplete: (Boolean, String) -> Unit = { _, _ -> },
    ) = finance.addExpense(title, amount, category, notes, onComplete)

    fun addExpense(
        title: String,
        amount: Double,
        category: String,
        notes: String = "",
        onComplete: (Boolean, String) -> Unit = { _, _ -> },
    ) = addExpense(title, Money.fromPounds(amount), category, notes, onComplete)

    fun addCashAdjustment(
        type: String,
        amount: Long,
        reason: String,
        onComplete: (Boolean, String) -> Unit = { _, _ -> },
    ) = finance.addCashAdjustment(type, amount, reason, onComplete)

    fun addCashAdjustment(
        type: String,
        amount: Double,
        reason: String,
        onComplete: (Boolean, String) -> Unit = { _, _ -> },
    ) = addCashAdjustment(type, Money.fromPounds(amount), reason, onComplete)

    fun deleteExpense(
        expenseId: Long,
        onComplete: (Boolean) -> Unit = {},
    ) = finance.deleteExpense(expenseId, onComplete)

    // --- الطلبات والمرتجعات ---
    // المنطق كله في OrderOperations؛ هنا واجهة عامة ثابتة تفوّض إليه.
    // loadOrderForEdit تبقى هنا لأنها تكتب حالة السلة (تنتقل مع 1.10).
    private val orderOps =
        OrderOperations(
            scope = viewModelScope,
            context = application,
            repository = repository,
            dao = db.posDao(),
            permissions = permissions,
            appSettings = { _appSettings.value },
            receiptSettings = { receiptSettings() },
            cashierNameFor = { order -> cashierNameFor(order) },
            currentUserId = { _currentUser.value?.id },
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

    /**
     * Loads an order into cart for editing safely without cancelling the original order until checkout is confirmed
     */
    fun loadOrderForEdit(
        order: Order,
        onSuccess: () -> Unit,
    ) = cartOps.loadOrderForEdit(order, onSuccess)

    // --- Returns & Refunds Handling ---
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
    ): Long = orderOps.calculateReturnRefundAmount(order, orderItems, quantities)

    @JvmName("calculateReturnRefundAmountInt")
    fun calculateReturnRefundAmount(
        order: Order,
        orderItems: List<OrderItem>,
        quantities: Map<Long, Int>,
    ): Double = Money.toPounds(repository.calculateReturnRefundAmount(order, orderItems, quantities.mapValues { it.value * 1000L }))

    // =========================================================================
    // BACKUP & RESTORE / EXCEL EXPORT & IMPORT
    // =========================================================================

    // المنطق في BackupOperations (النسخ الاحتياطي والاسترجاع وإعادة الضبط) وDataTransferOperations
    // (استيراد وتصدير CSV وExcel)؛ هنا واجهة عامة ثابتة تفوّض إليهما.
    // المزامنة بين أجهزة المتجر (المرحلة 8): مدير واحد في العملية، وطبقة صلاحيات وتشغيل تلقائي هنا.
    val sync: SyncOperations =
        SyncOperations(
            scope = viewModelScope,
            manager = SyncManager.get(application),
            permissions = permissions,
            currentUserId = { _currentUser.value?.id },
        ).also { it.start() }

    private val backup =
        BackupOperations(
            scope = viewModelScope,
            repository = repository,
            permissions = permissions,
            context = application,
            clearAllTables = { db.clearAllTables() },
            integrityProblems = { DatabaseIntegrity.problems(db.openHelper.readableDatabase) },
            clearCurrentUser = { _currentUser.value = null },
            setAppSettings = { _appSettings.value = it },
            logFailure = { logFailure(it) },
            syncGuard = sync,
        )

    private val dataTransfer =
        DataTransferOperations(
            scope = viewModelScope,
            repository = repository,
            dao = db.posDao(),
            permissions = permissions,
            allCustomers = { allCustomers.value },
            allProducts = { allProducts.value },
            allIngredients = { allIngredients.value },
            allSuppliers = { allSuppliers.value },
            allExpenses = { allExpenses.value },
        )

    fun exportFullBackup(onReady: (String) -> Unit) = backup.exportFullBackup(onReady)

    fun restoreFullBackup(
        jsonString: String,
        onResult: (Boolean, String) -> Unit,
    ) = backup.restoreFullBackup(jsonString, onResult)

    fun factoryReset(onResult: (Boolean) -> Unit) = backup.factoryReset(onResult)

    // --- Customer Excel Export / Import ---
    fun exportCustomersExcel(onReady: (String) -> Unit) = dataTransfer.exportCustomersExcel(onReady)

    fun importCustomersExcel(
        csvText: String,
        onResult: (Boolean, String) -> Unit,
    ) = dataTransfer.importCustomersExcel(csvText, onResult)

    // --- Products Excel Export / Import ---
    fun exportProductsExcel(onReady: (String) -> Unit) = dataTransfer.exportProductsExcel(onReady)

    fun importProductsExcel(
        csvText: String,
        onResult: (Boolean, String) -> Unit,
    ) = dataTransfer.importProductsExcel(csvText, onResult)

    // --- Inventory Excel Export / Import ---
    fun exportInventoryExcel(onReady: (String) -> Unit) = dataTransfer.exportInventoryExcel(onReady)

    fun importInventoryExcel(
        csvText: String,
        onResult: (Boolean, String) -> Unit,
    ) = dataTransfer.importInventoryExcel(csvText, onResult)

    // --- Suppliers Excel Export / Import ---
    fun exportSuppliersExcel(onReady: (String) -> Unit) = dataTransfer.exportSuppliersExcel(onReady)

    fun importSuppliersExcel(
        csvText: String,
        onResult: (Boolean, String) -> Unit,
    ) = dataTransfer.importSuppliersExcel(csvText, onResult)

    // --- Orders History Excel Export ---
    fun exportOrdersExcel(onReady: (String) -> Unit) = dataTransfer.exportOrdersExcel(onReady)

    // --- Expenses Excel Export ---
    fun exportExpensesExcel(onReady: (String) -> Unit) = dataTransfer.exportExpensesExcel(onReady)

    // =========================================================================
    // --- Shift & Z-Report Management Operations ---
    // =========================================================================

    // المنطق كله في ShiftOperations وShiftReportFormatter؛ هنا واجهة عامة ثابتة تفوّض إليه.
    private val shifts =
        ShiftOperations(
            scope = viewModelScope,
            repository = repository,
            permissions = permissions,
            orders = { loadedOrders.value },
            returns = { allReturnTransactions.value },
            expenses = { allExpenses.value },
            cashTransactions = { allCashTransactions.value },
            appSettings = { _appSettings.value },
            onCashierChanged = { name -> settingsPrinting.setCurrentCashierName(name) },
            currentUserId = { _currentUser.value?.id },
            onShiftClosed = { sync.onShiftClosed() },
        )

    val shiftActionInProgress: StateFlow<Boolean> = shifts.actionInProgress

    fun calculateShiftLiveStats(shift: Shift): ShiftLiveStats = shifts.calculateShiftLiveStats(shift)

    fun startShift(
        openingCash: Long,
        cashierName: String,
        notes: String,
        onResult: (Shift?, String?) -> Unit,
    ) = shifts.startShift(openingCash, cashierName, notes, onResult)

    fun startShift(
        openingCash: Double,
        cashierName: String,
        notes: String,
        onResult: (Shift?, String?) -> Unit,
    ) = startShift(Money.fromPounds(openingCash), cashierName, notes, onResult)

    fun closeShift(
        shift: Shift,
        actualCash: Long,
        closingNotes: String,
        onResult: (Shift?, String?, String?) -> Unit,
    ) = shifts.closeShift(shift, actualCash, closingNotes, onResult)

    fun closeShift(
        shift: Shift,
        actualCash: Double,
        closingNotes: String,
        onResult: (Shift?, String?, String?) -> Unit,
    ) = closeShift(shift, Money.fromPounds(actualCash), closingNotes, onResult)

    fun deleteShift(
        shiftId: Long,
        onResult: (Boolean, String) -> Unit = { _, _ -> },
    ) = shifts.deleteShift(shiftId, onResult)

    fun updateCurrentCashierName(name: String) = settingsPrinting.updateCurrentCashierName(name)

    fun generateZReportText(
        shift: Shift,
        stats: ShiftLiveStats? = null,
    ): String = shifts.generateZReportText(shift, stats)

    fun generateXReportText(shift: Shift): String = shifts.generateXReportText(shift)

    // =========================================================================
    // User Authentication & Permissions Logic
    // =========================================================================

    // المنطق كله في AuthOperations؛ هنا واجهة عامة ثابتة تفوّض إليه.
    private val auth =
        AuthOperations(
            scope = viewModelScope,
            repository = repository,
            permissions = permissions,
            currentUser = _currentUser,
            onCashierChanged = { name -> settingsPrinting.setCurrentCashierName(name) },
        )

    /** الثواني المتبقية لقفل الدخول لهذا المستخدم (0 = غير مقفل). */
    fun loginLockSecondsLeft(username: String): Int = auth.loginLockSecondsLeft(username)

    fun login(
        username: String,
        password: String,
        onResult: (LoginResult) -> Unit,
    ) = auth.login(username, password, onResult)

    fun createInitialAdmin(
        username: String,
        displayName: String,
        password: String,
        onResult: (Boolean, String) -> Unit,
    ) = auth.createInitialAdmin(username, displayName, password, onResult)

    fun logout() = auth.logout()

    fun factoryResetApp(onComplete: (Boolean) -> Unit) = backup.factoryResetApp(onComplete)

    fun switchUser(user: User) = auth.switchUser(user)

    fun addUser(
        username: String,
        displayName: String,
        password: String,
        role: String,
        canAccessPos: Boolean = true,
        canAccessInventory: Boolean = true,
        canAccessReports: Boolean = true,
        canAccessPurchases: Boolean = true,
        canAccessExpenses: Boolean = true,
        canAccessCashSafe: Boolean = true,
        canAccessReturns: Boolean = true,
        canAccessRecipes: Boolean = true,
        canAccessShifts: Boolean = true,
        canAccessSettings: Boolean = true,
        canManageUsers: Boolean = true,
        canSellOnCredit: Boolean = true,
        onComplete: (Boolean, String) -> Unit = { _, _ -> },
    ) = auth.addUser(
        username,
        displayName,
        password,
        role,
        canAccessPos,
        canAccessInventory,
        canAccessReports,
        canAccessPurchases,
        canAccessExpenses,
        canAccessCashSafe,
        canAccessReturns,
        canAccessRecipes,
        canAccessShifts,
        canAccessSettings,
        canManageUsers,
        canSellOnCredit,
        onComplete,
    )

    fun updateUser(
        user: User,
        onComplete: (Boolean, String) -> Unit = { _, _ -> },
    ) = auth.updateUser(user, onComplete)

    fun deleteUser(
        userId: Long,
        onComplete: (Boolean, String) -> Unit = { _, _ -> },
    ) = auth.deleteUser(userId, onComplete)

    // --- Customer Order History ---
    fun getOrdersForCustomer(customerId: Long): Flow<List<Order>> = repository.getOrdersForCustomer(customerId)

    // --- Purchases & Supply Invoices Management ---
    // المنطق كله في PurchaseOperations؛ هنا واجهة عامة ثابتة تفوّض إليه.
    private val purchases =
        PurchaseOperations(
            scope = viewModelScope,
            context = application,
            repository = repository,
            dao = db.posDao(),
            hasPurchasesPermission = { hasPermission(Permission.PURCHASES) },
            appSettings = { _appSettings.value },
            logFailure = ::logFailure,
            currentUserId = { _currentUser.value?.id },
        )

    val editingPurchaseInvoice: StateFlow<PurchaseInvoice?> = purchases.editingInvoice
    val editingPurchaseItems: StateFlow<List<PurchaseItem>> = purchases.editingItems

    fun getPurchaseInvoicesForSupplier(supplierId: Long): Flow<List<PurchaseInvoice>> = repository.getPurchaseInvoicesForSupplier(supplierId)

    fun getPurchaseItems(invoiceId: Long): Flow<List<PurchaseItem>> = repository.getPurchaseItemsForInvoice(invoiceId)

    fun createPurchaseInvoice(
        supplierId: Long,
        supplierName: String,
        items: List<PurchaseItem>,
        paidAmount: Long,
        paymentType: String,
        notes: String,
        onComplete: (Boolean, String) -> Unit = { _, _ -> },
    ) = purchases.createInvoice(supplierId, supplierName, items, paidAmount, paymentType, notes, onComplete)

    fun createPurchaseInvoice(
        supplierId: Long,
        supplierName: String,
        items: List<PurchaseItem>,
        paidAmount: Double,
        paymentType: String,
        notes: String,
        onComplete: (Boolean, String) -> Unit = { _, _ -> },
    ) = purchases.createInvoice(supplierId, supplierName, items, paidAmount, paymentType, notes, onComplete)

    fun paySupplierBalance(
        supplierId: Long,
        amount: Long,
        notes: String = "",
        onComplete: (Boolean, String) -> Unit = { _, _ -> },
    ) = purchases.paySupplierBalance(supplierId, amount, notes, onComplete)

    fun paySupplierBalance(
        supplierId: Long,
        amount: Double,
        notes: String = "",
        onComplete: (Boolean, String) -> Unit = { _, _ -> },
    ) = purchases.paySupplierBalance(supplierId, amount, notes, onComplete)

    fun deletePurchaseInvoice(
        invoiceId: Long,
        onComplete: (Boolean, String) -> Unit = { _, _ -> },
    ) = purchases.deleteInvoice(invoiceId, onComplete)

    fun loadPurchaseInvoiceForEdit(
        invoice: PurchaseInvoice,
        onLoaded: () -> Unit = {},
    ) = purchases.loadInvoiceForEdit(invoice, onLoaded)

    fun clearEditingPurchaseInvoice() = purchases.clearEditingInvoice()

    fun reprintPurchaseInvoice(
        invoice: PurchaseInvoice,
        onReady: (String) -> Unit,
    ) = purchases.reprintInvoice(invoice, onReady)

    fun loadPurchaseItemsSync(
        invoiceId: Long,
        onLoaded: (List<PurchaseItem>) -> Unit,
        onFailure: (String) -> Unit = {},
    ) = purchases.loadItemsSync(invoiceId, onLoaded, onFailure)

    fun loadPurchaseReturnQuantities(
        invoiceId: Long,
        onLoaded: (Map<Long, Long>) -> Unit,
    ) = purchases.loadReturnQuantities(invoiceId, onLoaded)

    fun cancelPurchaseInvoice(
        invoiceId: Long,
        reason: String,
        onResult: (Boolean, String) -> Unit = { _, _ -> },
    ) = purchases.cancelInvoice(invoiceId, reason, onResult)

    fun processPurchaseReturn(
        invoice: PurchaseInvoice,
        returnedQuantities: Map<Long, Long>,
        refundMethod: String,
        reason: String,
        onResult: (Boolean, String, Long) -> Unit = { _, _, _ -> },
    ) = purchases.processReturn(invoice, returnedQuantities, refundMethod, reason, onResult)

    // --- Customers, Suppliers, Contacts & Caller ID ---
    // المنطق كله في PartiesOperations؛ هنا واجهة عامة ثابتة تفوّض إليه.
    private val parties =
        PartiesOperations(
            scope = viewModelScope,
            repository = repository,
            customerContactsRepository = customerContactsRepository,
            customerContactsDao = db.customerContactsDao(),
            permissions = permissions,
            currentUserId = { _currentUser.value?.id },
            ordersForCaller = db.posDao()::getOrdersForCallerSync,
            customers = { allCustomers.value },
            selectCustomer = ::selectCustomer,
            logFailure = ::logFailure,
        )

    val incomingCallState: StateFlow<IncomingCallData?> = parties.incomingCallState

    fun addCustomer(
        name: String,
        phone: String,
        address: String = "",
        notes: String = "",
        extraPhones: List<String> = emptyList(),
        extraAddresses: List<String> = emptyList(),
        onComplete: ((Long) -> Unit)? = null,
    ) = parties.addCustomer(name, phone, address, notes, extraPhones, extraAddresses, onComplete)

    fun updateCustomer(customer: Customer) = parties.updateCustomer(customer)

    fun updateCustomerWithContacts(
        customer: Customer,
        extraPhones: List<String>,
        extraAddresses: List<String>,
        onComplete: (() -> Unit)? = null,
    ) = parties.updateCustomerWithContacts(customer, extraPhones, extraAddresses, onComplete)

    /** سداد دين عميل آجل (كلي أو جزئي). المبلغ بالقرش. يتطلب وردية مفتوحة ولا يتجاوز الدين. */
    fun payCustomerDebt(
        customerId: Long,
        amount: Long,
        method: String,
        note: String = "",
        onResult: (Boolean, String) -> Unit = { _, _ -> },
    ) = parties.payCustomerDebt(customerId, amount, method, note, onResult)

    fun deleteCustomer(
        id: Long,
        onResult: (Boolean, String) -> Unit = { _, _ -> },
    ) = parties.deleteCustomer(id, onResult)

    fun addSupplier(
        name: String,
        category: String,
        phone: String,
        address: String = "",
        email: String = "",
    ) = parties.addSupplier(name, category, phone, address, email)

    fun updateSupplier(supplier: Supplier) = parties.updateSupplier(supplier)

    fun deleteSupplier(
        id: Long,
        onComplete: (Boolean, String) -> Unit = { _, _ -> },
    ) = parties.deleteSupplier(id, onComplete)

    suspend fun getExtraPhones(customerId: Long): List<String> = parties.getExtraPhones(customerId)

    suspend fun getExtraAddresses(customerId: Long): List<String> = parties.getExtraAddresses(customerId)

    fun observeExtraPhones(customerId: Long): kotlinx.coroutines.flow.Flow<List<CustomerPhone>> = parties.observeExtraPhones(customerId)

    fun observeExtraAddresses(customerId: Long): kotlinx.coroutines.flow.Flow<List<CustomerAddress>> = parties.observeExtraAddresses(customerId)

    fun updateExtraPhone(
        id: Long,
        newPhone: String,
    ) = parties.updateExtraPhone(id, newPhone)

    fun deleteExtraPhone(id: Long) = parties.deleteExtraPhone(id)

    fun updateExtraAddress(
        id: Long,
        newAddress: String,
    ) = parties.updateExtraAddress(id, newAddress)

    fun deleteExtraAddress(id: Long) = parties.deleteExtraAddress(id)

    fun addExtraPhone(
        customerId: Long,
        phone: String,
    ) = parties.addExtraPhone(customerId, phone)

    fun updatePrimaryPhone(
        customerId: Long,
        newPhone: String,
        onResult: (Boolean, String) -> Unit = { _, _ -> },
    ) = parties.updatePrimaryPhone(customerId, newPhone, onResult)

    fun updatePrimaryAddress(
        customerId: Long,
        newAddress: String,
        onResult: (Boolean, String) -> Unit = { _, _ -> },
    ) = parties.updatePrimaryAddress(customerId, newAddress, onResult)

    fun addExtraAddress(
        customerId: Long,
        address: String,
    ) = parties.addExtraAddress(customerId, address)

    fun saveCustomerContacts(
        customerId: Long,
        phones: List<String>,
        addresses: List<String>,
    ) = parties.saveCustomerContacts(customerId, phones, addresses)

    fun handleIncomingCall(phoneRaw: String) = parties.handleIncomingCall(phoneRaw)

    fun dismissIncomingCall() = parties.dismissIncomingCall()

    fun saveCustomerFromCall(
        name: String,
        phone: String,
        address: String,
        notes: String,
        onSaved: (Customer) -> Unit = {},
    ) = parties.saveCustomerFromCall(name, phone, address, notes, onSaved)

    // نصوص التقارير في ReportOperations؛ هنا واجهة عامة ثابتة تفوّض إليه.
    private val reports = ReportOperations { _appSettings.value }

    fun generateFilteredOrdersReportText(
        filteredOrders: List<Order>,
        fromDateStr: String,
        toDateStr: String,
        fromTimeStr: String = "00:00",
        toTimeStr: String = "23:59",
        statusFilter: String = "الكل",
        typeFilter: String = "الكل",
    ): String =
        reports.generateFilteredOrdersReportText(
            filteredOrders,
            fromDateStr,
            toDateStr,
            fromTimeStr,
            toTimeStr,
            statusFilter,
            typeFilter,
        )
}
