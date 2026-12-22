package com.moamen.pos.data.repository

import com.moamen.pos.data.RefundCalculator
import com.moamen.pos.data.ReportData
import com.moamen.pos.data.dao.PosDao
import com.moamen.pos.data.dao.ReconciliationDao
import com.moamen.pos.data.dao.ReportDao
import com.moamen.pos.data.model.AppResult
import com.moamen.pos.data.model.AuditAction
import com.moamen.pos.data.model.AuditEntity
import com.moamen.pos.data.model.CartDraftRow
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
import com.moamen.pos.data.model.OrderType
import com.moamen.pos.data.model.PaymentMethod
import com.moamen.pos.data.model.Product
import com.moamen.pos.data.model.ProductCostAnalysis
import com.moamen.pos.data.model.ProductView
import com.moamen.pos.data.model.PurchaseInvoice
import com.moamen.pos.data.model.PurchaseItem
import com.moamen.pos.data.model.PurchaseReturnWithItems
import com.moamen.pos.data.model.RemovalOutcome
import com.moamen.pos.data.model.ReturnTransaction
import com.moamen.pos.data.model.Shift
import com.moamen.pos.data.model.StockItem
import com.moamen.pos.data.model.Supplier
import com.moamen.pos.data.model.UnitConversion
import com.moamen.pos.data.model.User
import com.moamen.pos.data.model.appResultOf
import com.moamen.pos.domain.payments.CustomPayment
import com.moamen.pos.domain.pricing.TaxContext
import com.moamen.pos.util.BackupHelper
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class PosRepository(
    dao: PosDao,
) : PosCatalogRepository(dao) {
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

    /** باركودات المتغيرات ووحدات التحويل لكل منتج، يجمعها بحث شاشة المنتجات. */
    val productExtraBarcodes: Flow<Map<Long, List<String>>> =
        kotlinx.coroutines.flow.combine(dao.observeVariantBarcodes(), dao.observeUnitConversionBarcodesByProduct()) { variants, units ->
            (variants + units).groupBy({ it.productId }, { it.barcode })
        }
    val lowStockProducts: Flow<List<Product>> = dao.getLowStockProducts()
    val allCategories: Flow<List<Category>> = dao.getAllCategories()
    val ordersFrom: (Long) -> Flow<List<Order>> = dao::getOrdersFrom
    val ordersCount: Flow<Int> = dao.observeOrdersCount()

    suspend fun updateOrder(order: Order) = dao.updateOrder(order)

    /** يسجّل في سجل التدقيق إلغاء صنف بعد إرساله للمطبخ (خطة الطاولات، المرحلة 5). */
    suspend fun logKitchenItemCancelled(
        userId: Long?,
        itemText: String,
        details: String,
    ): Long = dao.logAudit(AuditAction.KITCHEN_ITEM_CANCEL, AuditEntity.KITCHEN_ITEM, null, userId, before = itemText, details = details)

    /** يسجّل في سجل التدقيق حذف طلب مفتوح فيه أصناف اتبعتت للمطبخ. */
    suspend fun logKitchenOrderDiscarded(
        userId: Long?,
        itemsText: String,
        details: String,
    ): Long = dao.logAudit(AuditAction.KITCHEN_ORDER_DISCARD, AuditEntity.KITCHEN_ITEM, null, userId, before = itemsText, details = details)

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
    val allCustomers: Flow<List<Customer>> = dao.getAllCustomers()
    val allCustomerPayments: Flow<List<CustomerPayment>> = dao.getAllCustomerPayments()

    /** سداد دين عميل (جدول مستقل). يرجع id الدفعة أو -1 عند الرفض. */
    suspend fun payCustomerDebt(
        customerId: Long,
        amount: Long,
        method: String,
        note: String = "",
        userId: Long? = null,
        invoices: Set<Long> = emptySet(),
    ): Long = dao.executeCustomerPaymentTransaction(customerId, amount, method, note, userId, chosenInvoices = invoices)

    val allSuppliers: Flow<List<Supplier>> = dao.getAllSuppliers()
    val allPurchaseInvoices: Flow<List<PurchaseInvoice>> = dao.getAllPurchaseInvoices()
    val allReturnTransactions: Flow<List<ReturnTransaction>> = dao.getAllReturnTransactions()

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

    suspend fun insertExpense(expense: Expense): Long = dao.insertExpense(expense)

    suspend fun insertExpenseWithCashTransaction(expense: Expense): Long = dao.insertExpenseWithCashTransaction(expense)

    suspend fun deleteExpense(id: Long) = dao.deleteExpense(id)

    suspend fun deleteExpenseWithCashReversal(
        id: Long,
        userId: Long? = null,
    ): Boolean = dao.deleteExpenseWithCashReversal(id, userId)

    suspend fun insertCashTransaction(tx: CashTransaction): Long = dao.insertCashTransaction(tx)

    // Purchases & Supply Invoices CRUD
    fun getPurchaseInvoicesForSupplier(supplierId: Long): Flow<List<PurchaseInvoice>> = dao.getPurchaseInvoicesForSupplier(supplierId)

    fun getPurchaseItemsForInvoice(invoiceId: Long): Flow<List<PurchaseItem>> = dao.getPurchaseItemsForInvoice(invoiceId)

    suspend fun getPurchaseItemsForInvoiceSync(invoiceId: Long): List<PurchaseItem> = dao.getPurchaseItemsForInvoiceSync(invoiceId)

    /** مرتجعات فاتورة شراء مع بنودها (لطباعة إيصال المرتجع، المرحلة 8). الأحدث أولاً. */
    suspend fun getPurchaseReturnsWithItems(invoiceId: Long): List<PurchaseReturnWithItems> = dao.getPurchaseReturnsForInvoiceSync(invoiceId).map { PurchaseReturnWithItems(it, dao.getPurchaseReturnItemsSync(it.id)) }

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
    suspend fun exportFullBackupData(): BackupHelper.FullBackupData = buildFullBackupData(dao)

    /**
     * Atomically restores full database from backup data
     */
    suspend fun restoreFullDatabase(backupData: BackupHelper.FullBackupData) = applyFullRestore(dao, backupData)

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
        tableNumber: String? = null,
        prepSecondsOverride: Int? = null,
        taxContext: TaxContext? = null,
        taxExemptReason: String = "",
        customPayments: List<CustomPayment> = emptyList(),
    ): Long =
        runCheckout(
            dao,
            cartItems,
            taxRate,
            paymentMethod,
            customerId,
            shiftId,
            customerName,
            customerPhone,
            customerAddress,
            orderType,
            deliveryFee,
            orderDiscountType,
            orderDiscountValue,
            pointsRedeemed,
            cashPaid,
            cardPaid,
            qrPaid,
            creditAmount,
            requireShift,
            allowNegativeStock,
            enableAutoBomDeduction,
            blockExpiredSales,
            userId,
            replaceOrderId,
            enableLoyaltyPoints,
            tableNumber,
            prepSecondsOverride,
            taxContext,
            taxExemptReason,
            customPayments,
        )

    suspend fun processReturn(
        order: Order,
        itemsToReturn: List<Pair<OrderItem, Long>>,
        reason: String,
        refundMethod: String,
        shouldRestock: Boolean = true,
        shiftId: Long? = null,
        userId: Long? = null,
    ): Long =
        runProcessReturn(
            dao,
            order,
            itemsToReturn,
            reason,
            refundMethod,
            shouldRestock,
            shiftId,
            userId,
        )

    fun calculateReturnRefundAmount(
        order: Order,
        orderItems: List<OrderItem>,
        quantities: Map<Long, Long>,
        alreadyReturned: Map<Long, Long> = emptyMap(),
    ): Long = RefundCalculator.calculate(order, orderItems, quantities, alreadyReturned)

    val allHeldInvoices: Flow<List<HeldInvoice>> = dao.getAllHeldInvoices()

    suspend fun getHeldInvoiceItems(heldInvoiceId: Long): List<HeldInvoiceItem> = dao.getHeldInvoiceItems(heldInvoiceId)

    suspend fun insertHeldInvoiceWithItems(
        heldInvoice: HeldInvoice,
        items: List<HeldInvoiceItem>,
    ): Long = dao.insertHeldInvoiceWithItems(heldInvoice, items)

    /** نفس اللي فوق، بس بيرفض ([TableNumbers.HELD_TABLE_TAKEN]) لو فيه طلب مفتوح على نفس رقم الطاولة. */
    suspend fun insertHeldInvoiceWithItemsIfTableFree(
        heldInvoice: HeldInvoice,
        items: List<HeldInvoiceItem>,
    ): Long = dao.insertHeldInvoiceWithItemsIfTableFree(heldInvoice, items)

    /** مسودة السلة المحفوظة (صف واحد): مسودة الجهاز، بتتقرا وتتكتب وتتمسح من `RoomCartDraftStore`. */
    suspend fun loadCartDraftRow(): CartDraftRow? = dao.getCartDraftRow()

    suspend fun saveCartDraftRow(row: CartDraftRow) = dao.saveCartDraftRow(row)

    suspend fun clearCartDraftRow() = dao.clearCartDraftRow()

    suspend fun deleteHeldInvoice(id: Long) {
        dao.deleteHeldInvoiceItems(id)
        dao.deleteHeldInvoice(id)
    }

    /** Cancels an order, restocks inventory ingredients and reverses cash safe. */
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

    /** هل الباركود مستعمل في منتج أو متغير أو وحدة أو مادة؟ المنتج البسيط ومادته يتشاركان باركوداً ([BarcodeDao.isBarcodeTaken]). */
    @Suppress("LongParameterList") // نفس معاملات BarcodeDao.isBarcodeTaken
    suspend fun isBarcodeTaken(
        barcode: String?,
        exceptProductId: Long = 0L,
        exceptVariantId: Long = 0L,
        exceptUnitConversionId: Long = 0L,
        exceptStockItemId: Long = 0L,
        exceptProductsOfStockItemId: Long = 0L,
    ): Boolean =
        dao.isBarcodeTaken(
            barcode,
            exceptProductId,
            exceptVariantId,
            exceptUnitConversionId,
            exceptStockItemId,
            exceptProductsOfStockItemId,
        )

    /** مادة المخزن صاحبة هذا الباركود (غير المحذوفة)، أو null. */
    suspend fun getStockItemByBarcode(barcode: String): StockItem? = dao.getStockItemByBarcode(barcode)

    suspend fun generateUniqueBarcode(prefix: String = "BR"): String = dao.generateUniqueBarcode(prefix)

    suspend fun getUnitConversionById(id: Long): UnitConversion? = dao.getUnitConversionById(id)

    suspend fun insertUnitConversion(unitConversion: UnitConversion): Long = dao.insertUnitConversion(unitConversion)

    suspend fun insertUnitConversions(unitConversions: List<UnitConversion>): List<Long> = dao.insertUnitConversions(unitConversions)

    suspend fun updateUnitConversion(unitConversion: UnitConversion) = dao.updateUnitConversion(unitConversion)

    suspend fun deleteUnitConversion(id: Long) = dao.deleteUnitConversion(id)
}
