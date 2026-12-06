package com.moamen.pos.ui.viewmodel

import com.moamen.pos.data.CategoryNames
import com.moamen.pos.data.ProductStockLinkValidator
import com.moamen.pos.data.model.Customer
import com.moamen.pos.data.model.Expense
import com.moamen.pos.data.model.Product
import com.moamen.pos.data.model.StockItem
import com.moamen.pos.data.model.Supplier
import com.moamen.pos.data.repository.ExportRepository
import com.moamen.pos.data.repository.PosRepository
import com.moamen.pos.domain.kitchen.PrepTimeInput
import com.moamen.pos.domain.permission.ActionPermission
import com.moamen.pos.util.AppDispatchers
import com.moamen.pos.util.AppLog
import com.moamen.pos.util.BackupHelper
import com.moamen.pos.util.Money
import com.moamen.pos.util.Qty
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** ترويسة ملف المنتجات CSV. العمود الأخير (PrepTimeMinutes) اختياري عند الاستيراد، فالملفات القديمة بتتقري عادي. */
private const val PRODUCTS_CSV_HEADER =
    "ID,Name,Category,Price,CostPrice,WholesalePrice,StockQuantity,MinStockAlert,Unit,Barcode,TrackingMode," +
        "PrepTimeMinutes"

/**
 * استيراد وتصدير البيانات: المنتجات بصيغة CSV (تصدير واستيراد مع التحقق من ربط المخزون) وملفات Excel/CSV
 * للعملاء والمنتجات والمخزون والموردين، وتصدير سجل الطلبات والمصروفات.
 *
 * لا يعرف شيئاً عن الـViewModel: كل ما يحتاجه يصله عبر الـconstructor، ولا يحمل قيماً افتراضية
 * للمعاملات (لا توجد أصلاً في هذه الدوال).
 *
 * @param allCustomers وallProducts وallIngredients وallSuppliers وallExpenses تُستدعى وقت التصدير
 *   لقراءة القوائم الحالية من تدفقات الـViewModel (لا تُحفظ نتيجتها)، فإن كانت فارغة تُقرأ من القاعدة.
 */
@Suppress("LongParameterList") // تبعيات تُحقن من PosViewModel (دوال قراءة/كتابة)، لا حالة متراكمة
internal class DataTransferOperations(
    private val scope: CoroutineScope,
    private val repository: PosRepository,
    private val exports: ExportRepository,
    private val permissions: PermissionGate,
    private val allCustomers: () -> List<Customer>,
    private val allProducts: () -> List<Product>,
    private val allIngredients: () -> List<StockItem>,
    private val allSuppliers: () -> List<Supplier>,
    private val allExpenses: () -> List<Expense>,
) {
    fun exportProductsCsv(onReady: (String) -> Unit) {
        if (!permissions.has(Permission.INVENTORY)) return
        scope.launch(AppDispatchers.io) {
            val productViews = repository.getAllProductViewsSync()
            val categoryNameById = repository.getAllCategoriesSync().associate { it.id to it.name }
            val sb = java.lang.StringBuilder()
            sb.appendLine(PRODUCTS_CSV_HEADER)
            for (pv in productViews) {
                val p = pv.product
                val cleanName = p.name.replace(",", " ")
                val cleanCat =
                    p.categoryId
                        ?.let { categoryNameById[it] }
                        .orEmpty()
                        .replace(",", " ")
                val fields =
                    listOf(
                        p.id,
                        cleanName,
                        cleanCat,
                        p.price,
                        pv.costPrice,
                        p.wholesalePrice,
                        pv.stockQuantity,
                        pv.minStockAlert,
                        p.unit,
                        p.barcode.orEmpty(),
                        p.trackingMode,
                        PrepTimeInput.toMinutesText(p.prepTimeSeconds),
                    )
                sb.appendLine(fields.joinToString(","))
            }
            withContext(Dispatchers.Main) {
                onReady(sb.toString())
            }
        }
    }

    fun importProductsCsv(
        csvContent: String,
        onResult: (Boolean, String) -> Unit,
    ) {
        if (!permissions.has(Permission.INVENTORY)) {
            onResult(false, PERMISSION_DENIED_MESSAGE)
            return
        }
        scope.launch(AppDispatchers.io) {
            try {
                val lines = csvContent.lines().filter { it.isNotBlank() }
                if (lines.size <= 1) {
                    withContext(Dispatchers.Main) { onResult(false, "ملف CSV فارغ أو لا يحتوي على بيانات صالحة") }
                    return@launch
                }
                var count = 0
                var skipped = 0
                for (i in 1 until lines.size) {
                    val cols = lines[i].split(",")
                    if (cols.size >= 4) {
                        val name = cols.getOrNull(1)?.trim() ?: continue
                        val cat = CategoryNames.normalizeLegacy(cols.getOrNull(2)?.trim() ?: "")
                        val price = cols.getOrNull(3)?.trim()?.toDoubleOrNull() ?: 0.0
                        val cost = cols.getOrNull(4)?.trim()?.toDoubleOrNull() ?: 0.0
                        val wholesale = cols.getOrNull(5)?.trim()?.toDoubleOrNull() ?: 0.0
                        val stock = cols.getOrNull(6)?.trim()?.toDoubleOrNull() ?: 0.0
                        val minAlert = cols.getOrNull(7)?.trim()?.toDoubleOrNull() ?: 5.0
                        val unit = cols.getOrNull(8)?.trim() ?: "قطعة"
                        // باركود فارغ في الملف: يُولَّد باركود داخلي فريد (التوليد القديم بالوقت كان يتصادم مع القيد الفريد)
                        val barcode =
                            cols
                                .getOrNull(9)
                                ?.trim()
                                .orEmpty()
                                .ifBlank { repository.generateUniqueBarcode() }
                        val trackingMode = cols.getOrNull(10)?.trim()?.ifBlank { "SIMPLE" } ?: "SIMPLE"
                        // عمود اختياري (وقت التحضير بالدقايق): الفاضي أو الغلط = من غير وقت
                        val prepSeconds = PrepTimeInput.secondsOrNull(cols.getOrNull(11).orEmpty())

                        val isSimpleOrBatch = trackingMode == "SIMPLE" || trackingMode == "BATCH"
                        val stockItem =
                            if (isSimpleOrBatch) {
                                StockItem(
                                    name = name,
                                    unit = unit,
                                    costPerUnitMilli = Money.costFromPounds(cost),
                                    stockQuantity = 0L,
                                    minStockAlert = Qty.fromDouble(minAlert),
                                    itemType = "RESALE",
                                    trackingMode = trackingMode,
                                )
                            } else {
                                null
                            }

                        val dummyProd =
                            Product(
                                name = name,
                                price = Money.fromPounds(price),
                                wholesalePrice = Money.fromPounds(wholesale),
                                barcode = barcode,
                                unit = unit,
                                trackingMode = trackingMode,
                                stockItemId = if (isSimpleOrBatch) 1L else null,
                                prepTimeSeconds = prepSeconds,
                            )
                        val violations =
                            ProductStockLinkValidator.validate(
                                dummyProd,
                                if (isSimpleOrBatch) stockItem?.copy(id = 1L) else null,
                                emptyList(),
                            )
                        if (violations.isNotEmpty()) {
                            skipped++
                            continue
                        }

                        val newId =
                            repository.createProductWithStock(
                                product = dummyProd.copy(stockItemId = null),
                                stockItem = stockItem,
                                openingQty = Qty.fromDouble(stock),
                                recipeLines = emptyList(),
                                categoryName = cat,
                            )
                        // -1 = الباركود مستعمل بالفعل: يُتخطى الصف
                        if (newId > 0L) count++ else skipped++
                    }
                }
                withContext(Dispatchers.Main) {
                    val msg =
                        if (skipped > 0) {
                            "تم استيراد $count منتج بنجاح (تم تخطي $skipped منتج لمخالفتها قواعد ربط المخزون أو لتكرار الباركود)"
                        } else {
                            "تم استيراد $count منتج بنجاح!"
                        }
                    onResult(true, msg)
                }
            } catch (e: android.database.sqlite.SQLiteException) {
                withContext(Dispatchers.Main) {
                    onResult(false, "فشل استيراد المنتجات: ${e.localizedMessage}")
                }
            }
        }
    }

    fun exportCustomersExcel(onReady: (String) -> Unit) {
        if (!permissions.has(Permission.POS)) return
        scope.launch(AppDispatchers.io) {
            val customers = allCustomers().ifEmpty { exports.getAllCustomersSync() }
            val csv = BackupHelper.exportCustomersToCsv(customers)
            withContext(Dispatchers.Main) {
                onReady(csv)
            }
        }
    }

    fun importCustomersExcel(
        csvText: String,
        onResult: (Boolean, String) -> Unit,
    ) {
        if (!permissions.has(Permission.POS)) {
            onResult(false, PERMISSION_DENIED_MESSAGE)
            return
        }
        scope.launch(AppDispatchers.io) {
            try {
                val parsed = BackupHelper.importCustomersFromCsv(csvText)
                if (parsed.isEmpty()) {
                    withContext(Dispatchers.Main) {
                        onResult(false, "لم يتم العثور على بيانات صالحة في ملف الإكسيل")
                    }
                    return@launch
                }
                repository.insertCustomers(parsed)
                withContext(Dispatchers.Main) {
                    onResult(true, "تم استيراد ${parsed.size} عميل بنجاح!")
                }
            } catch (e: android.database.sqlite.SQLiteException) {
                AppLog.w("PosViewModel", "Customer import failed: ${e.javaClass.simpleName}")
                withContext(Dispatchers.Main) {
                    onResult(false, "تعذر استيراد العملاء. تحقق من الملف وحاول مرة أخرى.")
                }
            }
        }
    }

    fun exportProductsExcel(onReady: (String) -> Unit) {
        if (!permissions.has(Permission.INVENTORY)) return
        scope.launch(AppDispatchers.io) {
            val products = allProducts().ifEmpty { repository.getAllProductsSync() }
            val categoryNameById = repository.getAllCategoriesSync().associate { it.id to it.name }
            val csv = BackupHelper.exportProductsToCsv(products, categoryNameById)
            withContext(Dispatchers.Main) {
                onReady(csv)
            }
        }
    }

    fun importProductsExcel(
        csvText: String,
        onResult: (Boolean, String) -> Unit,
    ) {
        if (!permissions.has(Permission.INVENTORY)) {
            onResult(false, PERMISSION_DENIED_MESSAGE)
            return
        }
        scope.launch(AppDispatchers.io) {
            try {
                val parsed = BackupHelper.importProductsFromCsv(csvText)
                if (parsed.isEmpty()) {
                    withContext(Dispatchers.Main) {
                        onResult(false, "لم يتم العثور على منتجات صالحة في الملف")
                    }
                    return@launch
                }
                var imported0 = 0
                parsed.forEach { imported ->
                    val p = imported.product
                    val newId =
                        repository.createProductWithStock(
                            product = p.copy(id = 0L, trackingMode = "SIMPLE", stockItemId = null),
                            stockItem =
                                StockItem(
                                    name = p.name,
                                    unit = p.unit,
                                    costPerUnitMilli = 0L,
                                    stockQuantity = 0L,
                                    minStockAlert = 0L,
                                    itemType = "RESALE",
                                ),
                            openingQty = 0L,
                            recipeLines = emptyList(),
                            categoryName = imported.categoryName,
                        )
                    if (newId > 0L) imported0++
                }
                withContext(Dispatchers.Main) {
                    val skippedRows = parsed.size - imported0
                    val suffix = if (skippedRows > 0) " (تم تخطي $skippedRows منتج لتكرار الباركود)" else ""
                    onResult(true, "تم استيراد $imported0 منتج بنجاح إلى قائمة البيع!$suffix")
                }
            } catch (e: android.database.sqlite.SQLiteException) {
                AppLog.w("PosViewModel", "Product import failed: ${e.javaClass.simpleName}")
                withContext(Dispatchers.Main) {
                    onResult(false, "تعذر استيراد المنتجات. تحقق من الملف وحاول مرة أخرى.")
                }
            }
        }
    }

    fun exportInventoryExcel(onReady: (String) -> Unit) {
        if (!permissions.has(Permission.INVENTORY)) return
        scope.launch(AppDispatchers.io) {
            val ingredients = allIngredients().ifEmpty { repository.getAllStockItemsSync() }
            val csv = BackupHelper.exportInventoryToCsv(ingredients)
            withContext(Dispatchers.Main) {
                onReady(csv)
            }
        }
    }

    fun importInventoryExcel(
        csvText: String,
        onResult: (Boolean, String) -> Unit,
    ) {
        if (!permissions.has(Permission.INVENTORY)) {
            onResult(false, PERMISSION_DENIED_MESSAGE)
            return
        }
        scope.launch(AppDispatchers.io) {
            try {
                val parsed = BackupHelper.importInventoryFromCsv(csvText)
                if (parsed.isEmpty()) {
                    withContext(Dispatchers.Main) {
                        onResult(false, "لم يتم العثور على مواد خام صالحة في الملف")
                    }
                    return@launch
                }
                parsed.forEach { item ->
                    repository.createStockItemWithOpening(
                        StockItem(
                            id = item.id,
                            name = item.name,
                            unit = item.unit,
                            costPerUnitMilli = item.costPerUnitMilli,
                            stockQuantity = 0L,
                            minStockAlert = item.minStockAlert,
                            itemType = item.itemType,
                            trackingMode = item.trackingMode,
                            category = item.category,
                        ),
                        item.stockQuantity,
                    )
                }
                withContext(Dispatchers.Main) {
                    onResult(true, "تم استيراد ${parsed.size} صنف إلى المخزون بنجاح!")
                }
            } catch (e: android.database.sqlite.SQLiteException) {
                AppLog.w("PosViewModel", "Inventory import failed: ${e.javaClass.simpleName}")
                withContext(Dispatchers.Main) {
                    onResult(false, "تعذر استيراد المخزون. تحقق من الملف وحاول مرة أخرى.")
                }
            }
        }
    }

    fun exportSuppliersExcel(onReady: (String) -> Unit) {
        if (!permissions.has(Permission.PURCHASES)) return
        scope.launch(AppDispatchers.io) {
            val suppliers = allSuppliers().ifEmpty { exports.getAllSuppliersSync() }
            val csv = BackupHelper.exportSuppliersToCsv(suppliers)
            withContext(Dispatchers.Main) {
                onReady(csv)
            }
        }
    }

    fun importSuppliersExcel(
        csvText: String,
        onResult: (Boolean, String) -> Unit,
    ) {
        if (!permissions.has(Permission.PURCHASES)) {
            onResult(false, PERMISSION_DENIED_MESSAGE)
            return
        }
        scope.launch(AppDispatchers.io) {
            try {
                val parsed = BackupHelper.importSuppliersFromCsv(csvText)
                if (parsed.isEmpty()) {
                    withContext(Dispatchers.Main) {
                        onResult(false, "لم يتم العثور على موردين صالحين في الملف")
                    }
                    return@launch
                }
                repository.insertSuppliers(parsed)
                withContext(Dispatchers.Main) {
                    onResult(true, "تم استيراد ${parsed.size} مورد بنجاح!")
                }
            } catch (e: android.database.sqlite.SQLiteException) {
                AppLog.w("PosViewModel", "Supplier import failed: ${e.javaClass.simpleName}")
                withContext(Dispatchers.Main) {
                    onResult(false, "تعذر استيراد الموردين. تحقق من الملف وحاول مرة أخرى.")
                }
            }
        }
    }

    fun exportOrdersExcel(onReady: (String) -> Unit) {
        if (!permissions.has(Permission.REPORTS) || !permissions.authorize(ActionPermission.REPORTS_EXPORT)) return
        scope.launch(AppDispatchers.io) {
            val orders = exports.getAllOrdersSync()
            val csv = BackupHelper.exportOrdersToCsv(orders)
            withContext(Dispatchers.Main) {
                onReady(csv)
            }
        }
    }

    fun exportExpensesExcel(onReady: (String) -> Unit) {
        if (!permissions.has(Permission.EXPENSES) || !permissions.authorize(ActionPermission.REPORTS_EXPORT)) return
        scope.launch(AppDispatchers.io) {
            val expenses = allExpenses().ifEmpty { exports.getAllExpensesSync() }
            val csv = BackupHelper.exportExpensesToCsv(expenses)
            withContext(Dispatchers.Main) {
                onReady(csv)
            }
        }
    }
}
