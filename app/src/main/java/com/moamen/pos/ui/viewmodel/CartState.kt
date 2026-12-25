package com.moamen.pos.ui.viewmodel

import com.moamen.pos.data.model.CartItem
import com.moamen.pos.data.model.Customer
import com.moamen.pos.data.model.DiscountType
import com.moamen.pos.data.model.OrderType
import com.moamen.pos.data.model.TaxRate
import kotlinx.coroutines.flow.MutableStateFlow

internal const val DEFAULT_DELIVERY_FEE = 1500L

/**
 * حالة السلة المشتركة بين منطق السلة والدفع وتحميل الطلب للتعديل: كائنات StateFlow قابلة للتعديل.
 *
 * الـViewModel يبقي أسماءه القديمة (_cart وغيرها) مراجع لهذه الكائنات نفسها، فلا تتغير الواجهة العامة
 * ولا سلوك أي دالة تقرأ هذه الحالة أو تكتبها.
 */
class CartState {
    val cart = MutableStateFlow<List<CartItem>>(emptyList())

    /** آخر سطر اتضاف أو زاد من شاشة البيع، علشان السلة تميّزه وتمرّر له. */
    val lastAddedLineId = MutableStateFlow<String?>(null)
    val productVariantSelection = MutableStateFlow<ProductVariantSelection?>(null)
    val editingOrderId = MutableStateFlow<Long?>(null)
    val orderType = MutableStateFlow(OrderType.DINE_IN) // DINE_IN (صالة), TAKEAWAY (سفري), DELIVERY (دليفري)
    val deliveryFee = MutableStateFlow(DEFAULT_DELIVERY_FEE)
    val orderDiscountType = MutableStateFlow(DiscountType.NONE) // NONE, FIXED, PERCENTAGE
    val orderDiscountValue = MutableStateFlow(0.0)
    val redeemedPoints = MutableStateFlow(0)
    val customerPhone = MutableStateFlow("")
    val customerAddress = MutableStateFlow("")
    val selectedCustomer = MutableStateFlow<Customer?>(null)

    /** «بيع بالجملة» على السلة الحالية؛ لا أثر له إلا مع تفعيل `enableWholesale`. */
    val wholesale = MutableStateFlow(false)

    /** نسب الضريبة الحية من جدول `tax_rates` (تغذّيها `TaxCartOperations`)، وحالة إعفاء الفاتورة وسببها. */
    val taxRates = MutableStateFlow<List<TaxRate>>(emptyList())
    val taxExempt = MutableStateFlow(false)
    val taxExemptReason = MutableStateFlow("")

    /** الإعفاء مأذون (صلاحية أو تجاوز مدير) وقت تفعيله؛ يبقى مأذوناً حتى الدفع ولو استُهلك إذن التجاوز. */
    val taxExemptApproved = MutableStateFlow(false)

    fun clearTaxExempt() {
        taxExempt.value = false
        taxExemptReason.value = ""
        taxExemptApproved.value = false
    }

    /** رقم الطاولة على السلة (صالة بس). null = من غير طاولة. */
    val tableNumber = MutableStateFlow<String?>(null)

    /** تعديل الشيف لوقت تحضير الطلب بالثواني (شاشة التحضير). null = محسوب من أطول صنف. بيتنقل مع التعليق والدفع. */
    val prepSecondsOverride = MutableStateFlow<Int?>(null)

    /**
     * حفظ مسودة السلة على القرص فوراً بدل انتظار تأخير الحفظ التلقائي (250 مللي ثانية). بيركّبه `CartDraftSync` عند
     * البدء؛ من غيره (الاختبارات) مفيش حفظ فبيفضل فاضي. بيتنادى قبل طباعة بون المطبخ وبعد ختم الدفعة.
     */
    @Volatile
    var draftFlush: suspend () -> Unit = {}

    /** مسح مسودة السلة فوراً (عند نجاح الدفع)، علشان الفاتورة المدفوعة ما ترجعش سلة مفتوحة لو التطبيق اتقفل. */
    @Volatile
    var draftClear: suspend () -> Unit = {}

    /** يختار العميل في السلة؛ وتغيير العميل يلغي استبدال النقاط وخصم الطلب. */
    fun selectCustomer(customer: Customer?) {
        if (selectedCustomer.value?.id != customer?.id && redeemedPoints.value > 0) {
            redeemedPoints.value = 0
            orderDiscountType.value = DiscountType.NONE
            orderDiscountValue.value = 0.0
        }
        selectedCustomer.value = customer
        customerPhone.value = customer?.phone.orEmpty()
        customerAddress.value = customer?.address.orEmpty()
    }
}
