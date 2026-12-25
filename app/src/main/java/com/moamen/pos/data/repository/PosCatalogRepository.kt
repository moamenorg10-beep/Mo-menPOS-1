package com.moamen.pos.data.repository

import androidx.room.RoomDatabase
import androidx.room.withTransaction
import com.moamen.pos.data.ZReportDetails
import com.moamen.pos.data.dao.PosDao
import com.moamen.pos.data.model.AuditAction
import com.moamen.pos.data.model.AuditEntity
import com.moamen.pos.data.model.Category
import com.moamen.pos.data.model.Product
import com.moamen.pos.data.model.ProductAddon
import com.moamen.pos.data.model.ProductAttribute
import com.moamen.pos.data.model.ProductAttributeValue
import com.moamen.pos.data.model.ProductBarcode
import com.moamen.pos.data.model.ProductVariant
import com.moamen.pos.data.model.ProductVariantDraft
import com.moamen.pos.data.model.ProductVariantView
import com.moamen.pos.data.model.ProductView
import com.moamen.pos.data.model.Recipe
import com.moamen.pos.data.model.RecipeDetail
import com.moamen.pos.data.model.RemovalOutcome
import com.moamen.pos.data.model.ReturnItem
import com.moamen.pos.data.model.Shift
import com.moamen.pos.data.model.StockItem
import com.moamen.pos.data.model.StockMovement
import com.moamen.pos.data.model.VariantRecipeDetail
import com.moamen.pos.data.model.WasteRow
import com.moamen.pos.domain.catalog.AddBarcodeResult
import com.moamen.pos.domain.catalog.ParentCheck
import kotlinx.coroutines.flow.Flow

/**
 * عمليات المخزون والأصناف والفئات والوصفات (مقتطعة من PosRepository دون تغيير سلوك).
 */
open class PosCatalogRepository(
    protected val dao: PosDao,
) {
    /** يضبطها AppContainer؛ بدونها (اختبارات بلا قاعدة) تُنفَّذ الكتلة مباشرة. */
    var database: RoomDatabase? = null

    suspend fun <T> inTransaction(block: suspend () -> T): T = database?.withTransaction { block() } ?: block()

    /** سبب الإعفاء الضريبي المسجَّل وقت البيع، أو فارغ. */
    suspend fun taxExemptReasonOf(orderId: Long): String =
        dao
            .getAuditLogForEntity(AuditEntity.ORDER, orderId)
            .firstOrNull { it.action == AuditAction.TAX_EXEMPT }
            ?.details
            .orEmpty()

    suspend fun loadZReportDetails(shift: Shift): ZReportDetails = dao.loadZReportDetails(shift)

    fun getProductsByCategory(categoryId: Long): Flow<List<Product>> = dao.getProductsByCategory(categoryId)

    fun getRecipeDetailsForProduct(productId: Long): Flow<List<RecipeDetail>> = dao.getRecipeDetailsForProduct(productId)

    suspend fun getReturnItemsSync(returnId: Long): List<ReturnItem> = dao.getReturnItemsForReturnSync(returnId)

    suspend fun getProductByBarcode(barcode: String): Product? = dao.getProductByBarcode(barcode)

    suspend fun getProductByScalePlu(plu: String): Product? = dao.getProductByScalePlu(plu)

    /** هل رمز الميزان المطبَّع [plu] مستعمل في منتج نشط غير [exceptProductId]؟ */
    suspend fun isScalePluTaken(
        plu: String,
        exceptProductId: Long = 0L,
    ): Boolean = dao.countOtherProductsWithScalePlu(plu, exceptProductId) > 0

    suspend fun getActiveProductsByStockItem(stockItemId: Long): List<Product> = dao.getActiveProductsByStockItem(stockItemId)

    // Ingredients / StockItems CRUD
    suspend fun getAllStockItemsSync(): List<StockItem> = dao.getAllIngredientsSync()

    suspend fun getStockItemById(id: Long): StockItem? = dao.getStockItemById(id)

    suspend fun updateStockItem(item: StockItem) = dao.writeStockItemFromGateway(item.copy(category = dao.canonicalStockCategory(item.category)))

    fun getStockCategories(): Flow<List<String>> = dao.getStockCategories()

    suspend fun createStockItemWithOpening(
        item: StockItem,
        openingQty: Long,
        batchNumber: String = "",
        expiryDate: String = "",
    ) = dao.createStockItemWithOpening(item, openingQty, batchNumber, expiryDate)

    suspend fun deleteIngredient(id: Long): Boolean = dao.deleteStockItemIfUnused(id)

    suspend fun forceDeleteIngredient(id: Long): Boolean = dao.forceDeleteIngredient(id)

    suspend fun receiveStockItem(
        id: Long,
        qty: Long,
        totalCost: Long,
        isCashPaid: Boolean = true,
    ): Boolean = dao.receiveStockItem(id, qty, totalCost, isCashPaid)

    suspend fun stockIn(
        id: Long,
        qty: Long,
        unitCost: Long?,
        type: String,
        refType: String,
        refId: Long,
        batchNumber: String = "",
        expiryDate: String = "",
    ): Boolean = dao.stockIn(id, qty, unitCost, type, refType, refId, batchNumber, expiryDate)

    suspend fun deleteStockItem(id: Long): Boolean = dao.deleteStockItemIfUnused(id)

    // Categories CRUD
    suspend fun getAllCategoriesSync(): List<Category> = dao.getAllCategoriesSync()

    suspend fun insertCategory(category: Category): Long = dao.insertCategory(category)

    suspend fun insertCategories(categories: List<Category>): List<Long> = dao.insertCategories(categories)

    suspend fun updateCategory(category: Category) = dao.updateCategory(category)

    /** إضافة فئة بالاسم أو تحديث إعداداتها إن وُجدت (لا يغيّر id الفئة الموجودة). */
    suspend fun saveCategoryByName(category: Category): Long = dao.saveCategoryByName(category)

    /** معرّف الفئة بالاسم وتُنشأ إن لم توجد؛ الاسم الفارغ يرجع null (بلا فئة). */
    suspend fun ensureCategoryId(
        rawName: String,
        defaultTrackingMode: String = "SIMPLE",
    ): Long? = dao.ensureCategoryId(rawName, defaultTrackingMode)

    /** إعادة تسمية الفئة بالمعرّف، مع دمجها بفئة موجودة بنفس الاسم المنظَّف. يرجع عدد منتجاتها بعد العملية. */
    suspend fun renameCategory(
        categoryId: Long,
        newName: String,
    ): Int = dao.renameCategoryTransaction(categoryId, newName)

    fun observeProductBarcodes(productId: Long): Flow<List<ProductBarcode>> = dao.observeProductBarcodes(productId)

    /** يضيف باركوداً إضافياً للمنتج بعد الفحص المركزي لتفرده؛ لا يُكتب شيء إن لم تكن النتيجة ADDED. */
    suspend fun addProductBarcode(
        productId: Long,
        barcode: String?,
    ): AddBarcodeResult = dao.addProductBarcode(productId, barcode)

    suspend fun deleteProductBarcode(id: Long) = dao.deleteProductBarcode(id)

    /** يضبط أب الفئة (null = جذر) بعد فحص الدورات والعمق؛ لا يكتب شيئاً إن لم تكن النتيجة OK. */
    suspend fun setCategoryParent(
        categoryId: Long,
        parentId: Long?,
    ): ParentCheck = dao.setCategoryParent(categoryId, parentId)

    /** يفصل منتجات الفئة ثم يحذفها. يرجع عدد المنتجات التي فُصلت. */
    suspend fun deleteCategoryDetachingProducts(categoryId: Long): Int = dao.deleteCategoryDetachingProducts(categoryId)

    // Product Addons CRUD
    val allProductAddons: Flow<List<ProductAddon>> = dao.getAllProductAddons()

    suspend fun getAllProductAddonsSync(): List<ProductAddon> = dao.getAllProductAddonsSync()

    suspend fun insertProductAddon(addon: ProductAddon): Long = dao.insertProductAddon(addon)

    suspend fun insertProductAddons(addons: List<ProductAddon>): List<Long> = dao.insertProductAddons(addons)

    suspend fun updateProductAddon(addon: ProductAddon) = dao.updateProductAddon(addon)

    suspend fun deleteProductAddon(id: Long) = dao.deleteProductAddon(id)

    // Products CRUD
    suspend fun getAllProductsSync(): List<Product> = dao.getAllProductsSync()

    suspend fun getProductById(id: Long): Product? = dao.getProductById(id)

    suspend fun getProductViewById(id: Long): ProductView? = dao.getProductViewById(id)

    suspend fun getAllProductViewsSync(): List<ProductView> = dao.getAllProductViewsSync()

    suspend fun createProductWithStock(
        product: Product,
        stockItem: StockItem?,
        openingQty: Long,
        recipeLines: List<Pair<Long, Long>>,
        batchNumber: String = "",
        expiryDate: String = "",
        categoryName: String = "",
    ) = dao.createProductWithStock(product, stockItem, openingQty, recipeLines, batchNumber, expiryDate, categoryName)

    suspend fun getProductAttributes(): List<ProductAttribute> = dao.getProductAttributes()

    suspend fun getProductAttributeValues(attributeId: Long): List<ProductAttributeValue> = dao.getProductAttributeValues(attributeId)

    suspend fun getProductVariants(productId: Long): List<ProductVariant> = dao.getProductVariants(productId)

    suspend fun getActiveProductVariantViews(productId: Long): List<ProductVariantView> = dao.getActiveProductVariantViews(productId)

    suspend fun getAllProductVariantViews(productId: Long): List<ProductVariantView> = dao.getAllProductVariantViews(productId)

    suspend fun getProductVariant(variantId: Long): ProductVariant? = dao.getProductVariant(variantId)

    suspend fun getProductVariantByBarcode(barcode: String): ProductVariant? = dao.getProductVariantByBarcode(barcode)

    suspend fun createProductVariantWithStock(
        productId: Long,
        name: String,
        combinationKey: String,
        barcode: String,
        price: Long?,
        wholesalePrice: Long?,
        stockItem: StockItem,
        openingQty: Long,
        attributeValueIds: List<Long>,
        batchNumber: String = "",
        expiryDate: String = "",
    ): Long =
        dao.createProductVariantWithStock(
            productId,
            name,
            combinationKey,
            barcode,
            price,
            wholesalePrice,
            stockItem,
            openingQty,
            attributeValueIds,
            batchNumber,
            expiryDate,
        )

    suspend fun createProductWithVariants(
        product: Product,
        attributes: List<Pair<String, List<String>>>,
        variants: List<ProductVariantDraft>,
        categoryName: String = "",
    ): Long = dao.createProductWithVariants(product, attributes, variants, categoryName)

    suspend fun setProductVariantActive(
        variantId: Long,
        isActive: Boolean,
    ): Boolean = dao.setProductVariantActive(variantId, isActive) > 0

    suspend fun getVariantRecipeDetails(variantId: Long): List<VariantRecipeDetail> = dao.getVariantRecipeDetailsSync(variantId)

    suspend fun saveRecipeVariant(
        productId: Long,
        variantId: Long,
        name: String,
        barcode: String,
        price: Long?,
        stockMode: String,
        linkedStockItemId: Long?,
        linkedStockItemQty: Long,
        recipeLines: List<Pair<Long, Long>>,
        wholesalePrice: Long? = null,
    ): Long =
        dao.saveRecipeVariant(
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

    suspend fun deleteRecipeVariantIfUnused(variantId: Long): Boolean = dao.deleteRecipeVariantIfUnused(variantId)

    suspend fun updateProduct(
        product: Product,
        userId: Long? = null,
    ) {
        val old = dao.getProductById(product.id) ?: return
        dao.updateProductAudited(
            product.copy(
                trackingMode = old.trackingMode,
                stockItemId = old.stockItemId,
                // هوية الصف وحالته لا تتغير بتعديل البيانات من الواجهة
                uuid = old.uuid,
                isActive = old.isActive,
                deletedAt = old.deletedAt,
            ),
            userId,
        )
    }

    suspend fun reconcileProductStock(
        productId: Long,
        actualQty: Long,
    ) = dao.reconcileProductStock(productId, actualQty)

    suspend fun adjustProductStock(
        productId: Long,
        delta: Long,
    ) = dao.adjustProductStock(productId, delta)

    suspend fun reconcileStock(
        itemId: Long,
        actualQty: Long,
        note: String = "",
        userId: Long? = null,
    ): Boolean = dao.reconcileStock(itemId, actualQty, "ADJUSTMENT", note, userId)

    suspend fun getMovementsForItem(itemId: Long): List<StockMovement> = dao.getMovementsForItem(itemId)

    suspend fun recordWaste(
        itemId: Long,
        qty: Long,
        note: String,
        userId: Long?,
    ): Boolean = dao.recordWaste(itemId, qty, note, userId)

    suspend fun getWasteRows(
        fromMs: Long,
        toMs: Long,
    ): List<WasteRow> = dao.getWasteRows(fromMs, toMs)

    suspend fun deleteProduct(id: Long): Boolean = dao.deleteProduct(id)

    suspend fun removeOrDeactivateProduct(
        id: Long,
        userId: Long? = null,
    ): RemovalOutcome = dao.removeOrDeactivateProduct(id, userId)

    suspend fun reactivateProduct(
        id: Long,
        userId: Long? = null,
    ): Boolean = dao.reactivateProduct(id, userId)

    // Recipes CRUD
    suspend fun getAllRecipesSync(): List<Recipe> = dao.getAllRecipesSync()

    suspend fun getRecipesForProductSync(productId: Long): List<Recipe> = dao.getRecipesForProductSync(productId)

    suspend fun insertRecipe(recipe: Recipe): Long = dao.insertRecipe(recipe)

    suspend fun deleteRecipe(id: Long) = dao.deleteRecipe(id)

    suspend fun deleteRecipesForProduct(productId: Long) = dao.deleteRecipesForProduct(productId)

    /** يسجّل في سجل التدقيق موافقة مدير (أو رفضها) على عملية. يُستدعى قبل منح الإذن، فلا إذن بلا أثر. */
    suspend fun logManagerOverride(
        requesterId: Long?,
        scope: Long?,
        approved: Boolean,
        details: String,
        afterText: String,
    ): Long =
        dao.logAudit(
            if (approved) AuditAction.MANAGER_OVERRIDE else AuditAction.MANAGER_OVERRIDE_DENIED,
            AuditEntity.OVERRIDE,
            scope,
            requesterId,
            after = afterText,
            details = details,
        )

    /** يسجّل تغيير صلاحيات العمليات لمستخدم: القيمتان المخزّنتان قبل وبعد (null = قالب الدور). */
    suspend fun logUserPermissionsChange(
        actorId: Long?,
        targetUserId: Long,
        before: String?,
        after: String?,
    ): Long =
        dao.logAudit(
            AuditAction.USER_PERMISSIONS_CHANGE,
            AuditEntity.USER,
            targetUserId,
            actorId,
            before = before.orEmpty(),
            after = after.orEmpty(),
        )

    // قراءة مباشرة من القاعدة (إغلاق الوردية وفحص تعديل الفواتير)
    suspend fun getSaleById(orderId: Long) = dao.getOrderById(orderId)

    suspend fun readAllOrders() = dao.getAllOrdersSync()

    suspend fun readAllReturns() = dao.getAllReturnTransactionsSync()

    suspend fun readAllExpenses() = dao.getAllExpensesSync()

    suspend fun readAllCash() = dao.getAllCashTransactionsSync()
}
