package com.moamen.pos.domain.kitchen

import com.moamen.pos.data.model.KitchenItemStatus

/** مصدر الطلب على شاشة التحضير: السلة الحالية، أو فاتورة معلّقة، أو طلب مدفوع. */
enum class KitchenTicketSource { CART, HELD, ORDER }

/** مفتاح الطلب: المصدر ومعرّفه (السلة الحالية معرّفها صفر، لأنها واحدة بس). */
data class KitchenTicketKey(
    val source: KitchenTicketSource,
    val id: Long,
)

/**
 * تحديد سطر جوه طلب: [lineId] لسطر السلة الحالية، و[rowId] لصف الفاتورة المعلّقة أو الطلب المدفوع. نفس الصنف
 * والحجم والدفعة ممكن يبقى في أكتر من سطر، فما ينفعش يتحددوا بيهم.
 */
data class KitchenLineRef(
    val lineId: String = "",
    val rowId: Long = 0L,
)

/** سطر على بون المطبخ، بعد ما اتسحب من السلة أو الفاتورة المعلّقة أو الطلب. الكمية بالميلي وحدة (x1000). */
data class KitchenLine(
    val productId: Long,
    val variantId: Long?,
    val batch: Int,
    val productName: String,
    val variantName: String,
    val quantity: Long,
    val note: String,
    val addons: List<String>,
    val status: String,
    val sentAt: Long?,
    val readyAt: Long?,
    val cancelled: Boolean,
    /** وقت تحضير المنتج بالثواني، أو null لو المنتج برّه حساب الوقت. */
    val prepSeconds: Int?,
    val lineId: String = "",
    val rowId: Long = 0L,
) {
    val ref: KitchenLineRef get() = KitchenLineRef(lineId, rowId)

    /** من الدفعة التانية وطالع: إضافة على طلب اتبعت قبل كده. */
    val isAddition: Boolean get() = batch > 1

    val isReady: Boolean get() = status == KitchenItemStatus.READY
}

/**
 * طلب على شاشة التحضير. [orderNumber] فاضي لو الطلب لسه ما اتدفعش، و[customerName] null لو العميل النقدي العام.
 * [overrideSeconds] هو تعديل الشيف لوقت الطلب كله (بيغلب أطول بند).
 */
data class KitchenTicket(
    val key: KitchenTicketKey,
    val orderType: String,
    val tableNumber: String?,
    val customerName: String?,
    val orderNumber: String,
    val overrideSeconds: Int?,
    val lines: List<KitchenLine>,
)

/** بيانات السلة الحالية اللي بتتحط على طلبها في شاشة التحضير (غير الأسطر). */
data class KitchenCartMeta(
    val orderType: String,
    val tableNumber: String?,
    val customerName: String?,
    val overrideSeconds: Int?,
)

/** حالة العدّاد: من غير وقت متوقع، في الميعاد، قربت تتأخر، اتأخرت. */
enum class KitchenTimerLevel { NONE, ON_TIME, WARNING, LATE }
