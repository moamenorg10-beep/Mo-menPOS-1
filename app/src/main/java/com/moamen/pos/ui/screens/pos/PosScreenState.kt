package com.moamen.pos.ui.screens.pos

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.moamen.pos.data.model.CartItem
import com.moamen.pos.data.model.PaymentMethod

/**
 * حالة واجهة شاشة نقطة البيع: فتح/إغلاق النوافذ والشيتات، وعناصر الحوار المختارة،
 * وحقول إدخال بيانات العميل والتوصيل وطريقة الدفع.
 * تُنشأ مرة واحدة في PosScreen عبر remember، وقيمها الابتدائية هي نفسها قبل النقل.
 */
class PosScreenState(
    customerPhone: String,
    customerAddress: String,
    deliveryFee: Long,
) {
    var showRedeemPointsDialog by mutableStateOf(false)
    var pointsToRedeemInput by mutableStateOf("")

    var showCartSheet by mutableStateOf(false)

    /** السلة ظاهرة كعمود ثابت (تصميم التابلت) بدل الشيت. */
    var inlineCart by mutableStateOf(false)
    var showBarcodeDialog by mutableStateOf(false)
    var showOrderDiscountDialog by mutableStateOf(false)
    var showCustomerPickerSheet by mutableStateOf(false)
    var showQuickAddCustomerDialog by mutableStateOf(false)
    var showHeldInvoicesSheet by mutableStateOf(false)
    var showTableMap by mutableStateOf(false)
    var showHoldNoteDialog by mutableStateOf(false)
    var showNoShiftDialog by mutableStateOf(false)
    var showPaymentSplitDialog by mutableStateOf(false)
    var showClearCartConfirmation by mutableStateOf(false)
    var selectedItemForDiscount by mutableStateOf<CartItem?>(null)
    var selectedItemForPrice by mutableStateOf<CartItem?>(null)
    var selectedItemForNote by mutableStateOf<CartItem?>(null)

    var customerNameInput by mutableStateOf("عميل نقدي عام")
    var customerPhoneInput by mutableStateOf(customerPhone)
    var customerAddressInput by mutableStateOf(customerAddress)
    var deliveryFeeInput by mutableStateOf(deliveryFee.toInt().toString())
    var selectedPaymentMethod by mutableStateOf(PaymentMethod.CASH)
}
