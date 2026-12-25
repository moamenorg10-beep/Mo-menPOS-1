package com.moamen.pos.ui.viewmodel

import android.widget.Toast
import com.moamen.pos.R
import com.moamen.pos.data.model.AutoPricing
import com.moamen.pos.data.model.CartItem
import com.moamen.pos.data.model.HeldInvoice
import com.moamen.pos.data.model.HeldInvoiceWithDetails
import com.moamen.pos.data.model.Order
import com.moamen.pos.data.model.OrderItem
import com.moamen.pos.data.model.OrderType
import com.moamen.pos.data.model.Product
import com.moamen.pos.data.model.SavedPricing
import com.moamen.pos.data.model.TableNumbers
import com.moamen.pos.domain.permission.ActionPermission
import com.moamen.pos.util.SoundHelper
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

internal fun CartOperations.holdCurrentCart(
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
        val table = tableNumberToPersist()
        val note =
            referenceNote.trim().ifBlank {
                table?.let { context.getString(R.string.table_held_note, it) } ?: "فاتورة معلقة #${(heldInvoices().size + 1)}"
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
                tableNumber = table,
                prepSecondsOverride = state.prepSecondsOverride.value,
                isWholesale = state.wholesale.value,
            )

        val heldItems = heldItemsFrom(currentCart)

        // الطاولة اتاخدت بطلب مفتوح تاني: السلة تفضل زي ما هي ومفيش تعليق
        if (repository.insertHeldInvoiceWithItemsIfTableFree(heldInvoice, heldItems) == TableNumbers.HELD_TABLE_TAKEN) {
            onFailure(context.getString(R.string.table_error_occupied, table.orEmpty()))
            return@launch
        }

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

internal fun CartOperations.restoreHeldInvoice(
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
                    tableNumber = tableNumberToPersist(),
                    prepSecondsOverride = state.prepSecondsOverride.value,
                    isWholesale = state.wholesale.value,
                )
            val heldItems = heldItemsFrom(_cart.value)
            // لو الطاولة اتاخدت في الأثناء السلة تتعلّق من غير طاولة بدل ما تضيع
            if (repository.insertHeldInvoiceWithItemsIfTableFree(heldInvoice, heldItems) == TableNumbers.HELD_TABLE_TAKEN) {
                repository.insertHeldInvoiceWithItems(heldInvoice.copy(tableNumber = null), heldItems)
            }
        }

        // Restore details to current cart
        state.wholesale.value = details.heldInvoice.isWholesale
        _cart.value = details.cartItems
        // الاسترجاع يلغي وضع التعديل؛ وإلا كان الدفع التالي سيستبدل الفاتورة القديمة بمحتوى المعلقة
        _editingOrderId.value = null
        _redeemedPoints.value = 0
        state.clearTaxExempt()
        _orderType.value = details.heldInvoice.orderType
        _deliveryFee.value = details.heldInvoice.deliveryFee
        _orderDiscountType.value = details.heldInvoice.discountType
        _orderDiscountValue.value = details.heldInvoice.discountValue
        _customerPhone.value = details.heldInvoice.customerPhone
        _customerAddress.value = details.heldInvoice.customerAddress
        // الطاولة بتتنقل زي ما هي حتى لو الزر اتقفل بعد التعليق (مفيش فقد بيانات)
        state.tableNumber.value = details.heldInvoice.tableNumber
        state.prepSecondsOverride.value = details.heldInvoice.prepSecondsOverride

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

internal fun CartOperations.deleteHeldInvoice(heldInvoiceId: Long) {
    if (!permissions.has(Permission.POS)) {
        return
    }
    scope.launch {
        // طلب مفتوح فيه أصناف اتبعتت للمطبخ: الحذف بيتسجّل في سجل التدقيق قبل ما يتمسح
        heldInvoices().firstOrNull { it.heldInvoice.id == heldInvoiceId }?.let {
            kitchen.logDiscardedOpenOrder(it.cartItems, it.heldInvoice.tableNumber)
        }
        repository.deleteHeldInvoice(heldInvoiceId)
    }
}

internal fun CartOperations.loadOrderForEdit(
    order: Order,
    onSuccess: () -> Unit,
) {
    // تعديل فاتورة مدفوعة عملية حساسة: صلاحية «تعديل فاتورة» أو إذن مدير لهذه الفاتورة (يُفحص هنا لا في الواجهة فقط)
    if (!permissions.authorize(ActionPermission.INVOICE_EDIT, order.id)) return
    scope.launch {
        if (order.shiftId != null && order.shiftId != repository.getActiveShiftSync()?.id) {
            Toast.makeText(context, R.string.closed_shift_invoice, Toast.LENGTH_LONG).show()
            return@launch
        }
        val newCart = cartItemsForEdit(order)
        state.wholesale.value = false
        _cart.value = newCart
        _customerPhone.value = order.customerPhone
        _customerAddress.value = order.customerAddress
        _orderDiscountType.value = order.discountType
        _orderDiscountValue.value = order.discountValue
        // النقاط المستبدلة تبقى مرتبطة بالخصم: ترجع للعميل بإلغاء القديمة وتُخصم ثانية عند الحفظ
        _redeemedPoints.value = order.pointsRedeemed
        state.clearTaxExempt()
        if (order.taxExempt) {
            state.taxExempt.value = true
            state.taxExemptReason.value =
                repository.taxExemptReasonOf(order.id).ifBlank { context.getString(R.string.tax_exempt_kept_reason) }
            state.taxExemptApproved.value = permissions.can(ActionPermission.TAX_EXEMPT)
        }
        _orderType.value = order.orderType
        _deliveryFee.value = order.deliveryFee
        state.tableNumber.value = order.tableNumber
        state.prepSecondsOverride.value = order.prepSecondsOverride
        val cust =
            if (order.customerId != null && order.customerId > 0) {
                repository.allCustomers.first().firstOrNull { it.id == order.customerId }
            } else {
                null
            }
        // رصيد العرض يشمل نقاط هذه الفاتورة حتى يمكن إعادة استبدالها
        _selectedCustomer.value = cust?.let { it.copy(points = it.points + order.pointsRedeemed) }
        _editingOrderId.value = order.id
        onSuccess()
    }
}

private suspend fun CartOperations.cartItemsForEdit(order: Order): MutableList<CartItem> {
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
        val addons = item.addonNames.mapNotNull { n -> allAddonsList.firstOrNull { it.name == n } }
        newCart.add(
            CartItem(
                product = prod,
                quantity = item.quantity,
                itemDiscountType = item.discountType,
                itemDiscountValue = item.discountValue,
                itemNote = item.itemNote,
                selectedAddons = addons,
                variant = item.variantId?.let { repository.getProductVariant(it) },
                // العرض المحفوظ لا يُلغى إلا إذا لم تعد شروطه متحققة (SavedLineRepricer)
                auto =
                    AutoPricing(
                        listUnitPrice = item.unitPrice - addons.sumOf { it.price },
                        promotionId = item.promotionId,
                        promotionName = item.promotionName,
                        promotionRule = item.promotionRule,
                        promotionDiscount = item.promotionDiscountAmount,
                        customerDiscount = item.customerDiscountAmount,
                        saved =
                            item
                                .savedPricing(order.customerId?.takeIf { it > 0 })
                                .copy(baseUnitPrice = item.unitPrice - addons.sumOf { it.price }),
                    ),
                kitchenBatch = item.kitchenBatch,
                kitchenStatus = item.kitchenStatus,
                kitchenSentAt = item.kitchenSentAt,
                kitchenReadyAt = item.kitchenReadyAt,
                kitchenCancelledAt = item.kitchenCancelledAt,
            ),
        )
    }
    return newCart
}

private fun OrderItem.savedPricing(customerId: Long?): SavedPricing =
    SavedPricing(
        quantity = quantity,
        unitPrice = unitPrice,
        promotionId = promotionId,
        promotionName = promotionName,
        promotionRule = promotionRule,
        promotionDiscount = promotionDiscountAmount,
        customerDiscount = customerDiscountAmount,
        customerId = customerId,
        originalUnitPrice = originalUnitPrice,
    )
