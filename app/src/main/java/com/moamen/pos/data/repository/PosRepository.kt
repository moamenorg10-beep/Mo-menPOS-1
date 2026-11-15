package com.moamen.pos.data.repository

import com.moamen.pos.data.OrderPaymentSplit
import com.moamen.pos.data.RefundCalculator
import com.moamen.pos.data.ReportData
import com.moamen.pos.data.dao.PosDao
import com.moamen.pos.data.dao.ReconciliationDao
import com.moamen.pos.data.dao.ReportDao
import com.moamen.pos.data.model.AppResult
import com.moamen.pos.data.model.CartItem
import com.moamen.pos.data.model.CashTransaction
import com.moamen.pos.data.model.Category
import com.moamen.pos.data.model.Customer
import com.moamen.pos.data.model.CustomerPayment
import com.moamen.pos.data.model.DiscountType
import com.moamen.pos.data.model.Expense
import com.moamen.pos.data.model.HeldInvoice
import com.moamen.pos.data.model.HeldInvoiceItem
import com.moamen.pos.data.model.Ingredient
import com.moamen.pos.data.model.Order
import com.moamen.pos.data.model.OrderItem
import com.moamen.pos.data.model.OrderStatus
import com.moamen.pos.data.model.OrderType
import com.moamen.pos.data.model.PaymentMethod
import com.moamen.pos.data.model.Product
import com.moamen.pos.data.model.ProductAddon
import com.moamen.pos.data.model.ProductAttribute
import com.moamen.pos.data.model.ProductAttributeValue
import com.moamen.pos.data.model.ProductCostAnalysis
import com.moamen.pos.data.model.ProductVariant
import com.moamen.pos.data.model.ProductVariantDraft
import com.moamen.pos.data.model.ProductVariantView
import com.moamen.pos.data.model.ProductView
import com.moamen.pos.data.model.PurchaseInvoice
import com.moamen.pos.data.model.PurchaseItem
import com.moamen.pos.data.model.Recipe
import com.moamen.pos.data.model.RecipeDetail
import com.moamen.pos.data.model.RemovalOutcome
import com.moamen.pos.data.model.ReturnItem
import com.moamen.pos.data.model.ReturnTransaction
import com.moamen.pos.data.model.Shift
import com.moamen.pos.data.model.StockItem
import com.moamen.pos.data.model.StockMovement
import com.moamen.pos.data.model.Supplier
import com.moamen.pos.data.model.UnitConversion
import com.moamen.pos.data.model.User
import com.moamen.pos.data.model.VariantRecipeDetail
import com.moamen.pos.data.model.WasteRow
import com.moamen.pos.data.model.appResultOf
import com.moamen.pos.util.BackupHelper
import com.moamen.pos.util.Money
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class PosRepository(
    private val dao: PosDao,
) {
    /** استعلامات التقارير (قراءة فقط) لصفحة الاستعلامات: يبني منها كل صف جدوله (ReportCatalog). */
    val reports: ReportDao get() = dao

    /** مطابقة أرصدة العملاء والموردين مع دفتر الحركات (قراءة فقط): يعتمد عليها «تقرير مطابقة حساب العميل». */
    val reconciliation: ReconciliationDao get() = dao

    val allUsers: Flow<List<User>> = dao.getAllUsers()
    val activeUsers: Flow<List<User>> = dao.getActiveUsers()
    val allShifts: Flow<List<Shift>> = dao.getAllShifts()
    val activeShift: Flow<Shift?> = dao.getActiveShift()
    val allIngredients: Flow<List<Ingredient>> = dao.getAllIngredients()
    val lowStockIngredients: Flow<List<Ingredient>> = dao.getLowStockIngredients()
    val lowStockItems: Flow<List<StockItem>> = dao.getLowStockIngredients()
    val allStockItems: Flow<List<StockItem>> = dao.getAllStockItems()
    val allProducts: Flow<List<Product>> = dao.getAllProducts()
    val allProductViews: Flow<List<ProductView>> = dao.getAllProductViews()
    val lowStockProducts: Flow<List<Product>> = dao.getLowStockProducts()
    val allCategories: Flow<List<Category>> = dao.getAllCategories()
    val ordersFrom: (Long) -> Flow<List<Order>> = dao::getOrdersFrom
    val ordersCount: Flow<Int> = dao.observeOrdersCount()

    suspend fun updateOrder(order: Order) = dao.updateOrder(order)

    suspend fun updateCustomerCreditBalance(
        customerId: Long,
        amount: Long,
    ) = dao.updateCustomerCreditBalance(customerId, amount)

    suspend fun getCustomerById(id: Long): Customer? = dao.getCustomerById(id)

    suspend fun updateCustomer(
        customer: Customer,
        userId: Long? = null,
    ) = dao.updateCustomerAudited(customer, userId)

    val allExpenses: Flow<List<Expense>> = dao.getAllExpenses()
    val allCashTransactions: Flow<List<CashTransaction>> = dao.getAllCashTransactions()
    val allRecipes: Flow<List<Recipe>> = dao.getAllRecipes()
    val allCustomers: Flow<List<Customer>> = dao.getAllCustomers()
    val allCustomerPayments: Flow<List<CustomerPayment>> = dao.getAllCustomerPayments()

    /** سداد دين عميل (جدول مستقل). يرجع id الدفعة أو -1 عند الرفض. */
    suspend fun payCustomerDebt(
        customerId: Long,
        amount: Long,
        method: String,
        note: String = "",
        userId: Long? = null,
    ): Long = dao.executeCustomerPaymentTransaction(customerId, amount, method, note, userId)

    val allSuppliers: Flow<List<Supplier>> = dao.getAllSuppliers()
    val allPurchaseInvoices: Flow<List<PurchaseInvoice>> = dao.getAllPurchaseInvoices()
    val allReturnTransactions: Flow<List<ReturnTransaction>> = dao.getAllReturnTransactions()
    val allReturnItems: Flow<List<ReturnItem>> = dao.observeAllReturnItems()

    /**
     * تقرير الفترة [from, to] (المرحلة 7-أ): يُعاد تحميله عند أي تغيّر في جداول التقرير. القيمة الأولى فورية.
     * التجميع في SQL فلا يُحمَّل من الجداول إلا صف الإجماليات وقوائم الفترة نفسها.
     */
    fun observeReport(
        from: Long,
        to: Long,
    ): Flow<ReportData> = dao.observeReportTick().map { dao.loadReport(from, to) }

    suspend fun getPurchaseInvoiceById(id: Long): PurchaseInvoice? = dao.getPurchaseInvoiceById(id)

    suspend fun insertUser(user: User): Long = dao.insertUser(user)

    suspend fun insertUsers(users: List<User>): List<Long> = dao.insertUsers(users)

    suspend fun updateUser(user: User) = dao.updateUser(user)

    suspend fun deleteUser(id: Long) = dao.deleteUser(id)

    suspend fun getUsersCount(): Int = dao.getUsersCount()

    suspend fun getUserByUsername(username: String): User? = dao.getUserByUsername(username)

    suspend fun getUserById(id: Long): User? = dao.getUserById(id)

    suspend fun getAllUsersSync(): List<User> = dao.getAllUsersSync()

    // Shifts CRUD
    suspend fun getActiveShiftSync(): Shift? = dao.getActiveShiftSync()

    suspend fun getShiftById(id: Long): Shift? = dao.getShiftById(id)

    suspend fun getAllShiftsSync(): List<Shift> = dao.getAllShiftsSync()

    suspend fun insertShift(shift: Shift): Long = dao.insertShift(shift)

    suspend fun startShiftTransaction(
        shift: Shift,
        userId: Long? = null,
    ): Long = dao.startShiftTransaction(shift, userId)

    suspend fun updateShift(shift: Shift) = dao.updateShift(shift)

    suspend fun closeShiftTransaction(
        shift: Shift,
        cashTransaction: CashTransaction?,
        userId: Long? = null,
    ): Boolean = dao.closeShiftTransaction(shift, cashTransaction, userId)

    suspend fun deleteShift(
        id: Long,
        userId: Long? = null,
    ): Boolean = dao.deleteShiftIfUnlinked(id, userId)

    fun getProductsByCategory(categoryId: Long): Flow<List<Product>> = dao.getProductsByCategory(categoryId)

    fun getRecipeDetailsForProduct(productId: Long): Flow<List<RecipeDetail>> = dao.getRecipeDetailsForProduct(productId)

    fun getOrderItems(orderId: Long): Flow<List<OrderItem>> = dao.getOrderItemsForOrder(orderId)

    fun getReturnItems(returnId: Long): Flow<List<ReturnItem>> = dao.getReturnItemsForReturn(returnId)

    suspend fun getReturnItemsSync(returnId: Long): List<ReturnItem> = dao.getReturnItemsForReturnSync(returnId)

    suspend fun getProductByBarcode(barcode: String): Product? = dao.getProductByBarcode(barcode)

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

    suspend fun stockInItem(
        id: Long,
        qty: Long,
        unitCost: Long?,
        type: String,
        refType: String,
        refId: Long,
        batchNumber: String = "",
        expiryDate: String = "",
    ): Boolean = dao.stockIn(id, qty, unitCost, type, refType, refId, batchNumber, expiryDate)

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

    // Expenses CRUD
    suspend fun insertExpense(expense: Expense): Long = dao.insertExpense(expense)

    suspend fun insertExpenseWithCashTransaction(expense: Expense): Long = dao.insertExpenseWithCashTransaction(expense)

    suspend fun deleteExpense(id: Long) = dao.deleteExpense(id)

    suspend fun deleteExpenseWithCashReversal(
        id: Long,
        userId: Long? = null,
    ): Boolean = dao.deleteExpenseWithCashReversal(id, userId)

    // Cash Transactions CRUD
    suspend fun insertCashTransaction(tx: CashTransaction): Long = dao.insertCashTransaction(tx)

    // Purchases & Supply Invoices CRUD
    fun getPurchaseInvoicesForSupplier(supplierId: Long): Flow<List<PurchaseInvoice>> = dao.getPurchaseInvoicesForSupplier(supplierId)

    fun getPurchaseItemsForInvoice(invoiceId: Long): Flow<List<PurchaseItem>> = dao.getPurchaseItemsForInvoice(invoiceId)

    suspend fun getPurchaseItemsForInvoiceSync(invoiceId: Long): List<PurchaseItem> = dao.getPurchaseItemsForInvoiceSync(invoiceId)

    suspend fun insertPurchaseInvoice(invoice: PurchaseInvoice): Long = dao.insertPurchaseInvoice(invoice)

    suspend fun deletePurchaseInvoice(id: Long): Boolean = dao.deletePurchaseInvoice(id)

    suspend fun executePurchase(
        invoice: PurchaseInvoice,
        items: List<PurchaseItem>,
        userId: Long? = null,
    ): Long = dao.executePurchaseTransaction(invoice, items, userId)

    suspend fun paySupplierDebt(
        supplierId: Long,
        amount: Long,
        notes: String = "",
    ): Boolean = dao.paySupplierDebt(supplierId, amount, notes)

    // Customer Order History
    fun getOrdersForCustomer(customerId: Long): Flow<List<Order>> = dao.getOrdersForCustomer(customerId)

    suspend fun getOrdersForCustomerSync(customerId: Long): List<Order> = dao.getOrdersForCustomerSync(customerId)

    suspend fun getOrdersForCaller(
        customerId: Long?,
        phone: String,
    ): List<Order> = dao.getOrdersForCallerSync(customerId, phone)

    // Customers CRUD
    suspend fun insertCustomer(customer: Customer): Long = dao.insertCustomer(customer)

    suspend fun insertCustomers(customers: List<Customer>): List<Long> = dao.insertCustomers(customers)

    suspend fun deleteCustomer(id: Long): Boolean = dao.deleteCustomerIfUnlinked(id)

    suspend fun removeOrDeactivateCustomer(
        id: Long,
        userId: Long? = null,
    ): RemovalOutcome = dao.removeOrDeactivateCustomer(id, userId)

    suspend fun reactivateCustomer(
        id: Long,
        userId: Long? = null,
    ): Boolean = dao.reactivateCustomer(id, userId)

    // Suppliers CRUD
    suspend fun insertSupplier(supplier: Supplier): Long = dao.insertSupplier(supplier)

    suspend fun insertSuppliers(suppliers: List<Supplier>): List<Long> = dao.insertSuppliers(suppliers)

    suspend fun updateSupplier(supplier: Supplier) = dao.updateSupplier(supplier)

    suspend fun deleteSupplier(id: Long): Boolean = dao.deleteSupplierIfUnused(id)

    suspend fun removeOrDeactivateSupplier(
        id: Long,
        userId: Long? = null,
    ): RemovalOutcome = dao.removeOrDeactivateSupplier(id, userId)

    suspend fun reactivateSupplier(
        id: Long,
        userId: Long? = null,
    ): Boolean = dao.reactivateSupplier(id, userId)

    /**
     * Creates full backup data bundle of all tables
     */
    suspend fun exportFullBackupData(): BackupHelper.FullBackupData =
        BackupHelper.FullBackupData(
            version = BackupHelper.FORMAT_VERSION,
            appName = "Mo'men POS",
            timestamp = System.currentTimeMillis(),
            stockItems = dao.getAllIngredientsSync(),
            stockMovements = dao.getAllStockMovementsSync(),
            stockBatches = dao.getAllStockBatchesSync(),
            categories = dao.getAllCategoriesSync(),
            products = dao.getAllProductsSync(),
            recipes = dao.getAllRecipesSync(),
            orders = dao.getAllOrdersSync(),
            orderItems = dao.getAllOrderItemsSync(),
            expenses = dao.getAllExpensesSync(),
            cashTransactions = dao.getAllCashTransactionsSync(),
            customers = dao.getAllCustomersSync(),
            suppliers = dao.getAllSuppliersSync(),
            purchaseInvoices = dao.getAllPurchaseInvoicesSync(),
            purchaseItems = dao.getAllPurchaseItemsSync(),
            returnTransactions = dao.getAllReturnTransactionsSync(),
            returnItems = dao.getAllReturnItemsSync(),
            shifts = dao.getAllShiftsSync(),
            users = dao.getAllUsersSync(),
            heldInvoices = dao.getAllHeldInvoicesSync(),
            heldInvoiceItems = dao.getAllHeldInvoiceItemsSync(),
            orderItemIngredients = dao.getAllOrderItemIngredientsSync(),
            productAddons = dao.getAllProductAddonsSync(),
            productAttributes = dao.getProductAttributes(),
            productAttributeValues = dao.getAllProductAttributeValuesSync(),
            productVariants = dao.getAllProductVariantsSync(),
            variantAttributeValues = dao.getAllVariantAttributeValuesSync(),
            variantRecipes = dao.getAllVariantRecipesSync(),
            customerPayments = dao.getAllCustomerPaymentsSync(),
            customerPhones = dao.getAllCustomerPhonesSync(),
            customerAddresses = dao.getAllCustomerAddressesSync(),
            purchaseReturnTransactions = dao.getAllPurchaseReturnsSync(),
            purchaseReturnItems = dao.getAllPurchaseReturnItemsSync(),
            auditLogs = dao.getAllAuditLogSync(),
        )

    /**
     * Atomically restores full database from backup data
     */
    suspend fun restoreFullDatabase(backupData: BackupHelper.FullBackupData) {
        dao.restoreFullDatabase(
            ingredients = backupData.ingredients,
            products = backupData.products,
            recipes = backupData.recipes,
            orders = backupData.orders,
            orderItems = backupData.orderItems,
            expenses = backupData.expenses,
            cashTransactions = backupData.cashTransactions,
            customers = backupData.customers,
            suppliers = backupData.suppliers,
            purchaseInvoices = backupData.purchaseInvoices,
            purchaseItems = backupData.purchaseItems,
            returnTransactions = backupData.returnTransactions,
            returnItems = backupData.returnItems,
            shifts = backupData.shifts,
            users = backupData.users,
            heldInvoices = backupData.heldInvoices,
            heldInvoiceItems = backupData.heldInvoiceItems,
            orderItemIngredients = backupData.orderItemIngredients,
            productAddons = backupData.productAddons,
            productAttributes = backupData.productAttributes,
            productAttributeValues = backupData.productAttributeValues,
            productVariants = backupData.productVariants,
            variantAttributeValues = backupData.variantAttributeValues,
            variantRecipes = backupData.variantRecipes,
            stockMovements = backupData.stockMovements,
            stockBatches = backupData.stockBatches,
            categories = backupData.categories,
            unitConversions = backupData.unitConversions,
            customerPayments = backupData.customerPayments,
            customerPhones = backupData.customerPhones,
            customerAddresses = backupData.customerAddresses,
            purchaseReturnTransactions = backupData.purchaseReturnTransactions,
            purchaseReturnItems = backupData.purchaseReturnItems,
            auditLogs = backupData.auditLogs,
            restoreExtendedData = true,
        )
    }

    /**
     * Calculates cost analysis for a product based on its recipe BOM.
     */
    suspend fun getProductCostAnalysis(product: Product): ProductCostAnalysis {
        val details = dao.getRecipeDetailsForProductSync(product.id)
        val foodCost = details.sumOf { it.calculatedCost }
        val profit = product.price - foodCost
        val margin = if (product.price > 0L) (profit.toDouble() / product.price.toDouble()) * 100.0 else 0.0

        val maxServings =
            if (details.isEmpty()) {
                999L
            } else {
                details.minOfOrNull {
                    if (it.quantityRequired > 0L) (it.currentStock / it.quantityRequired) else 999L
                } ?: 999L
            }

        return ProductCostAnalysis(
            product = product,
            ingredients = details,
            foodCost = foodCost,
            profit = profit,
            profitMarginPercent = margin,
            canFulfillQuantity = (maxServings.coerceAtLeast(0L) * 1000L),
        )
    }

    /**
     * Executes atomic POS checkout
     */
    companion object {
        private const val DISCOUNT_TYPE_NONE = DiscountType.NONE
        private const val DISCOUNT_TYPE_FIXED = DiscountType.FIXED
        private const val DISCOUNT_TYPE_PERCENTAGE = DiscountType.PERCENTAGE
        private val VALID_ORDER_DISCOUNT_TYPES =
            setOf(
                DISCOUNT_TYPE_NONE,
                DISCOUNT_TYPE_FIXED,
                DISCOUNT_TYPE_PERCENTAGE,
            )
    }

    suspend fun checkout(
        cartItems: List<CartItem>,
        taxRate: Double = 0.15,
        paymentMethod: String = PaymentMethod.CASH,
        customerId: Long? = null,
        shiftId: Long? = null,
        customerName: String = "عميل نقدي عام",
        customerPhone: String = "",
        customerAddress: String = "",
        orderType: String = OrderType.DINE_IN,
        deliveryFee: Long = 0L,
        orderDiscountType: String = DiscountType.NONE,
        orderDiscountValue: Double = 0.0,
        pointsRedeemed: Int = 0,
        cashPaid: Long = 0L,
        cardPaid: Long = 0L,
        qrPaid: Long = 0L,
        creditAmount: Long = 0L,
        requireShift: Boolean = false,
        allowNegativeStock: Boolean = false,
        enableAutoBomDeduction: Boolean = true,
        blockExpiredSales: Boolean = false,
        userId: Long? = null,
        replaceOrderId: Long? = null,
        enableLoyaltyPoints: Boolean = true,
    ): Long {
        if (cartItems.isEmpty()) return -1L
        if (!taxRate.isFinite() || taxRate !in 0.0..1.0 ||
            deliveryFee < 0L ||
            !orderDiscountValue.isFinite() || orderDiscountValue < 0.0 ||
            orderDiscountType !in VALID_ORDER_DISCOUNT_TYPES ||
            (orderDiscountType == DiscountType.PERCENTAGE && orderDiscountValue > 100.0) ||
            cashPaid < 0L || cardPaid < 0L || qrPaid < 0L || creditAmount < 0L ||
            cartItems.any { item ->
                item.quantity <= 0L || item.product.price < 0L ||
                    !item.itemDiscountValue.isFinite() || item.itemDiscountValue < 0.0 ||
                    item.itemDiscountType !in VALID_ORDER_DISCOUNT_TYPES ||
                    (item.itemDiscountType == DiscountType.PERCENTAGE && item.itemDiscountValue > 100.0)
            }
        ) {
            return -1L
        }

        val itemsSubtotal = cartItems.sumOf { it.subtotal }
        val orderDiscountAmount =
            when (orderDiscountType) {
                DiscountType.PERCENTAGE -> Money.percentageDiscount(itemsSubtotal, orderDiscountValue)
                DiscountType.FIXED -> Money.fromPounds(orderDiscountValue).coerceAtMost(itemsSubtotal)
                else -> 0L
            }
        val taxableSubtotal = (itemsSubtotal - orderDiscountAmount).coerceAtLeast(0L)
        val taxRatePercent = if (taxRate <= 1.0 && taxRate > 0.0) taxRate * 100.0 else taxRate
        val tax = Money.calculateTax(taxableSubtotal, taxRatePercent)
        val finalDeliveryFee = if (orderType == OrderType.DELIVERY) deliveryFee.coerceAtLeast(0L) else 0L
        val total = taxableSubtotal + tax + finalDeliveryFee

        if (total != (cashPaid + cardPaid + qrPaid + creditAmount)) return -1L
        // الآجل يحتاج عميلاً مسجلاً (فرض على مستوى المستودع لا الواجهة فقط)
        if (creditAmount > 0L && (customerId == null || customerId <= 0L)) return -1L

        val resolvedShiftId = shiftId ?: dao.getActiveShiftSync()?.id
        if (requireShift && (resolvedShiftId == null || resolvedShiftId <= 0L)) {
            return -1L
        }
        // رقم الفاتورة وdeviceId وseq تُسند داخل معاملة الحفظ (NumberingDao.nextNumber) فتُتجاهل القيمة هنا.
        // لا نولّده في المستودع: التوليد خارج المعاملة هو ما كان يسمح بالتكرار (التاريخ + رقم عشوائي).
        val order =
            Order(
                orderNumber = "",
                customerId = customerId,
                shiftId = resolvedShiftId,
                totalAmount = total,
                taxAmount = tax,
                totalFoodCost = 0L,
                status = OrderStatus.COMPLETED,
                // طريقة الدفع المحفوظة تُشتق من الأجزاء الفعلية لا من بطاقة الكاشير
                paymentMethod =
                    OrderPaymentSplit.deriveMethod(
                        cashPaid,
                        cardPaid,
                        qrPaid,
                        creditAmount,
                        PaymentMethod.normalize(paymentMethod),
                    ),
                customerName = customerName.ifBlank { "عميل نقدي عام" },
                customerPhone = customerPhone,
                customerAddress = customerAddress,
                orderType = orderType,
                deliveryFee = finalDeliveryFee,
                discountAmount = orderDiscountAmount,
                discountType = orderDiscountType,
                discountValue = orderDiscountValue,
                createdAt = System.currentTimeMillis(),
                userId = userId,
                cashPaid = cashPaid,
                cardPaid = cardPaid,
                qrPaid = qrPaid,
                creditAmount = creditAmount,
            )

        return try {
            if (replaceOrderId == null) {
                dao.executeCheckoutTransaction(
                    order = order,
                    cartItems = cartItems,
                    pointsRedeemed = pointsRedeemed,
                    allowNegativeStock = allowNegativeStock,
                    enableAutoBomDeduction = enableAutoBomDeduction,
                    blockExpiredSales = blockExpiredSales,
                    enableLoyaltyPoints = enableLoyaltyPoints,
                )
            } else {
                dao.executeReplaceOrderCheckoutTransaction(
                    oldOrderId = replaceOrderId,
                    newOrder = order,
                    cartItems = cartItems,
                    pointsRedeemed = pointsRedeemed,
                    allowNegativeStock = allowNegativeStock,
                    enableAutoBomDeduction = enableAutoBomDeduction,
                    blockExpiredSales = blockExpiredSales,
                    enableLoyaltyPoints = enableLoyaltyPoints,
                    userId = userId,
                )
            }
        } catch (e: IllegalStateException) {
            -1L
        }
    }

    /**
     * Process return/refund transaction
     */
    suspend fun processReturn(
        order: Order,
        itemsToReturn: List<Pair<OrderItem, Long>>,
        reason: String,
        refundMethod: String,
        shouldRestock: Boolean = true,
        shiftId: Long? = null,
        userId: Long? = null,
    ): Long {
        if (itemsToReturn.isEmpty()) return -1L

        val orderItems = dao.getOrderItemsForOrderSync(order.id)
        val orderItemsById = orderItems.associateBy { it.id }
        val requestedQuantities =
            itemsToReturn
                .groupBy { it.first.id }
                .mapValues { (_, items) -> items.sumOf { it.second } }
        if (requestedQuantities.any { (itemId, quantity) ->
                quantity <= 0L || itemId !in orderItemsById ||
                    quantity > orderItemsById.getValue(itemId).quantity
            }
        ) {
            return -1L
        }

        val returnItems =
            requestedQuantities.map { (itemId, qtyToReturn) ->
                val orderItem = orderItemsById.getValue(itemId)
                val subtotal = RefundCalculator.calculate(order, orderItems, mapOf(itemId to qtyToReturn))
                ReturnItem(
                    returnTransactionId = 0L,
                    productId = orderItem.productId,
                    productName = orderItem.productName,
                    quantityReturned = qtyToReturn,
                    unitPrice = if (qtyToReturn > 0L) (subtotal * 1000L) / qtyToReturn else orderItem.unitPrice,
                    refundSubtotal = subtotal,
                    orderItemId = orderItem.id,
                    variantId = orderItem.variantId,
                    variantName = orderItem.variantName,
                    addonsText = orderItem.addonsText,
                )
            }

        val totalRefundAmount = returnItems.sumOf { it.refundSubtotal }
        if (totalRefundAmount < 0L || totalRefundAmount > order.totalAmount) {
            return -1L
        }

        val effectiveShiftId = shiftId ?: order.shiftId ?: dao.getActiveShiftSync()?.id
        val returnTx =
            ReturnTransaction(
                // يُسنده DAO داخل معاملة المرتجع (قيمة مؤقتة تُتجاهل)
                returnNumber = "",
                orderId = order.id,
                orderNumber = order.orderNumber,
                customerName = order.customerName,
                totalRefundAmount = totalRefundAmount,
                reason = reason,
                refundMethod = refundMethod,
                restockedToInventory = shouldRestock,
                createdAt = System.currentTimeMillis(),
                shiftId = effectiveShiftId,
                userId = userId,
            )

        return try {
            dao.executeReturnTransaction(
                returnTx = returnTx,
                itemsToReturn = returnItems,
                shouldRestockBOM = shouldRestock,
            )
        } catch (e: IllegalStateException) {
            -1L
        }
    }

    fun calculateReturnRefundAmount(
        order: Order,
        orderItems: List<OrderItem>,
        quantities: Map<Long, Long>,
    ): Long = RefundCalculator.calculate(order, orderItems, quantities)

    val allHeldInvoices: Flow<List<HeldInvoice>> = dao.getAllHeldInvoices()

    suspend fun getHeldInvoiceItems(heldInvoiceId: Long): List<HeldInvoiceItem> = dao.getHeldInvoiceItems(heldInvoiceId)

    suspend fun insertHeldInvoiceWithItems(
        heldInvoice: HeldInvoice,
        items: List<HeldInvoiceItem>,
    ): Long = dao.insertHeldInvoiceWithItems(heldInvoice, items)

    suspend fun deleteHeldInvoice(id: Long) {
        dao.deleteHeldInvoiceItems(id)
        dao.deleteHeldInvoice(id)
    }

    /**
     * Cancels an order, restocks inventory ingredients and reverses cash safe
     */
    suspend fun cancelOrder(
        orderId: Long,
        reason: String = "إلغاء بناء على طلب العميل",
        userId: Long? = null,
    ): AppResult<Boolean> =
        appResultOf {
            dao.executeCancelOrderTransaction(orderId, reason, userId)
        }

    suspend fun cancelPurchaseInvoice(
        invoiceId: Long,
        reason: String = "إلغاء بناء على طلب المستخدم",
        userId: Long? = null,
    ): AppResult<Boolean> =
        appResultOf {
            dao.executeCancelPurchaseInvoiceTransaction(invoiceId, reason, userId)
        }

    suspend fun processPurchaseReturn(
        invoiceId: Long,
        returnedQuantities: Map<Long, Long>,
        refundMethod: String,
        reason: String,
        userId: Long? = null,
    ): AppResult<Long> =
        appResultOf {
            dao.executePurchaseReturnTransaction(invoiceId, returnedQuantities, refundMethod, reason, userId)
        }

    suspend fun updatePurchaseInvoice(
        oldInvoiceId: Long,
        newInvoice: PurchaseInvoice,
        newItems: List<PurchaseItem>,
        userId: Long? = null,
    ): AppResult<Long> =
        appResultOf {
            dao.executeUpdatePurchaseInvoiceTransaction(oldInvoiceId, newInvoice, newItems, userId)
        }

    fun getBatchesExpiringBefore(untilDate: String) = dao.getBatchesExpiringBefore(untilDate)

    // Unit Conversions (WP-E)
    fun getUnitConversionsForStockItem(stockItemId: Long): Flow<List<UnitConversion>> = dao.getUnitConversionsForStockItem(stockItemId)

    suspend fun getUnitConversionsForStockItemSync(stockItemId: Long): List<UnitConversion> = dao.getUnitConversionsForStockItemSync(stockItemId)

    suspend fun getAllUnitConversionsSync(): List<UnitConversion> = dao.getAllUnitConversionsSync()

    suspend fun getUnitConversionByBarcode(barcode: String): UnitConversion? = dao.getUnitConversionByBarcode(barcode)

    /** هل الباركود مستعمل في منتج أو متغير أو وحدة؟ (استثنِ السجل الجاري تعديله بمعرّفه). */
    suspend fun isBarcodeTaken(
        barcode: String?,
        exceptProductId: Long = 0L,
        exceptVariantId: Long = 0L,
        exceptUnitConversionId: Long = 0L,
    ): Boolean = dao.isBarcodeTaken(barcode, exceptProductId, exceptVariantId, exceptUnitConversionId)

    suspend fun generateUniqueBarcode(prefix: String = "BR"): String = dao.generateUniqueBarcode(prefix)

    suspend fun getUnitConversionById(id: Long): UnitConversion? = dao.getUnitConversionById(id)

    suspend fun insertUnitConversion(unitConversion: UnitConversion): Long = dao.insertUnitConversion(unitConversion)

    suspend fun insertUnitConversions(unitConversions: List<UnitConversion>): List<Long> = dao.insertUnitConversions(unitConversions)

    suspend fun updateUnitConversion(unitConversion: UnitConversion) = dao.updateUnitConversion(unitConversion)

    suspend fun deleteUnitConversion(id: Long) = dao.deleteUnitConversion(id)
}
