package com.moamen.pos.ui.viewmodel

import android.content.Context
import android.widget.Toast
import com.moamen.pos.data.model.CartItem
import com.moamen.pos.data.model.Customer
import com.moamen.pos.data.model.DiscountType
import com.moamen.pos.data.model.HeldInvoice
import com.moamen.pos.data.model.HeldInvoiceItem
import com.moamen.pos.data.model.HeldInvoiceWithDetails
import com.moamen.pos.data.model.Order
import com.moamen.pos.data.model.OrderType
import com.moamen.pos.data.model.Product
import com.moamen.pos.data.model.ProductAddon
import com.moamen.pos.data.model.ProductVariant
import com.moamen.pos.data.model.ProductVariantView
import com.moamen.pos.data.repository.LookupRepository
import com.moamen.pos.data.repository.PosRepository
import com.moamen.pos.util.AppSettings
import com.moamen.pos.util.SoundHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * منطق السلة: الإضافة والكمية والملاحظات والإضافات، الخصومات (على الصنف وعلى الطلب واستبدال نقاط الولاء)،
 * نوع الطلب والتوصيل، اختيار العميل، تعليق الفواتير واسترجاعها، إضافة صنف بالباركود،
 * وتحميل طلب محفوظ إلى السلة للتعديل.
 *
 * الحالة (السلة والخصم والعميل...) في [CartState] وتبقى مشتركة مع الدفع في [PosViewModel]؛ المراجع
 * _cart و_orderType... هنا مجرد أسماء لنفس كائنات الحالة كي تبقى أجسام الدوال كما كانت حرفياً.
 *
 * لا يعرف شيئاً عن الـViewModel: كل ما يحتاجه يصله عبر الـconstructor. لا قيم افتراضية للمعاملات
 * (تبقى في الواجهة العامة لـ[PosViewModel]) عدا [addToCart] لأن دوالاً هنا تستدعيها بقيمها الافتراضية.
 *
 * @param appSettings تُستدعى وقت الحاجة لقراءة إعدادات التطبيق الحالية (لا تُحفظ نتيجتها).
 * @param heldInvoices تُستدعى لقراءة الفواتير المعلقة الحالية (لترقيم الملاحظة التلقائية).
 * @param allProductAddons تُستدعى لقراءة إضافات المنتجات الحالية (لتحميل طلب للتعديل).
 * @param allCustomers تُستدعى لقراءة العملاء الحاليين (لتحميل طلب للتعديل).
 */
internal class CartOperations(
    private val scope: CoroutineScope,
    private val repository: PosRepository,
    private val lookups: LookupRepository,
    private val permissions: PermissionGate,
    private val context: Context,
    state: CartState,
    private val appSettings: () -> AppSettings,
    private val heldInvoices: () -> List<HeldInvoiceWithDetails>,
    private val allProductAddons: () -> List<ProductAddon>,
    private val allCustomers: () -> List<Customer>,
) {
    private val _cart = state.cart
    private val _productVariantSelection = state.productVariantSelection
    private val _editingOrderId = state.editingOrderId
    private val _orderType = state.orderType
    private val _deliveryFee = state.deliveryFee
    private val _orderDiscountType = state.orderDiscountType
    private val _orderDiscountValue = state.orderDiscountValue
    private val _redeemedPoints = state.redeemedPoints
    private val _customerPhone = state.customerPhone
    private val _customerAddress = state.customerAddress
    private val _selectedCustomer = state.selectedCustomer

    /** الكسور مسموحة فقط إذا فُعّل «البيع بالوزن» في الإعدادات وكانت فئة الصنف تسمح بالكميات العشرية. */
    private suspend fun allowsDecimal(product: Product): Boolean =
        appSettings().enableWeightSales &&
            product.categoryId?.let { id -> lookups.getCategoryById(id)?.allowDecimalQty } == true

    private fun heldItemsFrom(cartItems: List<CartItem>): List<HeldInvoiceItem> =
        cartItems.map { item ->
            HeldInvoiceItem(
                heldInvoiceId = 0,
                productId = item.product.id,
                quantity = item.quantity,
                itemDiscountType = item.itemDiscountType,
                itemDiscountValue = item.itemDiscountValue,
                itemNote = item.itemNote,
                addonIds = item.selectedAddons.joinToString(",") { it.id.toString() },
                variantId = item.variant?.id,
                variantName = item.variant?.name.orEmpty(),
            )
        }

    fun requestAddProduct(product: Product) {
        scope.launch {
            val allVariants = repository.getProductVariants(product.id)
            val variants = repository.getActiveProductVariantViews(product.id)
            if (allVariants.isEmpty()) {
                addToCart(product)
            } else {
                _productVariantSelection.value = ProductVariantSelection(product, variants)
            }
        }
    }

    fun addSelectedProductVariant(variant: ProductVariantView) {
        if (!variant.isAvailable) return
        val selection = _productVariantSelection.value ?: return
        if (selection.variants.none { it.variant.id == variant.variant.id }) return
        addToCart(selection.product, variant = variant.variant)
        _productVariantSelection.value = null
    }

    fun dismissProductVariantSelection() {
        _productVariantSelection.value = null
    }

    fun cancelOrderEdit() {
        _editingOrderId.value = null
        clearCart()
    }

    fun setOrderType(type: String) {
        val s = appSettings()
        if (type == OrderType.DELIVERY && !s.enableDeliveryOrder) return
        if (type == OrderType.TAKEAWAY && !s.enableTakeawayOrder) return
        _orderType.value = type
    }

    fun setDeliveryFee(fee: Long) {
        _deliveryFee.value = fee.coerceAtLeast(0L)
    }

    fun setOrderDiscount(
        type: String,
        value: Double,
    ) {
        // الخصم اليدوي معطّل من الإعدادات: لا يُقبل أي خصم جديد ويُمسح الموجود
        if (!appSettings().enableManualDiscount && type != DiscountType.NONE) {
            clearOrderDiscount()
            return
        }
        _redeemedPoints.value = 0
        _orderDiscountType.value = type
        _orderDiscountValue.value = if (type == DiscountType.PERCENTAGE) value.coerceIn(0.0, 100.0) else value.coerceAtLeast(0.0)
    }

    fun clearOrderDiscount() {
        _orderDiscountType.value = DiscountType.NONE
        _orderDiscountValue.value = 0.0
        _redeemedPoints.value = 0
    }

    fun setItemDiscount(
        productId: Long,
        type: String,
        value: Double,
        variantId: Long?,
    ) {
        val current = _cart.value.toMutableList()
        val index = current.indexOfFirst { it.product.id == productId && it.variant?.id == variantId }
        if (index >= 0) {
            current[index] =
                current[index].copy(
                    itemDiscountType = type,
                    itemDiscountValue = if (type == DiscountType.PERCENTAGE) value.coerceIn(0.0, 100.0) else value.coerceAtLeast(0.0),
                )
            _cart.value = current
        }
    }

    fun removeItemDiscount(
        productId: Long,
        variantId: Long?,
    ) {
        val current = _cart.value.toMutableList()
        val index = current.indexOfFirst { it.product.id == productId && it.variant?.id == variantId }
        if (index >= 0) {
            current[index] =
                current[index].copy(
                    itemDiscountType = DiscountType.NONE,
                    itemDiscountValue = 0.0,
                )
            _cart.value = current
        }
    }

    fun setCustomerDetails(
        phone: String,
        address: String,
    ) {
        _customerPhone.value = phone
        _customerAddress.value = address
    }

    fun selectCustomer(customer: Customer?) {
        if (_selectedCustomer.value?.id != customer?.id && _redeemedPoints.value > 0) {
            _redeemedPoints.value = 0
            _orderDiscountType.value = DiscountType.NONE
            _orderDiscountValue.value = 0.0
        }
        _selectedCustomer.value = customer
        if (customer != null) {
            _customerPhone.value = customer.phone
            _customerAddress.value = customer.address
        } else {
            _customerPhone.value = ""
            _customerAddress.value = ""
        }
    }

    fun createAndSaveCustomer(
        name: String,
        phone: String,
        address: String,
        onCreated: ((Customer) -> Unit)?,
    ) {
        if (!permissions.has(Permission.POS)) return
        if (name.isBlank()) return
        scope.launch {
            val newCustomer =
                Customer(
                    name = name,
                    phone = phone,
                    address = address,
                )
            val newId = repository.insertCustomer(newCustomer)
            val savedCustomer = newCustomer.copy(id = newId)
            selectCustomer(savedCustomer)
            onCreated?.invoke(savedCustomer)
        }
    }

    fun addToCart(
        product: Product,
        playSound: Boolean = true,
        variant: ProductVariant? = null,
    ) {
        val current = _cart.value.toMutableList()
        val index = current.indexOfFirst { it.product.id == product.id && it.variant?.id == variant?.id }
        if (index >= 0) {
            val existing = current[index]
            current[index] = existing.copy(quantity = existing.quantity + 1000L)
        } else {
            current.add(CartItem(product = product, quantity = 1000L, variant = variant))
        }
        _cart.value = current

        if (playSound && appSettings().enableSoundEffects && appSettings().enableAddToCartBeep) {
            SoundHelper.playAddToCartBeep()
        }
    }

    fun updateCartQuantity(
        productId: Long,
        quantity: Long,
        variantId: Long?,
    ) {
        val current = _cart.value.toMutableList()
        val index = current.indexOfFirst { it.product.id == productId && it.variant?.id == variantId }
        if (index >= 0) {
            val item = current[index]
            if (quantity % 1000L != 0L) {
                scope.launch {
                    if (!allowsDecimal(item.product)) {
                        withContext(Dispatchers.Main) {
                            Toast.makeText(context, "هذا الصنف لا يقبل كميات كسرية", Toast.LENGTH_SHORT).show()
                        }
                    } else {
                        val list = _cart.value.toMutableList()
                        val idx = list.indexOfFirst { it.product.id == productId && it.variant?.id == variantId }
                        if (idx >= 0) {
                            if (quantity <= 0L) {
                                list.removeAt(idx)
                            } else {
                                list[idx] = list[idx].copy(quantity = quantity)
                            }
                            _cart.value = list
                        }
                    }
                }
                return
            }
            if (quantity <= 0L) {
                current.removeAt(index)
            } else {
                current[index] = current[index].copy(quantity = quantity)
            }
            _cart.value = current
        }
    }

    fun updateCartItemNote(
        productId: Long,
        note: String,
        variantId: Long?,
    ) {
        val current = _cart.value.toMutableList()
        val index = current.indexOfFirst { it.product.id == productId && it.variant?.id == variantId }
        if (index >= 0) {
            current[index] = current[index].copy(itemNote = note.trim())
            _cart.value = current
        }
    }

    fun updateCartItemAddons(
        productId: Long,
        addons: List<ProductAddon>,
        variantId: Long?,
    ) {
        val current = _cart.value.toMutableList()
        val index = current.indexOfFirst { it.product.id == productId && it.variant?.id == variantId }
        if (index >= 0) {
            current[index] = current[index].copy(selectedAddons = addons)
            _cart.value = current
        }
    }

    fun updateCartItemCustomization(
        productId: Long,
        note: String,
        addons: List<ProductAddon>,
        variantId: Long?,
    ) {
        val current = _cart.value.toMutableList()
        val index = current.indexOfFirst { it.product.id == productId && it.variant?.id == variantId }
        if (index >= 0) {
            current[index] =
                current[index].copy(
                    itemNote = note.trim(),
                    selectedAddons = addons,
                )
            _cart.value = current
        }
    }

    fun removeFromCart(
        productId: Long,
        variantId: Long?,
    ) {
        _cart.value = _cart.value.filterNot { it.product.id == productId && it.variant?.id == variantId }
    }

    fun clearCart() {
        _cart.value = emptyList()
        _orderDiscountType.value = DiscountType.NONE
        _orderDiscountValue.value = 0.0
        _redeemedPoints.value = 0
        _editingOrderId.value = null
    }

    fun holdCurrentCart(
        referenceNote: String,
        onSuccess: () -> Unit,
        onFailure: (String) -> Unit,
    ) {
        val currentCart = _cart.value
        if (currentCart.isEmpty()) return
        if (!appSettings().enableHoldOrders) {
            onFailure("تعليق الفواتير معطّل من الإعدادات.")
            return
        }
        if (_redeemedPoints.value > 0) {
            onFailure("ألغِ استبدال نقاط الولاء قبل تعليق الفاتورة.")
            return
        }
        if (_editingOrderId.value != null) {
            onFailure("لا يمكن تعليق فاتورة قيد التعديل. أكمل التعديل أو ألغِه أولاً.")
            return
        }

        scope.launch {
            val note =
                referenceNote.trim().ifBlank {
                    "فاتورة معلقة #${(heldInvoices().size + 1)}"
                }

            val heldInvoice =
                HeldInvoice(
                    referenceNote = note,
                    orderType = _orderType.value,
                    deliveryFee = if (_orderType.value == OrderType.DELIVERY) _deliveryFee.value else 0L,
                    discountType = _orderDiscountType.value,
                    discountValue = _orderDiscountValue.value,
                    customerId = _selectedCustomer.value?.id,
                    customerName = _selectedCustomer.value?.name ?: "عميل نقدي عام",
                    customerPhone = _customerPhone.value,
                    customerAddress = _customerAddress.value,
                    createdAt = System.currentTimeMillis(),
                )

            val heldItems = heldItemsFrom(currentCart)

            repository.insertHeldInvoiceWithItems(heldInvoice, heldItems)

            // Clear active cart & reset customer details
            clearCart()
            _selectedCustomer.value = null
            _customerPhone.value = ""
            _customerAddress.value = ""

            if (appSettings().enableSoundEffects) {
                SoundHelper.playAddToCartBeep()
            }

            onSuccess()
        }
    }

    fun restoreHeldInvoice(
        details: HeldInvoiceWithDetails,
        autoHoldCurrentCartFirst: Boolean,
        onComplete: () -> Unit,
    ) {
        scope.launch {
            // سلة قيد تعديل فاتورة محفوظة لا تُعلّق تلقائياً (كانت ستتحول لنسخة مكررة من الفاتورة الأصلية)
            val wasEditing = _editingOrderId.value != null
            if (autoHoldCurrentCartFirst && !wasEditing && _cart.value.isNotEmpty()) {
                val autoNote = "سلة سابقة تلقائية #${System.currentTimeMillis() % 1000}"
                val heldInvoice =
                    HeldInvoice(
                        referenceNote = autoNote,
                        orderType = _orderType.value,
                        deliveryFee = if (_orderType.value == OrderType.DELIVERY) _deliveryFee.value else 0L,
                        discountType = _orderDiscountType.value,
                        discountValue = _orderDiscountValue.value,
                        customerId = _selectedCustomer.value?.id,
                        customerName = _selectedCustomer.value?.name ?: "عميل نقدي عام",
                        customerPhone = _customerPhone.value,
                        customerAddress = _customerAddress.value,
                        createdAt = System.currentTimeMillis(),
                    )
                val heldItems = heldItemsFrom(_cart.value)
                repository.insertHeldInvoiceWithItems(heldInvoice, heldItems)
            }

            // Restore details to current cart
            _cart.value = details.cartItems
            // الاسترجاع يلغي وضع التعديل؛ وإلا كان الدفع التالي سيستبدل الفاتورة القديمة بمحتوى المعلقة
            _editingOrderId.value = null
            _redeemedPoints.value = 0
            _orderType.value = details.heldInvoice.orderType
            _deliveryFee.value = details.heldInvoice.deliveryFee
            _orderDiscountType.value = details.heldInvoice.discountType
            _orderDiscountValue.value = details.heldInvoice.discountValue
            _customerPhone.value = details.heldInvoice.customerPhone
            _customerAddress.value = details.heldInvoice.customerAddress

            if (details.heldInvoice.customerId != null) {
                val customer = repository.allCustomers.first().firstOrNull { it.id == details.heldInvoice.customerId }
                _selectedCustomer.value = customer
            } else {
                _selectedCustomer.value = null
            }

            // Delete restored invoice from held invoices
            repository.deleteHeldInvoice(details.heldInvoice.id)

            if (appSettings().enableSoundEffects) {
                SoundHelper.playAddToCartBeep()
            }

            onComplete()
        }
    }

    fun deleteHeldInvoice(heldInvoiceId: Long) {
        if (!permissions.has(Permission.POS)) {
            return
        }
        scope.launch {
            repository.deleteHeldInvoice(heldInvoiceId)
        }
    }

    fun onBarcodeScanned(
        barcode: String,
        onResult: (Boolean, String) -> Unit,
    ) {
        scope.launch {
            val cleanBarcode = barcode.trim()
            val variant = repository.getProductVariantByBarcode(cleanBarcode)
            if (variant != null && variant.isActive) {
                val product = repository.getProductById(variant.productId)
                if (product != null) {
                    val stockView =
                        repository
                            .getActiveProductVariantViews(product.id)
                            .firstOrNull { it.variant.id == variant.id }
                    if (stockView == null || !stockView.isAvailable) {
                        if (appSettings().enableSoundEffects) SoundHelper.playErrorBeep()
                        onResult(false, "المتغير ${variant.name} غير متاح أو نفد مخزونه")
                        return@launch
                    }
                    requestAddProduct(product)
                    if (appSettings().enableSoundEffects && appSettings().enableBarcodeBeep) {
                        SoundHelper.playBarcodeBeep()
                    }
                    onResult(true, "تمت إضافة: ${product.name} / ${variant.name}")
                    return@launch
                }
            }
            val product = repository.getProductByBarcode(cleanBarcode)
            if (product != null) {
                addToCart(product, playSound = false)
                if (appSettings().enableSoundEffects && appSettings().enableBarcodeBeep) {
                    SoundHelper.playBarcodeBeep()
                }
                onResult(true, "تمت إضافة: ${product.name}")
            } else {
                if (appSettings().enableSoundEffects) {
                    SoundHelper.playErrorBeep()
                }
                onResult(false, "لا يوجد منتج بهذا الباركود $barcode")
            }
        }
    }

    fun redeemPointsForDiscount(points: Int) {
        if (!appSettings().enableLoyaltyPoints) return
        val cust = _selectedCustomer.value ?: return
        if (points <= 0 || points > cust.points) return
        val discountAmount = (points / 10.0)
        _redeemedPoints.value = points
        _orderDiscountType.value = DiscountType.FIXED
        _orderDiscountValue.value = discountAmount
    }

    fun loadOrderForEdit(
        order: Order,
        onSuccess: () -> Unit,
    ) {
        scope.launch {
            val items = lookups.getOrderItemsForOrderSync(order.id)
            val allProds = repository.getAllProductsSync()
            val allAddonsList = allProductAddons()
            val newCart = mutableListOf<CartItem>()
            for (item in items) {
                val prod =
                    allProds.firstOrNull { it.id == item.productId } ?: Product(
                        id = item.productId,
                        name = item.productName,
                        categoryId = null,
                        price = item.unitPrice,
                    )
                newCart.add(
                    CartItem(
                        product = prod,
                        quantity = item.quantity,
                        itemDiscountType = item.discountType,
                        itemDiscountValue = item.discountValue,
                        itemNote = item.itemNote,
                        selectedAddons =
                            item.addonNames.mapNotNull { n ->
                                allAddonsList.firstOrNull { it.name == n }
                            },
                    ),
                )
            }
            _cart.value = newCart
            _customerPhone.value = order.customerPhone
            _customerAddress.value = order.customerAddress
            _orderDiscountType.value = order.discountType
            _orderDiscountValue.value = order.discountValue
            _redeemedPoints.value = 0
            _orderType.value = order.orderType
            _deliveryFee.value = order.deliveryFee
            val cust =
                if (order.customerId != null && order.customerId > 0) {
                    allCustomers().firstOrNull { it.id == order.customerId }
                } else {
                    null
                }
            _selectedCustomer.value = cust
            _editingOrderId.value = order.id
            onSuccess()
        }
    }
}
