package com.moamen.pos.data

object CategoryNames {
    const val ALL = "الكل"

    /** تسمية واجهة فقط للخيار "بلا فئة"؛ القيمة المخزَّنة دائماً NULL في products.categoryId. */
    const val NONE_LABEL = "بدون فئة"

    /** اسم الفئة القديمة المُلغاة؛ يُستعمل فقط لتحويل البيانات القديمة (استعادة نسخة v<23 واستيراد CSV). */
    private const val LEGACY_GENERAL = "عام"

    private val WHITESPACE_RUN = Regex("\\s+")

    /**
     * تنظيف اسم الفئة قبل الحفظ والمقارنة: قصّ الأطراف وطيّ المسافات المتتالية إلى مسافة واحدة.
     * لا يغيّر حالة الأحرف عند التخزين (يبقى ما كتبه المستخدم)، والفرادة غير حساسة للحالة
     * عبر collation NOCASE على عمود categories.name.
     */
    fun clean(raw: String): String = raw.trim().replace(WHITESPACE_RUN, " ")

    /** مفتاح المقارنة بين اسمين: الاسم المنظَّف بأحرف صغيرة. */
    fun key(raw: String): String = clean(raw).lowercase(java.util.Locale.ROOT)

    /** يرفض اسماً فارغاً أو محجوزاً لفئة جديدة/معدَّلة. */
    fun isValidCategoryName(raw: String): Boolean {
        val n = clean(raw)
        return n.isNotEmpty() && !n.equals(ALL, ignoreCase = true) && !n.equals(NONE_LABEL, ignoreCase = true)
    }

    /** تحويل اسم الفئة القديمة إلى "" (بلا فئة). أي اسم آخر يُعاد مقصوصاً كما هو. */
    fun normalizeLegacy(raw: String): String = clean(raw).let { if (it == LEGACY_GENERAL) "" else it }
}
