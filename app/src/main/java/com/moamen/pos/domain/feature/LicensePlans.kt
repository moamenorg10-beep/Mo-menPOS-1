package com.moamen.pos.domain.feature

/**
 * يحوّل ما في مفتاح الترخيص إلى [LicensePlan]. المنطق هنا نقي (بلا Android) كي يُختبر وحده،
 * و`LicenseManager.planOf` يقرأ حالة الترخيص ويستدعيه.
 *
 * الرمز في المفتاح (الحقل الثالث من `DEVICE|EXPIRY|PLAN`):
 * - [BASIC_CODE]: الخطة الأساسية.
 * - أي رمز آخر، ومنه الرمز القديم `pro` الذي أصدره المولّد قبل وجود الخطط: المتقدمة، كي لا يخسر
 *   عميل فُعّل بمفتاح قديم أي وحدة.
 */
object LicensePlans {
    /** رمز الخطة الأساسية داخل المفتاح الموقَّع (يطابق ما يصدره `:keygen`). */
    const val BASIC_CODE = "basic"

    /** رمز الخطة المتقدمة داخل المفتاح الموقَّع (يطابق ما يصدره `:keygen`). */
    const val ADVANCED_CODE = "advanced"

    /** خطة مفتاح مدفوع سليم من رمزه [code] (الفراغ والحالة لا يؤثران). */
    fun fromCode(code: String?): LicensePlan = if (code?.trim()?.lowercase() == BASIC_CODE) LicensePlan.BASIC else LicensePlan.ADVANCED

    /**
     * خطة المتجر الآن.
     *
     * @param isTrial الفترة التجريبية سارية: كل الوحدات مفتوحة لمدة محدودة.
     * @param isPaid مفتاح مدفوع سليم وغير منتهٍ.
     * @param planCode رمز الخطة داخل المفتاح المدفوع.
     * أي حالة أخرى (منتهٍ أو غير مفعّل) تعطي الأساسية؛ التطبيق مقفول فيها أصلاً، والأساسية أكثرها تحفظاً
     * ولا تحذف بيانات أي وحدة (تبقى مقروءة).
     */
    fun resolve(
        isTrial: Boolean,
        isPaid: Boolean,
        planCode: String?,
    ): LicensePlan =
        when {
            isTrial -> LicensePlan.TRIAL
            isPaid -> fromCode(planCode)
            else -> LicensePlan.BASIC
        }
}
