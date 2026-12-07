package com.moamen.pos.domain.permission

import com.moamen.pos.data.model.UserRole

/**
 * قواعد صلاحيات العمليات الخالصة: التخزين النصي، قوالب الأدوار، ومن يملك ماذا. لا تعرف شيئاً عن الواجهة أو القاعدة.
 *
 * التخزين: `users.actionPermissions` نص مفاتيح مفصولة بفاصلة. **null = «اتبع قالب الدور»** (المستخدمون القدامى
 * ونسخ احتياطية بلا الحقل)، والنص الفارغ = لا صلاحية عملية مطلقاً، وأي مفتاح غير معروف يُتجاهل عند القراءة.
 */
object ActionPermissions {
    private const val SEPARATOR = ","

    val ALL: Set<ActionPermission> = ActionPermission.entries.toSet()

    /** تحليل النص المخزّن: null يبقى null (اتبع القالب)، وما عداه مجموعة مفاتيحه المعروفة. */
    fun parse(raw: String?): Set<ActionPermission>? {
        val parts = raw?.split(SEPARATOR) ?: return null
        return parts.mapNotNull { if (it.isBlank()) null else ActionPermission.fromKey(it) }.toSet()
    }

    /** النص المخزّن لمجموعة: بترتيب الكتالوج دائماً، فتتساوى المجموعتان المتساويتان نصاً (مهم للمزامنة والمقارنة). */
    fun serialize(permissions: Set<ActionPermission>): String {
        val ordered = ActionPermission.entries.filter { it in permissions }
        return ordered.joinToString(SEPARATOR) { it.key }
    }

    /**
     * قالب الدور: ما يملكه دور بلا تخصيص. يعكس ما كان كل دور يفعله قبل هذه المرحلة (انظر القوالب في شاشة المستخدمين):
     * المدير كل شيء، المشرف كل شيء عدا الإعفاء الضريبي (كان للمدير وحده)، الكاشير الخصم والإلغاء والاسترجاع والتعديل،
     * ومدير المخزون المخزون والتكلفة. بيع الرصيد غير الكافي وتجاوز حد الخصم لا يملكهما غير المدير والمشرف.
     */
    fun template(role: String): Set<ActionPermission> =
        when (role) {
            UserRole.ADMIN -> {
                ALL
            }

            UserRole.SUPERVISOR -> {
                ALL - ActionPermission.TAX_EXEMPT
            }

            UserRole.INVENTORY_MANAGER -> {
                setOf(ActionPermission.STOCK_ADJUST, ActionPermission.COST_VIEW)
            }

            else -> {
                setOf(
                    ActionPermission.DISCOUNT_APPLY,
                    ActionPermission.INVOICE_CANCEL,
                    ActionPermission.INVOICE_EDIT,
                    ActionPermission.SALE_RETURN,
                )
            }
        }

    /** ما يملكه المستخدم فعلاً: المدير كل شيء دائماً، وبلا تخصيص (null) قالب دوره، وإلا ما خُزّن له. */
    fun effective(
        role: String,
        stored: String?,
    ): Set<ActionPermission> =
        if (role == UserRole.ADMIN) {
            ALL
        } else {
            parse(stored) ?: template(role)
        }

    /**
     * السلوك قبل تفعيل النظام الجديد (المفتاح `enableActionPermissions` مطفأ): كل العمليات مسموحة لمن يملك صلاحية
     * وحدتها، عدا الإعفاء الضريبي الذي كان للمدير وحده منذ المرحلة 1. يبقي المتاجر القائمة كما هي حتى تُفعَّل.
     */
    fun legacyAllows(
        role: String,
        action: ActionPermission,
    ): Boolean = action != ActionPermission.TAX_EXEMPT || role == UserRole.ADMIN

    /** هل يملك المستخدم [action]؟ [enforced] = النظام الجديد مفعّل. المدير يملك الكل في الحالتين. */
    fun allows(
        role: String,
        stored: String?,
        action: ActionPermission,
        enforced: Boolean,
    ): Boolean =
        when {
            role == UserRole.ADMIN -> true
            enforced -> action in effective(role, stored)
            else -> legacyAllows(role, action)
        }

    /** الصلاحيات من [required] التي لا يملكها المستخدم (فارغة = مسموح بلا تجاوز). */
    fun missing(
        role: String,
        stored: String?,
        required: Set<ActionPermission>,
        enforced: Boolean,
    ): Set<ActionPermission> = required.filterTo(linkedSetOf()) { !allows(role, stored, it, enforced) }

    /**
     * هل يجوز لمن يملك [actor] أن يغيّر صلاحيات مستخدم من [existing] إلى [proposed]؟ لا يمنح أحد ما لا يملكه
     * (فلا يرقّي مشرف نفسه أو غيره إلى ما فوق صلاحيته). السحب مسموح دائماً. المدير يملك الكل فيجوز له أي تغيير.
     */
    fun isGrantAllowed(
        actor: Set<ActionPermission>,
        existing: Set<ActionPermission>,
        proposed: Set<ActionPermission>,
    ): Boolean = (proposed - existing).all { it in actor }
}
