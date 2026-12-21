package com.moamen.pos.domain.stock

import com.moamen.pos.util.AppSettings

/** إعداد باركود الميزان كما ضبطه المتجر (البادئات وخانات رمز المنتج ونوع القيمة)، مصحَّحاً إن خرجت القيم عن الحدود. */
internal fun AppSettings.scaleBarcodeConfig(): ScaleBarcodeConfig =
    ScaleBarcodeConfig.fromSettings(
        prefixFrom = scaleBarcodePrefixFrom,
        prefixTo = scaleBarcodePrefixTo,
        pluDigits = scaleBarcodePluDigits,
        carriesPrice = scaleBarcodeCarriesPrice,
    )
