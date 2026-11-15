package com.moamen.pos.data

import com.moamen.pos.data.model.Product
import com.moamen.pos.data.model.Recipe
import com.moamen.pos.data.model.StockItem

data class ProductStockViolation(
    val productId: Long,
    val rule: String,
    val messageArabic: String,
)

/**
 * مدقق سلامة ربط المنتجات بالمخزون (D2 / WP-D).
 *
 * القواعد:
 * - SIMPLE و BATCH: stockItemId مطلوب وموجود، ونمط تتبع صنف المخزون يطابق نمط تتبع المنتج، وبلا وصفات تصنيع.
 * - RECIPE: stockItemId يجب أن يكون null، ويتطلب وصفة تصنيع واحدة على الأقل.
 * - SERVICE: stockItemId يجب أن يكون null، وبلا وصفات تصنيع.
 */
object ProductStockLinkValidator {
    const val RULE_STOCK_ITEM_REQUIRED = "STOCK_ITEM_REQUIRED"
    const val RULE_STOCK_ITEM_NOT_FOUND = "STOCK_ITEM_NOT_FOUND"
    const val RULE_TRACKING_MODE_MISMATCH = "TRACKING_MODE_MISMATCH"
    const val RULE_RECIPES_NOT_ALLOWED = "RECIPES_NOT_ALLOWED"
    const val RULE_STOCK_ITEM_NOT_ALLOWED = "STOCK_ITEM_NOT_ALLOWED"
    const val RULE_RECIPE_REQUIRED = "RECIPE_REQUIRED"
    const val RULE_UNKNOWN_TRACKING_MODE = "UNKNOWN_TRACKING_MODE"

    fun validate(
        product: Product,
        stockItem: StockItem?,
        recipes: List<Recipe> = emptyList(),
    ): List<ProductStockViolation> {
        val violations = mutableListOf<ProductStockViolation>()

        when (product.trackingMode) {
            "SIMPLE", "BATCH" -> {
                // 1. stockItemId مطلوب
                if (product.stockItemId == null) {
                    violations.add(
                        ProductStockViolation(
                            productId = product.id,
                            rule = RULE_STOCK_ITEM_REQUIRED,
                            messageArabic = "المنتج بنمط تتبع ${product.trackingMode} يتطلب تحديد صنف مخزون مرتبط.",
                        ),
                    )
                } else if (stockItem == null) {
                    // 2. صنف المخزون يجب أن يكون موجوداً
                    violations.add(
                        ProductStockViolation(
                            productId = product.id,
                            rule = RULE_STOCK_ITEM_NOT_FOUND,
                            messageArabic = "صنف المخزون المرتبط بالمنتج غير موجود.",
                        ),
                    )
                } else if (stockItem.trackingMode != product.trackingMode) {
                    // 3. StockItem.trackingMode يساوي Product.trackingMode
                    violations.add(
                        ProductStockViolation(
                            productId = product.id,
                            rule = RULE_TRACKING_MODE_MISMATCH,
                            messageArabic = "نمط تتبع المنتج (${product.trackingMode}) لا يطابق نمط تتبع صنف المخزون المرتبط (${stockItem.trackingMode}).",
                        ),
                    )
                }

                // 4. لا وصفات
                if (recipes.isNotEmpty()) {
                    violations.add(
                        ProductStockViolation(
                            productId = product.id,
                            rule = RULE_RECIPES_NOT_ALLOWED,
                            messageArabic = "المنتج بنمط تتبع ${product.trackingMode} لا يمكن أن يحتوي على وصفات تصنيع.",
                        ),
                    )
                }
            }

            "RECIPE" -> {
                // 1. stockItemId يجب أن يكون null
                if (product.stockItemId != null) {
                    violations.add(
                        ProductStockViolation(
                            productId = product.id,
                            rule = RULE_STOCK_ITEM_NOT_ALLOWED,
                            messageArabic = "المنتج بنمط تتبع RECIPE لا يمكن ربطه بصنف مخزون مباشر (يجب أن يكون خاليًا).",
                        ),
                    )
                }

                // 2. وصفة واحدة على الأقل
                if (recipes.isEmpty()) {
                    violations.add(
                        ProductStockViolation(
                            productId = product.id,
                            rule = RULE_RECIPE_REQUIRED,
                            messageArabic = "المنتج بنمط تتبع RECIPE يتطلب وصفة تصنيع واحدة على الأقل.",
                        ),
                    )
                }
            }

            "SERVICE" -> {
                // 1. stockItemId يجب أن يكون null
                if (product.stockItemId != null) {
                    violations.add(
                        ProductStockViolation(
                            productId = product.id,
                            rule = RULE_STOCK_ITEM_NOT_ALLOWED,
                            messageArabic = "المنتج بنمط تتبع SERVICE لا يمكن ربطه بصنف مخزون مباشر.",
                        ),
                    )
                }

                // 2. لا وصفات
                if (recipes.isNotEmpty()) {
                    violations.add(
                        ProductStockViolation(
                            productId = product.id,
                            rule = RULE_RECIPES_NOT_ALLOWED,
                            messageArabic = "المنتج بنمط تتبع SERVICE لا يمكن أن يحتوي على وصفات تصنيع.",
                        ),
                    )
                }
            }

            else -> {
                violations.add(
                    ProductStockViolation(
                        productId = product.id,
                        rule = RULE_UNKNOWN_TRACKING_MODE,
                        messageArabic = "نمط تتبع المنتج غير معروف: ${product.trackingMode}.",
                    ),
                )
            }
        }

        return violations
    }

    fun validateAll(
        products: List<Product>,
        stockItemMap: Map<Long, StockItem>,
        recipesByProduct: Map<Long, List<Recipe>>,
    ): List<ProductStockViolation> =
        products.flatMap { product ->
            val stockItem = product.stockItemId?.let { stockItemMap[it] }
            val recipes = recipesByProduct[product.id].orEmpty()
            validate(product, stockItem, recipes)
        }
}
