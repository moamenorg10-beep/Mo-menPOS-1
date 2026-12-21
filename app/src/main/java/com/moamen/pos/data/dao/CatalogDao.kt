package com.moamen.pos.data.dao

import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.moamen.pos.data.Barcodes
import com.moamen.pos.data.CategoryNames
import com.moamen.pos.data.model.AuditAction
import com.moamen.pos.data.model.AuditEntity
import com.moamen.pos.data.model.Category
import com.moamen.pos.data.model.Product
import com.moamen.pos.data.model.ProductAddon
import com.moamen.pos.data.model.Recipe
import com.moamen.pos.data.model.RecipeDetail
import com.moamen.pos.data.model.RemovalOutcome
import com.moamen.pos.data.model.StockItem
import com.moamen.pos.domain.catalog.CategoryNode
import com.moamen.pos.domain.catalog.CategoryTree
import com.moamen.pos.domain.catalog.ParentCheck
import kotlinx.coroutines.flow.Flow

/** المنتجات والفئات والإضافات. جزء من PosDao (خطة التقسيم، المرحلة 3.1). */
interface CatalogDao :
    RecipeDao,
    StockDao,
    BarcodeDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertProductNew(product: Product): Long

    @Transaction
    suspend fun createProductWithStock(
        product: Product,
        stockItem: StockItem?,
        openingQty: Long,
        recipeLines: List<Pair<Long, Long>>,
        batchNumber: String = "",
        expiryDate: String = "",
        /** اسم الفئة (اختياري): إن وُجد يُحَلّ إلى معرّف الفئة (وتُنشأ إن لم توجد) ويحلّ محل product.categoryId. */
        categoryName: String = "",
    ): Long {
        // الباركود: "" يصير NULL، ومستعمل (منتج/متغير/وحدة) يُرفض بـ -1 قبل أي كتابة
        val cleanProduct = product.copy(barcode = Barcodes.normalize(product.barcode))
        if (isBarcodeTaken(cleanProduct.barcode)) return -1L
        val stockItemId =
            when (product.trackingMode) {
                "SIMPLE", "BATCH" -> {
                    // المنتج البسيط ومادته نفس الصنف: تأخذ المادة باركود المنتج (مفحوص أعلاه أنه غير مستعمل)
                    createStockItemWithOpening(
                        requireNotNull(stockItem).copy(
                            itemType = "RESALE",
                            trackingMode = product.trackingMode,
                            barcode = cleanProduct.barcode,
                        ),
                        openingQty,
                        batchNumber,
                        expiryDate,
                    )
                }

                else -> {
                    null
                }
            }
        val resolvedCategoryId =
            if (categoryName.isNotBlank()) {
                ensureCategoryId(categoryName, product.trackingMode)
            } else {
                product.categoryId
            }
        val productId = insertProductNew(cleanProduct.copy(id = 0L, stockItemId = stockItemId, categoryId = resolvedCategoryId))
        if (product.trackingMode == "RECIPE") {
            recipeLines.forEach { (itemId, qty) ->
                insertRecipeNew(Recipe(productId = productId, stockItemId = itemId, quantityRequired = qty))
            }
        }
        return productId
    }

    @Transaction
    suspend fun reconcileProductStock(
        productId: Long,
        actualQty: Long,
    ): Boolean {
        val itemId = getProductById(productId)?.stockItemId ?: return false
        return reconcileStock(itemId, actualQty)
    }

    @Transaction
    suspend fun adjustProductStock(
        productId: Long,
        delta: Long,
    ): Boolean {
        val itemId = getProductById(productId)?.stockItemId ?: return false
        if (delta == 0L) return getStockItemById(itemId) != null
        return if (delta > 0L) {
            stockIn(itemId, delta, null, "ADJUSTMENT", "MANUAL", 0L)
        } else {
            stockOut(itemId, -delta, "ADJUSTMENT", "MANUAL", 0L, allowNegative = false)
        }
    }

    // --- Products ---

    /** المنتجات الفعّالة فقط (شبكة البيع والقوائم). الموقوف والمحذوف منطقياً مستثنى (المرحلة 5-ج). */
    @Query("SELECT * FROM products WHERE isActive = 1 AND deletedAt IS NULL ORDER BY name ASC")
    fun getAllProducts(): Flow<List<Product>>

    /** **كل** الصفوف بما فيها الموقوف (النسخ الاحتياطي والبحث بالمعرّف في تاريخ الطلبات). لا تُفلتر. */
    @Query("SELECT * FROM products ORDER BY name ASC")
    suspend fun getAllProductsSync(): List<Product>

    @Query("UPDATE products SET isActive = :active, deletedAt = :deletedAt WHERE id = :id")
    suspend fun setProductState(
        id: Long,
        active: Boolean,
        deletedAt: Long?,
    )

    // --- Categories ---

    /** الفئات غير المحذوفة منطقياً (المرحلة 5-د). */
    @Query("SELECT * FROM categories WHERE deletedAt IS NULL ORDER BY sortOrder ASC, name ASC")
    fun getAllCategories(): Flow<List<Category>>

    /** الفئات الحيّة (بلا المحذوفة منطقياً بالدمج). */
    @Query("SELECT * FROM categories WHERE deletedAt IS NULL ORDER BY sortOrder ASC, name ASC")
    suspend fun getAllCategoriesSync(): List<Category>

    /** كل صفوف الفئات بما فيها المحذوفة منطقياً (للمزامنة لاحقاً). */
    @Query("SELECT * FROM categories ORDER BY id ASC")
    suspend fun getAllCategoriesIncludingDeletedSync(): List<Category>

    // لا REPLACE على الفئات: الاستبدال يحذف الصف القديم فيتغير id وتنقطع روابط المنتجات (FK RESTRICT).
    // الإدراج الذي يحترم الاسم الفريد يمر عبر saveCategoryByName / ensureCategoryId.
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCategory(category: Category): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCategories(categories: List<Category>): List<Long>

    @Update
    suspend fun updateCategory(category: Category)

    @Query("DELETE FROM categories WHERE id = :id")
    suspend fun deleteCategory(id: Long)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCategoryIfAbsent(category: Category): Long

    @Query("SELECT * FROM categories WHERE id = :id LIMIT 1")
    suspend fun getCategoryById(id: Long): Category?

    /**
     * البحث بالاسم؛ المقارنة غير حساسة للحالة (collation NOCASE على العمود).
     * على المستدعي تمرير الاسم بعد [CategoryNames.clean].
     */
    @Query("SELECT * FROM categories WHERE name = :cleanName LIMIT 1")
    suspend fun getCategoryByName(cleanName: String): Category?

    @Query("SELECT COUNT(*) FROM products WHERE categoryId = :categoryId")
    suspend fun countProductsInCategory(categoryId: Long): Int

    @Query("UPDATE products SET categoryId = :toId WHERE categoryId = :fromId")
    suspend fun moveProductsToCategory(
        fromId: Long,
        toId: Long?,
    ): Int

    /**
     * يرجع معرّف الفئة بالاسم، وينشئها إن لم توجد. الاسم الفارغ = بلا فئة (null).
     * يُستدعى من داخل معاملة (المنتج الجديد، الاستيراد، الاستعادة القديمة).
     */
    @Transaction
    suspend fun ensureCategoryId(
        rawName: String,
        defaultTrackingMode: String = "SIMPLE",
    ): Long? {
        val name = CategoryNames.clean(rawName)
        if (name.isEmpty()) return null
        getCategoryByName(name)?.let { return it.id }
        val newId = insertCategoryIfAbsent(Category(name = name, defaultTrackingMode = defaultTrackingMode))
        return if (newId > 0L) newId else getCategoryByName(name)?.id
    }

    /**
     * إضافة فئة بالاسم أو تحديث إعداداتها إن كانت موجودة (بدل REPLACE القديم الذي كان يغيّر id الفئة).
     * يرجع معرّف الفئة (الجديد أو الموجود).
     */
    @Transaction
    suspend fun saveCategoryByName(category: Category): Long {
        val name = CategoryNames.clean(category.name)
        val existing = getCategoryByName(name)
        if (existing != null) {
            updateCategory(
                existing.copy(
                    defaultTrackingMode = category.defaultTrackingMode,
                    allowDecimalQty = category.allowDecimalQty,
                    hasAddons = category.hasAddons,
                ),
            )
            return existing.id
        }
        return insertCategoryIfAbsent(category.copy(id = 0L, name = name))
    }

    /**
     * إعادة تسمية فئة. المنتجات مرتبطة بالمعرّف فتتبع الاسم الجديد تلقائياً.
     * إن وُجدت فئة أخرى بنفس الاسم المنظَّف (من فرعين مثلاً) تُدمجان: تبقى الأقدم (الأصغر id)،
     * وتُنقل منتجات الأخرى إليها ثم تُحذف المكررة **منطقياً** (deletedAt) ليصل خبر الدمج للمزامنة؛
     * يُغيَّر اسم صفها بلاحقة `~محذوفة-uuid` كي لا تصطدم بفهرس الاسم الفريد.
     * يرجع عدد المنتجات الواقعة بعد العملية تحت الفئة الباقية، أو 0 إن لم توجد الفئة.
     */
    @Transaction
    suspend fun renameCategoryTransaction(
        categoryId: Long,
        newRawName: String,
    ): Int {
        val name = CategoryNames.clean(newRawName)
        val current = getCategoryById(categoryId) ?: return 0
        val clash = getCategoryByName(name)
        if (clash == null || clash.id == current.id) {
            updateCategory(current.copy(name = name))
            return countProductsInCategory(current.id)
        }
        val keep = if (clash.id < current.id) clash else current
        val drop = if (clash.id < current.id) current else clash
        moveProductsToCategory(drop.id, keep.id)
        // فروع المكررة تنتقل إلى الباقية؛ وأب الباقية إن كان هو المكررة يصير أب المكررة (أو جذراً)
        moveChildCategories(drop.id, keep.id)
        val keepParent =
            (if (keep.parentId == drop.id) drop.parentId else keep.parentId)?.takeIf { it != keep.id && it != drop.id }
        updateCategory(drop.copy(name = "${drop.name}~محذوفة-${drop.uuid.take(8)}", deletedAt = System.currentTimeMillis()))
        updateCategory(keep.copy(name = name, parentId = keepParent))
        return countProductsInCategory(keep.id)
    }

    /** يفصل منتجات الفئة (categoryId = NULL) ثم يحذفها. يرجع عدد المنتجات التي فُصلت. */
    @Transaction
    suspend fun deleteCategoryDetachingProducts(categoryId: Long): Int {
        // أبناؤها الفرعيون يصعدون إلى أبيها (أو يصيرون جذوراً) بدل أن يبقوا مشيرين إلى صف محذوف
        val parent = getCategoryById(categoryId)?.parentId?.takeIf { it != categoryId }
        moveChildCategories(categoryId, parent)
        val moved = moveProductsToCategory(categoryId, null)
        deleteCategory(categoryId)
        return moved
    }

    /** ينقل الفئات الفرعية لـ[fromId] إلى أب جديد ([toId] = null: جذور). */
    @Query("UPDATE categories SET parentId = :toId WHERE parentId = :fromId")
    suspend fun moveChildCategories(
        fromId: Long,
        toId: Long?,
    )

    /**
     * يجعل [parentId] أباً للفئة [categoryId] (null = جذر) بعد التحقق من الدورات والعمق
     * ([CategoryTree.checkParent]). يرجع [ParentCheck.OK] وقد حُفظ التغيير، وإلا لا يُكتب شيء.
     */
    @Transaction
    suspend fun setCategoryParent(
        categoryId: Long,
        parentId: Long?,
    ): ParentCheck {
        val live = getAllCategoriesSync()
        val current = live.firstOrNull { it.id == categoryId } ?: return ParentCheck.MISSING_PARENT
        val nodes = live.map { CategoryNode(it.id, it.parentId, it.name) }
        val verdict = CategoryTree.checkParent(nodes, categoryId, parentId)
        if (verdict == ParentCheck.OK && current.parentId != parentId) updateCategory(current.copy(parentId = parentId))
        return verdict
    }

    @Query("SELECT * FROM products WHERE categoryId = :categoryId AND isActive = 1 AND deletedAt IS NULL ORDER BY name ASC")
    fun getProductsByCategory(categoryId: Long): Flow<List<Product>>

    @Query("SELECT * FROM products WHERE id = :id")
    suspend fun getProductById(id: Long): Product?

    /** المنتج بباركوده الأساسي أو بأحد باركوداته الإضافية (`product_barcodes`)؛ الأساسي يتقدم عند الالتباس. */
    @Query(
        "SELECT * FROM products WHERE isActive = 1 AND deletedAt IS NULL AND (barcode = :barcode OR id IN " +
            "(SELECT productId FROM product_barcodes WHERE barcode = :barcode AND deletedAt IS NULL)) " +
            "ORDER BY (barcode = :barcode) DESC LIMIT 1",
    )
    suspend fun getProductByBarcode(barcode: String): Product?

    /** منتج بالميزان برمز PLU مطبَّع (بلا أصفار بادئة). */
    @Query("SELECT * FROM products WHERE scalePlu = :plu AND isActive = 1 AND deletedAt IS NULL ORDER BY id ASC LIMIT 1")
    suspend fun getProductByScalePlu(plu: String): Product?

    /** عدد المنتجات النشطة الأخرى التي تحمل رمز الميزان المطبَّع نفسه؛ أكبر من صفر = الرمز مستعمل. */
    @Query("SELECT COUNT(*) FROM products WHERE scalePlu = :plu AND id != :exceptProductId AND isActive = 1 AND deletedAt IS NULL")
    suspend fun countOtherProductsWithScalePlu(
        plu: String,
        exceptProductId: Long,
    ): Int

    /** المنتجات النشطة المرتبطة بمادة مخزن (حدّ 2 يكفي لمعرفة هل الربط وحيد أم ملتبس). للكاشير عند مسح باركود وحدة تحويل. */
    @Query("SELECT * FROM products WHERE stockItemId = :stockItemId AND isActive = 1 AND deletedAt IS NULL ORDER BY id ASC LIMIT 2")
    suspend fun getActiveProductsByStockItem(stockItemId: Long): List<Product>

    @Query(
        """
        SELECT p.* FROM products p 
        INNER JOIN stock_items s ON s.id = p.stockItemId 
        WHERE s.stockQuantity <= s.minStockAlert AND p.isActive = 1 AND p.deletedAt IS NULL
        ORDER BY s.stockQuantity ASC
    """,
    )
    fun getLowStockProducts(): Flow<List<Product>>

    // RESTORE ONLY
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun restoreProductRows(products: List<Product>): List<Long>

    @Update
    suspend fun updateProduct(product: Product)

    @Query("SELECT COUNT(*) FROM order_items WHERE productId = :id")
    suspend fun countOrderItemsForProduct(id: Long): Int

    @Query("SELECT COUNT(*) FROM return_items WHERE productId = :id")
    suspend fun countReturnItemsForProduct(id: Long): Int

    @Query("SELECT COUNT(*) FROM recipes WHERE productId = :id")
    suspend fun countRecipesForProduct(id: Long): Int

    @Query("SELECT COUNT(*) FROM held_invoice_items WHERE productId = :id")
    suspend fun countHeldInvoiceItemsForProduct(id: Long): Int

    @Query("DELETE FROM products WHERE id = :id")
    suspend fun deleteProductRow(id: Long): Int

    @Transaction
    suspend fun deleteProduct(id: Long): Boolean {
        if (countOrderItemsForProduct(id) > 0 ||
            countReturnItemsForProduct(id) > 0 ||
            countRecipesForProduct(id) > 0 ||
            countHeldInvoiceItemsForProduct(id) > 0
        ) {
            return false
        }

        val prod = getProductById(id)
        val deleted = deleteProductRow(id) == 1
        if (deleted && prod?.stockItemId != null) {
            val stockItem = getStockItemById(prod.stockItemId)
            if (stockItem?.itemType == "RESALE") {
                deleteStockItemIfUnused(prod.stockItemId)
            }
        }
        return deleted
    }

    /**
     * "حذف" منتج (المرحلة 5-ج): بلا أي ارتباط → حذف فعلي؛ له طلبات/مرتجعات/وصفات/فواتير معلّقة → إيقاف
     * (يُخفى من الشبكة والقوائم ويبقى في تاريخه). يُسجَّل في التدقيق.
     */
    @Transaction
    suspend fun removeOrDeactivateProduct(
        id: Long,
        userId: Long? = null,
    ): RemovalOutcome {
        val product = getProductById(id) ?: return RemovalOutcome.NOT_FOUND
        return if (deleteProduct(id)) {
            logAudit(AuditAction.DELETE, AuditEntity.PRODUCT, id, userId, before = product.name)
            RemovalOutcome.DELETED
        } else {
            setProductState(id, active = false, deletedAt = System.currentTimeMillis())
            logAudit(AuditAction.DEACTIVATE, AuditEntity.PRODUCT, id, userId, before = product.name, details = "له سجل طلبات/وصفات")
            RemovalOutcome.DEACTIVATED
        }
    }

    @Transaction
    suspend fun reactivateProduct(
        id: Long,
        userId: Long? = null,
    ): Boolean {
        val product = getProductById(id) ?: return false
        setProductState(id, active = true, deletedAt = null)
        logAudit(AuditAction.REACTIVATE, AuditEntity.PRODUCT, id, userId, after = product.name)
        return true
    }

    /** تعديل منتج مع تسجيل أي تغيير في السعر (سعر البيع أو الجملة) في سجل التدقيق. */
    @Transaction
    suspend fun updateProductAudited(
        product: Product,
        userId: Long? = null,
    ) {
        val old = getProductById(product.id)
        updateProduct(product)
        if (old != null) followProductBarcode(old, product)
        if (old != null && (old.price != product.price || old.wholesalePrice != product.wholesalePrice)) {
            logAudit(
                action = AuditAction.PRICE_CHANGE,
                entityType = AuditEntity.PRODUCT,
                entityId = product.id,
                userId = userId,
                before = "بيع ${old.price} / جملة ${old.wholesalePrice}",
                after = "بيع ${product.price} / جملة ${product.wholesalePrice}",
                details = product.name,
            )
        }
    }

    /**
     * المنتج ومادته المرتبطة نفس الصنف: إن تغيّر باركود المنتج وكانت المادة تحمل باركوده القديم (أو بلا باركود)
     * تلحق به. المادة التي لها باركود مختلف عمداً لا تُمسّ.
     */
    suspend fun followProductBarcode(
        old: Product,
        updated: Product,
    ) {
        val oldCode = Barcodes.normalize(old.barcode)
        val newCode = Barcodes.normalize(updated.barcode)
        val stock = updated.stockItemId?.takeIf { oldCode != newCode }?.let { getStockItemById(it) }
        val stockCode = Barcodes.normalize(stock?.barcode)
        val inSync = stockCode == null || stockCode == oldCode
        if (stock != null && inSync && !isBarcodeTaken(newCode, exceptProductId = updated.id, exceptStockItemId = stock.id)) {
            writeStockItemFromGateway(stock.copy(barcode = newCode))
        }
    }

    @Query("DELETE FROM products")
    suspend fun deleteAllProducts()

    // --- Product Addons ---
    @Query("SELECT * FROM product_addons ORDER BY name ASC")
    fun getAllProductAddons(): Flow<List<ProductAddon>>

    @Query("SELECT * FROM product_addons ORDER BY name ASC")
    suspend fun getAllProductAddonsSync(): List<ProductAddon>

    @Query("SELECT * FROM product_addons WHERE id = :id LIMIT 1")
    suspend fun getProductAddonById(id: Long): ProductAddon?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProductAddon(addon: ProductAddon): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProductAddons(addons: List<ProductAddon>): List<Long>

    @Update
    suspend fun updateProductAddon(addon: ProductAddon)

    @Query("DELETE FROM product_addons WHERE id = :id")
    suspend fun deleteProductAddon(id: Long)

    @Query("DELETE FROM product_addons")
    suspend fun deleteAllProductAddons()

    // --- Recipes (Bill of Materials) ---
    @Query(
        """
        SELECT 
            r.id AS recipeId,
            r.productId AS productId,
            r.stockItemId AS stockItemId,
            s.name AS itemName,
            s.unit AS unit,
            s.costPerUnitMilli AS costPerUnitMilli,
            r.quantityRequired AS quantityRequired,
            s.stockQuantity AS currentStock
        FROM recipes r
        INNER JOIN stock_items s ON r.stockItemId = s.id
        WHERE r.productId = :productId
    """,
    )
    fun getRecipeDetailsForProduct(productId: Long): Flow<List<RecipeDetail>>

    @Query("DELETE FROM recipes WHERE productId = :productId")
    suspend fun deleteRecipesForProduct(productId: Long)

    @Query("DELETE FROM categories")
    suspend fun deleteAllCategories()

    // RESTORE ONLY
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun restoreCategoryRows(rows: List<Category>): List<Long>
}
