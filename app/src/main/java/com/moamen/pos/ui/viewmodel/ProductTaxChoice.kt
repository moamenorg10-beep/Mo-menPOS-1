package com.moamen.pos.ui.viewmodel

/** اختيار ضريبة المنتج من نموذجه: نسبة محددة (null = الافتراضية) وهل السعر المُدخل شامل الضريبة. */
data class ProductTaxChoice(
    val taxRateId: Long? = null,
    val priceIncludesTax: Boolean = false,
    val priceChangeAllowed: Boolean = false,
)
