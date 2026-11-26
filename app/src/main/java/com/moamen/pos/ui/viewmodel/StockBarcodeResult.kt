package com.moamen.pos.ui.viewmodel

/** نتيجة حفظ مادة أو تعيين باركودها. الواجهة تحوّلها لنص عبر strings.xml (لا نصوص عربية في الـViewModel). */
enum class StockBarcodeResult {
    SAVED,
    REMOVED,
    TAKEN,
    NO_PERMISSION,
    NOT_FOUND,
    ;

    val isSuccess: Boolean get() = this == SAVED || this == REMOVED
}
