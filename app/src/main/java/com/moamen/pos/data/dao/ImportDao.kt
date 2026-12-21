package com.moamen.pos.data.dao

import androidx.room.Query
import androidx.room.Transaction
import com.moamen.pos.data.Barcodes
import com.moamen.pos.data.model.AuditAction
import com.moamen.pos.data.model.AuditEntity
import com.moamen.pos.data.model.Product
import com.moamen.pos.data.model.StockItem
import com.moamen.pos.data.model.TaxRate
import com.moamen.pos.domain.imports.ExistingItem
import com.moamen.pos.domain.imports.ImportNumbers
import com.moamen.pos.domain.imports.ImportOutcome
import com.moamen.pos.domain.imports.ImportPlan
import com.moamen.pos.domain.imports.ImportPlanner
import com.moamen.pos.domain.imports.ImportRequest
import com.moamen.pos.domain.imports.ImportSnapshot
import com.moamen.pos.domain.imports.ImportTarget
import com.moamen.pos.domain.imports.ImportValues
import com.moamen.pos.domain.imports.PlannedRow
import com.moamen.pos.domain.imports.RowAction
import com.moamen.pos.domain.pricing.TaxKinds

/** استيراد المنتجات والمواد (المرحلة 5ج). جزء من PosDao. */
interface ImportDao :
    CatalogDao,
    TaxRateTransactions {
    @Query(
        "SELECT barcode FROM (SELECT barcode FROM products UNION ALL SELECT barcode FROM product_variants " +
            "UNION ALL SELECT barcode FROM unit_conversions UNION ALL SELECT barcode FROM stock_items " +
            "UNION ALL SELECT barcode FROM product_barcodes) " +
            "WHERE barcode IS NOT NULL AND barcode != ''",
    )
    suspend fun getAllUsedBarcodes(): List<String>

    /** لقطة ما هو موجود للمطابقة. تُبنى من جديد داخل معاملة التنفيذ نفسها. */
    suspend fun buildImportSnapshot(target: ImportTarget): ImportSnapshot {
        val rates = getTaxRatesSync().filter { it.kind == TaxKinds.PERCENT && it.isActive }
        val stock = getAllIngredientsSync().filter { it.deletedAt == null }
        val items =
            if (target == ImportTarget.STOCK_ITEMS) {
                stock.map { it.toExisting() }
            } else {
                val stockById = stock.associateBy { it.id }
                getAllProductsSync().filter { it.deletedAt == null }.map { product ->
                    val linked = product.stockItemId?.let { stockById[it] }
                    ExistingItem(
                        id = product.id,
                        name = product.name,
                        barcode = product.barcode,
                        price = product.price,
                        wholesalePrice = product.wholesalePrice,
                        costMilli = linked?.costPerUnitMilli ?: 0L,
                        minAlert = linked?.minStockAlert ?: 0L,
                        preferredQty = linked?.preferredQty ?: 0L,
                        hasCategory = product.categoryId != null,
                        hasDescription = product.description.isNotBlank(),
                        hasTaxRate = product.taxRateId != null,
                        hasStock = linked != null,
                    )
                }
            }
        return ImportSnapshot(
            items = items,
            usedBarcodes = getAllUsedBarcodes().toSet(),
            taxRateByBasisPoints = rates.associate { it.rateValue to it.id },
            taxRateByName = rates.associate { ImportPlanner.nameKey(it.name) to it.id },
        )
    }

    suspend fun planImport(request: ImportRequest): ImportPlan =
        ImportPlanner(request.target, request.policy, request.mapping) { Barcodes.normalize(it) }
            .plan(request.table, buildImportSnapshot(request.target))

    /**
     * يخطط من جديد على بيانات اللحظة ثم يكتب، كله في معاملة واحدة: أي خطأ يتراجع عنه بالكامل فلا يبقى نصف استيراد.
     * الرصيد الافتتاحي يُطبَّق للأصناف الجديدة فقط.
     */
    @Transaction
    suspend fun executeImport(request: ImportRequest): ImportOutcome {
        val plan = planImport(request)
        val newRates = if (request.createMissingTaxRates) createTaxRates(plan.newTaxRates) else emptyMap()
        var created = 0
        var changed = 0
        for (row in plan.rows) {
            when (row.action) {
                RowAction.CREATE -> {
                    createRow(request, row, newRates)
                    created++
                }

                RowAction.CHANGE -> {
                    changeRow(request, row, newRates)
                    changed++
                }

                RowAction.SKIP, RowAction.ERROR -> {
                    Unit
                }
            }
        }
        val outcome = ImportOutcome(created, changed, plan.count(RowAction.SKIP), plan.count(RowAction.ERROR), newRates.size)
        logAudit(
            action = AuditAction.DATA_IMPORT,
            entityType = if (request.target == ImportTarget.PRODUCTS) AuditEntity.PRODUCT else AuditEntity.STOCK_ITEM,
            entityId = null,
            userId = request.userId,
            after = "$created/$changed",
            details = "${request.target}:${request.policy}",
        )
        return outcome
    }

    private suspend fun createTaxRates(basisPoints: List<Long>): Map<Long, Long> =
        basisPoints.associateWith { bp ->
            insertTaxRate(TaxRate(name = ImportNumbers.percentName(bp), kind = TaxKinds.PERCENT, rateValue = bp))
        }

    private suspend fun createRow(
        request: ImportRequest,
        row: PlannedRow,
        newRates: Map<Long, Long>,
    ) {
        val v = row.values
        val name = checkNotNull(v.name)
        val unit = v.unit ?: request.defaultUnit
        val stockItem =
            StockItem(
                name = name,
                unit = unit,
                stockQuantity = 0L,
                costPerUnitMilli = v.costMilli ?: 0L,
                minStockAlert = v.minAlert ?: 0L,
                preferredQty = v.preferredQty ?: 0L,
                category = if (request.target == ImportTarget.STOCK_ITEMS) v.category.orEmpty() else "",
                barcode = if (request.target == ImportTarget.STOCK_ITEMS) v.barcode else null,
            )
        if (request.target == ImportTarget.STOCK_ITEMS) {
            createStockItemWithOpening(stockItem, v.openingQty ?: 0L)
            return
        }
        val product =
            Product(
                name = name,
                price = checkNotNull(v.price),
                wholesalePrice = v.wholesalePrice ?: 0L,
                barcode = v.barcode ?: generateUniqueBarcode(),
                description = v.description.orEmpty(),
                unit = unit,
                taxRateId = v.taxRateId ?: v.newTaxBasisPoints?.let { newRates[it] },
            )
        val id = createProductWithStock(product, stockItem, v.openingQty ?: 0L, emptyList(), categoryName = v.category.orEmpty())
        check(id > 0L) { "import_barcode_taken" }
    }

    private suspend fun changeRow(
        request: ImportRequest,
        row: PlannedRow,
        newRates: Map<Long, Long>,
    ) {
        val id = checkNotNull(row.existingId)
        if (request.target == ImportTarget.STOCK_ITEMS) {
            changeStockItem(id, row)
        } else {
            changeProduct(id, row, newRates, request.userId)
        }
    }

    private suspend fun changeStockItem(
        id: Long,
        row: PlannedRow,
    ) {
        val item = getStockItemById(id) ?: return
        val v = row.values
        val barcode = v.barcode?.takeIf { !isBarcodeTaken(it, exceptStockItemId = id, exceptProductsOfStockItemId = id) }
        writeStockItemFromGateway(
            item.copy(
                name = v.name ?: item.name,
                barcode = barcode ?: item.barcode,
                category = v.category?.let { canonicalStockCategory(it) } ?: item.category,
                costPerUnitMilli = v.costMilli ?: item.costPerUnitMilli,
                minStockAlert = v.minAlert ?: item.minStockAlert,
                preferredQty = v.preferredQty ?: item.preferredQty,
            ),
        )
    }

    private suspend fun changeProduct(
        id: Long,
        row: PlannedRow,
        newRates: Map<Long, Long>,
        userId: Long?,
    ) {
        val product = getProductById(id) ?: return
        val v = row.values
        val barcode =
            v.barcode?.takeIf { !isBarcodeTaken(it, exceptProductId = id, exceptProductsOfStockItemId = product.stockItemId ?: 0L) }
        val categoryId = v.category?.let { ensureCategoryId(it, product.trackingMode) } ?: product.categoryId
        updateProductAudited(
            product.mergedWith(v, barcode, categoryId, newRates),
            userId,
        )
        val linked = product.stockItemId?.let { getStockItemById(it) } ?: return
        if (v.costMilli != null || v.minAlert != null || v.preferredQty != null) {
            writeStockItemFromGateway(linked.mergedWithCosts(v))
        }
    }
}

private fun StockItem.toExisting() =
    ExistingItem(
        id = id,
        name = name,
        barcode = barcode,
        costMilli = costPerUnitMilli,
        minAlert = minStockAlert,
        preferredQty = preferredQty,
        hasCategory = category.isNotBlank(),
    )

private fun Product.mergedWith(
    v: ImportValues,
    barcode: String?,
    categoryId: Long?,
    newRates: Map<Long, Long>,
) = copy(
    name = v.name ?: name,
    barcode = barcode ?: this.barcode,
    price = v.price ?: price,
    wholesalePrice = v.wholesalePrice ?: wholesalePrice,
    categoryId = categoryId,
    description = v.description ?: description,
    taxRateId = v.taxRateId ?: v.newTaxBasisPoints?.let { newRates[it] } ?: taxRateId,
    updatedAt = System.currentTimeMillis(),
)

private fun StockItem.mergedWithCosts(v: ImportValues) =
    copy(
        costPerUnitMilli = v.costMilli ?: costPerUnitMilli,
        minStockAlert = v.minAlert ?: minStockAlert,
        preferredQty = v.preferredQty ?: preferredQty,
    )
