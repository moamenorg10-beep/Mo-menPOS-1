package com.moamen.pos.ui.viewmodel

import com.moamen.pos.data.model.Product
import com.moamen.pos.data.model.ProductVariantDraft
import com.moamen.pos.data.model.ProductVariantView
import com.moamen.pos.data.model.Recipe
import com.moamen.pos.data.model.VariantRecipeDetail
import com.moamen.pos.data.repository.PosRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * منطق المتغيرات والوصفات: متغيرات المنتج (كريب بانيه وغيره) بوصفة أو مخزون خاص، وإنشاء منتج بمتغيراته،
 * ووصفة المنتج (استبدال القائمة وإضافة مكوّن وحذفه).
 *
 * لا يعرف شيئاً عن الـViewModel: كل ما يحتاجه يصله عبر الـconstructor، ولا يحمل قيماً افتراضية
 * للمعاملات (القيم الافتراضية تبقى في الواجهة العامة لـ[PosViewModel]).
 *
 * @param recipesEnabled true إذا كانت وحدة الوصفات تعمل بالكامل؛ وإلا تُمنع عمليات كتابة الوصفة (لا حذف لبياناتها).
 * @param getProductById تقرأ المنتج من قاعدة البيانات بعد تعديل الوصفة.
 * @param loadProductCostAnalysis تحدّث حالة تحليل التكلفة في الـViewModel (الحالة نفسها تبقى هناك).
 * @param logFailure تسجّل فشل العملية دون تسريب تفاصيلها.
 * @param userMessage تحوّل الاستثناء إلى رسالة مناسبة للمستخدم.
 */
internal class VariantRecipeOperations(
    private val scope: CoroutineScope,
    private val repository: PosRepository,
    private val permissions: PermissionGate,
    private val recipesEnabled: () -> Boolean,
    private val getProductById: suspend (Long) -> Product?,
    private val loadProductCostAnalysis: (Product) -> Unit,
    private val logFailure: (Throwable) -> Unit,
    private val userMessage: (Throwable?, String) -> String,
) {
    fun loadProductVariantsForManagement(
        productId: Long,
        onLoaded: (List<ProductVariantView>) -> Unit,
    ) {
        scope.launch {
            val views =
                try {
                    repository.getAllProductVariantViews(productId)
                } catch (e: android.database.sqlite.SQLiteException) {
                    logFailure(e)
                    emptyList()
                }
            withContext(Dispatchers.Main) { onLoaded(views) }
        }
    }

    fun loadVariantRecipe(
        variantId: Long,
        onLoaded: (List<VariantRecipeDetail>) -> Unit,
    ) {
        scope.launch {
            val rows =
                try {
                    repository.getVariantRecipeDetails(variantId)
                } catch (e: android.database.sqlite.SQLiteException) {
                    logFailure(e)
                    emptyList()
                }
            withContext(Dispatchers.Main) { onLoaded(rows) }
        }
    }

    /**
     * يحفظ متغيراً يخصم من المخزون عبر وصفة المنتج أو وصفة خاصة به، مع صنف مرتبط اختياري (مثل الإضافة).
     * [variantId] = 0 للإضافة. الأسعار بالقروش والكميات بالميلي وحدة.
     */
    fun saveRecipeVariant(
        productId: Long,
        variantId: Long,
        name: String,
        barcode: String,
        price: Long?,
        stockMode: String,
        linkedStockItemId: Long?,
        linkedStockItemQty: Long,
        recipeLines: List<Pair<Long, Long>>,
        wholesalePrice: Long?,
        onResult: (Boolean, String) -> Unit,
    ) {
        if (!permissions.has(Permission.INVENTORY)) {
            onResult(false, PERMISSION_DENIED_MESSAGE)
            return
        }
        scope.launch {
            try {
                val id =
                    repository.saveRecipeVariant(
                        productId,
                        variantId,
                        name,
                        barcode,
                        price,
                        stockMode,
                        linkedStockItemId,
                        linkedStockItemQty,
                        recipeLines,
                        wholesalePrice,
                    )
                withContext(Dispatchers.Main) {
                    onResult(
                        id > 0L,
                        if (id > 0L) "تم حفظ المتغير." else "تعذر حفظ المتغير. تأكد أن الاسم غير مكرر وأن الباركود والكميات صحيحة.",
                    )
                }
            } catch (e: android.database.sqlite.SQLiteException) {
                logFailure(e)
                withContext(Dispatchers.Main) { onResult(false, userMessage(e, "تعذر حفظ المتغير.")) }
            }
        }
    }

    fun setProductVariantActive(
        variantId: Long,
        isActive: Boolean,
        onResult: (Boolean) -> Unit,
    ) {
        if (!permissions.has(Permission.INVENTORY)) {
            onResult(false)
            return
        }
        scope.launch {
            val ok =
                try {
                    repository.setProductVariantActive(variantId, isActive)
                } catch (e: android.database.sqlite.SQLiteException) {
                    logFailure(e)
                    false
                }
            withContext(Dispatchers.Main) { onResult(ok) }
        }
    }

    fun deleteRecipeVariant(
        variantId: Long,
        onResult: (Boolean, String) -> Unit,
    ) {
        if (!permissions.has(Permission.INVENTORY)) {
            onResult(false, PERMISSION_DENIED_MESSAGE)
            return
        }
        scope.launch {
            val ok =
                try {
                    repository.deleteRecipeVariantIfUnused(variantId)
                } catch (e: android.database.sqlite.SQLiteException) {
                    logFailure(e)
                    false
                }
            withContext(Dispatchers.Main) {
                onResult(ok, if (ok) "تم حذف المتغير." else "لا يمكن حذف متغير سبق بيعه أو معلّق في فاتورة. عطّله بدلاً من ذلك.")
            }
        }
    }

    fun addProductWithVariants(
        product: Product,
        attributes: List<Pair<String, List<String>>>,
        variants: List<ProductVariantDraft>,
        categoryName: String = "",
        onResult: (Boolean, String) -> Unit,
    ) {
        if (!permissions.has(Permission.INVENTORY)) {
            onResult(false, PERMISSION_DENIED_MESSAGE)
            return
        }
        scope.launch {
            try {
                if (repository.scalePluInUse(product.scalePlu)) {
                    withContext(Dispatchers.Main) { onResult(false, SCALE_PLU_TAKEN_ERROR) }
                    return@launch
                }
                val productId = repository.createProductWithVariants(product, attributes, variants, categoryName)
                withContext(Dispatchers.Main) {
                    onResult(
                        productId > 0L,
                        if (productId >
                            0L
                        ) {
                            "تم إنشاء المنتج ومتغيراته."
                        } else {
                            "تعذر إنشاء المنتج. راجع قيم المتغيرات والباركود."
                        },
                    )
                }
            } catch (e: android.database.sqlite.SQLiteException) {
                logFailure(e)
                withContext(Dispatchers.Main) {
                    onResult(false, userMessage(e, "تعذر إنشاء المنتج ومتغيراته."))
                }
            }
        }
    }

    fun updateProductRecipe(
        productId: Long,
        recipeIngredients: List<Pair<Long, Long>>,
    ) {
        if (!permissions.has(Permission.INVENTORY, Permission.RECIPES) || !recipesEnabled()) return
        scope.launch {
            repository.deleteRecipesForProduct(productId)
            for ((ingId, qty) in recipeIngredients) {
                repository.insertRecipe(
                    Recipe(
                        productId = productId,
                        stockItemId = ingId,
                        quantityRequired = qty,
                    ),
                )
            }
            val prod = getProductById(productId)
            if (prod != null) {
                loadProductCostAnalysis(prod)
            }
        }
    }

    fun addRecipeIngredient(
        productId: Long,
        stockItemId: Long,
        quantity: Long,
    ) {
        if (!permissions.has(Permission.INVENTORY, Permission.RECIPES) || !recipesEnabled()) return
        scope.launch {
            repository.insertRecipe(
                Recipe(
                    productId = productId,
                    stockItemId = stockItemId,
                    quantityRequired = quantity,
                ),
            )
            val prod = getProductById(productId)
            if (prod != null) {
                loadProductCostAnalysis(prod)
            }
        }
    }

    fun removeRecipeIngredient(
        productId: Long,
        stockItemId: Long,
    ) {
        if (!permissions.has(Permission.INVENTORY, Permission.RECIPES) || !recipesEnabled()) return
        scope.launch {
            val recipes = repository.getRecipeDetailsForProduct(productId).first()
            val target = recipes.find { it.stockItemId == stockItemId }
            if (target != null) {
                repository.deleteRecipe(target.recipeId)
            }
            val prod = getProductById(productId)
            if (prod != null) {
                loadProductCostAnalysis(prod)
            }
        }
    }
}
