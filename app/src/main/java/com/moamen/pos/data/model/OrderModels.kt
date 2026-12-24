// نماذج الطلبات وبنودها وعناصر السلة. (مفصولة من Entities.kt، خطة التقسيم المرحلة 3.2)
package com.moamen.pos.data.model

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.moamen.pos.util.Money

/**
 * Customer orders placed at POS.
 */
@Entity(
    tableName = "orders",
    foreignKeys = [
        ForeignKey(
            entity = Shift::class,
            parentColumns = ["id"],
            childColumns = ["shiftId"],
            onDelete = ForeignKey.SET_NULL,
        ),
        ForeignKey(
            entity = Customer::class,
            parentColumns = ["id"],
            childColumns = ["customerId"],
            onDelete = ForeignKey.SET_NULL,
        ),
        ForeignKey(
            entity = User::class,
            parentColumns = ["id"],
            childColumns = ["userId"],
            onDelete = ForeignKey.SET_NULL,
        ),
        // المرحلة 5-أ: من ألغى الفاتورة. حذف المستخدم لا يحذف الفاتورة (يصير NULL).
        ForeignKey(
            entity = User::class,
            parentColumns = ["id"],
            childColumns = ["cancelledBy"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [
        Index("customerId"),
        Index("shiftId"),
        Index("userId"),
        Index("cancelledBy"),
        // المرحلة 5-د: هوية المزامنة
        Index(value = ["uuid"], unique = true),
        // المرحلة 3-ب: الضمان الحقيقي (deviceId, seq) + رقم العرض الفريد للبحث الآمن
        Index(value = ["orderNumber"], unique = true),
        Index(value = ["deviceId", "seq"], unique = true),
        // المرحلة 4: قوائم الطلبات تُرتَّب بـ createdAt DESC، والتقارير (المرحلة 7) بنطاق تاريخ + حالة.
        // المركّب (status, createdAt) يخدم أيضاً أي بحث بالحالة وحدها (العمود الأول)، فلا فهرس status منفصل.
        Index("createdAt"),
        Index(value = ["status", "createdAt"]),
    ],
)
data class Order(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    /** الرقم الظاهر (مثل `A-1042`). تُسنده المعاملة (NumberingDao.nextNumber) وتتجاهل أي قيمة يمررها المستدعي. */
    val orderNumber: String,
    val customerId: Long? = null,
    val shiftId: Long? = null,
    val totalAmount: Long = 0L, // In Qirsh
    val taxAmount: Long = 0L, // In Qirsh
    val totalFoodCost: Long = 0L, // In Qirsh
    val status: String = STATUS_COMPLETED, // COMPLETED, CANCELLED, REFUNDED, PARTIALLY_REFUNDED
    val paymentMethod: String = PAYMENT_METHOD_CASH, // نقدي، بطاقة، QR، آجل، مختلط (انظر PaymentMethod)
    val customerName: String = DEFAULT_CUSTOMER_NAME,
    val customerPhone: String = EMPTY_STRING,
    val customerAddress: String = EMPTY_STRING,
    val orderType: String = ORDER_TYPE_DINE_IN, // DINE_IN (صالة), TAKEAWAY (سفري), DELIVERY (دليفري)
    val deliveryFee: Long = 0L, // In Qirsh
    val discountAmount: Long = 0L, // In Qirsh
    val discountType: String = DISCOUNT_TYPE_NONE, // NONE, FIXED, PERCENTAGE
    val discountValue: Double = 0.0, // Rate / percentage value (نسبة)
    val createdAt: Long = System.currentTimeMillis(),
    val userId: Long? = null,
    val pointsEarned: Int = 0, // لقطة: نقاط الولاء المكتسبة من هذه الفاتورة وقت الإتمام
    val pointsRedeemed: Int = 0, // لقطة: نقاط الولاء المستبدلة في هذه الفاتورة وقت الإتمام
    val cashPaid: Long = 0L, // In Qirsh (الدفع النقدي المجزأ)
    val cardPaid: Long = 0L, // In Qirsh (الدفع بالبطاقة المجزأ)
    val qrPaid: Long = 0L, // In Qirsh (الدفع الإلكتروني المجزأ)
    val creditAmount: Long = 0L, // In Qirsh (المبلغ الآجل على العميل)
    /** هوية الجهاز الذي أنشأ الفاتورة (device_info.deviceId). null فقط لصفوف قديمة مستوردة من نسخة احتياطية أو للاختبارات. */
    val deviceId: String? = null,
    /** التسلسل الرقمي لهذا الجهاز؛ مع deviceId يشكّل القيد الفريد. null يعني بلا ترقيم (صفوف مستوردة). */
    val seq: Long? = null,
    /** معرّف الفرع وقت الإنشاء (device_info.branchId). null إن لم يُسجَّل الجهاز في فرع بعد. */
    val branchId: String? = null,
    // المرحلة 5-أ: الإلغاء. الحالة CANCELLED تبقى في `status`؛ هذه الأعمدة تُجيب متى ومن ولماذا (تُملأ في executeCancelOrderTransaction).
    val cancelledAt: Long? = null,
    val cancelledBy: Long? = null,
    val cancelReason: String? = null,
    /** آخر تعديل (أساس المزامنة التزايدية). يُحدَّث تلقائياً بمشغّل عند أي UPDATE (AppDatabase.installTriggers). */
    val updatedAt: Long = System.currentTimeMillis(),
    /** هوية السجل بين الأجهزة (المرحلة 5-د). */
    val uuid: String = newRowUuid(),
    /** حذف منطقي للمزامنة (المرحلة 5-د): null = غير محذوف. */
    val deletedAt: Long? = null,
    /** رقم الطاولة (صالة). نص علشان يقبل أرقام وحروف (VIP1)؛ null = من غير طاولة. التنظيف عبر [TableNumbers.normalize]. */
    val tableNumber: String? = null,
    /** وقت تحضير الطلب بالثواني لو الشيف عدّله يدوياً (من غير ما يمس وقت المنتج). null = محسوب من أطول بند. */
    val prepSecondsOverride: Int? = null,
    /** الفاتورة معفاة من الضريبة بالكامل (سببها في audit_log). */
    @ColumnInfo(defaultValue = "0") val taxExempt: Boolean = false,
    /** فرق التقريب النقدي بالقرش (المرحلة 4ج): موجب = زيادة على المستحق، سالب = نقص. سطر مستقل في الإيصال والتقارير. */
    @ColumnInfo(defaultValue = "0") val roundingAdjustment: Long = 0L,
    /** ملاحظة تُطبع على الإيصال (المرحلة 8). */
    @ColumnInfo(defaultValue = "") val publicNote: String = "",
    /** ملاحظة داخلية لا تُطبع. */
    @ColumnInfo(defaultValue = "") val internalNote: String = "",
) {
    companion object {
        private const val EMPTY_STRING = ""
        private const val STATUS_COMPLETED = OrderStatus.COMPLETED
        private const val PAYMENT_METHOD_CASH = PaymentMethod.CASH
        private const val DEFAULT_CUSTOMER_NAME = "عميل نقدي عام"
        private const val ORDER_TYPE_DINE_IN = OrderType.DINE_IN
        private const val DISCOUNT_TYPE_NONE = DiscountType.NONE
    }
}

/**
 * Line items within an order.
 */
@Entity(
    tableName = "order_items",
    foreignKeys = [
        ForeignKey(
            entity = Order::class,
            parentColumns = ["id"],
            childColumns = ["orderId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = Product::class,
            parentColumns = ["id"],
            childColumns = ["productId"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [
        Index("orderId"),
        Index("productId"),
        Index(value = ["uuid"], unique = true),
    ],
)
data class OrderItem(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val orderId: Long,
    val productId: Long,
    val productName: String,
    val quantity: Long, // In milli-units (x1000)
    val unitPrice: Long, // In Qirsh
    val unitCostQirsh: Long = 0L, // In Qirsh
    val discountAmount: Long = 0L, // In Qirsh
    val discountType: String = DiscountType.NONE, // NONE, FIXED, PERCENTAGE
    val discountValue: Double = 0.0, // Rate / percentage value (نسبة)
    @ColumnInfo(defaultValue = "")
    val itemNote: String = "",
    /** أسماء الإضافات المختارة مفصولة بـ "|" (تظهر في فاتورة العميل والمطبخ). */
    @ColumnInfo(defaultValue = "")
    val addonsText: String = "",
    val variantId: Long? = null,
    @ColumnInfo(defaultValue = "") val variantName: String = "",
    val uuid: String = newRowUuid(),
    val deletedAt: Long? = null,
    /** رقم دفعة الإرسال للمطبخ (1، 2...). صفر = البند ما اتبعتش للمطبخ لسه. */
    @ColumnInfo(defaultValue = "0")
    val kitchenBatch: Int = 0,
    /** حالة البند في المطبخ (انظر [KitchenItemStatus]). */
    @ColumnInfo(defaultValue = KitchenItemStatus.NEW)
    val kitchenStatus: String = KitchenItemStatus.NEW,
    /** وقت إرسال البند للمطبخ (بداية العدّاد). null = ما اتبعتش. */
    val kitchenSentAt: Long? = null,
    /** وقت ما البند بقى جاهز. null = لسه. */
    val kitchenReadyAt: Long? = null,
    /** وقت إلغاء البند بعد إرساله للمطبخ. البند ما بيتمسحش ويفضل ظاهر ملغي (المسؤول والسبب في سجل التدقيق). null = مش ملغي. */
    val kitchenCancelledAt: Long? = null,
    /**
     * لقطة الضريبة وقت البيع (docs/TAX_MODEL.md). [taxKind] فارغ = فاتورة قديمة بلا لقطة. [taxValue] أجزاء من عشرة آلاف
     * للنسبة أو قرش للوحدة للمبلغ الثابت. [taxNetAmount] صافي البند بدون ضريبة بعد كل الخصومات، و[taxAmount] ضريبته.
     */
    @ColumnInfo(defaultValue = "") val taxKind: String = "",
    @ColumnInfo(defaultValue = "0") val taxValue: Long = 0L,
    @ColumnInfo(defaultValue = "") val taxName: String = "",
    @ColumnInfo(defaultValue = "0") val taxNetAmount: Long = 0L,
    @ColumnInfo(defaultValue = "0") val taxAmount: Long = 0L,
    @ColumnInfo(defaultValue = "0") val priceIncludesTax: Boolean = false,
    /** سعر الوحدة قبل تعديله يدوياً وقت البيع (المرحلة 3). 0 = لا لقطة (لم يُعدَّل السعر أو فاتورة قديمة). */
    @ColumnInfo(defaultValue = "0") val originalUnitPrice: Long = 0L,
    /** العرض الذي أثّر في البند (لقطة). بلا مفتاح أجنبي في Room؛ المزامنة تحوّله إلى uuid. null = بلا عرض. */
    val promotionId: Long? = null,
    @ColumnInfo(defaultValue = "") val promotionName: String = "",
    /** لقطة شرط العرض وأثره، لفحصه عند تعديل الفاتورة (انظر PromotionRuleCodec). */
    @ColumnInfo(defaultValue = "") val promotionRule: String = "",
    /** خصم العروض الآلي بالقرش؛ جزء من [discountAmount] (إجمالي خصم البند) للتفصيل في التقارير. */
    @ColumnInfo(defaultValue = "0") val promotionDiscountAmount: Long = 0L,
    /** خصم العميل أو مجموعته الآلي بالقرش؛ جزء من [discountAmount]. */
    @ColumnInfo(defaultValue = "0") val customerDiscountAmount: Long = 0L,
) {
    /** للبند لقطة ضريبة (فاتورة أُنشئت بعد نموذج الضريبة المتعدد). */
    val hasTaxSnapshot: Boolean get() = taxKind.isNotEmpty()

    /** إجمالي البند بعد الخصومات مع الضريبة. صحيح لبنود اللقطة فقط. */
    val taxSnapshotTotal: Long get() = taxNetAmount + taxAmount

    /** قائمة أسماء الإضافات بعد فك التجميع. */
    val addonNames: List<String>
        get() = addonsText.split("|").map { it.trim() }.filter { it.isNotEmpty() }
}

@Entity(
    tableName = "order_item_ingredients",
    foreignKeys = [
        ForeignKey(
            entity = OrderItem::class,
            parentColumns = ["id"],
            childColumns = ["orderItemId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = StockItem::class,
            parentColumns = ["id"],
            childColumns = ["stockItemId"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [
        Index("orderItemId"),
        Index("stockItemId"),
        Index(value = ["uuid"], unique = true),
    ],
)
data class OrderItemIngredient(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val orderItemId: Long,
    val stockItemId: Long,
    val quantityPerUnit: Long, // In milli-units (x1000)
    val uuid: String = newRowUuid(),
    val deletedAt: Long? = null,
) {
    val ingredientId: Long get() = stockItemId
}

/** تسعير بند كما حُفظ في الفاتورة، مرجعاً لإعادة فحص شروط العرض عند تعديلها. */
data class SavedPricing(
    val quantity: Long,
    val unitPrice: Long,
    val promotionId: Long?,
    val promotionName: String,
    val promotionRule: String,
    val promotionDiscount: Long,
    val customerDiscount: Long,
    val customerId: Long?,
    val originalUnitPrice: Long,
    /** سعر الوحدة المحفوظ من غير الإضافات؛ يُرجَع إليه عند إطفاء زر الجملة. */
    val baseUnitPrice: Long? = null,
)

/** نتيجة التسعير الآلي لبند السلة، بالقرش. [listUnitPrice] سعر قائمة العميل بدل سعر المنتج (null = لا قائمة). */
data class AutoPricing(
    val listUnitPrice: Long? = null,
    val promotionId: Long? = null,
    val promotionName: String = "",
    val promotionDiscount: Long = 0L,
    val customerDiscount: Long = 0L,
    /** لقطة شرط العرض المطبَّق (انظر PromotionRuleCodec). */
    val promotionRule: String = "",
    /** غير null = بند من فاتورة محفوظة: يُعاد حسابه من لقطته لا من قواعد اليوم. */
    val saved: SavedPricing? = null,
) {
    val discount: Long get() = promotionDiscount + customerDiscount
}

data class CartItem(
    val product: Product,
    val quantity: Long = 1000L, // In milli-units (1.0 = 1000L)
    val foodCost: Long = 0L, // In Qirsh
    val itemDiscountType: String = DiscountType.NONE,
    val itemDiscountValue: Double = 0.0, // Percentage rate or input amount
    val itemNote: String = "",
    val selectedAddons: List<ProductAddon> = emptyList(),
    val variant: ProductVariant? = null,
    /**
     * حقول المطبخ (خطة الطاولات، المرحلة 5). السطر الواحد في السلة = صف واحد في الطلب المفتوح والمدفوع:
     * [kitchenBatch] صفر = ما اتبعتش للمطبخ، وبعد الإرسال السطر بيتقفل (ما بيتعدّلش ولا بيتدمج مع إضافة جديدة)
     * والإضافة بتبقى سطر جديد.
     */
    val kitchenBatch: Int = 0,
    val kitchenStatus: String = KitchenItemStatus.NEW,
    val kitchenSentAt: Long? = null,
    val kitchenReadyAt: Long? = null,
    /** السطر اتلغى بعد إرساله للمطبخ: بيفضل ظاهر ملغي في الطلب المفتوح وما بيدخلش في الإجمالي ولا في الفاتورة. */
    val kitchenCancelledAt: Long? = null,
    /** التسعير الآلي (قائمة أسعار، عرض، خصم عميل). يُعاد حسابه من القواعد ولا يُحفظ مع المسودة. */
    val auto: AutoPricing = AutoPricing(),
    /** سعر وحدة عدّله المستخدم (قبل الإضافات) بالقرش. يلغي التسعير الآلي للبند. null = بلا تعديل. */
    val manualUnitPrice: Long? = null,
    /**
     * هوية السطر في السلة: كل عمليات السلة (كمية، إضافات، خصم، سعر، حذف، مطبخ) بتستهدف السطر بيها، لأن نفس
     * الصنف والحجم ممكن يبقى في أكتر من سطر. `copy` بيحافظ عليها. مش عمود في القاعدة.
     */
    val lineId: String = newRowUuid(),
    /** معرّف صف `held_invoice_items` اللي السطر اتقرا منه (لشاشة التحضير)، وصفر لو مش من فاتورة معلّقة. */
    val heldRowId: Long = 0L,
) {
    /** اتبعت للمطبخ في دفعة؟ */
    val isSent: Boolean get() = kitchenBatch > 0

    /** اتلغى بعد الإرسال؟ (بيتحسب بصفر في الإجمالي) */
    val isCancelled: Boolean get() = kitchenCancelledAt != null

    val addonsPrice: Long get() = selectedAddons.sumOf { it.price }
    val addonsCost: Long get() = selectedAddons.sumOf { it.costPrice }
    val unitEffectivePrice: Long get() = (manualUnitPrice ?: auto.listUnitPrice ?: variant?.price ?: product.price) + addonsPrice
    val unitEffectiveCost: Long get() = foodCost + addonsCost

    /** متطلبات مخزون الإضافات للوحدة الواحدة: stockItemId -> الكمية بالميلي وحدة. */
    val addonRequirementsPerUnit: Map<Long, Long>
        get() {
            val m = LinkedHashMap<Long, Long>()
            for (a in selectedAddons) {
                val id = a.linkedStockItemId ?: continue
                if (a.linkedStockItemQty > 0L) m[id] = (m[id] ?: 0L) + a.linkedStockItemQty
            }
            return m
        }

    /** تكلفة الإضافات غير المربوطة بالمخزون فقط (المربوطة تتحسب من متوسط تكلفة المخزون). */
    val unlinkedAddonsCost: Long
        get() = selectedAddons.filter { it.linkedStockItemId == null }.sumOf { it.costPrice }

    val itemDiscountAmount: Long get() {
        if (isCancelled) return 0L
        val gross = Money.multiplyPriceByQty(unitEffectivePrice, quantity)
        if (gross <= 0L) return 0L
        // الخصم الآلي أولاً ثم اليدوي على المتبقي (docs/PRICING_MODEL.md)
        val automatic = auto.discount.coerceIn(0L, gross)
        val remaining = gross - automatic
        val manual =
            when (itemDiscountType) {
                DiscountType.PERCENTAGE -> Money.percentageDiscount(remaining, itemDiscountValue)
                DiscountType.FIXED -> Money.fromPounds(itemDiscountValue).coerceIn(0L, remaining)
                else -> 0L
            }
        return automatic + manual
    }
    val subtotalBeforeDiscount: Long get() = if (isCancelled) 0L else Money.multiplyPriceByQty(unitEffectivePrice, quantity)
    val subtotal: Long get() = (subtotalBeforeDiscount - itemDiscountAmount).coerceAtLeast(0L)

    fun toOrderItem(orderId: Long): OrderItem =
        OrderItem(
            orderId = orderId,
            productId = product.id,
            productName = product.name,
            quantity = quantity,
            unitPrice = unitEffectivePrice,
            unitCostQirsh = unitEffectiveCost,
            discountAmount = itemDiscountAmount,
            discountType = itemDiscountType,
            discountValue = itemDiscountValue,
            itemNote = itemNote,
            addonsText = addonsStorageText,
            variantId = variant?.id,
            variantName = variant?.name.orEmpty(),
            kitchenBatch = kitchenBatch,
            kitchenStatus = kitchenStatus,
            kitchenSentAt = kitchenSentAt,
            kitchenReadyAt = kitchenReadyAt,
            kitchenCancelledAt = kitchenCancelledAt,
            originalUnitPrice = originalUnitPriceSnapshot(),
            promotionId = auto.promotionId.takeUnless { isCancelled },
            promotionName = if (isCancelled) "" else auto.promotionName,
            promotionRule = if (isCancelled) "" else auto.promotionRule,
            promotionDiscountAmount = if (isCancelled) 0L else auto.promotionDiscount,
            customerDiscountAmount = if (isCancelled) 0L else auto.customerDiscount,
        )

    /** السعر قبل أي تعديل يدوي؛ للبند المحفوظ هو ما حُفظ معه أول مرة. */
    private fun originalUnitPriceSnapshot(): Long {
        val saved = auto.saved
        return when {
            manualUnitPrice == null -> saved?.originalUnitPrice ?: 0L
            saved == null -> (variant?.price ?: product.price) + addonsPrice
            else -> saved.originalUnitPrice.takeIf { it > 0L } ?: saved.unitPrice
        }
    }

    /** أسماء الإضافات مجمعة للتخزين مع بند الفاتورة. */
    val addonsStorageText: String
        get() = selectedAddons.joinToString("|") { it.name.replace("|", " ") }
}
