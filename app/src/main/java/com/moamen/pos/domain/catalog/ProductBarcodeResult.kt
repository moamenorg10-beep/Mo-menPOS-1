package com.moamen.pos.domain.catalog

/** نتيجة إضافة باركود إضافي لمنتج. */
enum class AddBarcodeResult {
    /** أُضيف. */
    ADDED,

    /** الباركود فارغ بعد التنظيف. */
    EMPTY,

    /** مستعمل في منتج أو متغير أو وحدة أو مادة أو باركود إضافي آخر (أو هو الباركود الأساسي للمنتج نفسه). */
    TAKEN,

    /** المنتج غير موجود. */
    PRODUCT_MISSING,
}
