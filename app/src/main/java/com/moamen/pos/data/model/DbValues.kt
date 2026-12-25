// القيم النصية المسموحة لأعمدة الحالة والنوع، في مكان واحد. (المرحلة 6 من خطة قاعدة البيانات)
package com.moamen.pos.data.model

import com.moamen.pos.domain.pricing.TaxKinds

/*
 * لماذا ثوابت `const val` وليس `enum class` + TypeConverter؟
 *  - الأعمدة تبقى `TEXT` بنفس القيم المخزَّنة اليوم، فلا يتغير شكل أي استعلام SQL ولا صيغة النسخ الاحتياطي.
 *  - الثوابت تصلح داخل `when` وفي `@ColumnInfo(defaultValue = ...)` (تحتاج ثابتاً وقت الترجمة).
 *  - الحماية الحقيقية على مستوى القاعدة: مشغّلات `AppDatabase.installValueTriggers` تبنيها من [DbValues.ENUM_RULES]
 *    فيُرفض أي إدراج أو تعديل بقيمة خارج المجموعة، حتى لو تجاوز أحدهم الـ DAO.
 *
 * لكل مجموعة: `ALL` (المجموعة المسموحة)، و`isValid`، و`normalize` للنسخ الاحتياطية القديمة.
 */

/** `orders.status` */
object OrderStatus {
    const val COMPLETED = "COMPLETED"
    const val CANCELLED = "CANCELLED"
    const val REFUNDED = "REFUNDED"
    const val PARTIALLY_REFUNDED = "PARTIALLY_REFUNDED"

    val ALL: Set<String> = setOf(COMPLETED, CANCELLED, REFUNDED, PARTIALLY_REFUNDED)

    fun isValid(value: String?): Boolean = value in ALL

    /** نسخ قديمة: يطابق بلا اعتبار للحالة والمسافات؛ غير المعروف يعود إلى [fallback]. */
    fun normalize(
        raw: String?,
        fallback: String = COMPLETED,
    ): String = DbValues.matchOrFallback(raw, ALL, fallback)
}

/**
 * `orders.paymentMethod`.
 *
 * **جرد المرحلة 6 كشف أن القيمة المخزَّنة فعلاً نص عربي** (هو ما تعرضه الواجهة وتبحث به وتطبعه)،
 * لا `CASH/CARD/QR` كما افترضت الخطة. بقيت كما هي كي لا يتغير عرض الفواتير المطبوعة والبحث والتقارير،
 * وتفرض القاعدة المجموعة نفسها. (التحويل إلى رموز إنجليزية + تسمية للعرض قرار مستقل، انظر خطة القاعدة.)
 *
 * القيم نفسها تعرّفها `OrderPaymentSplit.METHOD_*`، وتُحال إليها من هنا لمصدر واحد.
 */
object PaymentMethod {
    const val CASH = "نقدي"
    const val CARD = "بطاقة"
    const val QR = "QR"
    const val CREDIT = "آجل"
    const val MIXED = "مختلط"

    val ALL: Set<String> = setOf(CASH, CARD, QR, CREDIT, MIXED)

    fun isValid(value: String?): Boolean = value in ALL

    /**
     * تحويل أي كتابة قديمة أو إنجليزية إلى القيمة المعتمدة (للنسخ الاحتياطية والبيانات المستوردة).
     * غير المعروف يعود إلى [fallback]، فلا يسقط الاستعادة بسبب نص حر.
     */
    fun normalize(
        raw: String?,
        fallback: String = CASH,
    ): String {
        val v = raw?.trim().orEmpty()
        if (v.isEmpty()) return fallback
        return when (v.uppercase()) {
            "CASH", "نقدي", "نقد", "كاش" -> CASH
            "CARD", "بطاقة", "بطاقة بنكية", "شبكة", "فيزا", "VISA" -> CARD
            "QR", "باركود", "محفظة", "محفظة QR", "رمز QR" -> QR
            "CREDIT", "آجل", "اجل", "على الحساب" -> CREDIT
            "MIXED", "SPLIT", "مختلط", "مقسم" -> MIXED
            else -> fallback
        }
    }
}

/** `orders.orderType` (و`held_invoices` حيث يوجد). */
object OrderType {
    const val DINE_IN = "DINE_IN" // صالة
    const val TAKEAWAY = "TAKEAWAY" // سفري
    const val DELIVERY = "DELIVERY" // دليفري

    val ALL: Set<String> = setOf(DINE_IN, TAKEAWAY, DELIVERY)

    fun isValid(value: String?): Boolean = value in ALL

    fun normalize(
        raw: String?,
        fallback: String = DINE_IN,
    ): String = DbValues.matchOrFallback(raw, ALL, fallback)
}

/** `orders.discountType` و`order_items.discountType`. */
object DiscountType {
    const val NONE = "NONE"
    const val FIXED = "FIXED"
    const val PERCENTAGE = "PERCENTAGE"

    val ALL: Set<String> = setOf(NONE, FIXED, PERCENTAGE)

    fun isValid(value: String?): Boolean = value in ALL

    fun normalize(
        raw: String?,
        fallback: String = NONE,
    ): String = DbValues.matchOrFallback(raw, ALL, fallback)
}

/** `tax_rates.kind` (القيم الخام هنا فقط؛ [TaxKinds] يعيد تصديرها للحساب الضريبي الخالص). */
object TaxKindValues {
    const val PERCENT = "PERCENT"
    const val FIXED = "FIXED"
}

/** `purchase_invoices.paymentType`. */
object PurchasePaymentType {
    const val CASH = "CASH"
    const val CREDIT = "CREDIT"
    const val BANK = "BANK"

    val ALL: Set<String> = setOf(CASH, CREDIT, BANK)

    fun isValid(value: String?): Boolean = value in ALL

    /** يقبل الكتابة العربية القديمة («نقدي»/«نقد») التي كان الكود يعاملها كنقد. */
    fun normalize(
        raw: String?,
        fallback: String = CASH,
    ): String {
        val v = raw?.trim().orEmpty()
        if (v.isEmpty()) return fallback
        return when (v.uppercase()) {
            "CASH", "نقدي", "نقد" -> CASH
            "CREDIT", "آجل", "اجل" -> CREDIT
            "BANK", "بنك", "تحويل بنكي" -> BANK
            else -> fallback
        }
    }

    /** الدفع يُسجَّل حركة خروج من الدرج (النقد فقط). */
    fun isCash(raw: String?): Boolean = normalize(raw, fallback = "") == CASH
}

/** `purchase_invoices.paymentStatus` (CANCELLED = ملغاة، تبقى بسجلها). */
object PurchasePaymentStatus {
    const val PAID = "PAID"
    const val PARTIAL = "PARTIAL"
    const val UNPAID = "UNPAID"
    const val CANCELLED = "CANCELLED"

    val ALL: Set<String> = setOf(PAID, PARTIAL, UNPAID, CANCELLED)

    fun isValid(value: String?): Boolean = value in ALL

    fun normalize(
        raw: String?,
        fallback: String = PAID,
    ): String = DbValues.matchOrFallback(raw, ALL, fallback)
}

/** `cash_transactions.type`. */
object CashTxType {
    const val IN = "IN"
    const val OUT = "OUT"
    const val SALE = "SALE"

    val ALL: Set<String> = setOf(IN, OUT, SALE)

    fun isValid(value: String?): Boolean = value in ALL

    fun normalize(
        raw: String?,
        fallback: String = IN,
    ): String = DbValues.matchOrFallback(raw, ALL, fallback)
}

/**
 * `cash_transactions.category`: يفسّر `refId` (انظر ملاحظة [CashTransaction]).
 * `MANUAL` الافتراضي لحركات الدرج اليدوية ودفعات الموردين من الجرد.
 */
object CashCategory {
    const val MANUAL = "MANUAL"
    const val SALE = "SALE"
    const val RETURN = "RETURN"
    const val SHIFT_CLOSE = "SHIFT_CLOSE"
    const val OPENING_FLOAT = "OPENING_FLOAT"
    const val SUPPLIER_PAYMENT = "SUPPLIER_PAYMENT"
    const val CUSTOMER_PAYMENT = "CUSTOMER_PAYMENT"
    const val PURCHASE_CANCEL = "PURCHASE_CANCEL"
    const val PURCHASE_RETURN = "PURCHASE_RETURN"
    const val EXPENSE = "EXPENSE"

    /** عكس مصروف حُذف داخل ورديته نفسها: لا يدخل حساب المتوقع لأن المصروف وسحبه خرجا منه. */
    const val EXPENSE_VOID = "EXPENSE_VOID"
    const val SALE_CANCEL = "SALE_CANCEL"

    val ALL: Set<String> =
        setOf(
            MANUAL,
            SALE,
            RETURN,
            SHIFT_CLOSE,
            OPENING_FLOAT,
            SUPPLIER_PAYMENT,
            CUSTOMER_PAYMENT,
            PURCHASE_CANCEL,
            PURCHASE_RETURN,
            EXPENSE,
            EXPENSE_VOID,
            SALE_CANCEL,
        )

    fun isValid(value: String?): Boolean = value in ALL

    fun normalize(
        raw: String?,
        fallback: String = MANUAL,
    ): String = DbValues.matchOrFallback(raw, ALL, fallback)
}

/** `shifts.status`. */
object ShiftStatus {
    const val OPEN = "OPEN"
    const val CLOSED = "CLOSED"
    const val REMOTE_OPEN = "REMOTE_OPEN"

    val ALL: Set<String> = setOf(OPEN, CLOSED, REMOTE_OPEN)

    fun isValid(value: String?): Boolean = value in ALL

    fun normalize(
        raw: String?,
        fallback: String = CLOSED,
    ): String = DbValues.matchOrFallback(raw, ALL, fallback)
}

/** `users.role`. */
object UserRole {
    const val ADMIN = "ADMIN"
    const val CASHIER = "CASHIER"
    const val SUPERVISOR = "SUPERVISOR"
    const val INVENTORY_MANAGER = "INVENTORY_MANAGER"

    val ALL: Set<String> = setOf(ADMIN, CASHIER, SUPERVISOR, INVENTORY_MANAGER)

    fun isValid(value: String?): Boolean = value in ALL

    fun normalize(
        raw: String?,
        fallback: String = CASHIER,
    ): String = DbValues.matchOrFallback(raw, ALL, fallback)
}

/** `order_items.kitchenStatus` و`held_invoice_items.kitchenStatus`: حالة البند في المطبخ (NEW = لسه ما اتبدأش). */
object KitchenItemStatus {
    const val NEW = "NEW"
    const val PREPARING = "PREPARING"
    const val READY = "READY"

    val ALL: Set<String> = setOf(NEW, PREPARING, READY)

    fun isValid(value: String?): Boolean = value in ALL

    fun normalize(
        raw: String?,
        fallback: String = NEW,
    ): String = DbValues.matchOrFallback(raw, ALL, fallback)
}

/**
 * قواعد القاعدة المجمَّعة: مصدر واحد تبني منه `AppDatabase.installValueTriggers` المشغّلات
 * ويقرؤها اختبار المرحلة 6 للتأكد أن كل مجموعة في الكود هي نفسها المفروضة في القاعدة.
 *
 * **ليست جزءاً من بصمة مخطط Room** (مشغّلات SQLite لا CHECK في الكيان): Room لا يوفّر `CHECK` في `@Entity`.
 *
 * `expenses.category` **نص حر عمداً**: يكتبه المستخدم بالعربية (مثل «مستلزمات وتعبئة») ولا مجموعة ثابتة له.
 */
object DbValues {
    /** (الجدول، العمود) → القيم المسموحة. */
    data class EnumRule(
        val table: String,
        val column: String,
        val allowed: Set<String>,
    )

    val ENUM_RULES: List<EnumRule> =
        listOf(
            EnumRule("orders", "status", OrderStatus.ALL),
            EnumRule("orders", "paymentMethod", PaymentMethod.ALL),
            EnumRule("orders", "orderType", OrderType.ALL),
            EnumRule("orders", "discountType", DiscountType.ALL),
            EnumRule("order_items", "discountType", DiscountType.ALL),
            EnumRule("order_items", "kitchenStatus", KitchenItemStatus.ALL),
            EnumRule("held_invoice_items", "kitchenStatus", KitchenItemStatus.ALL),
            EnumRule("purchase_invoices", "paymentType", PurchasePaymentType.ALL),
            EnumRule("purchase_invoices", "paymentStatus", PurchasePaymentStatus.ALL),
            EnumRule("cash_transactions", "type", CashTxType.ALL),
            EnumRule("cash_transactions", "category", CashCategory.ALL),
            EnumRule("shifts", "status", ShiftStatus.ALL),
            EnumRule("users", "role", UserRole.ALL),
            // الضريبة (المرحلة 1): نوع النسبة. أعمدة taxKind على البنود خارج القواعد عمداً: الفارغ فيها = فاتورة قديمة بلا لقطة
            EnumRule("tax_rates", "kind", TaxKinds.ALL),
            // خطة Aronium: التسعير والدفع (القيم الثابتة في PricingTableModels وPaymentTableModels)
            EnumRule("promotion_items", "effectKind", PromotionEffectKinds.ALL),
            EnumRule("promotion_items", "quantityMode", PromotionQuantityModes.ALL),
            EnumRule("payment_types", "accountingKind", PaymentAccountingKinds.ALL),
            EnumRule("order_payments", "accountingKind", PaymentAccountingKinds.ALL),
        )

    /** (الجدول، العمود) يجب أن يكون **أكبر من صفر** (كميات ومبالغ لا معنى لصفرها). */
    data class NumericRule(
        val table: String,
        val column: String,
    )

    val POSITIVE_RULES: List<NumericRule> =
        listOf(
            NumericRule("order_items", "quantity"),
            NumericRule("purchase_items", "quantity"),
            NumericRule("purchase_return_items", "quantity"),
            NumericRule("customer_payments", "amount"),
            NumericRule("expenses", "amount"),
        )

    /** (الجدول، العمود) يجب أن يكون **صفراً أو أكبر**. */
    val NON_NEGATIVE_RULES: List<NumericRule> =
        listOf(
            NumericRule("orders", "totalAmount"),
            NumericRule("orders", "taxAmount"),
            NumericRule("orders", "deliveryFee"),
            NumericRule("orders", "discountAmount"),
            NumericRule("orders", "cashPaid"),
            NumericRule("orders", "cardPaid"),
            NumericRule("orders", "qrPaid"),
            NumericRule("orders", "creditAmount"),
            NumericRule("order_items", "unitPrice"),
            NumericRule("order_items", "unitCostQirsh"),
            // المطبخ (المرحلة 3): رقم الدفعة صفر أو أكبر (صفر = ما اتبعتش). الأعمدة الاختيارية الفاضية (NULL) بتعدّي.
            NumericRule("order_items", "kitchenBatch"),
            NumericRule("held_invoice_items", "kitchenBatch"),
            NumericRule("products", "prepTimeSeconds"),
            NumericRule("orders", "prepSecondsOverride"),
            NumericRule("held_invoices", "prepSecondsOverride"),
            NumericRule("purchase_invoices", "totalAmount"),
            NumericRule("purchase_invoices", "paidAmount"),
            NumericRule("stock_items", "preferredQty"),
            NumericRule("purchase_items", "unitCostMilli"),
            NumericRule("purchase_items", "totalCost"),
            NumericRule("cash_transactions", "amount"),
            // لقطة الضريبة ونسب الضريبة: كلها صفر أو أكبر
            NumericRule("tax_rates", "rateValue"),
            NumericRule("order_items", "taxValue"),
            NumericRule("order_items", "taxNetAmount"),
            NumericRule("order_items", "taxAmount"),
            NumericRule("return_items", "taxValue"),
            NumericRule("return_items", "refundTaxAmount"),
            // خطة Aronium: لا مبلغ ولا نسبة ولا كمية سالبة في التسعير والدفع والولاء
            NumericRule("promotion_items", "effectValue"),
            NumericRule("promotion_items", "minQtyMilli"),
            NumericRule("promotion_items", "buyQtyMilli"),
            NumericRule("promotion_items", "getQtyMilli"),
            NumericRule("customer_discounts", "percentBasisPoints"),
            NumericRule("price_list_items", "unitPrice"),
            NumericRule("order_payments", "amount"),
            NumericRule("customer_payment_allocations", "amount"),
            NumericRule("loyalty_tiers", "minPoints"),
            NumericRule("loyalty_tiers", "earnMultiplierBasisPoints"),
            NumericRule("order_items", "originalUnitPrice"),
            NumericRule("order_items", "promotionDiscountAmount"),
            NumericRule("order_items", "customerDiscountAmount"),
        )

    internal fun matchOrFallback(
        raw: String?,
        allowed: Set<String>,
        fallback: String,
    ): String {
        val v = raw?.trim()?.uppercase().orEmpty()
        return allowed.firstOrNull { it.uppercase() == v } ?: fallback
    }
}

/** رموز نوع الأثر داخل لقطة العرض المحفوظة مع بند الفاتورة (`order_items.promotionRule`). */
object PromotionRuleKinds {
    const val PERCENT = "PERCENT"
    const val FIXED = "FIXED"
}
