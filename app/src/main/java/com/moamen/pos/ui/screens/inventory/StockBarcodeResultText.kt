package com.moamen.pos.ui.screens.inventory

import androidx.annotation.StringRes
import com.moamen.pos.R
import com.moamen.pos.ui.viewmodel.StockBarcodeResult

/** نص الرسالة المناسب لنتيجة حفظ مادة أو باركودها. */
@StringRes
fun StockBarcodeResult.messageRes(): Int =
    when (this) {
        StockBarcodeResult.SAVED -> R.string.stock_barcode_saved
        StockBarcodeResult.REMOVED -> R.string.stock_barcode_removed
        StockBarcodeResult.TAKEN -> R.string.stock_barcode_taken
        StockBarcodeResult.NO_PERMISSION -> R.string.stock_barcode_no_permission
        StockBarcodeResult.NOT_FOUND -> R.string.stock_barcode_not_found
    }
