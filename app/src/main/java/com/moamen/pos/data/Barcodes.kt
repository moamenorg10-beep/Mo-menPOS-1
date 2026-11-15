package com.moamen.pos.data

/**
 * تنظيف الباركود قبل الحفظ (المرحلة 3-ب).
 *
 * الأعمدة `products.barcode` و`product_variants.barcode` و`unit_conversions.barcode` تقبل NULL
 * وعليها فهرس فريد. SQLite يعدّ كل NULL قيمة مختلفة، أما النص الفارغ `""` فقيمة واحدة تتكرر
 * وتكسر القيد، لذلك يجب أن يمر كل باركود بهذه الدالة قبل أن يصل إلى القاعدة.
 */
object Barcodes {
    /** يحذف المسافات الطرفية، والنتيجة null إن كان المدخل null أو فارغاً. */
    fun normalize(raw: String?): String? = raw?.trim()?.takeIf { it.isNotEmpty() }
}
