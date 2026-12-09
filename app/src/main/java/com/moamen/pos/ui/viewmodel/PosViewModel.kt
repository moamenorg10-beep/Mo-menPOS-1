package com.moamen.pos.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.moamen.pos.data.CategoryNames
import com.moamen.pos.data.model.CartItem
import com.moamen.pos.data.model.Category
import com.moamen.pos.data.model.Customer
import com.moamen.pos.data.model.HeldInvoiceWithDetails
import com.moamen.pos.data.model.Order
import com.moamen.pos.data.model.OrderItem
import com.moamen.pos.data.model.PaymentMethod
import com.moamen.pos.data.model.Product
import com.moamen.pos.data.model.ProductAddon
import com.moamen.pos.data.model.ProductVariant
import com.moamen.pos.data.model.ProductVariantView
import com.moamen.pos.data.model.ProductView
import com.moamen.pos.data.model.StockBatch
import com.moamen.pos.data.model.User
import com.moamen.pos.di.AppContainer
import com.moamen.pos.domain.feature.FeatureGate
import com.moamen.pos.util.AppDateFormatter
import com.moamen.pos.util.AppSettings
import com.moamen.pos.util.AppSettingsManager
import com.moamen.pos.util.Money
import com.moamen.pos.util.PrinterConfigManager
import com.moamen.pos.util.PrinterSettings
import com.moamen.pos.util.Qty
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.koin.core.context.GlobalContext

internal const val PERMISSION_DENIED_MESSAGE = "ليست لديك صلاحية تنفيذ هذه العملية."

class PosViewModel(
    application: Application,
    private val container: AppContainer = GlobalContext.get().get(),
    private val sessionState: SessionState = SessionState(),
    private val settingsState: SettingsState =
        SettingsState(
            AppSettingsManager.getSettings(application),
            PrinterConfigManager.getSettings(application),
        ),
    private val cartState: CartState = CartState(),
    private val checkoutState: CheckoutState = CheckoutState(),
) : AndroidViewModel(application) {
    private val lookups = container.lookupRepository
    private val repository = container.posRepository
    private val customerContactsRepository = container.customerContactsRepository

    // --- Users, Authentication & Permissions ---
    private val _currentUser = sessionState.currentUser
    val currentUser: StateFlow<User?> = _currentUser.asStateFlow()

    // الصلاحيات في PermissionGate.
    private val permissions = sessionState.gate { settingsState.appSettings.value.enableActionPermissions }

    // --- Product Add-ons & Modifiers Management (Moved up to prevent uninitialized property Flow combine NPE) ---
    private val _allProductAddons = MutableStateFlow<List<ProductAddon>>(emptyList())
    val allProductAddons: StateFlow<List<ProductAddon>> = _allProductAddons.asStateFlow()

    // --- Held Invoices State (Moved up to prevent uninitialized property Flow combine NPE) ---
    private val _heldInvoicesWithDetails = MutableStateFlow<List<HeldInvoiceWithDetails>>(emptyList())
    val heldInvoicesWithDetails: StateFlow<List<HeldInvoiceWithDetails>> = _heldInvoicesWithDetails.asStateFlow()

    init {
        viewModelScope.launch {
            repository.allProductAddons.collect { addons ->
                _allProductAddons.value = addons
            }
        }

        viewModelScope.launch {
            combine(repository.allHeldInvoices, repository.allProducts, allProductAddons) { heldList, productsList, addonsList ->
                buildHeldInvoicesWithDetails(repository, heldList, productsList, addonsList)
            }.collect { list ->
                _heldInvoicesWithDetails.value = list
            }
        }
    }

    private val expiringBatches =
        run {
            val thirtyDaysAhead =
                AppDateFormatter("yyyy-MM-dd", java.util.Locale.US).format(
                    java.util.Date(System.currentTimeMillis() + 30L * 86400000L),
                )
            repository.getBatchesExpiringBefore(thirtyDaysAhead)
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

    // --- App Features & General Settings ---
    // الحالة (إعدادات التطبيق والطابعة) في SettingsState (كائنات StateFlow نفسها، فتبقى مشتركة مع بقية الدوال هنا)،
    // والمنطق في SettingsPrintingOperations؛ الاسمان _appSettings و_printerSettings مجرد مراجع لنفس الكائنات.
    private val _appSettings = settingsState.appSettings
    val appSettings: StateFlow<AppSettings> = _appSettings.asStateFlow()

    /** بوابة الوحدات الاختيارية المشتركة (انظر [SettingsState.features]). */
    val features: FeatureGate = settingsState.features

    // --- Thermal Printer Settings (ESC/POS Bluetooth & Network) ---
    private val _printerSettings = settingsState.printerSettings
    val printerSettings: StateFlow<PrinterSettings> = _printerSettings.asStateFlow()

    private fun receiptSettings(): PrinterSettings = settingsPrinting.receiptSettings()

    /** اسم المستخدم (الكاشير) الذي أنشأ الطلب؛ وإن لم يوجد يُستخدم المستخدم الحالي. */
    private suspend fun cashierNameFor(order: Order): String = settingsPrinting.cashierNameFor(order)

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
    private val cartOps =
        CartOperations(
            scope = viewModelScope,
            repository = repository,
            lookups = lookups,
            permissions = permissions,
            context = application,
            state = cartState,
            appSettings = { _appSettings.value },
            features = features,
            heldInvoices = { _heldInvoicesWithDetails.value },
            allProductAddons = { _allProductAddons.value },
            receiptSettings = { receiptSettings() },
            currentUserId = { _currentUser.value?.id },
        ).also { it.startDraftSync() }

    // ضريبة السلة: سياق الحساب الحي وإعفاء الفاتورة ومزامنة النسبة الافتراضية (docs/TAX_MODEL.md)
    internal val tax = TaxCartOperations.create(viewModelScope, container.taxRepository, cartState, permissions, _appSettings, application)

    /** الإرسال للمطبخ بدفعات والإلغاء بعد الإرسال (المرحلة 5). */
    internal val kitchen get() = cartOps.kitchen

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

    val tableNumber: StateFlow<String?> = cartState.tableNumber.asStateFlow()

    fun setTableNumber(raw: String?) = cartOps.setTableNumber(raw)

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

    private val settingsStore = AppSettingsStore(viewModelScope, application, settingsState, permissions) { _currentUser.value }

    // المنطق كله في SettingsPrintingOperations؛ هنا واجهة عامة ثابتة تفوّض إليه.
    private val settingsPrinting =
        SettingsPrintingOperations(
            scope = viewModelScope,
            repository = repository,
            lookups = lookups,
            context = application,
            settingsState = settingsState,
            checkoutState = checkoutState,
            currentUser = { _currentUser.value },
            store = settingsStore,
        )

    fun clearPrintErrorNotification() = settingsPrinting.clearPrintErrorNotification()

    /**
     * استبدال نقاط العميل برصيد خصم مالي مباشر (كل 10 نقاط = 1 وحدة نقدية)
     */
    fun redeemPointsForDiscount(points: Int) = cartOps.redeemPointsForDiscount(points)

    /** يرسم صورة فاتورة العميل (نفس اللي بتتطبع) للمعاينة. بيشتغل على خيط خلفي. */
    suspend fun renderReceiptBitmap(
        order: Order,
        items: List<OrderItem>,
    ): android.graphics.Bitmap? = settingsPrinting.renderReceiptBitmap(order, items)

    /** نفس الدالة السابقة لكن بتجيب أصناف الفاتورة من قاعدة البيانات (لإعادة الطباعة من شاشة الطلبات). */
    suspend fun renderReceiptBitmap(order: Order): android.graphics.Bitmap? = settingsPrinting.renderReceiptBitmap(order)

    /** صورة بون المطبخ للمعاينة (نفس اللي بتتطبع). */
    suspend fun renderKitchenBitmap(
        order: Order,
        items: List<OrderItem>,
    ): android.graphics.Bitmap? = settingsPrinting.renderKitchenBitmap(order, items)

    /** نفس الدالة السابقة بأصناف الطلب من قاعدة البيانات. */
    suspend fun renderKitchenBitmap(order: Order): android.graphics.Bitmap? = settingsPrinting.renderKitchenBitmap(order)

    /** يطبع إشعار مرتجع مبيعات محفوظ كصورة. */
    fun printReturnVoucher(
        returnId: Long,
        onResult: (Boolean, String) -> Unit,
    ) = settingsPrinting.printReturnVoucher(returnId, onResult)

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
            lookups = lookups,
            permissions = permissions,
            context = application,
            customerContactsRepository = customerContactsRepository,
            cartState = cartState,
            checkoutState = checkoutState,
            appSettings = { _appSettings.value },
            features = features,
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

    // --- الطلبات والمرتجعات ---
    // إعادة الطباعة والإلغاء والمرتجعات في ReturnsViewModel؛ تحميل الطلب للتعديل هنا لأنه يكتب حالة السلة.

    /**
     * Loads an order into cart for editing safely without cancelling the original order until checkout is confirmed
     */
    fun loadOrderForEdit(
        order: Order,
        onSuccess: () -> Unit,
    ) = cartOps.loadOrderForEdit(order, onSuccess)
}
