package com.moamen.pos.util

import com.moamen.pos.data.model.Product

/** ملصق باركود المنتج كمستند صورة: الاسم والسعر كبار، والباركود نفسه مرسوم Code128 (مش رقم نصي بس). */
internal object BarcodeLabelDocument {
    fun build(
        product: Product,
        storeName: String,
        currencySymbol: String,
        /** اسم فئة المنتج للعرض (المنتج يحمل معرّف الفئة فقط)؛ فارغ = لا يُطبع القسم. */
        categoryName: String = "",
    ): PrintDocument =
        printDocument {
            rule(RuleKind.DOUBLE)
            center(storeName, bold = true)
            center(product.name, DocSize.XLARGE, bold = true)
            val categoryPart = if (categoryName.isNotBlank()) "القسم: $categoryName | " else ""
            center("${categoryPart}الوحدة: ${product.unit}", bold = true)
            rule(RuleKind.THIN)
            center("السعر: ${PrintDocuments.money(product.price, currencySymbol)}", DocSize.XLARGE, bold = true)
            if (product.wholesalePrice > 0L) {
                center("سعر الجملة: ${PrintDocuments.money(product.wholesalePrice, currencySymbol)}", bold = true)
            }
            rule(RuleKind.THIN)
            val code = product.barcode.orEmpty()
            if (code.isNotBlank()) {
                if (Code128.isEncodable(code)) {
                    barcode(code)
                } else {
                    // رقم فيه حروف غير ASCII: ما ينفعش Code128، فبيتطبع كنص
                    center("رقم الباركود: $code", bold = true)
                }
            }
            rule(RuleKind.DOUBLE)
        }
}
