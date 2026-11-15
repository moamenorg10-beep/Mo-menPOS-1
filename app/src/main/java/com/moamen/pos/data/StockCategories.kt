package com.moamen.pos.data

/**
 * تصنيف مواد المخزون (عمود `stock_items.category`، المرحلة 5-أ).
 * نص حر؛ الفارغ يعني «بدون تصنيف». مستقل عن جدول `categories` الخاص بمنتجات البيع.
 */
object StockCategories {
    /** تسمية واجهة فقط؛ القيمة المخزَّنة دائماً نص فارغ. */
    const val NONE_LABEL = "بدون تصنيف"

    /** تنظيف المدخل: قصّ الأطراف وطيّ المسافات، والأسماء المحجوزة (الكل / بدون تصنيف / بدون فئة) تصير فارغة. */
    fun clean(raw: String?): String {
        val c = CategoryNames.clean(raw ?: "")
        if (c.isEmpty()) return ""
        return if (isReserved(c)) "" else c
    }

    private fun isReserved(c: String): Boolean =
        c.equals(CategoryNames.ALL, ignoreCase = true) ||
            c.equals(NONE_LABEL, ignoreCase = true) ||
            c.equals(CategoryNames.NONE_LABEL, ignoreCase = true)

    /**
     * توحيد الحالة: إن وُجد تصنيف قائم يطابق المدخل بلا حساسية لحالة الأحرف يُعاد بتهجئته القائمة،
     * وإلا يُعاد المدخل منظَّفاً.
     */
    fun canonical(
        raw: String?,
        existing: Collection<String>,
    ): String {
        val clean = clean(raw)
        if (clean.isEmpty()) return ""
        val key = CategoryNames.key(clean)
        return existing.firstOrNull { it.isNotEmpty() && CategoryNames.key(it) == key } ?: clean
    }

    /** التسمية المعروضة للتصنيف (الفارغ → «بدون تصنيف»). */
    fun label(category: String): String = if (category.isBlank()) NONE_LABEL else category

    /** هل التصنيف المخزَّن يطابق تصنيفاً مطلوباً (بلا حساسية للحالة، والفارغ يطابق الفارغ). */
    fun matches(
        stored: String,
        wanted: String,
    ): Boolean = CategoryNames.key(clean(stored)) == CategoryNames.key(clean(wanted))
}
