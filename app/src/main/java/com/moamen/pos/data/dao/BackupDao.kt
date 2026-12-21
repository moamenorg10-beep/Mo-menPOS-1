package com.moamen.pos.data.dao

import androidx.room.Transaction
import com.moamen.pos.data.Barcodes
import com.moamen.pos.data.model.AuditAction
import com.moamen.pos.data.model.AuditEntity
import com.moamen.pos.data.model.AuditLog
import com.moamen.pos.data.model.CashTransaction
import com.moamen.pos.data.model.Category
import com.moamen.pos.data.model.Customer
import com.moamen.pos.data.model.CustomerAddress
import com.moamen.pos.data.model.CustomerPayment
import com.moamen.pos.data.model.CustomerPhone
import com.moamen.pos.data.model.Expense
import com.moamen.pos.data.model.GapPlanTables
import com.moamen.pos.data.model.HeldInvoice
import com.moamen.pos.data.model.HeldInvoiceItem
import com.moamen.pos.data.model.Ingredient
import com.moamen.pos.data.model.Order
import com.moamen.pos.data.model.OrderItem
import com.moamen.pos.data.model.OrderItemIngredient
import com.moamen.pos.data.model.Product
import com.moamen.pos.data.model.ProductAddon
import com.moamen.pos.data.model.ProductAttribute
import com.moamen.pos.data.model.ProductAttributeValue
import com.moamen.pos.data.model.ProductBarcode
import com.moamen.pos.data.model.ProductVariant
import com.moamen.pos.data.model.PurchaseInvoice
import com.moamen.pos.data.model.PurchaseItem
import com.moamen.pos.data.model.PurchaseReturnItem
import com.moamen.pos.data.model.PurchaseReturnTransaction
import com.moamen.pos.data.model.Recipe
import com.moamen.pos.data.model.ReturnItem
import com.moamen.pos.data.model.ReturnTransaction
import com.moamen.pos.data.model.Shift
import com.moamen.pos.data.model.ShiftStatus
import com.moamen.pos.data.model.StockBatch
import com.moamen.pos.data.model.StockCount
import com.moamen.pos.data.model.StockCountLine
import com.moamen.pos.data.model.StockMovement
import com.moamen.pos.data.model.Supplier
import com.moamen.pos.data.model.TaxRate
import com.moamen.pos.data.model.UnitConversion
import com.moamen.pos.data.model.User
import com.moamen.pos.data.model.VariantAttributeValue
import com.moamen.pos.data.model.VariantRecipe

/** الاستعادة الكاملة لقاعدة البيانات. جزء من PosDao (خطة التقسيم، المرحلة 3.1). */
interface BackupDao :
    CartDraftDao,
    GapPlanTablesDao,
    HeldInvoiceDao,
    ProductBarcodeDao,
    PurchaseDao,
    ReturnsDao,
    StockCountDao,
    TaxRateDao,
    UnitConversionDao,
    UserDao {
    @androidx.room.Query("SELECT id FROM shifts")
    suspend fun getExistingShiftIdsForRestore(): List<Long>

    /**
     * Atomic full database restore:
     * Clears tables and replaces them with provided backup data respecting Foreign Key constraints.
     */
    @Transaction
    suspend fun restoreFullDatabase(
        ingredients: List<Ingredient>,
        products: List<Product>,
        recipes: List<Recipe>,
        orders: List<Order>,
        orderItems: List<OrderItem>,
        expenses: List<Expense>,
        cashTransactions: List<CashTransaction>,
        customers: List<Customer>,
        suppliers: List<Supplier>,
        purchaseInvoices: List<PurchaseInvoice> = emptyList(),
        purchaseItems: List<PurchaseItem> = emptyList(),
        returnTransactions: List<ReturnTransaction> = emptyList(),
        returnItems: List<ReturnItem> = emptyList(),
        shifts: List<Shift> = emptyList(),
        users: List<User> = emptyList(),
        heldInvoices: List<HeldInvoice> = emptyList(),
        heldInvoiceItems: List<HeldInvoiceItem> = emptyList(),
        orderItemIngredients: List<OrderItemIngredient> = emptyList(),
        productAddons: List<ProductAddon> = emptyList(),
        productAttributes: List<ProductAttribute> = emptyList(),
        productAttributeValues: List<ProductAttributeValue> = emptyList(),
        productVariants: List<ProductVariant> = emptyList(),
        variantAttributeValues: List<VariantAttributeValue> = emptyList(),
        variantRecipes: List<VariantRecipe> = emptyList(),
        stockMovements: List<StockMovement> = emptyList(),
        stockBatches: List<StockBatch> = emptyList(),
        categories: List<Category> = emptyList(),
        unitConversions: List<UnitConversion> = emptyList(),
        taxRates: List<TaxRate> = emptyList(),
        restoreExtendedData: Boolean = false,
        customerPayments: List<CustomerPayment> = emptyList(),
        customerPhones: List<CustomerPhone> = emptyList(),
        customerAddresses: List<CustomerAddress> = emptyList(),
        purchaseReturnTransactions: List<PurchaseReturnTransaction> = emptyList(),
        purchaseReturnItems: List<PurchaseReturnItem> = emptyList(),
        auditLogs: List<AuditLog> = emptyList(),
        stockCounts: List<StockCount> = emptyList(),
        stockCountLines: List<StockCountLine> = emptyList(),
        gapPlan: GapPlanTables = GapPlanTables(),
        productBarcodes: List<ProductBarcode> = emptyList(),
    ) {
        // Clear children before parents for foreign keys
        clearTablesForRestore(restoreExtendedData)

        // تنظيف المراجع اليتيمة قبل الإدراج (FK مفعّلة): المرجع الاختياري المفقود يصير NULL،
        // والصف الذي أبوه إلزامي ومفقود يُهمل. المستخدمون/الورديات القائمة تبقى إن لم تُستعد.
        val userIds: Set<Long> =
            if (restoreExtendedData) users.map { it.id }.toSet() else getAllUsersSync().map { it.id }.toSet()
        val shiftIds: Set<Long> =
            if (restoreExtendedData) shifts.map { it.id }.toSet() else getExistingShiftIdsForRestore().toSet()
        val customerIds = customers.map { it.id }.toSet()
        val categoryIds = categories.map { it.id }.toSet()
        val stockItemIds = ingredients.map { it.id }.toSet()
        val taxRateIds = taxRates.map { it.id }.toSet()

        // الباركود فريد عبر المنتجات والمتغيرات والوحدات (المرحلة 3-ب). نسخ ما قبل القيد قد تحمل باركوداً مكرراً
        // (كان مسموحاً)، وإدراجها كما هي يُفشل الاستعادة كلها. القاعدة الصريحة: يحتفظ الأول بباركوده
        // ويصير باركود كل مكرر بعده NULL. (القرار النهائي لقبول/رفض النسخ القديمة بند 7-ب.)
        val seenBarcodes = HashSet<String>()

        fun firstUseBarcode(raw: String?): String? {
            val code = Barcodes.normalize(raw) ?: return null
            return if (seenBarcodes.add(code)) code else null
        }
        val cleanProducts =
            products.map { p ->
                p.copy(
                    categoryId = p.categoryId?.takeIf { it in categoryIds },
                    stockItemId = p.stockItemId?.takeIf { it in stockItemIds },
                    taxRateId = p.taxRateId?.takeIf { it in taxRateIds },
                    barcode = firstUseBarcode(p.barcode),
                )
            }
        val cleanVariants = productVariants.map { it.copy(barcode = firstUseBarcode(it.barcode)) }
        val cleanUnitConversions = unitConversions.map { it.copy(barcode = firstUseBarcode(it.barcode)) }
        // الباركودات الإضافية بعد الأساسية: من يتعارض مع باركود سبقه (أو تكرر، أو منتجه غير موجود) يُهمل
        val productIds = cleanProducts.map { it.id }.toSet()
        val cleanProductBarcodes =
            productBarcodes
                .filter { it.productId in productIds }
                .mapNotNull { row -> firstUseBarcode(row.barcode)?.let { row.copy(barcode = it) } }

        // وردية OPEN واحدة فقط (مشغّلات trg_shifts_single_open_*): نسخة قديمة قد تحوي أكثر من واحدة.
        // تبقى الأحدث مفتوحة وتُغلق البقية تلقائياً كي لا تفشل الاستعادة.
        val newestOpenShiftId = shifts.filter { it.status == ShiftStatus.OPEN }.maxByOrNull { it.startTime }?.id
        val cleanShifts =
            shifts.map { s ->
                if (s.status == ShiftStatus.OPEN && s.id != newestOpenShiftId) {
                    s.copy(
                        status = ShiftStatus.CLOSED,
                        endTime = s.endTime ?: s.startTime,
                        closingNotes = "${s.closingNotes} [أُغلقت تلقائياً عند الاستعادة: وردية مفتوحة مكررة]".trim(),
                    )
                } else {
                    s
                }
            }
        val cleanOrders =
            orders.map { o ->
                o.copy(
                    customerId = o.customerId?.takeIf { it in customerIds },
                    userId = o.userId?.takeIf { it in userIds },
                    shiftId = o.shiftId?.takeIf { it in shiftIds },
                    cancelledBy = o.cancelledBy?.takeIf { it in userIds },
                )
            }
        val supplierIds = suppliers.map { it.id }.toSet()
        val cleanPurchaseInvoices = purchaseInvoices.map { it.copy(cancelledBy = it.cancelledBy?.takeIf { id -> id in userIds }) }

        // المرحلة 5-أ: الحركات غير المنسوبة لوردية (نسخ قديمة، أو نسخ لا تحمل shiftId بعد) تُنسب للوردية التي
        // يقع توقيتها في نافذتها، فتبقى مطابقة الدرج كما كانت. (متاحة فقط حين تُستعاد الورديات نفسها.)
        fun inferShiftId(timestamp: Long): Long? =
            if (!restoreExtendedData) {
                null
            } else {
                cleanShifts.firstOrNull { timestamp >= it.startTime && timestamp <= (it.endTime ?: Long.MAX_VALUE) }?.id
            }
        val cleanExpenses =
            expenses.map { e ->
                e.copy(
                    shiftId = (e.shiftId ?: inferShiftId(e.date))?.takeIf { it in shiftIds },
                    userId = e.userId?.takeIf { it in userIds },
                    supplierId = e.supplierId?.takeIf { it in supplierIds },
                )
            }
        val cleanCashTransactions =
            cashTransactions.map { t ->
                t.copy(
                    shiftId = (t.shiftId ?: inferShiftId(t.timestamp))?.takeIf { it in shiftIds },
                    userId = t.userId?.takeIf { it in userIds },
                )
            }
        val orderIds = cleanOrders.map { it.id }.toSet()
        val cleanPayments =
            customerPayments
                .filter { it.customerId in customerIds }
                .map { it.copy(shiftId = it.shiftId?.takeIf { id -> id in shiftIds }, userId = it.userId?.takeIf { id -> id in userIds }) }
        val cleanReturns =
            returnTransactions
                .filter { it.orderId in orderIds }
                .map { it.copy(shiftId = it.shiftId?.takeIf { id -> id in shiftIds }, userId = it.userId?.takeIf { id -> id in userIds }) }
        val returnIds = cleanReturns.map { it.id }.toSet()
        val cleanReturnItems = returnItems.filter { it.returnTransactionId in returnIds }

        // مرتجع المشتريات (7-ب): يُهمل ما أبوه الإلزامي مفقود، وتُصفَّر مراجع الوردية/المستخدم المفقودة.
        val purchaseInvoiceIds = cleanPurchaseInvoices.map { it.id }.toSet()
        val purchaseItemIds = purchaseItems.map { it.id }.toSet()
        val cleanPurchaseReturns =
            purchaseReturnTransactions
                .filter { it.purchaseInvoiceId in purchaseInvoiceIds && it.supplierId in supplierIds }
                .map { it.copy(shiftId = it.shiftId?.takeIf { id -> id in shiftIds }, userId = it.userId?.takeIf { id -> id in userIds }) }
        val purchaseReturnIds = cleanPurchaseReturns.map { it.id }.toSet()
        val cleanPurchaseReturnItems =
            purchaseReturnItems.filter {
                it.purchaseReturnId in purchaseReturnIds && it.purchaseItemId in purchaseItemIds && it.stockItemId in stockItemIds
            }

        // Insert restored items in strict foreign-key order:
        // 1. Independent parent tables
        insertRestoredParentTables(
            restoreExtendedData = restoreExtendedData,
            users = users,
            cleanShifts = cleanShifts,
            customers = customers,
            customerPhones = customerPhones,
            customerAddresses = customerAddresses,
            cleanPayments = cleanPayments,
            suppliers = suppliers,
            ingredients = ingredients.map { it.copy(supplierId = it.supplierId?.takeIf { id -> id in supplierIds }) },
            cleanUnitConversions = cleanUnitConversions,
            taxRates = taxRates,
            categories = categories,
            stockMovements = stockMovements,
            stockBatches = stockBatches,
            cleanProducts = cleanProducts,
            cleanProductBarcodes = cleanProductBarcodes,
            productAddons = productAddons,
            recipes = recipes,
            productAttributes = productAttributes,
            productAttributeValues = productAttributeValues,
            cleanVariants = cleanVariants,
            variantAttributeValues = variantAttributeValues,
            variantRecipes = variantRecipes,
        )

        // مستندات الجرد: البنود تتبع رأسها (لا مفتاح أجنبي للصنف عمداً، اللقطة تكفي)
        val countIds = stockCounts.map { it.id }.toSet()
        if (stockCounts.isNotEmpty()) insertStockCounts(stockCounts)
        stockCountLines.filter { it.countId in countIds }.takeIf { it.isNotEmpty() }?.let { insertStockCountLines(it) }
        restoreGapPlanBeforeOrders(gapPlan, cleanProducts.map { it.id }.toSet(), categoryIds, customerIds)

        // 2. Orders & Order Items (depend on shifts, customers, products, ingredients)
        // 3. Financial & operational records
        insertRestoredOrdersAndFinancials(
            cleanOrders = cleanOrders,
            orderItems = orderItems,
            orderItemIngredients = orderItemIngredients,
            cleanExpenses = cleanExpenses,
            cleanCashTransactions = cleanCashTransactions,
        )
        restoreGapPlanAfterOrders(gapPlan, orderIds, cleanPayments.map { it.id }.toSet())

        // 4. Extended tables (purchases, returns, held invoices)
        if (restoreExtendedData) {
            insertRestoredExtendedData(
                cleanPurchaseInvoices = cleanPurchaseInvoices,
                purchaseItems = purchaseItems,
                cleanPurchaseReturns = cleanPurchaseReturns,
                cleanPurchaseReturnItems = cleanPurchaseReturnItems,
                cleanReturns = cleanReturns,
                cleanReturnItems = cleanReturnItems,
                heldInvoices = heldInvoices,
                heldInvoiceItems = heldInvoiceItems,
            )
        }

        // سجل التدقيق لا يُمسح بالاستعادة (للإضافة فقط): صفوف النسخة تُضاف إن لم تكن موجودة (بالـ uuid)، ثم تُسجَّل الاستعادة نفسها.
        if (restoreExtendedData && auditLogs.isNotEmpty()) restoreAuditLogRows(auditLogs.map { it.copy(id = 0) })
        logAudit(
            action = AuditAction.RESTORE_BACKUP,
            entityType = AuditEntity.DATABASE,
            entityId = null,
            details = "طلبات ${cleanOrders.size} - منتجات ${cleanProducts.size} - عملاء ${customers.size} - موردون ${suppliers.size}",
        )
    }
}

private suspend fun BackupDao.clearTablesForRestore(restoreExtendedData: Boolean) {
    clearCartDraftRow() // المسودة خاصة بالجهاز وبمعرّفات القاعدة القديمة: ما ترجعش بعد الاستعادة أو التهيئة
    // جداول خطة Aronium: الأبناء أولاً (تتبع الطلبات والعملاء والمنتجات) ثم الآباء.
    deleteAllCustomerPaymentAllocations()
    deleteAllOrderPayments()
    deleteAllCustomerDiscounts()
    deleteAllPromotionItems()
    deleteAllPriceListItems()
    deleteAllTableClaims()
    deleteAllPromotions()
    deleteAllPriceLists()
    deleteAllPaymentTypes()
    deleteAllCustomerGroups()
    deleteAllLoyaltyTiers()
    deleteAllCustomerPhones()
    deleteAllCustomerAddresses()
    deleteAllCustomerPayments()
    deleteAllUnitConversions()
    deleteAllProductBarcodes()
    deleteAllHeldInvoiceItems()
    deleteAllHeldInvoices()
    deleteAllReturnItems()
    deleteAllReturnTransactions()
    deleteAllStockCountLines()
    deleteAllStockCounts()
    deleteAllPurchaseReturnItems()
    deleteAllPurchaseReturnTransactions()
    deleteAllPurchaseItems()
    deleteAllPurchaseInvoices()
    deleteAllOrderItemIngredients()
    deleteAllOrderItems()
    deleteAllRecipes()
    deleteAllOrders()
    deleteAllProductAddons()
    deleteAllVariantRecipes()
    deleteAllProductVariants()
    deleteAllProductAttributeValues()
    deleteAllProductAttributes()
    deleteAllProducts()
    deleteAllTaxRates()
    deleteAllStockMovements()
    deleteAllStockBatches()
    deleteAllCategories()
    deleteAllStockItems()
    deleteAllExpenses()
    deleteAllCashTransactions()
    deleteAllCustomers()
    deleteAllSuppliers()
    if (restoreExtendedData) {
        deleteAllShifts()
        deleteAllUsers()
    }
}

private suspend fun BackupDao.insertRestoredParentTables(
    restoreExtendedData: Boolean,
    users: List<User>,
    cleanShifts: List<Shift>,
    customers: List<Customer>,
    customerPhones: List<CustomerPhone>,
    customerAddresses: List<CustomerAddress>,
    cleanPayments: List<CustomerPayment>,
    suppliers: List<Supplier>,
    ingredients: List<Ingredient>,
    cleanUnitConversions: List<UnitConversion>,
    taxRates: List<TaxRate>,
    categories: List<Category>,
    stockMovements: List<StockMovement>,
    stockBatches: List<StockBatch>,
    cleanProducts: List<Product>,
    cleanProductBarcodes: List<ProductBarcode>,
    productAddons: List<ProductAddon>,
    recipes: List<Recipe>,
    productAttributes: List<ProductAttribute>,
    productAttributeValues: List<ProductAttributeValue>,
    cleanVariants: List<ProductVariant>,
    variantAttributeValues: List<VariantAttributeValue>,
    variantRecipes: List<VariantRecipe>,
) {
    if (restoreExtendedData && users.isNotEmpty()) insertUsers(users)
    if (restoreExtendedData && cleanShifts.isNotEmpty()) insertShifts(cleanShifts)
    if (customers.isNotEmpty()) insertCustomers(customers)
    if (customerPhones.isNotEmpty()) insertCustomerPhones(customerPhones)
    if (customerAddresses.isNotEmpty()) insertCustomerAddresses(customerAddresses)
    if (cleanPayments.isNotEmpty()) insertCustomerPayments(cleanPayments)
    if (suppliers.isNotEmpty()) insertSuppliers(suppliers)
    if (ingredients.isNotEmpty()) restoreStockItemRows(ingredients)
    if (cleanUnitConversions.isNotEmpty()) insertUnitConversions(cleanUnitConversions)
    if (taxRates.isNotEmpty()) insertTaxRates(taxRates)
    if (categories.isNotEmpty()) restoreCategoryRows(categories)
    if (stockMovements.isNotEmpty()) restoreStockMovementRows(stockMovements)
    if (stockBatches.isNotEmpty()) restoreStockBatchRows(stockBatches)
    if (cleanProducts.isNotEmpty()) restoreProductRows(cleanProducts)
    if (cleanProductBarcodes.isNotEmpty()) insertProductBarcodes(cleanProductBarcodes)
    if (productAddons.isNotEmpty()) insertProductAddons(productAddons)
    if (recipes.isNotEmpty()) insertRecipes(recipes)
    if (productAttributes.isNotEmpty()) restoreProductAttributeRows(productAttributes)
    if (productAttributeValues.isNotEmpty()) restoreProductAttributeValueRows(productAttributeValues)
    if (cleanVariants.isNotEmpty()) restoreProductVariantRows(cleanVariants)
    if (variantAttributeValues.isNotEmpty()) restoreVariantAttributeValueRows(variantAttributeValues)
    if (variantRecipes.isNotEmpty()) insertVariantRecipes(variantRecipes)
}

private suspend fun BackupDao.insertRestoredOrdersAndFinancials(
    cleanOrders: List<Order>,
    orderItems: List<OrderItem>,
    orderItemIngredients: List<OrderItemIngredient>,
    cleanExpenses: List<Expense>,
    cleanCashTransactions: List<CashTransaction>,
) {
    if (cleanOrders.isNotEmpty()) insertOrders(cleanOrders)
    if (orderItems.isNotEmpty()) insertOrderItems(orderItems)
    if (orderItemIngredients.isNotEmpty()) insertOrderItemIngredients(orderItemIngredients)
    if (cleanExpenses.isNotEmpty()) insertExpenses(cleanExpenses)
    if (cleanCashTransactions.isNotEmpty()) insertCashTransactions(cleanCashTransactions)
}

private suspend fun BackupDao.insertRestoredExtendedData(
    cleanPurchaseInvoices: List<PurchaseInvoice>,
    purchaseItems: List<PurchaseItem>,
    cleanPurchaseReturns: List<PurchaseReturnTransaction>,
    cleanPurchaseReturnItems: List<PurchaseReturnItem>,
    cleanReturns: List<ReturnTransaction>,
    cleanReturnItems: List<ReturnItem>,
    heldInvoices: List<HeldInvoice>,
    heldInvoiceItems: List<HeldInvoiceItem>,
) {
    if (cleanPurchaseInvoices.isNotEmpty()) insertPurchaseInvoices(cleanPurchaseInvoices)
    if (purchaseItems.isNotEmpty()) insertPurchaseItems(purchaseItems)
    if (cleanPurchaseReturns.isNotEmpty()) cleanPurchaseReturns.forEach { insertPurchaseReturn(it) }
    if (cleanPurchaseReturnItems.isNotEmpty()) insertPurchaseReturnItems(cleanPurchaseReturnItems)
    if (cleanReturns.isNotEmpty()) insertReturnTransactions(cleanReturns)
    if (cleanReturnItems.isNotEmpty()) insertReturnItems(cleanReturnItems)
    heldInvoices.forEach { insertHeldInvoice(it) }
    if (heldInvoiceItems.isNotEmpty()) insertHeldInvoiceItems(heldInvoiceItems)
}

/**
 * جداول خطة Aronium التي لا تتبع الطلبات: آباؤها ثم أبناؤها التي تتبع المنتجات والتصنيفات والعملاء (أُدرجوا قبلها).
 * ما أبوه أو هدفه الإلزامي مفقود يُهمل، فلا يتسع خصم بفقدان هدفه ولا تبقى مراجع يتيمة.
 */
private suspend fun BackupDao.restoreGapPlanBeforeOrders(
    g: GapPlanTables,
    productIds: Set<Long>,
    categoryIds: Set<Long>,
    customerIds: Set<Long>,
) {
    if (g.customerGroups.isNotEmpty()) insertCustomerGroups(g.customerGroups)
    if (g.loyaltyTiers.isNotEmpty()) insertLoyaltyTiers(g.loyaltyTiers)
    if (g.priceLists.isNotEmpty()) insertPriceLists(g.priceLists)
    if (g.promotions.isNotEmpty()) insertPromotions(g.promotions)
    if (g.paymentTypes.isNotEmpty()) insertPaymentTypes(g.paymentTypes)
    if (g.tableClaims.isNotEmpty()) insertTableClaims(g.tableClaims)

    val promotionIds = g.promotions.map { it.id }.toSet()
    val priceListIds = g.priceLists.map { it.id }.toSet()
    val groupIds = g.customerGroups.map { it.id }.toSet()
    val promotionItems =
        g.promotionItems
            .filter { it.promotionId in promotionIds }
            .mapNotNull { item ->
                val productId = item.productId?.takeIf { it in productIds }
                val categoryId = item.categoryId?.takeIf { it in categoryIds }
                if (productId == null && categoryId == null) null else item.copy(productId = productId, categoryId = categoryId)
            }
    if (promotionItems.isNotEmpty()) insertPromotionItems(promotionItems)
    val priceListItems = g.priceListItems.filter { it.priceListId in priceListIds && it.productId in productIds }
    if (priceListItems.isNotEmpty()) insertPriceListItems(priceListItems)
    val discounts =
        g.customerDiscounts.mapNotNull { d ->
            val customerId = d.customerId?.takeIf { it in customerIds }
            val groupId = d.groupId?.takeIf { it in groupIds }
            val targetKept = (d.productId?.let { it in productIds } ?: true) && (d.categoryId?.let { it in categoryIds } ?: true)
            if (!targetKept || (customerId == null && groupId == null)) null else d.copy(customerId = customerId, groupId = groupId)
        }
    if (discounts.isNotEmpty()) insertCustomerDiscounts(discounts)
}

/** دفعات الفواتير وتوزيعات السداد: تتبع الطلبات (ودفعات العملاء) وأنواع الدفع، فتُدرج بعد الطلبات. */
private suspend fun BackupDao.restoreGapPlanAfterOrders(
    g: GapPlanTables,
    orderIds: Set<Long>,
    customerPaymentIds: Set<Long>,
) {
    val typeIds = g.paymentTypes.map { it.id }.toSet()
    val orderPayments =
        g.orderPayments
            .filter { it.orderId in orderIds }
            .map { it.copy(paymentTypeId = it.paymentTypeId?.takeIf { id -> id in typeIds }) }
    if (orderPayments.isNotEmpty()) insertOrderPayments(orderPayments)
    val allocations = g.customerPaymentAllocations.filter { it.orderId in orderIds && it.customerPaymentId in customerPaymentIds }
    if (allocations.isNotEmpty()) insertCustomerPaymentAllocations(allocations)
}
