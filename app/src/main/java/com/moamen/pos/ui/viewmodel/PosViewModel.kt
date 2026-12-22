package com.moamen.pos.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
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
import com.moamen.pos.data.model.User
import com.moamen.pos.data.repository.CustomerContactsRepository
import com.moamen.pos.data.repository.LookupRepository
import com.moamen.pos.data.repository.PosRepository
import com.moamen.pos.data.repository.PricingRepository
import com.moamen.pos.data.repository.TaxRepository
import com.moamen.pos.domain.feature.FeatureGate
import com.moamen.pos.domain.payments.CustomPayment
import com.moamen.pos.util.AppSettings
import com.moamen.pos.util.Money
import com.moamen.pos.util.PrinterSettings
import com.moamen.pos.util.Qty
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

internal const val PERMISSION_DENIED_MESSAGE = "ليست لديك صلاحية تنفيذ هذه العملية."

data class PosViewModelDependencies(
    val repository: PosRepository,
    val lookups: LookupRepository,
    val customerContactsRepository: CustomerContactsRepository,
    val taxRepository: TaxRepository,
    val pricingRepository: PricingRepository,
)

class PosViewModel(
    application: Application,
    dependencies: PosViewModelDependencies,
    private val sessionState: SessionState,
    private val settingsState: SettingsState,
    private val cartState: CartState,
    private val checkoutState: CheckoutState,
) : AndroidViewModel(application) {
    private val repository = dependencies.repository
    private val lookups = dependencies.lookups
    private val customerContactsRepository = dependencies.customerContactsRepository
    private val taxRepository = dependencies.taxRepository

    // --- Users, Authentication & Permissions ---
    private val _currentUser = sessionState.currentUser
    val currentUser: StateFlow<User?> = _currentUser.asStateFlow()

    // الصلاحيات في PermissionGate.
    private val permissions = sessionState.gate { settingsState.appSettings.value.enableActionPermissions }

    // Held-invoice and expiry streams are owned by focused operations, not this façade.
    private val heldInvoiceOps = HeldInvoiceOperations(viewModelScope, repository)
    val heldInvoicesWithDetails: StateFlow<List<HeldInvoiceWithDetails>> = heldInvoiceOps.heldInvoicesWithDetails

    private val expiryOps = PosExpiryOperations(viewModelScope, repository)
    val nearExpiryProducts: StateFlow<List<ProductView>> = expiryOps.nearExpiryProducts

    private val catalogOps = PosCatalogOperations(viewModelScope, repository, settingsState.appSettings, settingsState.features)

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

    // Catalog search/filter state and stream transformations are owned by PosCatalogOperations.
    val searchQuery: StateFlow<String> = catalogOps.searchQueryState
    val selectedCategory: StateFlow<String> = catalogOps.selectedCategoryState
    val filteredProducts: StateFlow<List<Product>> = catalogOps.filteredProducts

    fun setSearchQuery(query: String) = catalogOps.setSearchQuery(query)

    fun setSelectedCategory(category: String) = catalogOps.setSelectedCategory(category)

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
            heldInvoices = { heldInvoiceOps.heldInvoicesWithDetails.value },
            allProductAddons = { heldInvoiceOps.allProductAddons.value },
            receiptSettings = { receiptSettings() },
            currentUserId = { _currentUser.value?.id },
        ).also { it.startDraftSync() }

    // ضريبة السلة: سياق الحساب الحي وإعفاء الفاتورة ومزامنة النسبة الافتراضية (docs/TAX_MODEL.md)
    internal val tax = TaxCartOperations.create(viewModelScope, taxRepository, cartState, permissions, _appSettings, application)

    // العروض وقوائم الأسعار وخصومات العميل تُطبَّق على السلة تلقائياً
    private val autoPricing =
        AutoPricingOperations(viewModelScope, dependencies.pricingRepository, cartState, settingsState).also { it.start() }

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

    val wholesale: StateFlow<Boolean> = cartState.wholesale.asStateFlow()

    fun setWholesale(on: Boolean) {
        cartState.wholesale.value = on && appSettings.value.enableWholesale
    }

    fun setPriceOverride(
        productId: Long,
        variantId: Long?,
        price: Long?,
    ): Boolean = cartOps.setPriceOverride(productId, variantId, price)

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
            repriceCart = autoPricing::repriceNow,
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
        customPayments: List<CustomPayment> = emptyList(),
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
        customPayments,
        onFailure,
        onSuccess,
    )

    // Category streams are exposed for existing UI consumers; catalog operations own their derivation.
    val allCategories: StateFlow<List<Category>> = catalogOps.allCategories
    val allCategoryNames: StateFlow<List<String>> = catalogOps.allCategoryNames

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
