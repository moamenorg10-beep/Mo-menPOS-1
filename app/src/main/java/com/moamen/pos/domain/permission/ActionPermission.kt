package com.moamen.pos.domain.permission

/** مجموعة العرض في شاشة المستخدمين. الترتيب هو ترتيب ظهور المجموعات. */
enum class ActionGroup {
    DISCOUNTS,
    INVOICES,
    STOCK,
    MONEY,
    REPORTS,
}

/**
 * كتالوج صلاحيات العمليات (خطة سد فجوات Aronium، المرحلة 2). كل صلاحية مفتاح نصي ثابت [key] يُخزَّن في
 * `users.actionPermissions` (مفتاح غائب = غير ممنوحة)، فإضافة صلاحية لاحقاً لا تغيّر المخطط.
 *
 * هذه الصلاحيات تُضاف فوق صلاحيات الوحدات (`Permission` في `PermissionGate`) ولا تحل محلها: من لا يملك صلاحية
 * الوحدة لا تفتح له صلاحية العملية شيئاً. **لا تُغيَّر المفاتيح بعد اعتمادها** (هي ما يحفظه النسخ الاحتياطي والمزامنة).
 */
enum class ActionPermission(
    val key: String,
    val group: ActionGroup,
) {
    /** تطبيق خصم يدوي على صنف أو فاتورة. */
    DISCOUNT_APPLY("discount.apply", ActionGroup.DISCOUNTS),

    /** تجاوز الحد الأقصى للخصم (إعداد `discountLimitPercent`). */
    DISCOUNT_LIMIT_OVERRIDE("discount.limit", ActionGroup.DISCOUNTS),

    /** إلغاء فاتورة (منفصلة عن صلاحية المرتجعات). */
    INVOICE_CANCEL("invoice.cancel", ActionGroup.INVOICES),

    /** تعديل فاتورة مدفوعة. */
    INVOICE_EDIT("invoice.edit", ActionGroup.INVOICES),

    /** استرجاع مبيعات. */
    SALE_RETURN("sale.return", ActionGroup.INVOICES),

    /** تعديل سعر الصنف وقت البيع (يُفعَّل مساره في المرحلة 3). */
    PRICE_OVERRIDE("price.override", ActionGroup.INVOICES),

    /** إعفاء فاتورة من الضريبة. */
    TAX_EXEMPT("tax.exempt", ActionGroup.INVOICES),

    /** بيع صنف رصيده لا يكفي. */
    SELL_OUT_OF_STOCK("stock.sell_out", ActionGroup.STOCK),

    /** تعديل المخزون يدوياً (جرد، هالك، إعادة تخزين). */
    STOCK_ADJUST("stock.adjust", ActionGroup.STOCK),

    /** حركة نقدية داخل أو خارج الصندوق. */
    CASH_MOVEMENT("cash.movement", ActionGroup.MONEY),

    /** عرض التكلفة والربح في المخزن والتقارير. */
    COST_VIEW("cost.view", ActionGroup.REPORTS),

    /** تصدير التقارير والبيانات. */
    REPORTS_EXPORT("reports.export", ActionGroup.REPORTS),
    ;

    companion object {
        private val byKey: Map<String, ActionPermission> = entries.associateBy { it.key }

        /** الصلاحية صاحبة المفتاح، أو null لمفتاح غير معروف (نسخة أحدث من التطبيق مثلاً). */
        fun fromKey(key: String): ActionPermission? = byKey[key.trim()]
    }
}
