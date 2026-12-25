package com.moamen.pos.data.dao

import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.moamen.pos.data.model.AuditAction
import com.moamen.pos.data.model.AuditEntity
import com.moamen.pos.data.model.CashCategory
import com.moamen.pos.data.model.CashTransaction
import com.moamen.pos.data.model.CashTxType
import com.moamen.pos.data.model.DocType
import com.moamen.pos.data.model.PurchaseInvoice
import com.moamen.pos.data.model.PurchaseItem
import com.moamen.pos.data.model.PurchasePaymentStatus
import com.moamen.pos.data.model.PurchasePaymentType
import com.moamen.pos.data.model.PurchaseReturnItem
import com.moamen.pos.data.model.PurchaseReturnTransaction
import com.moamen.pos.data.model.newRowUuid
import com.moamen.pos.util.Money
import kotlinx.coroutines.flow.Flow

/** فواتير الشراء والإلغاء والمرتجع. جزء من PosDao (خطة التقسيم، المرحلة 3.1). */
interface PurchaseDao :
    StockDao,
    SupplierDao,
    NumberingDao {
    // --- Purchase returns (المرحلة 5-ب) ---
    @Query("SELECT * FROM purchase_return_transactions ORDER BY createdAt DESC, id DESC")
    suspend fun getAllPurchaseReturnsSync(): List<PurchaseReturnTransaction>

    @Query("SELECT * FROM purchase_return_transactions WHERE purchaseInvoiceId = :invoiceId ORDER BY createdAt DESC, id DESC")
    suspend fun getPurchaseReturnsForInvoiceSync(invoiceId: Long): List<PurchaseReturnTransaction>

    @Query("SELECT * FROM purchase_return_items WHERE purchaseReturnId = :returnId ORDER BY id ASC")
    suspend fun getPurchaseReturnItemsSync(returnId: Long): List<PurchaseReturnItem>

    @Query("SELECT * FROM purchase_return_items ORDER BY id ASC")
    suspend fun getAllPurchaseReturnItemsSync(): List<PurchaseReturnItem>

    // ABORT: رقم المرتجع فريد (القيد في الفهرس). لا REPLACE كي لا يُحذف مرتجع آخر بصمت.
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertPurchaseReturn(tx: PurchaseReturnTransaction): Long

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertPurchaseReturnItems(items: List<PurchaseReturnItem>): List<Long>

    @Query("DELETE FROM purchase_return_items")
    suspend fun deleteAllPurchaseReturnItems()

    @Query("DELETE FROM purchase_return_transactions")
    suspend fun deleteAllPurchaseReturnTransactions()

    // --- Purchases & Supply Invoices ---
    @Query("SELECT * FROM purchase_invoices ORDER BY createdAt DESC")
    fun getAllPurchaseInvoices(): Flow<List<PurchaseInvoice>>

    @Query("SELECT * FROM purchase_invoices ORDER BY createdAt DESC")
    suspend fun getAllPurchaseInvoicesSync(): List<PurchaseInvoice>

    @Query("SELECT * FROM purchase_invoices WHERE id = :id")
    suspend fun getPurchaseInvoiceById(id: Long): PurchaseInvoice?

    @Query("SELECT * FROM purchase_invoices WHERE supplierId = :supplierId ORDER BY createdAt DESC")
    fun getPurchaseInvoicesForSupplier(supplierId: Long): Flow<List<PurchaseInvoice>>

    @Query("SELECT * FROM purchase_items WHERE purchaseInvoiceId = :invoiceId")
    fun getPurchaseItemsForInvoice(invoiceId: Long): Flow<List<PurchaseItem>>

    @Query("SELECT * FROM purchase_items WHERE purchaseInvoiceId = :invoiceId")
    suspend fun getPurchaseItemsForInvoiceSync(invoiceId: Long): List<PurchaseItem>

    @Query("SELECT * FROM purchase_items")
    suspend fun getAllPurchaseItemsSync(): List<PurchaseItem>

    // ABORT (لا REPLACE): مع الفهارس الفريدة على رقم الفاتورة، REPLACE كان سيحذف فاتورة أخرى
    // وبنودها (CASCADE) بصمت عند أي تعارض. التكرار يجب أن يفشل بوضوح.
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertPurchaseInvoice(invoice: PurchaseInvoice): Long

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertPurchaseInvoices(invoices: List<PurchaseInvoice>): List<Long>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPurchaseItems(items: List<PurchaseItem>)

    @Query("DELETE FROM purchase_invoices WHERE id = :id")
    suspend fun deletePurchaseInvoiceRow(id: Long)

    @Update
    suspend fun updatePurchaseInvoice(invoice: PurchaseInvoice)

    @Transaction
    suspend fun executeCancelPurchaseInvoiceTransaction(
        invoiceId: Long,
        reason: String = "إلغاء بناء على طلب المستخدم",
        cancelledBy: Long? = null,
    ): Boolean {
        val invoice = getPurchaseInvoiceById(invoiceId) ?: return false
        if (invoice.paymentStatus == PurchasePaymentStatus.CANCELLED || getPurchaseReturnMovements(invoiceId).isNotEmpty()) return false

        val cancelledAt = System.currentTimeMillis()
        updatePurchaseInvoice(
            invoice.copy(
                paymentStatus = PurchasePaymentStatus.CANCELLED,
                notes = "${invoice.notes} [ملغاة: $reason]".trim(),
                cancelledAt = cancelledAt,
                cancelledBy = cancelledBy,
                cancelReason = reason,
            ),
        )

        val items = getPurchaseItemsForInvoiceSync(invoiceId)
        for (item in items) {
            reverseAverageCost(item.stockItemId, item.quantity, item.unitCostMilli)
            stockOut(
                itemId = item.stockItemId,
                qty = item.quantity,
                type = "PURCHASE_CANCEL",
                refType = "PURCHASE_INVOICE",
                refId = invoiceId,
                allowNegative = true,
            )
        }

        val paidInCash = PurchasePaymentType.isCash(invoice.paymentType)
        if (invoice.paidAmount > 0 && paidInCash) {
            insertCashTransaction(
                CashTransaction(
                    type = CashTxType.IN,
                    amount = invoice.paidAmount,
                    reason = "إلغاء فاتورة مشتريات #${invoice.invoiceNumber} - $reason",
                    timestamp = cancelledAt,
                    category = CashCategory.PURCHASE_CANCEL,
                    refId = invoiceId,
                    userId = cancelledBy,
                ),
            )
        }

        val unpaid = invoice.totalAmount - invoice.paidAmount
        if (unpaid > 0 && invoice.supplierId > 0) {
            val supplier = getSupplierById(invoice.supplierId)
            if (supplier != null) {
                val newBal = supplier.balance - unpaid
                updateSupplier(supplier.copy(balance = newBal))
            }
        }

        logAudit(
            action = AuditAction.PURCHASE_CANCEL,
            entityType = AuditEntity.PURCHASE_INVOICE,
            entityId = invoiceId,
            userId = cancelledBy,
            before = "${invoice.paymentStatus}: ${invoice.totalAmount}",
            after = PurchasePaymentStatus.CANCELLED,
            details = "فاتورة توريد #${invoice.invoiceNumber} - $reason",
        )
        return true
    }

    @Transaction
    suspend fun executePurchaseReturnTransaction(
        invoiceId: Long,
        returnedQuantities: Map<Long, Long>,
        refundMethod: String,
        reason: String,
        userId: Long? = null,
    ): Long {
        val invoice = getPurchaseInvoiceById(invoiceId) ?: return -1L
        if (invoice.paymentStatus == PurchasePaymentStatus.CANCELLED || returnedQuantities.isEmpty() ||
            returnedQuantities.values.any { it < 0L }
        ) {
            return -1L
        }
        val items = getPurchaseItemsForInvoiceSync(invoiceId).associateBy { it.id }
        if (returnedQuantities.any { (itemId, quantity) -> quantity > 0L && itemId !in items }) return -1L

        val returnedByStockItem =
            getPurchaseReturnMovements(invoiceId)
                .groupBy { it.itemId }
                .mapValues { (_, movements) -> movements.sumOf { -it.qtyDelta } }
        val requestedByStockItem =
            returnedQuantities
                .mapNotNull { (itemId, quantity) ->
                    items[itemId]?.let { it.stockItemId to quantity }
                }.groupBy({ it.first }, { it.second })
                .mapValues { (_, quantities) -> quantities.sum() }
        val purchasedByStockItem =
            items.values
                .groupBy { it.stockItemId }
                .mapValues { (_, rows) -> rows.sumOf { it.quantity } }
        if (requestedByStockItem.any { (stockItemId, quantity) ->
                quantity > (purchasedByStockItem[stockItemId] ?: 0L) - (returnedByStockItem[stockItemId] ?: 0L)
            }
        ) {
            return -1L
        }

        val totalRefund =
            returnedQuantities.entries.sumOf { (itemId, returnQty) ->
                if (returnQty <= 0L) 0L else Money.costForQty(returnQty, items.getValue(itemId).unitCostMilli)
            }
        if (totalRefund <= 0L) return -1L

        // الفحص لكل بند، والنقد المسترد لا يتجاوز ما دُفع فعلاً
        val previousReturns = getPurchaseReturnsForInvoiceSync(invoiceId)
        val returnedByLine =
            previousReturns
                .flatMap { getPurchaseReturnItemsSync(it.id) }
                .groupBy { it.purchaseItemId }
                .mapValues { (_, rows) -> rows.sumOf { it.quantity } }
        if (returnedQuantities.any { (id, qty) -> qty > 0L && qty > items.getValue(id).quantity - (returnedByLine[id] ?: 0L) }) {
            return -1L
        }
        val isCash = { m: String -> m.contains("نقد") || m.equals("CASH", ignoreCase = true) }
        val cashRefund = isCash(refundMethod)
        val cashReturned =
            previousReturns
                .filter { isCash(it.refundMethod) }
                .sumOf { it.totalAmount }
        if (cashRefund && totalRefund > invoice.paidAmount - cashReturned) return -1L

        for ((itemId, returnQty) in returnedQuantities) {
            if (returnQty <= 0L) continue
            val item = items[itemId] ?: continue

            check(
                stockOut(
                    itemId = item.stockItemId,
                    qty = returnQty,
                    type = "PURCHASE_RETURN",
                    refType = "PURCHASE_INVOICE",
                    refId = invoiceId,
                    allowNegative = false,
                ),
            ) { "purchase_return_stock_unavailable:${item.stockItemId}" }
        }

        // المرحلة 5-ب: المرتجع صف حقيقي برقم فريد وبنود، لا نصاً في الملاحظات فقط.
        val returnedAt = System.currentTimeMillis()
        val issued = nextNumber(DocType.PURCHASE_RETURN)
        val purchaseReturnId =
            insertPurchaseReturn(
                PurchaseReturnTransaction(
                    returnNumber = issued.number,
                    purchaseInvoiceId = invoiceId,
                    invoiceNumber = invoice.invoiceNumber,
                    supplierId = invoice.supplierId,
                    supplierName = invoice.supplierName,
                    totalAmount = totalRefund,
                    reason = reason,
                    refundMethod = refundMethod,
                    shiftId = currentOpenShiftId(),
                    userId = userId,
                    createdAt = returnedAt,
                    deviceId = issued.deviceId,
                    seq = issued.seq,
                    branchId = issued.branchId,
                ),
            )
        insertPurchaseReturnItems(
            returnedQuantities.entries
                .filter { it.value > 0L }
                .mapNotNull { (itemId, returnQty) ->
                    val item = items[itemId] ?: return@mapNotNull null
                    PurchaseReturnItem(
                        purchaseReturnId = purchaseReturnId,
                        purchaseItemId = item.id,
                        stockItemId = item.stockItemId,
                        itemName = item.itemName,
                        unit = item.unit,
                        quantity = returnQty,
                        unitCostMilli = item.unitCostMilli,
                        totalCost = Money.costForQty(returnQty, item.unitCostMilli),
                        batchNumber = item.batchNumber,
                    )
                },
        )

        if (cashRefund) {
            insertCashTransaction(
                CashTransaction(
                    type = CashTxType.IN,
                    amount = totalRefund,
                    reason = "مرتجع مشتريات #${invoice.invoiceNumber} - $reason",
                    timestamp = returnedAt,
                    category = CashCategory.PURCHASE_RETURN,
                    refId = invoiceId,
                    userId = userId,
                ),
            )
        } else if (invoice.supplierId > 0) {
            val supplier = getSupplierById(invoice.supplierId)
            if (supplier != null) {
                val newBal = supplier.balance - totalRefund
                updateSupplier(supplier.copy(balance = newBal))
            }
        }

        val formattedRefund = Money.format(totalRefund)
        // الوسم النصي في الملاحظات يبقى لتوافق التقارير والنسخ الاحتياطية القديمة (PurchaseReturnReport)
        // إلى أن يُنقل التصدير والتقارير إلى الجدول (المرحلة 7).
        updatePurchaseInvoice(
            invoice.copy(
                notes = "${invoice.notes} [مرتجع بقيمة $formattedRefund: $reason]".trim(),
            ),
        )

        logAudit(
            action = AuditAction.PURCHASE_RETURN,
            entityType = AuditEntity.PURCHASE_RETURN,
            entityId = purchaseReturnId,
            userId = userId,
            after = "$totalRefund",
            details = "مرتجع ${issued.number} على فاتورة توريد #${invoice.invoiceNumber} - $reason",
        )
        return totalRefund
    }

    @Transaction
    suspend fun executeUpdatePurchaseInvoiceTransaction(
        oldInvoiceId: Long,
        newInvoice: PurchaseInvoice,
        newItems: List<PurchaseItem>,
        userId: Long? = null,
    ): Long {
        val oldInvoice = getPurchaseInvoiceById(oldInvoiceId) ?: return -1L
        val cancelled = executeCancelPurchaseInvoiceTransaction(oldInvoiceId, "استبدال الفاتورة بعد التعديل", userId)
        if (!cancelled) return -1L
        val invoiceToInsert =
            if (newInvoice.uuid == oldInvoice.uuid) {
                newInvoice.copy(uuid = newRowUuid())
            } else {
                newInvoice
            }
        val newInvoiceId = executePurchaseTransaction(invoiceToInsert, newItems, userId)
        check(newInvoiceId > 0L) { "purchase_update_failed" }
        return newInvoiceId
    }

    @Transaction
    suspend fun deletePurchaseInvoice(id: Long): Boolean {
        val invoice = getPurchaseInvoiceById(id) ?: return false
        if (invoice.totalAmount != 0L || invoice.paidAmount != 0L ||
            getPurchaseItemsForInvoiceSync(id).isNotEmpty()
        ) {
            return false
        }

        deletePurchaseInvoiceRow(id)
        return true
    }

    @Query("DELETE FROM purchase_invoices")
    suspend fun deleteAllPurchaseInvoices()

    @Query("DELETE FROM purchase_items")
    suspend fun deleteAllPurchaseItems()

    /**
     * Atomic Purchase / Supply Invoice transaction:
     * - Inserts purchase invoice header
     * - Inserts purchase item rows
     * - Increases ingredient stock quantity & updates average unit cost (BOM food cost)
     * - Updates supplier unpaid debt balance if credit / partial
     * - Inserts an OUT cash transaction if paid in cash
     */
    @Transaction
    suspend fun executePurchaseTransaction(
        invoice: PurchaseInvoice,
        items: List<PurchaseItem>,
        userId: Long? = null,
    ): Long {
        if (items.isEmpty() || invoice.totalAmount < 0L ||
            invoice.paidAmount < 0L || invoice.paidAmount > invoice.totalAmount ||
            invoice.paymentType !in PurchasePaymentType.ALL ||
            (invoice.paymentType == PurchasePaymentType.CREDIT && invoice.paidAmount > 0L) ||
            getSupplierById(invoice.supplierId) == null
        ) {
            return -1L
        }

        val itemsTotal = items.sumOf { it.totalCost }
        if (itemsTotal != invoice.totalAmount ||
            items.any { item ->
                item.quantity <= 0L || item.unitCostMilli < 0L || item.totalCost < 0L ||
                    Money.costForQty(item.quantity, item.unitCostMilli) != item.totalCost ||
                    getIngredientById(item.ingredientId) == null
            }
        ) {
            return -1L
        }

        val expectedPaymentStatus =
            when {
                invoice.paidAmount >= invoice.totalAmount -> PurchasePaymentStatus.PAID
                invoice.paidAmount > 0L -> PurchasePaymentStatus.PARTIAL
                else -> PurchasePaymentStatus.UNPAID
            }
        if (invoice.paymentStatus != expectedPaymentStatus) return -1L

        // الترقيم: رقم الفاتورة وdeviceId وseq تُسند هنا داخل نفس المعاملة (قيمة invoice.invoiceNumber تُتجاهل).
        // فاتورة التعديل (executeUpdatePurchaseInvoiceTransaction) تأخذ رقماً جديداً أيضاً؛ القديمة تبقى ملغاة برقمها.
        val issued = nextNumber(DocType.PURCHASE)
        val numberedInvoice =
            invoice.copy(
                invoiceNumber = issued.number,
                deviceId = issued.deviceId,
                seq = issued.seq,
                branchId = issued.branchId,
            )
        val invoiceId = insertPurchaseInvoice(numberedInvoice)
        val populatedItems = items.map { it.copy(purchaseInvoiceId = invoiceId) }
        insertPurchaseItems(populatedItems)

        // Restock ingredients/stock items and update unit costs via stockIn gateway
        for (item in populatedItems) {
            check(
                stockIn(
                    itemId = item.ingredientId,
                    qty = item.quantity,
                    unitCost = item.unitCostMilli,
                    type = "PURCHASE",
                    refType = "PURCHASE",
                    refId = invoiceId,
                    batchNumber = item.batchNumber,
                    expiryDate = item.expiryDate,
                ),
            ) { "purchase_stock_in_failed:${item.ingredientId}" }
        }

        // Update supplier balance if unpaid
        val unpaid = (invoice.totalAmount - invoice.paidAmount).coerceAtLeast(0L)
        if (unpaid > 0L) {
            val supplier = getSupplierById(invoice.supplierId)
            if (supplier != null) {
                updateSupplier(supplier.copy(balance = supplier.balance + unpaid))
            }
        }

        // Log cash payout if paid in cash
        if (invoice.paidAmount > 0L && PurchasePaymentType.isCash(invoice.paymentType)) {
            insertCashTransaction(
                CashTransaction(
                    type = CashTxType.OUT,
                    amount = invoice.paidAmount,
                    reason = "سداد فاتورة توريد #${numberedInvoice.invoiceNumber} للمورد: ${invoice.supplierName}",
                    timestamp = invoice.createdAt,
                    userId = userId,
                ),
            )
        }

        return invoiceId
    }
}
