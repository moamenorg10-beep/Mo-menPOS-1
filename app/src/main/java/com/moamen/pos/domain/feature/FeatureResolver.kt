package com.moamen.pos.domain.feature

/**
 * يحسب حالة وصول المتجر إلى وحدة من ثلاثة مصادر: مفتاح المتجر، اعتماديات الوحدة، وخطة الترخيص.
 * دالة نقية بلا Android ولا حالة، كي تُختبر مباشرة وتُستعمل من أي طبقة.
 *
 * @param registry السجل المرجعي.
 */
internal class FeatureResolver(
    private val registry: FeatureRegistry = FeatureRegistry.default,
) {
    /**
     * حالة الوحدة [id].
     *
     * @param plan خطة الترخيص الحالية.
     * @param isStoreEnabled مفتاح التفعيل الذي اختاره المتجر لكل وحدة (من الإعدادات).
     */
    fun access(
        id: FeatureId,
        plan: LicensePlan,
        isStoreEnabled: (FeatureId) -> Boolean,
    ): FeatureAccess {
        if (!isStoreEnabled(id)) return FeatureAccess.OFF
        val module = registry[id]
        val own = if (plan.includes(module.tier)) FeatureAccess.ON else FeatureAccess.READ_ONLY
        val weakestDependency =
            module.dependsOn.minOfOrNull { access(it, plan, isStoreEnabled) } ?: FeatureAccess.ON
        return minOf(own, weakestDependency)
    }

    /** true إذا كانت خطة الترخيص [plan] تشمل الوحدة [id] نفسها (دون النظر لمفاتيح المتجر والاعتماديات). */
    fun isIncludedInPlan(
        id: FeatureId,
        plan: LicensePlan,
    ): Boolean = plan.includes(registry[id].tier)

    /** true إذا كانت الوحدة تعمل بالكامل (إنشاء وتعديل وعرض). */
    fun isOn(
        id: FeatureId,
        plan: LicensePlan,
        isStoreEnabled: (FeatureId) -> Boolean,
    ): Boolean = access(id, plan, isStoreEnabled) == FeatureAccess.ON

    /** true إذا كانت بيانات الوحدة تُعرض (كاملة أو للقراءة فقط). */
    fun isVisible(
        id: FeatureId,
        plan: LicensePlan,
        isStoreEnabled: (FeatureId) -> Boolean,
    ): Boolean = access(id, plan, isStoreEnabled) != FeatureAccess.OFF
}
