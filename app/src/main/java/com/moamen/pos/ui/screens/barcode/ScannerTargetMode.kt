package com.moamen.pos.ui.screens.barcode

/**
 * أنماط إطار الفحص البصري لتخصيص الحجم تلقائياً بحسب نوع الكود
 */
enum class ScannerTargetMode(
    val title: String,
    val hint: String,
) {
    AUTO("شامل", "وجّه الكاميرا نحو الباركود أو رمز QR"),
    QR_CODE("رمز QR", "ضع رمز QR داخل الإطار المربع"),
    BARCODE("باركود", "ضع باركود الصنف داخل الإطار العريض"),
}
