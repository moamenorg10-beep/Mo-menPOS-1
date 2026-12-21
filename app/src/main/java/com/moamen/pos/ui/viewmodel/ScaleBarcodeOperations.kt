package com.moamen.pos.ui.viewmodel

import android.content.Context
import com.moamen.pos.R
import com.moamen.pos.data.model.Product
import com.moamen.pos.data.repository.PosRepository
import com.moamen.pos.domain.stock.ScaleBarcodeParser
import com.moamen.pos.domain.stock.ScaleParse
import com.moamen.pos.domain.stock.scaleBarcodeConfig
import com.moamen.pos.util.AppSettings
import com.moamen.pos.util.Qty
import com.moamen.pos.util.SoundHelper

/**
 * مسح ملصق الميزان (المرحلة 5د): يحلّل الباركود (بادئة + رمز المنتج + وزن أو سعر + رقم فحص)، ويبحث عن المنتج
 * برمز الميزان `products.scalePlu`، ويضيفه للسلة بكميته المحسوبة. التحليل نفسه دالة خالصة في [ScaleBarcodeParser].
 *
 * يُستدعى من [CartOperations.onBarcodeScanned] **بعد** فشل البحث بالباركود العادي (فالباركود المخزَّن يسبق الميزان)
 * وبعد تفعيل وحدة الميزان فقط.
 */
internal class ScaleBarcodeOperations(
    private val repository: PosRepository,
    private val context: Context,
    private val appSettings: () -> AppSettings,
    private val allowsDecimal: suspend (Product) -> Boolean,
    private val addScaled: (Product, Long) -> Unit,
) {
    /** true = الباركود ملصق ميزان (سليم أو تالف) وانتهت معالجته هنا، وfalse = ليس ملصق ميزان فيكمل المسح العادي. */
    suspend fun handle(
        barcode: String,
        onResult: (Boolean, String) -> Unit,
    ): Boolean =
        when (val parsed = ScaleBarcodeParser.parse(barcode, appSettings().scaleBarcodeConfig())) {
            ScaleParse.NotScale -> {
                false
            }

            ScaleParse.BadCheckDigit -> {
                fail(context.getString(R.string.cashier_scale_bad_check), onResult)
                true
            }

            is ScaleParse.Item -> {
                addItem(parsed, onResult)
                true
            }
        }

    private suspend fun addItem(
        item: ScaleParse.Item,
        onResult: (Boolean, String) -> Unit,
    ) {
        val product = repository.getProductByScalePlu(ScaleBarcodeParser.normalizePlu(item.plu))
        val qty = product?.let { ScaleBarcodeParser.quantityMilli(item, it.price) } ?: 0L
        val failure =
            when {
                product == null -> context.getString(R.string.cashier_scale_unknown_plu, item.plu)
                qty <= 0L -> context.getString(R.string.cashier_scale_zero_qty)
                isFractionalForWholeUnitProduct(product, qty) -> context.getString(R.string.cashier_scale_no_decimal, product.name)
                else -> null
            }
        if (failure != null || product == null) {
            fail(failure.orEmpty(), onResult)
            return
        }
        addScaled(product, qty)
        if (appSettings().enableSoundEffects && appSettings().enableBarcodeBeep) SoundHelper.playBarcodeBeep()
        onResult(true, context.getString(R.string.cashier_scale_added, product.name, Qty.format(qty)))
    }

    private suspend fun isFractionalForWholeUnitProduct(
        product: Product,
        qty: Long,
    ): Boolean = qty % WHOLE_UNIT_MILLI != 0L && !allowsDecimal(product)

    private fun fail(
        message: String,
        onResult: (Boolean, String) -> Unit,
    ) {
        if (appSettings().enableSoundEffects) SoundHelper.playErrorBeep()
        onResult(false, message)
    }

    private companion object {
        const val WHOLE_UNIT_MILLI = 1000L
    }
}

/** هل رمز الميزان [plu] (قبل التطبيع) مستعمل في منتج نشط آخر غير [exceptProductId]؟ الرمز الفارغ لا يتعارض مع شيء. */
internal suspend fun PosRepository.scalePluInUse(
    plu: String?,
    exceptProductId: Long = 0L,
): Boolean {
    val clean = plu?.takeIf { it.isNotBlank() }?.let(ScaleBarcodeParser::normalizePlu) ?: return false
    return isScalePluTaken(clean, exceptProductId)
}
