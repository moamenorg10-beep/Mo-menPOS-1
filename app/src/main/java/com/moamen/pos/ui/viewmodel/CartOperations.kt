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

    /** مسح ملصق الميزان (المرحلة 5د): وحدة اختيارية تُستدعى بعد فشل الباركود العادي. */
    private val scale =
        ScaleBarcodeOperations(repository, context, appSettings, { allowsDecimal(it) }) { product, qty ->
            addToCart(product, playSound = false, quantityMilli = qty)
        }

    /** الخصم اليدوي على الصنف والفاتورة: مع صلاحياته وحد الخصم. */
    internal val discounts =
        CartDiscountOperations(state, permissions, appSettings) { lineId ->
            state.cart.value.indexOfLine(lineId)
        }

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

    /** السطر المرسل للمطبخ مقفول (الإضافة بعد الإرسال سطر جديد). وقت تعديل فاتورة محفوظة مفيش قفل. */
    private fun CartItem.isEditable(): Boolean = !isSent || _editingOrderId.value != null

    /** موضع السطر [lineId] لو ينفع يتعدّل، وإلا -1. */
    internal fun List<CartItem>.indexOfLine(lineId: String): Int = indexOfFirst { it.lineId == lineId && it.isEditable() }

    /**
     * في وضع الدمج: السطر اللي الإضافة الجديدة تزوّد كميته. لازم يكون خالي من أي تخصيص (إضافات، ملاحظة، سعر
     * معدّل، خصم يدوي)، وإلا القطعة الجديدة تتحاسب بتخصيص غيرها.
     */
    private fun List<CartItem>.indexOfMergeTarget(
        productId: Long,
        variantId: Long?,
    ): Int =
        indexOfLast {
            it.product.id == productId && it.variant?.id == variantId && it.isEditable() && !it.isCancelled && it.isPlain()
        }

    private fun CartItem.isPlain(): Boolean =
        selectedAddons.isEmpty() &&
            itemNote.isBlank() &&
            manualUnitPrice == null &&
            itemDiscountType == DiscountType.NONE

    internal fun heldItemsFrom(cartItems: List<CartItem>): List<HeldInvoiceItem> =
        cartItems.map { item ->
            HeldInvoiceItem(
                heldInvoiceId = 0,
                productId = item.product.id,
                quantity = item.quantity,
                itemDiscountType = item.itemDiscountType,
                itemDiscountValue = item.itemDiscountValue,
                itemNote = item.itemNote,
                manualUnitPrice = item.manualUnitPrice,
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

    /** الخصم اليدوي مع فحص صلاحياته (انظر [CartDiscountOperations]). يعيد false إن رُفض. */
    fun setOrderDiscount(
        type: String,
        value: Double,
    ): Boolean = discounts.setOrderDiscount(type, value)

    fun clearOrderDiscount() = discounts.clearOrderDiscount()

    fun setItemDiscount(
        lineId: String,
        type: String,
        value: Double,
    ): Boolean = discounts.setItemDiscount(lineId, type, value)

    fun removeItemDiscount(lineId: String) = discounts.removeItemDiscount(lineId)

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
        val index = if (appSettings().newLinePerAdd) -1 else current.indexOfMergeTarget(product.id, variant?.id)
        if (index >= 0) {
            val existing = current[index]
            current[index] = existing.copy(quantity = existing.quantity + quantityMilli)
            state.lastAddedLineId.value = existing.lineId
        } else {
            val line = CartItem(product = product, quantity = quantityMilli, variant = variant)
            current.add(line)
            state.lastAddedLineId.value = line.lineId
        }
        _cart.value = current

        if (playSound) playAddSound()
    }

    /** سهم الزيادة: يزوّد كمية نفس السطر (مش «إضافة منتج»، اللي ممكن تعمل سطر جديد). */
    fun incrementLine(lineId: String) {
        val item = _cart.value.firstOrNull { it.lineId == lineId } ?: return
        updateCartQuantity(lineId, item.quantity + 1000L)
        playAddSound()
    }

    /** سهم النقصان: من الكمية الحالية في السلة، مش من نسخة الشاشة. */
    fun decrementLine(lineId: String) {
        val item = _cart.value.firstOrNull { it.lineId == lineId } ?: return
        updateCartQuantity(lineId, item.quantity - 1000L)
    }

    private fun playAddSound() {
        if (appSettings().enableSoundEffects && appSettings().enableAddToCartBeep) SoundHelper.playAddToCartBeep()
    }

    fun updateCartQuantity(
        lineId: String,
        quantity: Long,
    ) {
        val current = _cart.value.toMutableList()
        val index = current.indexOfLine(lineId)
        if (index >= 0) {
            val item = current[index]
            // الفحص (من القاعدة) بس لما الجزء الكسري نفسه يتغيّر؛ الأسهم على كمية كسرية مقبولة بتتنفذ فوراً
            // علشان ضغطتين ورا بعض ما يقروش نفس الكمية القديمة
            val fraction = quantity % 1000L
            if (fraction != 0L && fraction != item.quantity % 1000L) {
                scope.launch {
                    if (!allowsDecimal(item.product)) {
                        withContext(Dispatchers.Main) {
                            Toast.makeText(context, "هذا الصنف لا يقبل كميات كسرية", Toast.LENGTH_SHORT).show()
                        }
                    } else {
                        val list = _cart.value.toMutableList()
                        val idx = list.indexOfLine(lineId)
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
        lineId: String,
        note: String,
    ) {
        val current = _cart.value.toMutableList()
        val index = current.indexOfLine(lineId)
        if (index >= 0) {
            current[index] = current[index].copy(itemNote = note.trim())
            _cart.value = current
        }
    }

    fun updateCartItemAddons(
        lineId: String,
        addons: List<ProductAddon>,
    ) {
        val current = _cart.value.toMutableList()
        val index = current.indexOfLine(lineId)
        if (index >= 0) {
            current[index] = current[index].copy(selectedAddons = addons)
            _cart.value = current
        }
    }

    fun updateCartItemCustomization(
        lineId: String,
        note: String,
        addons: List<ProductAddon>,
    ) {
        val current = _cart.value.toMutableList()
        val index = current.indexOfLine(lineId)
        if (index >= 0) {
            current[index] =
                current[index].copy(
                    itemNote = note.trim(),
                    selectedAddons = addons,
                )
            _cart.value = current
        }
    }

    fun removeFromCart(lineId: String) {
        val index = _cart.value.indexOfLine(lineId)
        if (index >= 0) _cart.value = _cart.value.toMutableList().also { it.removeAt(index) }
    }

    fun clearCart() {
        _cart.value = emptyList()
        _orderDiscountType.value = DiscountType.NONE
        _orderDiscountValue.value = 0.0
        _redeemedPoints.value = 0
        _editingOrderId.value = null
        state.lastAddedLineId.value = null
        state.clearTaxExempt()
        // لا ينتقل العميل أو التوصيل للفاتورة التالية
        _selectedCustomer.value = null
        _customerPhone.value = ""
        _customerAddress.value = ""
        _deliveryFee.value = DEFAULT_DELIVERY_FEE
        _orderType.value = OrderType.DINE_IN
        state.tableNumber.value = null
        state.prepSecondsOverride.value = null
        state.wholesale.value = false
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
            if (features.isOn(FeatureId.SCALE_BARCODE) && scale.handle(cleanBarcode, onResult)) return@launch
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
