package com.moamen.pos.ui.viewmodel

import com.moamen.pos.data.model.Product
import com.moamen.pos.data.model.ProductVariantView

data class ProductVariantSelection(
    val product: Product,
    val variants: List<ProductVariantView>,
)
