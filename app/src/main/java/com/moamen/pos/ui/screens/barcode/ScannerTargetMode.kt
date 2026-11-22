package com.moamen.pos.ui.screens.barcode

import androidx.annotation.StringRes
import com.moamen.pos.R

/**
 * أنماط إطار الفحص البصري لتخصيص الحجم تلقائياً بحسب نوع الكود
 */
enum class ScannerTargetMode(
    @StringRes val titleRes: Int,
    @StringRes val hintRes: Int,
) {
    AUTO(R.string.barcode_mode_auto_title, R.string.barcode_mode_auto_hint),
    QR_CODE(R.string.barcode_mode_qr_title, R.string.barcode_mode_qr_hint),
    BARCODE(R.string.barcode_mode_barcode_title, R.string.barcode_mode_barcode_hint),
}
