package com.moamen.pos.ui.viewmodel

import android.content.Context
import android.widget.Toast
import com.moamen.pos.R
import com.moamen.pos.data.model.CartItem
import com.moamen.pos.data.model.Customer
import com.moamen.pos.data.model.DiscountType
import com.moamen.pos.data.model.HeldInvoiceItem
import com.moamen.pos.data.model.HeldInvoiceWithDetails
import com.moamen.pos.data.model.OrderType
import com.moamen.pos.data.model.Product
import com.moamen.pos.data.model.ProductAddon
import com.moamen.pos.data.model.ProductVariant
import com.moamen.pos.data.model.ProductVariantView
import com.moamen.pos.data.repository.LookupRepository
import com.moamen.pos.data.repository.PosRepository
import com.moamen.pos.domain.feature.FeatureGate
import com.moamen.pos.domain.feature.FeatureId
import com.moamen.pos.util.AppDispatchers
import com.moamen.pos.util.AppSettings
import com.moamen.pos.util.CartDraftStore
import com.moamen.pos.util.PrinterSettings
import com.moamen.pos.util.Qty
import com.moamen.pos.util.RoomCartDraftStore
import com.moamen.pos.util.SoundHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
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
 * @param features بوابة الوحدات الاختيارية (البيع بالوزن وغيره) المشتركة مع بقية التطبيق.
 * @param heldInvoices تُستدعى لقراءة الفواتير المعلقة الحالية (لترقيم الملاحظة التلقائية).
 * @param allProductAddons تُستدعى لقراءة إضافات المنتجات الحالية (لتحميل طلب للتعديل).
 */
internal class CartOperations(
    internal val scope: CoroutineScope,
    internal val repository: PosRepository,
    internal val lookups: LookupRepository,
    internal val permissions: PermissionGate,
    internal val context: Context,
    internal val state: CartState,
    internal val appSettings: () -> AppSettings,
    internal val features: FeatureGate,
    internal val heldInvoices: () -> List<HeldInvoiceWithDetails>,
    internal val allProductAddons: () -> List<ProductAddon>,
    receiptSettings: () -> PrinterSettings = { PrinterSettings() },
    currentUserId: () -> Long? = { null },
) {
    /** الإرسال للمطبخ بدفعات (المرحلة 5): بيشارك السلة والصلاحيات مع باقي عمليات السلة. */
    internal val kitchen =
        KitchenOperations(scope, repository, lookups, permissions, context, state, features, receiptSettings, currentUserId)

    internal val _cart = state.cart
    internal val _productVariantSelection = state.productVariantSelection
    internal val _editingOrderId = state.editingOrderId
    internal val _orderType = state.orderType
    internal val _deliveryFee = state.deliveryFee
    internal val _orderDiscountType = state.orderDiscountType
    internal val _orderDiscountValue = state.orderDiscountValue
    internal val _redeemedPoints = state.redeemedPoints
    internal val _customerPhone = state.customerPhone
    internal val _customerAddress = state.customerAddress
    internal val _selectedCustomer = state.selectedCustomer

    private var draftSync: CartDraftSync? = null

    /**
     * يبدأ الحفظ التلقائي للسلة (مسودة في القاعدة، بزر `enableCartDraft`). بيتنادى مرة واحدة من مكان تركيب الكائن
     * (مش من الـconstructor)؛ اللي ما بيناديهوش (أغلب الاختبارات) مفيهوش حفظ ولا استرجاع. من غير [store] بيتستخدم
     * [RoomCartDraftStore]، وبيتمسح ملف المسودة القديم لو لسه موجود.
     */
    fun startDraftSync(
        store: CartDraftStore? = null,
        saveDelayMs: Long = CartDraftSync.DEFAULT_SAVE_DELAY_MS,
    ): CartDraftSync =
        draftSync ?: CartDraftSync(scope, repository, state, store ?: roomDraftStore(), appSettings, saveDelayMs).also {
            draftSync = it
            it.start()
        }

    private fun roomDraftStore(): CartDraftStore {
        scope.launch(AppDispatchers.io) { CartDraftStore.deleteLegacyFile(context) }
        return RoomCartDraftStore(repository)
    }

    /** الكسور مسموحة فقط إذا كانت وحدة «البيع بالوزن» تعمل وكانت فئة الصنف تسمح بالكميات العشرية. */
    internal suspend fun allowsDecimal(product: Product): Boolean =
        features.isOn(FeatureId.WEIGHT_SALES) &&
            product.categoryId?.let { id -> lookups.getCategoryById(id)?.allowDecimalQty } == true

    /**
     * السطر اللي عمليات السلة (إضافة، كمية، ملاحظة، خصم، حذف) بتتطبق عليه لـ(صنف، حجم): المعلّق، يعني اللي
     * لسه ما اتبعتش للمطبخ. السطر المرسل مقفول (الإضافة بعد الإرسال بتبقى سطر جديد). وقت تعديل فاتورة مدفوعة
     * مفيش قفل. من غير زر الإرسال بدفعات مفيش أسطر مرسلة، فالسلوك زي ما كان بالظبط.
     */
    private fun List<CartItem>.indexOfLine(
        productId: Long,
        variantId: Long?,
    ): Int = indexOfFirst { it.product.id == productId && it.variant?.id == variantId && (!it.isSent || _editingOrderId.value != null) }

    internal fun heldItemsFrom(cartItems: List<CartItem>): List<HeldInvoiceItem> =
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
                kitchenBatch = item.kitchenBatch,
                kitchenStatus = item.kitchenStatus,
                kitchenSentAt = item.kitchenSentAt,
                kitchenReadyAt = item.kitchenReadyAt,
                kitchenCancelledAt = item.kitchenCancelledAt,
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
        val index = current.indexOfLine(productId, variantId)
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
        val index = current.indexOfLine(productId, variantId)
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

    fun selectCustomer(customer: Customer?) = state.selectCustomer(customer)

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
        quantityMilli: Long = 1000L,
    ) {
        val current = _cart.value.toMutableList()
        val index = current.indexOfLine(product.id, variant?.id)
        if (index >= 0) {
            val existing = current[index]
            current[index] = existing.copy(quantity = existing.quantity + quantityMilli)
        } else {
            current.add(CartItem(product = product, quantity = quantityMilli, variant = variant))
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
        val index = current.indexOfLine(productId, variantId)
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
                        val idx = list.indexOfLine(productId, variantId)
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
        val index = current.indexOfLine(productId, variantId)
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
        val index = current.indexOfLine(productId, variantId)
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
        val index = current.indexOfLine(productId, variantId)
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
        val index = _cart.value.indexOfLine(productId, variantId)
        if (index >= 0) _cart.value = _cart.value.toMutableList().also { it.removeAt(index) }
    }

    fun clearCart() {
        _cart.value = emptyList()
        _orderDiscountType.value = DiscountType.NONE
        _orderDiscountValue.value = 0.0
        _redeemedPoints.value = 0
        _editingOrderId.value = null
        state.clearTaxExempt()
        state.tableNumber.value = null
        state.prepSecondsOverride.value = null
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
                return@launch
            }
            // باركود وحدة تحويل (كرتونة...): يُضاف المنتج المرتبط بنفس مادة المخزن بكمية = عدد وحدات الأساس في الوحدة
            if (appSettings().enableUnitConversion) {
                val conversion = repository.getUnitConversionByBarcode(cleanBarcode)
                if (conversion != null) {
                    val linked = repository.getActiveProductsByStockItem(conversion.stockItemId)
                    val unitProduct = linked.singleOrNull()
                    val failure =
                        when {
                            linked.isEmpty() -> {
                                context.getString(R.string.cashier_unit_no_product, conversion.unitName)
                            }

                            unitProduct == null -> {
                                context.getString(R.string.cashier_unit_many_products, conversion.unitName)
                            }

                            conversion.conversionFactor % 1000L != 0L && !allowsDecimal(unitProduct) -> {
                                context.getString(R.string.cashier_unit_no_decimal, unitProduct.name)
                            }

                            else -> {
                                null
                            }
                        }
                    if (failure != null || unitProduct == null) {
                        if (appSettings().enableSoundEffects) SoundHelper.playErrorBeep()
                        onResult(false, failure ?: context.getString(R.string.cashier_unit_failed))
                        return@launch
                    }
                    addToCart(unitProduct, playSound = false, quantityMilli = conversion.conversionFactor)
                    if (appSettings().enableSoundEffects && appSettings().enableBarcodeBeep) {
                        SoundHelper.playBarcodeBeep()
                    }
                    onResult(
                        true,
                        context.getString(
                            R.string.cashier_unit_added,
                            unitProduct.name,
                            Qty.format(conversion.conversionFactor),
                            conversion.unitName,
                        ),
                    )
                    return@launch
                }
            }
            if (appSettings().enableSoundEffects) {
                SoundHelper.playErrorBeep()
            }
            onResult(false, "لا يوجد منتج بهذا الباركود $barcode")
        }
    }

    fun redeemPointsForDiscount(points: Int) {
        if (!features.isOn(FeatureId.LOYALTY_POINTS)) return
        val cust = _selectedCustomer.value ?: return
        if (points <= 0 || points > cust.points) return
        val discountAmount = (points / 10.0)
        _redeemedPoints.value = points
        _orderDiscountType.value = DiscountType.FIXED
        _orderDiscountValue.value = discountAmount
    }
}
