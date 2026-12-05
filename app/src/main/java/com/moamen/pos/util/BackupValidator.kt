package com.moamen.pos.util

import com.moamen.pos.util.BackupHelper.FORMAT_VERSION
import com.moamen.pos.util.BackupHelper.JSON_STOCK_ITEMS
import com.moamen.pos.util.BackupHelper.MIN_SUPPORTED_FORMAT_VERSION
import org.json.JSONObject

object BackupValidator {
    fun requireSupportedVersion(version: Int) {
        require(version in MIN_SUPPORTED_FORMAT_VERSION..FORMAT_VERSION) {
            "صيغة النسخة الاحتياطية غير مدعومة (v$version). المدعوم فقط v$FORMAT_VERSION."
        }
    }

    fun requireCompleteSections(root: JSONObject) {
        val requiredSections =
            listOf(
                JSON_STOCK_ITEMS,
                "products",
                "recipes",
                "orders",
                "orderItems",
                "orderItemIngredients",
                "expenses",
                "cashTransactions",
                "customers",
                "suppliers",
                "purchaseInvoices",
                "purchaseItems",
                "returnTransactions",
                "returnItems",
                "shifts",
                "users",
                "heldInvoices",
                "heldInvoiceItems",
                "productAddons",
                "stockMovements",
                "stockBatches",
                "categories",
                "productAttributes",
                "productAttributeValues",
                "productVariants",
                "variantAttributeValues",
                "variantRecipes",
                "purchaseReturnTransactions",
                "purchaseReturnItems",
                "auditLog",
            )
        val missingSections = requiredSections.filter { root.optJSONArray(it) == null }
        require(missingSections.isEmpty()) {
            "ملف النسخة الاحتياطية ناقص أو تالف. أقسام مفقودة: ${missingSections.joinToString()}"
        }
        requireTaxRatesWhenReferenced(root)
    }

    /** نسخة قديمة بلا قسم النسب مقبولة، لكن منتجاً يشير إلى نسبة مع غياب القسم يعني ملفاً تالفاً (وإلا تُمسح النسب بصمت). */
    private fun requireTaxRatesWhenReferenced(root: JSONObject) {
        if (root.optJSONArray("taxRates") != null) return
        val products = root.optJSONArray("products") ?: return
        val referenced =
            (0 until products.length()).any { i ->
                products.optJSONObject(i)?.let { it.has("taxRateId") && !it.isNull("taxRateId") } == true
            }
        require(!referenced) { "Corrupt backup: products reference tax rates but the taxRates section is missing." }
    }
}
