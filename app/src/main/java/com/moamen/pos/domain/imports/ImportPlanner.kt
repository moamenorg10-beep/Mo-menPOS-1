package com.moamen.pos.domain.imports

/**
 * يقرر مصير كل صف دون أن يكتب شيئاً، فالمعاينة والتنفيذ يمران بالمنطق نفسه. المطابقة: بالباركود، وإلا
 * بالاسم (بين الأصناف التي لا باركود لها إن كان للصف باركود). رصيد صنف موجود لا يتغير بالاستيراد أبداً
 * حتى لا يتضاعف المخزون بإعادة استيراد الملف.
 *
 * @param normalizeBarcode توحيد الباركود كما يُخزَّن (null = فارغ).
 */
class ImportPlanner(
    private val target: ImportTarget,
    private val policy: DuplicatePolicy,
    private val mapping: Map<ImportField, Int>,
    private val normalizeBarcode: (String) -> String?,
) {
    internal class RowFailure(
        val error: ImportError,
        val field: ImportField,
    ) : Exception()

    fun plan(
        table: CsvTable,
        snapshot: ImportSnapshot,
    ): ImportPlan {
        val index = Index(snapshot)
        val seen = HashSet<String>()
        return ImportPlan(table.rows.mapIndexed { i, cells -> planRow(table.rowNumbers[i], cells, index, seen) })
    }

    private class Index(
        val snapshot: ImportSnapshot,
    ) {
        val byBarcode: Map<String, ExistingItem> =
            snapshot.items.mapNotNull { item -> item.barcode?.let { it to item } }.toMap()
        val byName: Map<String, List<ExistingItem>> = snapshot.items.groupBy { nameKey(it.name) }
    }

    private fun planRow(
        rowNumber: Int,
        cells: List<String>,
        index: Index,
        seen: MutableSet<String>,
    ): PlannedRow {
        val label = importText(cells, ImportField.NAME, target, mapping).orEmpty()
        return try {
            val values = read(cells, index.snapshot)
            val name = values.name ?: throw RowFailure(ImportError.MISSING_NAME, ImportField.NAME)
            val match = match(values, index)
            val fileKey = values.barcode?.let { "b:$it" } ?: "n:${nameKey(name)}"
            if (!seen.add(fileKey)) throw RowFailure(ImportError.DUPLICATE_IN_FILE, ImportField.NAME)
            if (match == null) create(rowNumber, values) else change(rowNumber, values, match)
        } catch (failure: RowFailure) {
            PlannedRow(rowNumber, RowAction.ERROR, label, error = failure.error, errorField = failure.field)
        }
    }

    private fun match(
        values: ImportValues,
        index: Index,
    ): ExistingItem? {
        val barcode = values.barcode
        val byBarcode = barcode?.let { index.byBarcode[it] }
        if (byBarcode != null) return byBarcode
        if (barcode != null && barcode in index.snapshot.usedBarcodes) {
            throw RowFailure(ImportError.BARCODE_TAKEN, ImportField.BARCODE)
        }
        val named =
            index.byName[nameKey(values.name.orEmpty())]
                .orEmpty()
                .filter { barcode == null || it.barcode == null }
        if (named.size > 1) throw RowFailure(ImportError.AMBIGUOUS_NAME, ImportField.NAME)
        return named.firstOrNull()
    }

    private fun create(
        rowNumber: Int,
        values: ImportValues,
    ): PlannedRow {
        if (target == ImportTarget.PRODUCTS && values.price == null) {
            throw RowFailure(ImportError.MISSING_PRICE, ImportField.PRICE)
        }
        return PlannedRow(rowNumber, RowAction.CREATE, values.name.orEmpty(), values)
    }

    private fun change(
        rowNumber: Int,
        values: ImportValues,
        match: ExistingItem,
    ): PlannedRow {
        val changes =
            when (policy) {
                DuplicatePolicy.SKIP -> ImportValues()
                DuplicatePolicy.MERGE -> merge(values, match)
                DuplicatePolicy.UPDATE -> update(values, match)
            }
        val action = if (changes.changesSomething) RowAction.CHANGE else RowAction.SKIP
        return PlannedRow(
            rowNumber = rowNumber,
            action = action,
            label = match.name,
            values = changes,
            existingId = match.id,
            openingIgnored = values.openingQty != null,
        )
    }

    private fun merge(
        v: ImportValues,
        e: ExistingItem,
    ): ImportValues =
        ImportValues(
            barcode = v.barcode.takeIf { e.barcode == null },
            category = v.category.takeIf { !e.hasCategory },
            price = v.price.takeIf { e.price == 0L },
            wholesalePrice = v.wholesalePrice.takeIf { e.wholesalePrice == 0L },
            costMilli = v.costMilli.takeIf { e.hasStock && e.costMilli == 0L },
            minAlert = v.minAlert.takeIf { e.hasStock && e.minAlert == 0L },
            preferredQty = v.preferredQty.takeIf { e.hasStock && e.preferredQty == 0L },
            taxRateId = v.taxRateId.takeIf { !e.hasTaxRate },
            newTaxBasisPoints = v.newTaxBasisPoints.takeIf { !e.hasTaxRate },
            description = v.description.takeIf { !e.hasDescription },
        )

    /** تُحذف القيم المطابقة للموجود حتى لا يُعدّ الصف تعديلاً. الوحدة لا تتغير: تغييرها يغيّر معنى الرصيد. */
    private fun update(
        v: ImportValues,
        e: ExistingItem,
    ): ImportValues =
        v.copy(
            name = v.name.takeIf { it != e.name },
            barcode = v.barcode.takeIf { it != e.barcode },
            price = v.price.takeIf { it != e.price },
            wholesalePrice = v.wholesalePrice.takeIf { it != e.wholesalePrice },
            costMilli = v.costMilli.takeIf { e.hasStock && it != e.costMilli },
            unit = null,
            openingQty = null,
            minAlert = v.minAlert.takeIf { e.hasStock && it != e.minAlert },
            preferredQty = v.preferredQty.takeIf { e.hasStock && it != e.preferredQty },
        )

    private fun read(
        cells: List<String>,
        snapshot: ImportSnapshot,
    ): ImportValues {
        val tax = importText(cells, ImportField.TAX_RATE, target, mapping)?.let { tax(it, snapshot) }
        return ImportValues(
            name = importText(cells, ImportField.NAME, target, mapping),
            barcode = importText(cells, ImportField.BARCODE, target, mapping)?.let(normalizeBarcode),
            category = importText(cells, ImportField.CATEGORY, target, mapping),
            price = importNumber(cells, ImportField.PRICE, MONEY_DECIMALS, target, mapping),
            wholesalePrice = importNumber(cells, ImportField.WHOLESALE_PRICE, MONEY_DECIMALS, target, mapping),
            costMilli = importNumber(cells, ImportField.COST, COST_DECIMALS, target, mapping),
            unit = importText(cells, ImportField.UNIT, target, mapping),
            openingQty = importNumber(cells, ImportField.OPENING_QTY, QTY_DECIMALS, target, mapping),
            minAlert = importNumber(cells, ImportField.MIN_ALERT, QTY_DECIMALS, target, mapping),
            preferredQty = importNumber(cells, ImportField.PREFERRED_QTY, QTY_DECIMALS, target, mapping),
            taxRateId = tax?.first,
            newTaxBasisPoints = tax?.second,
            description = importText(cells, ImportField.DESCRIPTION, target, mapping),
        )
    }

    /** نسبة قائمة باسمها أو بقيمتها، وإلا قيمة جديدة. المعرّف أولاً ثم القيمة الجديدة. */
    private fun tax(
        raw: String,
        snapshot: ImportSnapshot,
    ): Pair<Long?, Long?> {
        snapshot.taxRateByName[nameKey(raw)]?.let { return it to null }
        val basisPoints =
            ImportNumbers.scaled(raw, PERCENT_DECIMALS)?.takeIf { it <= MAX_BASIS_POINTS }
                ?: throw RowFailure(ImportError.BAD_NUMBER, ImportField.TAX_RATE)
        val existing = snapshot.taxRateByBasisPoints[basisPoints]
        return if (existing != null) existing to null else null to basisPoints
    }

    companion object {
        const val MONEY_DECIMALS = 2
        const val QTY_DECIMALS = 3
        const val COST_DECIMALS = 5
        private const val PERCENT_DECIMALS = 2
        private const val MAX_BASIS_POINTS = 10_000L

        fun nameKey(name: String): String = name.trim().replace(Regex("\\s+"), " ").lowercase(java.util.Locale.ROOT)
    }
}

private fun importText(
    cells: List<String>,
    field: ImportField,
    target: ImportTarget,
    mapping: Map<ImportField, Int>,
): String? {
    val column = if (target in field.targets) mapping[field] else null
    val text = column?.let { cells.getOrNull(it)?.trim() }
    return text?.takeIf { it.isNotEmpty() }
}

private fun importNumber(
    cells: List<String>,
    field: ImportField,
    decimals: Int,
    target: ImportTarget,
    mapping: Map<ImportField, Int>,
): Long? {
    val raw = importText(cells, field, target, mapping) ?: return null
    return ImportNumbers.scaled(raw, decimals)
        ?: throw ImportPlanner.RowFailure(com.moamen.pos.domain.imports.ImportError.BAD_NUMBER, field)
}
